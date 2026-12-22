package com.android.feature.violation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Error16
import com.android.core.designsystem.theme.ErrorText
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Info16
import com.android.core.designsystem.theme.InfoText
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.Success16
import com.android.core.designsystem.theme.SuccessText
import com.android.core.designsystem.theme.Warning
import com.android.core.designsystem.theme.Warning16
import com.android.core.designsystem.theme.WarningText
import com.android.feature.violation.domain.model.PointBand
import com.android.feature.violation.domain.model.PointTone

/** The web's "12 / 100" chip, coloured by `violationPointColor`. */
@Composable
fun PointTotalChip(points: Int, limit: Int, modifier: Modifier = Modifier) {
    val tone = PointTone.of(points, limit)
    TonalChip(label = "$points / $limit", fill = tone.fill, text = tone.text, modifier = modifier)
}

internal val PointTone.fill: Color
    @Composable @ReadOnlyComposable
    get() = when (this) {
        PointTone.CLEAN -> Success
        PointTone.SOME -> Info
        PointTone.HALF -> Warning
        PointTone.AT_LIMIT -> Error
    }

/** The light wash behind the tone's ink, for a badge or an icon tile. */
internal val PointTone.wash: Color
    @Composable @ReadOnlyComposable
    get() = when (this) {
        PointTone.CLEAN -> Success16
        PointTone.SOME -> Info16
        PointTone.HALF -> Warning16
        PointTone.AT_LIMIT -> Error16
    }

internal val PointTone.text: Color
    @Composable @ReadOnlyComposable
    get() = when (this) {
        PointTone.CLEAN -> SuccessText
        PointTone.SOME -> InfoText
        PointTone.HALF -> WarningText
        PointTone.AT_LIMIT -> ErrorText
    }

/** The web's Status column, coloured by `violationStudentStatus`. */
@Composable
fun PointBandChip(band: PointBand, modifier: Modifier = Modifier) {
    val (fill, text) = when (band) {
        PointBand.SAFE -> Success to SuccessText
        PointBand.NEAR_LIMIT -> Warning to WarningText
        PointBand.AT_LIMIT -> Error to ErrorText
    }
    TonalChip(label = band.label, fill = fill, text = text, modifier = modifier)
}

@Composable
fun ReductionChip(modifier: Modifier = Modifier) {
    TonalChip(label = "Pengurangan", fill = Info, text = InfoText, modifier = modifier)
}

@Composable
private fun TonalChip(label: String, fill: Color, text: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(fill.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = text, fontFamily = CustomFontFamily)
    }
}
