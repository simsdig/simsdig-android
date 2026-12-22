package com.android.feature.violation.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.violation.domain.model.OwnViolationPoints
import com.android.feature.violation.ui.components.OwnViolationPointsCard

@Preview(name = "Light", widthDp = 412, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun OwnViolationPointsCardPreview() {
    CoreAppTheme {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            listOf(15, 50, 85, 110).forEach { total ->
                OwnViolationPointsCard(points = OwnViolationPoints(totalPoints = total, limit = 100))
            }
        }
    }
}
