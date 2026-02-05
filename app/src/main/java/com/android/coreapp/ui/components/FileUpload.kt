package com.android.coreapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextSecondaryLight

@Composable
fun FileUpload(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Int = R.drawable.ic_add_24,
    isError: Boolean = false,
    errorMessage: String? = null
) {
    val tintColor = if (isError) Error else Primary
    val bgColor = if (isError) Error.copy(alpha = 0.1f) else Primary.copy(alpha = 0.1f)
    val iconBgColor = if (isError) Error.copy(alpha = 0.15f) else Primary.copy(alpha = 0.15f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                .background(bgColor)
                .clickable { onClick() }
                .padding(Dimens.FIELD_VERTICAL_PADDING),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(Dimens.ICON_CONTAINER_SIZE)
                    .clip(RoundedCornerShape(Dimens.ICON_CONTAINER_RADIUS))
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    tint = tintColor,
                    modifier = Modifier.size(Dimens.ICON_SIZE)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = CustomFontFamily,
                    color = tintColor
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily,
                    color = TextSecondaryLight
                )
            }
        }

        if (isError && errorMessage != null) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_error_24),
                    contentDescription = null,
                    tint = Error,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = errorMessage,
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily,
                    color = Error
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ButtonPrev(modifier: Modifier = Modifier) {
    FileUpload(
        title = "Upload Dokumen",
        subtitle = "Format File PNG, JPEG, JPG atau PDF(Maks. 5MB)",
        onClick = {},
        modifier = modifier
    )
}

