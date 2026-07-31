package com.android.feature.lms.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundPaperLight

/**
 * The card surface every LMS panel sits on — plain paper: white in light, the dark card tone in
 * dark. Same recipe as the Beranda "Presensi" widget (paper fill + soft shadow), so a card reads
 * the same wherever it appears in the app.
 *
 * Deliberately not `Surface(tonalElevation = …)`. M3's tonal elevation blends the theme's blue
 * `surfaceTint` into the fill, which tinted every LMS panel pale blue instead of leaving it white.
 * Depth here comes from the shadow alone.
 */
@Composable
fun LmsCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = BackgroundPaperLight,
        shadowElevation = 2.dp,
        content = content,
    )
}
