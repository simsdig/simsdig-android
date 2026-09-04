package com.android.feature.auth.ui.school

import androidx.compose.foundation.Image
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
import com.android.feature.auth.R
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.LoadingAnimation
import com.android.feature.auth.ui.components.GoogleSignInButton
import com.android.feature.auth.ui.school.components.LoginBottomSheet
import com.android.feature.auth.ui.school.components.LoginBackdrop
import com.android.feature.auth.ui.school.components.MascotPairView
import com.android.feature.auth.ui.school.components.SchoolListBottomSheet
import com.android.feature.auth.ui.school.components.SkylineView
import com.android.core.designsystem.theme.ActionFocusLight
import com.android.core.designsystem.theme.CoreAppTheme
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
    onContinueClicked: () -> Unit,
    onLoginDismissed: () -> Unit,
    onTokenReceived: (String) -> Unit,
    onGoogleSignInClick: () -> Unit,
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
                .padding(horizontal = 16.dp)
                // One bounded column for the whole foreground. On a tablet the skyline, the
                // mascots and the card stay a single composition in the middle of the window -
                // the mascots keep flanking the card instead of hugging the screen edges - while
                // the backdrop behind them still runs edge to edge. A no-op at phone width.
                .contentWidth(),
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            SkylineView(modifier = Modifier.fillMaxWidth())

            Spacer(modifier = Modifier.weight(1f))
            MascotPairView(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp))

            LoginCard(
                uiState = uiState,
                onOpenSchoolList = onOpenSchoolList,
                onContinueClicked = onContinueClicked,
                onGoogleSignInClick = onGoogleSignInClick,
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
                onSchoolSelected = { school ->
                    onSchoolSelected(school)
                },
                onSearchQueryChanged = { query ->
                    onSearchQueryChanged(query)
                },
                onDismiss = { onCloseSchoolList() }
            )
        }

        // Login Bottom Sheet (WebView) — Android keeps its own embedded WebView flow instead of
        // iOS's system browser sheet; presented with minimal chrome to match the "just log in"
        // feel of ASWebAuthenticationSession.
        if (uiState.showLoginSheet && uiState.selectedSchool != null) {
            val loginUrl = "${uiState.selectedSchool.domain}login?isMobile=true"

            LoginBottomSheet(
                loginUrl = loginUrl,
                onDismiss = { onLoginDismissed() },
                onTokenReceived = { token ->
                    onTokenReceived(token)
                }
            )
        }
    }
}

@Composable
private fun LoginCard(
    uiState: SchoolSelectionUiState,
    onOpenSchoolList: () -> Unit,
    onContinueClicked: () -> Unit,
    onGoogleSignInClick: () -> Unit,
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

        // Two tiers: pick the school first, then the sign-in methods below it.
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SchoolSelectField(
                selectedSchool = uiState.selectedSchool,
                onClick = onOpenSchoolList
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LoginButton(
                    enabled = uiState.selectedSchool != null && !uiState.isLoading,
                    isLoading = uiState.isLoading,
                    onClick = onContinueClicked
                )

                GoogleSignInButton(
                    onClick = onGoogleSignInClick,
                    enabled = !uiState.isLoading
                )
            }
        }
    }
}

@Composable
private fun SchoolSelectField(
    selectedSchool: SchoolUiModel?,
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
            Image(
                painter = painterResource(id = selectedSchool.logoResId),
                contentDescription = null,
                modifier = Modifier
                    .size(SchoolLogoSize)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Fit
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
            text = selectedSchool?.name ?: "Pilih Sekolah",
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
                text = "Masuk dengan Kata Sandi",
                fontFamily = CustomFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
        }
    }
}

@AdaptivePreviews
@Composable
private fun SchoolSelectionContentPreview() {
    CoreAppTheme(darkTheme = false) {
        SchoolSelectionContent(
            uiState = SchoolSelectionUiState(),
            onOpenSchoolList = {},
            onCloseSchoolList = {},
            onSchoolSelected = {},
            onSearchQueryChanged = {},
            onContinueClicked = {},
            onLoginDismissed = {},
            onTokenReceived = {},
            onGoogleSignInClick = {},
        )
    }
}
