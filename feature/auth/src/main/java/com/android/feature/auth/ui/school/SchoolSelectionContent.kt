package com.android.feature.auth.ui.school

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.ActionDisabledBgLight
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.LocalAppColors
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.auth.ui.school.components.OnboardingBackgroundShapes
import com.android.feature.auth.ui.school.components.OnboardingCard
import com.android.feature.auth.ui.school.components.OnboardingSchoolSelect
import com.android.feature.auth.ui.school.components.SchoolListBottomSheet

private val ButtonHeight = 56.dp
private val ButtonIndicatorSize = 28.dp

@Composable
fun SchoolSelectionContent(
    uiState: SchoolSelectionUiState,
    onOpenSchoolList: () -> Unit,
    onCloseSchoolList: () -> Unit,
    onSchoolSelected: (SchoolUiModel) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSignInClick: () -> Unit,
    onRetryLoadSchools: () -> Unit,
    modifier: Modifier = Modifier
) {
    var cardOrigin by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {
        OnboardingBackgroundShapes(modifier = Modifier.matchParentSize())

        OnboardingCard(
            backdropOrigin = cardOrigin,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.md)
                .onGloballyPositioned { cardOrigin = it.positionInParent() }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs)
            ) {
                Text(
                    text = "Selamat Datang",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimaryLight,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Silakan pilih instansi sekolah Anda",
                    style = CustomTypography.subtitle,
                    color = TextSecondaryLight,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg)
            ) {
                OnboardingSchoolSelect(
                    selectedSchool = uiState.selectedSchool,
                    isLoadingSchools = uiState.isLoadingSchools,
                    onClick = onOpenSchoolList
                )

                SignInButton(
                    enabled = uiState.selectedSchool != null,
                    isLoading = uiState.isLoading,
                    onClick = onSignInClick
                )

                uiState.errorMessage?.let { message ->
                    Text(
                        text = message,
                        style = CustomTypography.error,
                        color = Error,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (uiState.showSchoolListSheet) {
            SchoolListBottomSheet(
                schools = uiState.schools,
                searchQuery = uiState.searchQuery,
                isLoading = uiState.isLoadingSchools,
                errorMessage = uiState.schoolsError,
                onRetry = onRetryLoadSchools,
                onSchoolSelected = onSchoolSelected,
                onSearchQueryChanged = onSearchQueryChanged,
                onDismiss = onCloseSchoolList
            )
        }
    }
}

@Composable
private fun SignInButton(
    enabled: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onPrimary = LocalAppColors.current.onPrimary
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = modifier
            .fillMaxWidth()
            .height(ButtonHeight),
        shape = RoundedCornerShape(BorderRadius.full),
        contentPadding = PaddingValues(horizontal = Spacing.xl),
        colors = ButtonDefaults.buttonColors(
            containerColor = Primary,
            contentColor = onPrimary,
            disabledContainerColor = if (isLoading) Primary else ActionDisabledBgLight,
            disabledContentColor = if (isLoading) onPrimary else TextDisabledLight
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(ButtonIndicatorSize),
                color = onPrimary
            )
        } else {
            Text(text = "Masuk", style = CustomTypography.buttonLarge)
        }
    }
}
