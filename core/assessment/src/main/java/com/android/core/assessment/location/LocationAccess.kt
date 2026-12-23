package com.android.core.assessment.location

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.android.core.designsystem.theme.Error

/** What stands between a location-required exam or quiz and a start that Core accepts (SG-502, SG-733). */
enum class LocationAccess {
    READY,
    PERMISSION_MISSING,
    SERVICE_OFF;

    /** What the student has to do, null when there is nothing. [noun] is "Ujian" or "Kuis". */
    fun message(noun: String): String? = when (this) {
        READY -> null
        PERMISSION_MISSING -> "$noun ini wajib mengirim lokasi. Izinkan akses lokasi untuk melanjutkan."
        SERVICE_OFF -> "$noun ini wajib mengirim lokasi. Aktifkan lokasi (GPS) di HP-mu untuk melanjutkan."
    }
}

/** Holds [value]; [refresh] reads it again, e.g. once the permission dialog answers. */
class LocationAccessState internal constructor(private val read: () -> LocationAccess) {
    var value by mutableStateOf(read())
        private set

    fun refresh() {
        value = read()
    }
}

/**
 * Read again on every resume and whenever a location provider is switched, since the quick-settings tile
 * changes it without pausing the screen.
 */
@Composable
fun rememberLocationAccess(): LocationAccessState {
    val context = LocalContext.current
    val state = remember {
        LocationAccessState {
            when {
                !context.hasLocationPermission() -> LocationAccess.PERMISSION_MISSING
                !context.isLocationEnabled() -> LocationAccess.SERVICE_OFF
                else -> LocationAccess.READY
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = state.refresh()
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    return state
}

@Composable
fun LocationRequiredNotice(
    access: LocationAccess,
    noun: String,
    onGrantPermission: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = access.message(noun),
) {
    if (message == null) return
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = Error,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        when (access) {
            LocationAccess.PERMISSION_MISSING ->
                LocationSettingsButton(label = "Izinkan Lokasi", onClick = onGrantPermission, modifier = Modifier.fillMaxWidth())
            LocationAccess.SERVICE_OFF -> LocationSettingsButton(modifier = Modifier.fillMaxWidth())
            LocationAccess.READY -> Unit
        }
    }
}
