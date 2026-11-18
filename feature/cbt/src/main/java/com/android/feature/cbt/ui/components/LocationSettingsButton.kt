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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.Primary
import com.android.feature.cbt.ui.components.permission.openLocationSettings

/** Opens the system location settings unless [onClick] says otherwise. */
@Composable
fun LocationSettingsButton(
    modifier: Modifier = Modifier,
    label: String = "Aktifkan Lokasi",
    onClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    OutlinedButton(
        onClick = { if (onClick != null) onClick() else context.openLocationSettings() },
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Primary),
        modifier = modifier,
    ) {
        Icon(imageVector = Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge)
    }
}
