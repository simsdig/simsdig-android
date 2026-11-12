package com.android.core.assessment.integrity

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import com.android.core.common.assessment.AssessmentSession
import kotlinx.coroutines.delay

/** The lock task tier actually in force: read back from the system, never assumed (AND-59). */
enum class LockTaskTier {
    /** Device-owner lock task: no gesture leaves the app. */
    LOCKED,

    /** Screen pinning: the student can leave with the unpin gesture. */
    PINNED,

    NONE,
}

fun lockTaskTierOf(lockTaskModeState: Int): LockTaskTier = when (lockTaskModeState) {
    ActivityManager.LOCK_TASK_MODE_LOCKED -> LockTaskTier.LOCKED
    ActivityManager.LOCK_TASK_MODE_PINNED -> LockTaskTier.PINNED
    else -> LockTaskTier.NONE
}

/** Immersive-sticky: an edge swipe still reveals the bars. Leaves `decorFitsSystemWindows` alone,
 *  since resetting it breaks edge-to-edge for every later screen. */
fun Activity.setAssessmentFullscreen(enabled: Boolean) {
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    if (enabled) {
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

/** Best-effort: without a Device Policy Controller this degrades to screen pinning, so read the
 *  result with [Activity.lockTaskTier]. Failures are swallowed because some OEMs disable pinning. */
fun Activity.setAssessmentLockTask(enabled: Boolean) {
    try {
        if (enabled) startLockTask() else stopLockTask()
    } catch (_: IllegalArgumentException) {
    } catch (_: SecurityException) {
    }
}

fun Activity.lockTaskTier(): LockTaskTier {
    val manager = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return LockTaskTier.NONE
    return lockTaskTierOf(manager.lockTaskModeState)
}

/** FLAG_SECURE: no gesture bypasses it, but it cannot stop a second camera. */
fun Activity.setAssessmentScreenCaptureBlocked(enabled: Boolean) {
    if (enabled) {
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

/** Pre-31 fallback for [setAssessmentHideOverlayWindows]: overlays still show, but touches through
 *  them are ignored. */
fun Activity.setAssessmentFilterObscuredTouches(enabled: Boolean) {
    window.decorView.filterTouchesWhenObscured = enabled
}

/** API 31+ only; needs `HIDE_OVERLAY_WINDOWS` in this module's manifest (AND-65). */
fun Activity.setAssessmentHideOverlayWindows(enabled: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        window.setHideOverlayWindows(enabled)
    }
}

fun Activity.setAssessmentLockdown(enabled: Boolean) {
    setAssessmentWindowLockdown(enabled)
    setAssessmentLockTask(enabled)
}

/** Everything but lock task, which only [AssessmentLockdownEffect] may time. */
private fun Activity.setAssessmentWindowLockdown(enabled: Boolean) {
    setAssessmentFullscreen(enabled)
    setAssessmentScreenCaptureBlocked(enabled)
    setAssessmentFilterObscuredTouches(enabled)
    setAssessmentHideOverlayWindows(enabled)
}

/** The tier is not readable the instant `startLockTask()` returns, so it is sampled until it settles. */
private const val LOCK_TIER_PROBES = 6
private const val LOCK_TIER_PROBE_DELAY_MS = 500L

/** The unpin gesture has no callback, so the tier is re-read this often while the lockdown runs (SG-479). */
private const val LOCK_TIER_WATCH_DELAY_MS = 1_000L

/**
 * Holds the lockdown while [active] and releases it when [active] turns false or the caller leaves
 * composition. The window half is re-applied on every return to the foreground.
 *
 * Lock task is requested only when [active] or [lockTaskRequest] changes: on the pinning tier the
 * system confirmation cannot be taken back, so re-asking on resume could pin a screen that is about
 * to lock. Only what this effect switched on is switched off ([LockdownHold]), so a school kiosk lock
 * or someone else's FLAG_SECURE survives. A configuration change releases nothing (SG-30), and a pin
 * accepted after release is released when it lands (SG-278).
 *
 * While [active] the tier is also re-read every second in the foreground, so an unpin reaches
 * [onLockTier], and [AssessmentSession] says an assessment is running (SG-479).
 */
@Composable
fun AssessmentLockdownEffect(
    active: Boolean,
    lockTaskRequest: Int,
    onLockTier: (LockTaskTier) -> Unit = {},
) {
    val activity = LocalActivity.current
    val currentOnLockTier by rememberUpdatedState(onLockTier)
    var resumeTick by remember { mutableIntStateOf(0) }
    val hold = remember { LockdownHold() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(active, resumeTick) {
        if (hold.takeWindow(active)) activity?.setAssessmentWindowLockdown(active)
    }
    LaunchedEffect(active, lockTaskRequest) {
        applyLockTask(activity, active, hold, currentOnLockTier)
    }
    LaunchedEffect(active, lifecycleOwner) {
        if (!active) lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { releaseLateLockTask(activity, hold) }
    }
    LaunchedEffect(active, lifecycleOwner) {
        if (active && activity != null) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { watchLockTier(activity) { currentOnLockTier(it) } }
        }
    }
    DisposableEffect(active) {
        AssessmentSession.setActive(active)
        onDispose {
            if (activity?.isChangingConfigurations != true) AssessmentSession.setActive(false)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            if (activity?.isChangingConfigurations == true) return@onDispose
            if (hold.takeWindow(false)) activity?.setAssessmentWindowLockdown(false)
            val inForce = activity != null && activity.lockTaskTier() != LockTaskTier.NONE
            if (hold.takeLockTask(false, inForce) || hold.takeLateLockTask(inForce)) {
                activity?.setAssessmentLockTask(false)
            }
        }
    }
}

/**
 * Which halves of the lockdown were switched on here, so only those are switched off. A lock task
 * already [inForce] while active is adopted without asking again; one released before it was in
 * force may still land, and [takeLateLockTask] answers once whether to release it (SG-278).
 */
internal class LockdownHold {
    private var window = false
    private var lockTask = false
    private var lateLockTask = false

    val owesLateLockTask: Boolean get() = lateLockTask

    fun takeWindow(active: Boolean): Boolean = (active || window).also { if (it) window = active }

    fun takeLockTask(active: Boolean, inForce: Boolean = false): Boolean {
        if (active) lateLockTask = false
        if (active && inForce) {
            lockTask = true
            return false
        }
        return (active || lockTask).also {
            if (it) {
                if (!active) lateLockTask = !inForce
                lockTask = active
            }
        }
    }

    fun takeLateLockTask(inForce: Boolean): Boolean = (lateLockTask && inForce).also { if (it) lateLockTask = false }
}

private suspend fun applyLockTask(
    activity: Activity?,
    active: Boolean,
    hold: LockdownHold,
    onLockTier: (LockTaskTier) -> Unit,
) {
    val inForce = activity != null && activity.lockTaskTier() != LockTaskTier.NONE
    if (hold.takeLockTask(active, inForce)) activity?.setAssessmentLockTask(active)

    if (!active) {
        onLockTier(LockTaskTier.NONE)
        return
    }
    for (probe in 0 until LOCK_TIER_PROBES) {
        if (probe > 0) delay(LOCK_TIER_PROBE_DELAY_MS)
        val tier = activity?.lockTaskTier() ?: LockTaskTier.NONE
        onLockTier(tier)
        if (tier != LockTaskTier.NONE) break
    }
}

private suspend fun watchLockTier(activity: Activity, onLockTier: (LockTaskTier) -> Unit) {
    while (true) {
        delay(LOCK_TIER_WATCH_DELAY_MS)
        onLockTier(activity.lockTaskTier())
    }
}

/** Polls until a late pin lands and is released; a declined confirmation keeps it polling cheaply. */
private suspend fun releaseLateLockTask(activity: Activity?, hold: LockdownHold) {
    if (activity == null) return
    while (hold.owesLateLockTask) {
        if (hold.takeLateLockTask(activity.lockTaskTier() != LockTaskTier.NONE)) {
            activity.setAssessmentLockTask(false)
            return
        }
        delay(LOCK_TIER_PROBE_DELAY_MS)
    }
}
