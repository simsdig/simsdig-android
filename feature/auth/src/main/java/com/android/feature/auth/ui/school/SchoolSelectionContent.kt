package com.android.feature.auth.ui.school

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.feature.auth.R
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.LoadingAnimation
import com.android.feature.auth.ui.school.components.LoginBackdrop
import com.android.feature.auth.ui.school.components.MascotPairView
import com.android.feature.auth.ui.school.components.SchoolListBottomSheet
import com.android.feature.auth.ui.school.components.SkylineView
import com.android.core.designsystem.theme.ActionFocusLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

private val CardCornerRadius = 16.dp
private val FieldHeight = 52.dp
private val FieldCornerRadius = Dimens.INPUT_CORNER_RADIUS
private val SchoolLogoSize = 32.dp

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
    Box(modifier = modifier.fillMaxSize()) {
        // Animated scenery: gradient canvas + day/night sky + mascots, mirroring iOS's
        // OnboardingBackground/OnboardingScenery.
        LoginBackdrop(modifier = Modifier.matchParentSize(), leafTopInset = 96.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            SkylineView(modifier = Modifier.fillMaxWidth())

            Spacer(modifier = Modifier.weight(1f))
            MascotPairView(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp))

            LoginCard(
                uiState = uiState,
                onOpenSchoolList = onOpenSchoolList,
                onSignInClick = onSignInClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            )
        }

        // Loading overlay
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f))
                    .clickable(enabled = false, onClick = {}),
                contentAlignment = Alignment.Center
            ) {
                LoadingAnimation(
                    modifier = Modifier.size(300.dp),
                    shouldFadeOut = false
                )
            }
        }

        // School List Bottom Sheet — the ONLY sheet in this flow, mirroring iOS's SchoolListSheet.
        if (uiState.showSchoolListSheet) {
            SchoolListBottomSheet(
                schools = uiState.schools,
                searchQuery = uiState.searchQuery,
                selectedSchool = uiState.selectedSchool,
                isLoading = uiState.isLoadingSchools,
                errorMessage = uiState.schoolsError,
                onRetry = onRetryLoadSchools,
                onSchoolSelected = { school ->
                    onSchoolSelected(school)
                },
                onSearchQueryChanged = { query ->
                    onSearchQueryChanged(query)
                },
                onDismiss = { onCloseSchoolList() }
            )
        }
    }
}

@Composable
private fun LoginCard(
    uiState: SchoolSelectionUiState,
    onOpenSchoolList: () -> Unit,
    onSignInClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .shadow(
                elevation = 24.dp,
                shape = RoundedCornerShape(CardCornerRadius),
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.08f)
            )
            .clip(RoundedCornerShape(CardCornerRadius))
            .background(MaterialTheme.colorScheme.surface)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Heading
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Selamat Datang",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CustomFontFamily,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Silakan pilih instansi sekolah Anda",
                fontSize = 15.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center
            )
        }

        // Two tiers: pick the school, then the one button. Password, Google, Apple and passkey are
        // all offered by the school's own login page inside the browser tab (SG-4), so the app has
        // no second method to show and never sees a credential.
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SchoolSelectField(
                selectedSchool = uiState.selectedSchool,
                isLoadingSchools = uiState.isLoadingSchools,
                onClick = onOpenSchoolList
            )

            LoginButton(
                enabled = uiState.selectedSchool != null && !uiState.isLoading,
                isLoading = uiState.isLoading,
                onClick = onSignInClick
            )
        }
    }
}

@Composable
private fun SchoolSelectField(
    selectedSchool: SchoolUiModel?,
    isLoadingSchools: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(FieldHeight)
            .clip(RoundedCornerShape(FieldCornerRadius))
            .background(ActionFocusLight)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectedSchool != null) {
            AsyncImage(
                model = selectedSchool.logoUrl?.takeIf { it.isNotEmpty() },
                contentDescription = null,
                modifier = Modifier
                    .size(SchoolLogoSize)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Fit,
                fallback = painterResource(R.drawable.simsdig_logo),
                error = painterResource(R.drawable.simsdig_logo),
                placeholder = painterResource(R.drawable.simsdig_logo)
            )
        } else {
            Icon(
                painter = painterResource(id = R.drawable.ic_graduation_cap_24),
                contentDescription = null,
                modifier = Modifier.size(SchoolLogoSize).padding(2.dp),
                tint = TextSecondaryLight
            )
        }

        Spacer(modifier = Modifier.size(12.dp))

        Text(
            text = selectedSchool?.name ?: if (isLoadingSchools) "Memuat sekolah..." else "Pilih Sekolah",
            fontFamily = CustomFontFamily,
            fontSize = 16.sp,
            color = if (selectedSchool == null) TextSecondaryLight else TextPrimaryLight,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )

        Icon(
            painter = painterResource(id = R.drawable.ic_caret_up_down_24),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = TextSecondaryLight
        )
    }
}

@Composable
private fun LoginButton(
    enabled: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(FieldHeight),
        shape = RoundedCornerShape(FieldCornerRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = Primary,
            contentColor = Color.White,
            disabledContainerColor = Primary.copy(alpha = 0.5f),
            disabledContentColor = Color.White.copy(alpha = 0.7f)
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = Color.White,
                strokeWidth = 2.dp
            )
        } else {
            Text(
                text = "Masuk",
                fontFamily = CustomFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
        }
    }
}
