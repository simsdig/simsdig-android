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
import kotlinx.coroutines.delay

/**
 * Which tier of Android's lock task mode is actually in force (AND-59). The same `startLockTask()`
 * call yields either tier depending on whether a Device Policy Controller has allowlisted the app,
 * so it is read back from `ActivityManager.getLockTaskModeState()` rather than assumed — the
 * student is told what they actually have, never more.
 */
enum class LockTaskTier {
    /** Device-owner lock task: no prompt, and no user gesture leaves the app. */
    LOCKED,

    /** Plain screen pinning: the student can still leave with the system unpin gesture. */
    PINNED,

    /** Neither — the OEM refused pinning, or lock task isn't available on this device. */
    NONE,
}

/** Maps `ActivityManager.getLockTaskModeState()` onto [LockTaskTier]. */
fun lockTaskTierOf(lockTaskModeState: Int): LockTaskTier = when (lockTaskModeState) {
    ActivityManager.LOCK_TASK_MODE_LOCKED -> LockTaskTier.LOCKED
    ActivityManager.LOCK_TASK_MODE_PINNED -> LockTaskTier.PINNED
    else -> LockTaskTier.NONE
}

/** Hides (or restores) both system bars. Immersive-sticky: a swipe from the edge still reveals
 *  them transiently — there's no public API for a normal app to block that swipe outright.
 *
 *  `decorFitsSystemWindows` is left alone: MainActivity is edge-to-edge (`enableEdgeToEdge()`), so
 *  it is already false, and setting it back to true on the way out broke edge-to-edge for every
 *  screen after the first quiz or exam until the activity was recreated. */
