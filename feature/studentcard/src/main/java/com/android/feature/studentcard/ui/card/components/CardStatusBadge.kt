package com.android.feature.studentcard.ui.card.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.ErrorLight
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.SuccessLight
import com.android.core.designsystem.theme.Warning
import com.android.core.designsystem.theme.WarningLight
import com.android.feature.studentcard.domain.model.StudentCardStatus

/**
 * The card's state, in Core's exact words — `Belum lengkap`, `Tidak Berlaku`. Never translated,
 * never abbreviated (AND-106).
 *
 * The badge only appears when the state is something the reader has to act on or account for.
 * `Siap` is not: it sits above a card that is plainly there, spending a line of a small screen to
 * confirm what the reader can already see. A status this build does not recognise draws nothing
 * either — an unknown value is not something to describe, and the card underneath is the answer
 * they came for.
 */
@Composable
fun CardStatusBadge(
    status: StudentCardStatus,
    modifier: Modifier = Modifier,
) {
    val label = status.badgeLabel ?: return
    val (foreground, background) = status.colors()

    Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = CustomFontFamily,
        color = foreground,
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(background)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/**
 * What this state is worth putting on screen, which is not the same as what it is called.
 * [StudentCardStatus.label] stays the server's vocabulary in full — it is the domain's, and the
 * download and the tests speak it; this is only what the chip says.
 */
private val StudentCardStatus.badgeLabel: String?
    get() = when (this) {
        StudentCardStatus.INCOMPLETE, StudentCardStatus.FORMER_STUDENT -> label
        StudentCardStatus.READY, StudentCardStatus.UNKNOWN -> null
    }

@Composable
private fun StudentCardStatus.colors(): Pair<Color, Color> = when (this) {
    StudentCardStatus.INCOMPLETE -> Warning to WarningLight
    StudentCardStatus.FORMER_STUDENT -> Error to ErrorLight
    // Unreachable — badgeLabel already returned for these two — but the compiler wants the arm.
    StudentCardStatus.READY, StudentCardStatus.UNKNOWN -> Success to SuccessLight
}
