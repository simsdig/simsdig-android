package com.android.feature.qrscan.ui.result

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.qrscan.domain.model.QrScanRefusal
import com.android.feature.qrscan.domain.model.QrScanResult
import com.android.feature.qrscan.ui.scanner.QrScannerOutcome

/**
 * Renders a finished scan.
 *
 * This is the **only** place that knows what a Core QR type looks like. The `when` below is a
 * renderer lookup, not a guard: an unrecognised type is a first-class branch that tells the user to
 * update, so Core can ship a new QR feature and users on this build meet it politely instead of
 * meeting a crash. Teaching the app a new type means adding one branch here and one subtype in the
 * mapper — the scanner screen, the repository and the endpoint are untouched.
 */
@Composable
fun QrResultSheet(
    outcome: QrScannerOutcome,
    onScanAgain: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A ModalBottomSheet spans the window, so the result is capped as one column and centred:
    // otherwise on a tablet the icon, the sentence and the two buttons sit a metre apart. This also
    // makes ButtonCustom's own cap a no-op here, which is what keeps the buttons the same width as
    // the text above them. A no-op on a phone.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 24.dp)
            .contentWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (outcome) {
            is QrScannerOutcome.Resolved -> when (val result = outcome.result) {
                is QrScanResult.CourseAttendance -> CourseAttendanceResult(result)
                is QrScanResult.Unsupported -> ResultHeader(
                    icon = Icons.Filled.SystemUpdateAlt,
                    tint = Info,
                    title = "Fitur ini belum didukung",
                    message = "Kode berhasil dibaca, tapi versi aplikasi Anda belum mengenali " +
                        "jenisnya. Perbarui aplikasi untuk memakainya.",
                )
            }

            is QrScannerOutcome.Blocked -> ResultHeader(
                icon = if (outcome.refusal.alreadyDone) Icons.Filled.TaskAlt else Icons.Filled.ErrorOutline,
                tint = if (outcome.refusal.alreadyDone) Success else Error,
                title = if (outcome.refusal.alreadyDone) "Sudah tercatat" else "Tidak bisa diproses",
                message = outcome.refusal.message,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        ButtonCustom(
            text = "Selesai",
            onClick = onClose,
            isFullWidth = true,
            backgroundColor = Primary,
        )

        Spacer(modifier = Modifier.height(8.dp))

        ButtonCustom(
            text = "Pindai lagi",
            onClick = onScanAgain,
            isFullWidth = true,
            backgroundColor = Color.Transparent,
            textColor = Primary,
            borderColor = Primary,
        )
    }
}

/** Icon + title + explanation, the shape every result shares. */
@Composable
internal fun ResultHeader(
    icon: ImageVector,
    tint: Color,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(color = tint.copy(alpha = 0.12f), shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(34.dp),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = title,
            fontFamily = CustomFontFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = message,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
        )
    }
}

/** A labelled line inside a result's detail card. */
@Composable
internal fun ResultDetailRow(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            color = TextSecondaryLight,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight,
            textAlign = TextAlign.End,
        )
    }
}

// === Previews ===

/**
 * A refusal at all three window widths (see [AdaptivePreviews]). Compact must look exactly as the
 * sheet does today; on the two tablet frames the icon, the sentence and the buttons stay one column
 * wide instead of spreading across the window.
 */
@AdaptivePreviews
@Composable
private fun QrResultSheetBlockedPreview() {
    CoreAppTheme(darkTheme = false) {
        QrResultSheet(
            outcome = QrScannerOutcome.Blocked(
                refusal = QrScanRefusal(
                    code = "E-520003",
                    message = "Kode ini sudah tidak berlaku. Minta guru menampilkan kode terbaru, " +
                        "lalu pindai lagi.",
                    recoverable = false,
                ),
            ),
            onScanAgain = {},
            onClose = {},
        )
    }
}
