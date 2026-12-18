package com.android.feature.violation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.ErrorText
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.SuccessText
import com.android.core.designsystem.theme.Warning
import com.android.core.designsystem.theme.WarningText
import com.android.feature.violation.domain.model.ViolationStatus

@Composable
fun ViolationStatusChip(status: ViolationStatus, modifier: Modifier = Modifier) {
    val (fill, text) = when (status) {
        ViolationStatus.PENDING -> Warning to WarningText
        ViolationStatus.APPROVED -> Success to SuccessText
        ViolationStatus.REJECTED -> Error to ErrorText
    }
    Box(
        modifier = modifier
            .background(fill.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = ViolationFormat.statusLabel(status),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = text,
            fontFamily = CustomFontFamily
        )
    }
}
