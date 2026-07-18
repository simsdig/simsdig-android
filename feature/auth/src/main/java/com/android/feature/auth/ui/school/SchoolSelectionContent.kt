package com.android.feature.auth.ui.school

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.auth.R
import com.android.core.designsystem.components.LoadingAnimation
import com.android.feature.auth.ui.components.GoogleSignInButton
import com.android.feature.auth.ui.school.components.LoginBottomSheet
import com.android.feature.auth.ui.school.components.SchoolListBottomSheet
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.GradientEnd
import com.android.core.designsystem.theme.GradientStart
import com.android.core.designsystem.theme.InputBorderLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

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
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {
        // Modern Gradient Header Background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(GradientStart, GradientEnd)
                    ),
                    shape = RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp)
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(80.dp))

            // Header Section: App Logo and Title
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.simsdig_logo),
                        contentDescription = "App Logo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Aplikasi SIMSDIG",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = CustomFontFamily,
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Sistem Informasi Manajemen Digital",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = CustomFontFamily,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
            }

            // Main Action Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 12.dp
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Selamat Datang!",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CustomFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Silakan pilih instansi untuk melanjutkan",
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = CustomFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    // Clickable text field to open school list
                    Box {
                        OutlinedTextField(
                            value = uiState.selectedSchool?.name ?: "",
                            onValueChange = {},
                            readOnly = true,
                            enabled = false,
                            label = {
                                Text(
                                    text = "Instansi",
                                    fontFamily = CustomFontFamily,
                                    fontSize = 13.sp
                                )
                            },
                            placeholder = {
                                Text(
                                    text = "Cari sekolah atau instansi...",
                                    fontFamily = CustomFontFamily,
                                    fontSize = 14.sp,
                                    color = TextSecondaryLight.copy(alpha = 0.6f)
                                )
                            },
                            leadingIcon = if (uiState.selectedSchool != null) {
                                {
                                    Image(
                                        painter = painterResource(id = uiState.selectedSchool.logoResId),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            } else {
                                {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_school_24),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = Primary
                                    )
                                }
                            },
                            trailingIcon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_arrow_down_24),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = Primary
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            textStyle = TextStyle(
                                fontSize = 14.sp,
                                fontFamily = CustomFontFamily,
                                fontWeight = FontWeight.Medium
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Primary,
                                unfocusedBorderColor = InputBorderLight,
                                disabledTextColor = TextPrimaryLight,
                                disabledBorderColor = InputBorderLight,
                                disabledLabelColor = TextSecondaryLight
                            )
                        )

                        // Clickable overlay
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenSchoolList() }
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Button(
                        onClick = { onContinueClicked() },
                        enabled = uiState.selectedSchool != null && !uiState.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Primary,
                            contentColor = Color.White,
                            disabledContainerColor = Primary.copy(alpha = 0.4f),
                            disabledContentColor = Color.White.copy(alpha = 0.7f)
                        )
                    ) {
                        Text(
                            text = "Lanjutkan",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // "atau" separator between web login and native Google sign-in
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = DividerLight,
                            thickness = 0.5.dp
                        )
                        Text(
                            text = "atau",
                            modifier = Modifier.padding(horizontal = 12.dp),
                            fontFamily = CustomFontFamily,
                            fontSize = 13.sp,
                            color = TextSecondaryLight
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = DividerLight,
                            thickness = 0.5.dp
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Native Google sign-in — requires a selected school so its domain seeds the
                    // base URL for the cookieless exchange.
                    GoogleSignInButton(
                        onClick = { onGoogleSignInClick() },
                        enabled = !uiState.isLoading
                    )
                }
            }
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

        // School List Bottom Sheet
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

        // Login Bottom Sheet
        if (uiState.showLoginSheet && uiState.selectedSchool != null) {
            val loginUrl = "${uiState.selectedSchool.domain}login?isMobile=true"

            LoginBottomSheet(
                loginUrl = loginUrl,
                schoolName = uiState.selectedSchool.name,
                openedAtElapsedMs = uiState.loginSheetOpenedAtElapsedMs,
                onDismiss = { onLoginDismissed() },
                onTokenReceived = { token ->
                    onTokenReceived(token)
                }
            )
        }

        // App Version
        Text(
            text = "Versi 1.1.0",
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            color = TextSecondaryLight,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        )
    }
}
