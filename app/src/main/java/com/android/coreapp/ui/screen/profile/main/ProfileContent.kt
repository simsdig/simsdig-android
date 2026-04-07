package com.android.coreapp.ui.screen.profile.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.ButtonCustom
import com.android.coreapp.ui.screen.profile.components.ProfileHeader
import com.android.coreapp.ui.screen.profile.components.ProfileSection
import com.android.coreapp.ui.screen.profile.components.TopBarProfile
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextSecondaryLight

private object ProfileScreenConstants {
    val CONTENT_HORIZONTAL_PADDING = 20.dp
    val CONTENT_VERTICAL_PADDING = 16.dp
    val SECTION_SPACING = 20.dp
    val HEADER_SPACING = 24.dp
    val BOTTOM_SPACING = 32.dp
}

@Composable
fun ProfileContent(
    uiState: ProfileUiState,
    onEvent: (ProfileEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopBarProfile()
        },
        containerColor = BackgroundDefaultLight,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(BackgroundDefaultLight)
        ) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = Primary,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }

                uiState.error != null -> {
                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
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
                                    onClick = { onEvent(ProfileEvent.Refresh) }
                                )
                            }
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(
                                horizontal = ProfileScreenConstants.CONTENT_HORIZONTAL_PADDING,
                                vertical = ProfileScreenConstants.CONTENT_VERTICAL_PADDING
                            )
                    ) {
                        ProfileHeader(
                            name = uiState.userName,
                            email = uiState.userEmail,
                            imageUrl = uiState.userProfileImage,
                            onEditClick = { onEvent(ProfileEvent.OnEditProfileClick) }
                        )

                        Spacer(modifier = Modifier.height(ProfileScreenConstants.HEADER_SPACING))

                        ProfileSection(title = "Kehadiran") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEvent(ProfileEvent.OnAttendanceHistoryClick) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Primary.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_calendar_24),
                                            contentDescription = "Riwayat Presensi",
                                            tint = Primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Text(
                                        text = "Riwayat Presensi",
                                        fontSize = 14.sp,
                                        fontFamily = CustomFontFamily,
                                        color = TextSecondaryLight,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(ProfileScreenConstants.SECTION_SPACING))

                        ProfileSection(title = "Administrasi") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEvent(ProfileEvent.OnLetterListClick) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Primary.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_folder),
                                            contentDescription = "Persuratan",
                                            tint = Primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Text(
                                        text = "Persuratan",
                                        fontSize = 14.sp,
                                        fontFamily = CustomFontFamily,
                                        color = TextSecondaryLight,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(ProfileScreenConstants.SECTION_SPACING))

                        ProfileSection(title = "Informasi") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Privacy Policy
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onEvent(ProfileEvent.OnPrivacyPolicyClick) }
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Primary.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_verified_24),
                                            contentDescription = null,
                                            tint = Primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Text(
                                        text = "Kebijakan Privasi",
                                        fontSize = 14.sp,
                                        fontFamily = CustomFontFamily,
                                        color = TextSecondaryLight,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                // Terms & Conditions
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onEvent(ProfileEvent.OnTermsConditionsClick) }
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Primary.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_description_24),
                                            contentDescription = null,
                                            tint = Primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Text(
                                        text = "Syarat & Ketentuan",
                                        fontSize = 14.sp,
                                        fontFamily = CustomFontFamily,
                                        color = TextSecondaryLight,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(ProfileScreenConstants.SECTION_SPACING))

                        ProfileSection(title = "Pengaturan") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEvent(ProfileEvent.OnLogoutClick) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Error.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_logout),
                                            contentDescription = "Keluar",
                                            tint = Error,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Text(
                                        text = "Keluar dari Akun",
                                        fontSize = 14.sp,
                                        fontFamily = CustomFontFamily,
                                        color = Error,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(ProfileScreenConstants.BOTTOM_SPACING))
                    }
                }
            }
        }
    }
}
