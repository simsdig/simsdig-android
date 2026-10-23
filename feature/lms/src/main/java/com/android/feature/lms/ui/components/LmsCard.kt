package com.android.feature.lms.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundPaperLight

// Paper, not tonalElevation: M3 blends the blue surfaceTint into the fill. Depth comes from the shadow alone.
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
