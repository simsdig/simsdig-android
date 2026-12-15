package com.android.feature.letter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.letter.domain.model.ChipTone
import com.android.feature.letter.domain.model.StatusChip

/** Fill colours of the tone, with the text step so the label keeps its contrast in dark mode. */
@Composable
fun chipColors(tone: ChipTone): Pair<Color, Color> {
    val colors = LocalAppColors.current
    return when (tone) {
        ChipTone.INFO -> colors.info to colors.infoText
        ChipTone.WARNING -> colors.warning to colors.warningText
        ChipTone.SUCCESS -> colors.success to colors.successText
        ChipTone.ERROR -> colors.error to colors.errorText
        ChipTone.NEUTRAL -> colors.textSecondary to colors.textSecondary
    }
}

@Composable
fun ToneChip(chip: StatusChip, modifier: Modifier = Modifier) {
    val (fill, text) = chipColors(chip.tone)
    Text(
        text = chip.label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = text,
        modifier = modifier
            .background(fill.copy(alpha = 0.15f), RoundedCornerShape(BorderRadius.xs))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
