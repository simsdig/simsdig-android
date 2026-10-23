package com.android.feature.auth.ui.school.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.SurfaceContainerHigh
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.auth.R
import com.android.feature.auth.ui.school.SchoolUiModel

private val FieldHeight = 56.dp
private val SchoolLogoSize = 32.dp
private val PlaceholderIconSize = 24.dp
private val CaretSize = 16.dp

@Composable
fun OnboardingSchoolSelect(
    selectedSchool: SchoolUiModel?,
    isLoadingSchools: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(FieldHeight)
            .clip(RoundedCornerShape(BorderRadius.lgPlus))
            .background(SurfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (selectedSchool != null) {
            AsyncImage(
                model = selectedSchool.logoUrl?.takeIf { it.isNotEmpty() },
                contentDescription = null,
                modifier = Modifier
                    .size(SchoolLogoSize)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
                fallback = painterResource(R.drawable.simsdig_logo),
                error = painterResource(R.drawable.simsdig_logo),
                placeholder = painterResource(R.drawable.simsdig_logo),
            )
        } else {
            Icon(
                painter = painterResource(id = R.drawable.ic_graduation_cap_24),
                contentDescription = null,
                modifier = Modifier.size(PlaceholderIconSize),
                tint = TextSecondaryLight,
            )
        }

        Text(
            text = selectedSchool?.name ?: if (isLoadingSchools) "Memuat sekolah..." else "Pilih Sekolah",
            style = CustomTypography.rowTitle,
            color = if (selectedSchool == null) TextSecondaryLight else TextPrimaryLight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Icon(
            painter = painterResource(id = R.drawable.ic_caret_up_down_24),
            contentDescription = null,
            modifier = Modifier.size(CaretSize),
            tint = TextSecondaryLight,
        )
    }
}
