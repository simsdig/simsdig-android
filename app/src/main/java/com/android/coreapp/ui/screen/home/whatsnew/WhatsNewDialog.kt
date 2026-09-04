package com.android.coreapp.ui.screen.home.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.coreapp.ui.components.ButtonCustom

/**
 * The release note a user meets once, on the first launch after taking an update.
 *
 * Deliberately not dismissible by tapping outside or by back: it is shown at most once per release
 * and the seen-state is written when it closes, so a stray tap while the app is opening would
 * spend the one showing it gets. The single button is the only way out — there is no "don't show
 * again", which would need a switch in Pengaturan to undo and is its own feature.
 */
@Composable
fun WhatsNewDialog(
    release: WhatsNewRelease,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = { /* the button is the only way out — see the doc above */ }) {
        Column(
            modifier = Modifier
                // A Dialog centres what it is given, so a plain cap is all this needs (the same
                // shape the design system's toast uses). Without it the note runs the full width
                // of a tablet window and every highlight becomes a one-line ribbon.
                .widthIn(max = Dimens.MAX_CONTENT_WIDTH)
                .fillMaxWidth()
                .background(BackgroundPaperLight, RoundedCornerShape(20.dp))
                .padding(24.dp)
        ) {
            Text(
                text = "Versi ${release.versionName}",
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Primary
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = release.title,
                fontFamily = CustomFontFamily,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryLight
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                // A long note still has to fit a small screen in landscape, and the button below
                // must stay reachable — so the list scrolls rather than pushing it off.
                modifier = Modifier
                    .weight(weight = 1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                release.highlights.forEach { highlight ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(6.dp)
                                .background(Primary, CircleShape)
                        )
                        Spacer(modifier = Modifier.size(12.dp))
                        Text(
                            text = highlight,
                            fontFamily = CustomFontFamily,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = TextSecondaryLight
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            ButtonCustom(
                text = "Mengerti",
                onClick = onDismiss,
                isFullWidth = true
            )
        }
    }
}
