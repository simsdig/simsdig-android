package com.android.feature.profile.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.GradientEnd
import com.android.core.designsystem.theme.GradientStart
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.profile.R
import com.android.core.designsystem.components.ButtonCustom
import com.android.feature.profile.ui.components.LoadingOverlay
import com.android.feature.profile.ui.components.ProfileHeader
import com.android.feature.profile.ui.components.ProfileMenuDivider
import com.android.feature.profile.ui.components.ProfileMenuGroup
import com.android.feature.profile.ui.components.ProfileMenuRow

private object ProfileScreenConstants {
    val CONTENT_HORIZONTAL_PADDING = 20.dp
    val SECTION_SPACING = 20.dp
    val HEADER_SPACING = 24.dp
    val BOTTOM_SPACING = 32.dp
}

@Composable
fun ProfileContent(
    uiState: ProfileUiState,
    onRefresh: () -> Unit,
    onSettingsClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onAttendanceHistoryClick: () -> Unit,
    onLetterListClick: () -> Unit,
    onChangePasswordClick: () -> Unit,
    onNotificationClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onTermsConditionsClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onConfirmLogout: () -> Unit,
    onDismissLogoutDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = BackgroundDefaultLight,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(BackgroundDefaultLight)
            ) {
                when {
                    uiState.isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Primary,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }

                    uiState.error != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_error_24),
                                    contentDescription = "Error",
                                    tint = TextSecondaryLight,
                                    modifier = Modifier.size(64.dp)
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = uiState.error,
                                    fontSize = 14.sp,
                                    fontFamily = CustomFontFamily,
                                    color = TextSecondaryLight,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                ButtonCustom(
                                    text = "Coba Lagi",
                                    onClick = onRefresh
                                )
                            }
                        }
                    }

                    else -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // Paint the status-bar strip so the gradient reads edge-to-edge.
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .windowInsetsTopHeight(WindowInsets.statusBars)
                                    .background(GradientStart)
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .verticalScroll(scrollState)
                            ) {
                                // Gradient header (same as HomeScreen): the "Profil" title + settings
                                // sit over one GradientStart -> GradientEnd fill with a rounded bottom.
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(GradientStart, GradientEnd)
                                            ),
                                            shape = RoundedCornerShape(
                                                bottomStart = 32.dp,
                                                bottomEnd = 32.dp
                                            )
                                        )
                                        .padding(top = 4.dp, bottom = 56.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 20.dp, end = 8.dp, top = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Profil",
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = CustomFontFamily,
                                            color = Color.White,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = onSettingsClick) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_settings_24),
                                                contentDescription = "Pengaturan",
                                                tint = Color.White
                                            )
                                        }
                                    }
                                }

                                // Body pulled up so the identity card straddles the gradient.
                                Column(
                                    modifier = Modifier
                                        .offset(y = (-44).dp)
                                        // One bounded column for the identity card, the menu
                                        // groups and the sign-out button, so on a tablet they sit
                                        // together in the middle under the full-width gradient.
                                        .contentWidth()
                                ) {
                                    ProfileHeader(
                                        name = uiState.userName,
                                        identityLine = uiState.identityLine,
                                        imageUrl = uiState.userProfileImage,
                                        onEditClick = onEditProfileClick
                                    )

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                horizontal = ProfileScreenConstants.CONTENT_HORIZONTAL_PADDING
                                            )
                                    ) {
                                        Spacer(modifier = Modifier.height(ProfileScreenConstants.HEADER_SPACING))

                                        ProfileMenuGroup(title = "Layanan") {
                                            ProfileMenuRow(
                                                icon = R.drawable.ic_calendar_24,
                                                label = "Riwayat Presensi",
                                                onClick = onAttendanceHistoryClick
                                            )

                                            ProfileMenuDivider()

                                            ProfileMenuRow(
                                                icon = R.drawable.ic_folder,
                                                label = "Persuratan",
                                                onClick = onLetterListClick
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(ProfileScreenConstants.SECTION_SPACING))

                                        ProfileMenuGroup(title = "Akun & Data") {
                                            ProfileMenuRow(
                                                icon = R.drawable.ic_lock_24,
                                                label = "Ganti Kata Sandi",
                                                onClick = onChangePasswordClick
                                            )

                                            ProfileMenuDivider()

                                            ProfileMenuRow(
                                                icon = R.drawable.ic_notification,
                                                label = "Notifikasi",
                                                onClick = onNotificationClick
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(ProfileScreenConstants.SECTION_SPACING))

                                        ProfileMenuGroup(title = "Informasi") {
                                            ProfileMenuRow(
                                                icon = R.drawable.ic_verified_24,
                                                label = "Kebijakan Privasi",
                                                onClick = onPrivacyPolicyClick,
                                                tint = Success
                                            )

                                            ProfileMenuDivider()

                                            ProfileMenuRow(
                                                icon = R.drawable.ic_description_24,
                                                label = "Syarat & Ketentuan",
                                                onClick = onTermsConditionsClick,
                                                tint = Success
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(ProfileScreenConstants.SECTION_SPACING))

                                        ButtonCustom(
                                            text = "Keluar",
                                            onClick = onLogoutClick,
                                            modifier = Modifier.fillMaxWidth(),
                                            backgroundColor = Color.Transparent,
                                            textColor = Error,
                                            borderColor = Error,
                                            icon = {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_logout),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        )

                                        Spacer(modifier = Modifier.height(ProfileScreenConstants.BOTTOM_SPACING))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.showLogoutDialog) {
            AlertDialog(
                onDismissRequest = onDismissLogoutDialog,
                containerColor = BackgroundPaperLight,
                title = {
                    Text(
                        text = "Konfirmasi Keluar",
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                text = {
                    Text(
                        text = "Apakah Anda yakin ingin keluar dari akun ini?",
                        fontFamily = CustomFontFamily,
                        color = TextSecondaryLight
                    )
                },
                confirmButton = {
                    TextButton(onClick = onConfirmLogout) {
                        Text(
                            text = "Keluar",
                            color = Error,
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissLogoutDialog) {
                        Text(
                            text = "Batal",
                            color = Primary,
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            )
        }

        LoadingOverlay(
            isLoading = uiState.isLoggingOut,
            message = "Sedang keluar..."
        )
    }
}

@AdaptivePreviews
@Composable
private fun ProfileContentPreview() {
    CoreAppTheme(darkTheme = false) {
        ProfileContent(
            uiState = ProfileUiState(
                userName = "Siti Rahma Wulandari",
                userEmail = "siti.rahma@sman1samarinda.sch.id",
                identityLine = "NISN 0051234567 - Siswa"
            ),
            onRefresh = {},
            onSettingsClick = {},
            onEditProfileClick = {},
            onAttendanceHistoryClick = {},
            onLetterListClick = {},
            onChangePasswordClick = {},
            onNotificationClick = {},
            onPrivacyPolicyClick = {},
            onTermsConditionsClick = {},
            onLogoutClick = {},
            onConfirmLogout = {},
            onDismissLogoutDialog = {}
        )
    }
}