fun Activity.setAssessmentFullscreen(enabled: Boolean) {
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    if (enabled) {
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

/** Lock task mode, best-effort. The same call gives two very different things: with the app
 *  allowlisted by a Device Policy Controller it's a true lock with no way out, and without one it
 *  silently degrades to screen pinning, which the student leaves any time via the unpin gesture
 *  (long-press Back+Overview, or swipe-up-and-hold on gesture nav). Device owner can only be
 *  established on a freshly provisioned device, so BYOD student phones only ever reach the
 *  degraded tier — which is why [Activity.lockTaskTier] reads back what was actually granted
 *  instead of trusting this call, and why the server-side app-switch lock remains the enforcement
 *  that can't be walked around. Swallows failures silently: some OEMs disable pinning outright,
 *  and the tier readout tells the student that far better than a mid-attempt error. */
fun Activity.setAssessmentLockTask(enabled: Boolean) {
    try {
        if (enabled) startLockTask() else stopLockTask()
    } catch (_: IllegalArgumentException) {
        // stopLockTask() called while not pinned (e.g. the OEM silently refused startLockTask).
    } catch (_: SecurityException) {
        // Screen pinning disabled/unavailable on this device.
    }
}

/** What the system actually granted, as opposed to what [setAssessmentLockTask] asked for. */
fun Activity.lockTaskTier(): LockTaskTier {
    val manager = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return LockTaskTier.NONE
    return lockTaskTierOf(manager.lockTaskModeState)
}

/** FLAG_SECURE: blocks screenshots and screen recording of this window specifically (also blacks
 *  it out in the Recents thumbnail and on non-secure displays/casting). This is a real, complete
 *  block — unlike fullscreen/lock task above, there's no user gesture that bypasses it. It cannot
 *  stop someone photographing the screen with a second device; no software fix exists for that. */
fun Activity.setAssessmentScreenCaptureBlocked(enabled: Boolean) {
    if (enabled) {
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

/** Floating/overlay apps (chat heads, floating browsers) draw in a window type
 *  (TYPE_APPLICATION_OVERLAY) that a regular app has no authority to disable for other apps —
 *  that requires Device Owner + DevicePolicyManager, not feasible for BYOD student phones (same
 *  constraint as screen pinning above). The practical mitigation available to a normal app is
 *  rejecting touches while something else is drawn on top, so an overlay can't be used to
 *  tap-jack the UI beneath it — the floating bubble itself still shows, but interacting with our
 *  screen through it does nothing.
 *
 *  Kept as the pre-31 fallback for [setAssessmentHideOverlayWindows] below, which does better. */
fun Activity.setAssessmentFilterObscuredTouches(enabled: Boolean) {
    window.decorView.filterTouchesWhenObscured = enabled
}

/** API 31+ finally lets an ordinary app hide other apps' overlay windows over its own, rather than
 *  only refusing touches through them (AND-65) — so the floating bubble that could relay a question
 *  to a helper isn't drawn at all while the attempt is live. Needs `HIDE_OVERLAY_WINDOWS`, declared
 *  in this module's manifest; below 31 [setAssessmentFilterObscuredTouches] remains all there is. */
fun Activity.setAssessmentHideOverlayWindows(enabled: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        window.setHideOverlayWindows(enabled)
    }
}

/** All five restrictions above, on or off together. */
fun Activity.setAssessmentLockdown(enabled: Boolean) {
    setAssessmentWindowLockdown(enabled)
    setAssessmentLockTask(enabled)
}

/** The four that only change this window, so they can be applied early and taken back without the
 *  student ever noticing. Lock task is the odd one out: see [AssessmentLockdownEffect]. */
private fun Activity.setAssessmentWindowLockdown(enabled: Boolean) {
    setAssessmentFullscreen(enabled)
    setAssessmentScreenCaptureBlocked(enabled)
    setAssessmentFilterObscuredTouches(enabled)
    setAssessmentHideOverlayWindows(enabled)
}

/** `startLockTask()` resolves through the system — and on the pinning tier behind a user-facing
 *  confirmation — so the mode isn't readable the instant the call returns. Sample until it settles
 *  rather than reporting "no protection" that is merely early. */
private const val LOCK_TIER_PROBES = 6
private const val LOCK_TIER_PROBE_DELAY_MS = 500L

/**
 * Holds the lockdown (fullscreen, lock task, FLAG_SECURE, obscured-touch filtering, hidden
 * overlays) while [active], and releases it the moment [active] turns false or the caller leaves
 * composition. The screen itself stays put — only the window's mode changes.
 *
 * Re-applied on every return to the foreground: immersive mode and pinning are both things the
 * student can shed on the way out, and coming back to an attempt that quietly stopped enforcing
 * either of them would be the worst of both worlds.
 *
 * Lock task is the exception, asked for only when [active] or [lockTaskRequest] changes. On the
 * pinning tier `startLockTask()` puts up a system confirmation that `stopLockTask()` cannot take
 * back, so asking for it on every return pins a screen the leave's report may be about to lock: the
 * student is left facing "App is pinned" over the locked result. The caller knows when that report
 * has settled, and bumps [lockTaskRequest] then.
 *
 * Only what it switched on is ever switched off (see [LockdownHold]). Every quiz screen hosts
 * this effect, strict or not, and releasing a lockdown that was never held would call
 * `stopLockTask()` under a school's kiosk lock, or clear FLAG_SECURE someone else set.
 *
 * An activity recreation (SG-30) releases nothing: the new activity hosts the same attempt a moment
 * later. Dropping the pin there would lock the phone on a device that asks for the PIN to unpin, and
 * ask the student to pin again. The new window gets the window half again, and the new hold takes
 * over the pin that is still in force without asking for it.
 *
 * A release can also come too early (SG-278). When the attempt locks or ends while the student
 * still has the confirmation open, there is no pin yet for `stopLockTask()` to drop, and accepting
 * the confirmation afterwards pins the result screen and everything after it. The confirmation is a
 * system window that never takes this window's focus and tells the app nothing when it closes, so
 * while such a pin may still land and the screen is in view, the mode is read every half second
 * and a pin that landed late is released. It is released once more on the way out.
 *
 * [onLockTier] receives the tier the system actually granted, [LockTaskTier.NONE] while inactive.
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
 * Which halves of the lockdown [AssessmentLockdownEffect] has actually switched on, so it only
 * ever switches off what it switched on. [takeWindow] and [takeLockTask] answer whether [active]
 * should be applied now — always while active, since a return to the app re-applies, and only
 * once on the way out — and record it.
 *
 * A lock task already [inForce] while active is taken over without being asked for again. After a
 * recreation, or a process restart, it is the pin the attempt already had, and re-asking on the
 * pinning tier can put the confirmation up over a pinned screen. It is released on the way out like
 * one this hold asked for.
 *
 * A lock task released while not yet [inForce] may still land: its confirmation was open, and the
 * student can accept it after the release (SG-278). [takeLateLockTask] answers, once, whether such
 * a pin has landed and is this hold's to release. Activating again forgets it.
 */
internal class LockdownHold {
    private var window = false
    private var lockTask = false
    private var lateLockTask = false

    /** Whether a pin released before it was in force may still land and be this hold's to release. */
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

/** Reads the mode until a late pin lands and is released. A confirmation the student declined
 *  leaves nothing to read, so on a screen nobody leaves this keeps reading: one cheap system call
 *  every half second, and only after an attempt that was released with its confirmation open. */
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
