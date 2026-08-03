package com.android.feature.cbt.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.Error

/**
 * Re-runs the device-integrity check after a recoverable refusal (AND-64): the student went to
 * Setelan, turned off developer options / the remote-control service / the screen mirroring, and
 * came back. Same idiom as [LocationSettingsButton] one card over, deliberately — both are "you can
 * fix this yourself, here's the way back in" affordances shown next to a start error.
 *
 * Only ever shown for reasons the student can actually clear. An emulator or a rooted device is
 * terminal for that device, and offering a retry there would just be a button that can only fail.
 */
@Composable
fun IntegrityRecheckButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Error),
        modifier = modifier,
    ) {
        Icon(imageVector = Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text = "Cek ulang", style = MaterialTheme.typography.labelLarge)
    }
}
