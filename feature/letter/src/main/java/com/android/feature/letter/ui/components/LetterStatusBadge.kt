package com.android.feature.letter.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.feature.letter.domain.model.request.RequestStage
import com.android.feature.letter.ui.disposition.components.chipColors

@Composable
fun LetterStatusBadge(stage: RequestStage) {
    val (fill, text) = chipColors(stage.tone())

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, fill.copy(alpha = 0.15f), RoundedCornerShape(8.dp)),
        color = fill.copy(alpha = 0.08f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = stage.iconRes()),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = text
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stage.label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = text,
                fontFamily = CustomFontFamily
            )
        }
    }
}
