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

// The M3 button on the Figma card is 56 dp - 24 x 16 padding around a 24 dp line. The height is
// pinned so the 28 dp indicator that replaces the label while signing in cannot grow it.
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
    // Where the card sits on this screen, so its frosted backdrop can draw the shapes exactly
    // where the screen draws them. The card is a direct child of this Box, and the shapes fill
    // the Box from its origin, which is what makes positionInParent the right measure.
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

            // Two tiers: pick the school, then the one button. Password, Google, Apple and passkey
            // are all offered by the school's own login page inside the browser tab (SG-4), so the
            // app has no second method to show and never sees a credential. Whatever goes wrong -
            // a refused sign-in, no browser, the reason the session redirect gave - lands on the
            // line under the button, and the card grows to hold it.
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

        // School List Bottom Sheet — the ONLY sheet in this flow, mirroring iOS's SchoolListSheet.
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

/**
 * The one button. Disabled until a school is picked; while the sign-in is in flight it keeps its
 * fill and its size and swaps the label for an indicator, so nothing on the screen has to be
 * covered to say "wait".
 */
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
            // A button that is busy is not a button that is off: it stays Primary under the
            // indicator, as the Loading frame has it, and only the "no school yet" case greys out.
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
