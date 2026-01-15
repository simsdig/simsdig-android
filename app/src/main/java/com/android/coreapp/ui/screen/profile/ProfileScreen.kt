package com.android.coreapp.ui.screen.profile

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.android.coreapp.R
import com.android.coreapp.ui.components.CustomButton
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.profile.components.ProfileHeader
import com.android.coreapp.ui.screen.profile.components.ProfileInfoItem
import com.android.coreapp.ui.screen.profile.components.ProfileSection
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.utils.UserUtils
import com.android.domain.model.currentuser.UserAddress
import com.android.domain.model.currentuser.UserProfile
import org.koin.androidx.compose.koinViewModel

private object ProfileScreenConstants {
    val CONTENT_HORIZONTAL_PADDING = 20.dp
    val CONTENT_VERTICAL_PADDING = 16.dp
    val SECTION_SPACING = 20.dp
    val HEADER_SPACING = 24.dp
    val BOTTOM_SPACING = 32.dp
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    navController: NavController,
    viewModel: ProfileViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()

    LaunchedEffect(Unit) {
        viewModel.retry()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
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
                                text = uiState.error ?: "Terjadi kesalahan",
                                fontSize = 14.sp,
                                fontFamily = CustomFontFamily,
                                color = TextSecondaryLight,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            CustomButton(
                                text = "Coba Lagi",
                                onClick = { viewModel.retry() }
                            )
                        }
                    }
                }
            }

            uiState.userEmail != null -> {
                val userName = uiState.userName
                val userEmail = uiState.userEmail
                val userProfile = uiState.userProfile

                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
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
                            name = userName,
                            email = userEmail,
                            imageUrl = userProfile,
                            onEditClick = {
                                navController.navigate(Screen.EditProfile.route) {
                                    popUpTo(Screen.Profile.route) {
                                        inclusive = true
                                    }
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(ProfileScreenConstants.HEADER_SPACING))

                        ProfileSection(title = "Administrasi") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                    navController.navigate(Screen.LetterList.route) {
                                        launchSingleTop = true
                                    }
                                }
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

                        Spacer(modifier = Modifier.height(ProfileScreenConstants.BOTTOM_SPACING))
                    }
                }
            }
        }
    }
}

private data class EmployeeData(
    val nuptk: String?,
    val nik: String?,
    val npwp: String?,
    val gender: String?,
    val birthDate: String?,
    val bloodType: String?,
    val religion: String?,
    val phone: String?,
    val ptkType: String?,
    val ptkPosition: String?,
    val ptkStatus: String?,
    val assignmentDate: String?,
    val address: UserAddress?
)

