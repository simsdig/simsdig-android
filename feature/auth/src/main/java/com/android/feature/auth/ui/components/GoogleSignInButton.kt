package com.android.feature.auth.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.auth.R
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.InputBorderLight

/**
 * "Masuk dengan Google" button — card-surface pill with a subtle border and the multi-color
 * Google G logo, sized in lockstep with the school select and password button (52dp height,
 * standard input corner radius) so all three line up. Wire [onClick] to a Credential Manager
 * launcher (see `rememberGoogleSignInAction`).
 */
@Composable
fun GoogleSignInButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    text: String = "Masuk dengan Google",
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            // Full width, but never wider than a form column, matching ButtonCustom: on a tablet
            // the pill is 640dp and centred, on a phone the cap does nothing.
            .contentWidth()
            .height(52.dp),
        shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
        border = BorderStroke(1.dp, InputBorderLight),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
        )
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_google),
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            fontFamily = CustomFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp
        )
    }
}
