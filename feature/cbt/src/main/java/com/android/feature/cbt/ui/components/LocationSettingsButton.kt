package com.android.feature.cbt.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.android.core.designsystem.theme.Primary
import com.android.feature.cbt.ui.components.permission.isLocationEnabled
import com.android.feature.cbt.ui.components.permission.openLocationSettings

/** Tracks the device's location toggle (GPS on/off, AND-53), independent of app permission —
 *  rechecked on every `ON_RESUME` since a student typically flips it from the quick-settings
 *  panel or the system Settings app and comes straight back without the process restarting. */
@Composable
fun rememberLocationEnabledState(): Boolean {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(context.isLocationEnabled()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) enabled = context.isLocationEnabled()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return enabled
}

/** Opens the device's location toggle screen so the student can turn GPS back on (AND-53), offered
 *  in the exam info card alongside [rememberLocationEnabledState] when a `requireLocation` exam is
 *  opened with location off. An offer, not a demand: since CR-706 nothing is blocked on it, which is
 *  why the tint is the ordinary accent rather than the refusal red it wore while it was a way out of
 *  a gate. */
@Composable
fun LocationSettingsButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    OutlinedButton(
        onClick = { context.openLocationSettings() },
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Primary),
        modifier = modifier,
    ) {
        Icon(imageVector = Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text = "Aktifkan Lokasi", style = MaterialTheme.typography.labelLarge)
    }
}
