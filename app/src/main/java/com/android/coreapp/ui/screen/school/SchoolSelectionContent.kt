package com.android.coreapp.ui.screen.school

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.Dimens
import com.android.coreapp.ui.components.LoadingAnimation
import com.android.coreapp.ui.screen.school.components.LoginBottomSheet
import com.android.coreapp.ui.screen.school.components.SchoolListBottomSheet
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.InputBorderLight
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight

@Composable
fun SchoolSelectionContent(
    uiState: SchoolSelectionUiState,
    onEvent: (SchoolSelectionEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(100.dp))

            // Dynamic logo
            Image(
                painter = painterResource(
                    id = uiState.selectedSchool?.logoResId ?: R.drawable.simsdig_logo
                ),
                contentDescription = "Logo",
                modifier = Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Selamat Datang",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                fontFamily = CustomFontFamily,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Pilih sekolah untuk melanjutkan",
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = CustomFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(40.dp))

            // Clickable text field to open school list
            Box {
                OutlinedTextField(
                    value = uiState.selectedSchool?.name ?: "",
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = {
                        Text(
                            text = "Sekolah",
                            fontFamily = CustomFontFamily,
                            fontSize = 14.sp
                        )
                    },
                    placeholder = {
                        Text(
                            text = "Pilih sekolah",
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
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                contentScale = ContentScale.Fit
                            )
                        }
                    } else null,
                    trailingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_down_24),
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.ICON_SIZE),
                            tint = Primary
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        fontFamily = CustomFontFamily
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
                        .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                        .clickable { onEvent(SchoolSelectionEvent.OnOpenSchoolList) }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { onEvent(SchoolSelectionEvent.OnContinueClicked) },
                enabled = uiState.selectedSchool != null && !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Primary,
                    contentColor = Color.White,
                    disabledContainerColor = Primary.copy(alpha = 0.4f),
                    disabledContentColor = Color.White.copy(alpha = 0.7f)
                )
            ) {
                Text(
                    text = "Masuk",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
            }
        }

        // Loading overlay
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BackgroundDefaultLight)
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
                    onEvent(SchoolSelectionEvent.OnSchoolSelected(school))
                },
                onSearchQueryChanged = { query ->
                    onEvent(SchoolSelectionEvent.OnSearchQueryChanged(query))
                },
                onDismiss = { onEvent(SchoolSelectionEvent.OnCloseSchoolList) }
            )
        }

        // Login Bottom Sheet
        if (uiState.showLoginSheet && uiState.selectedSchool != null) {
            val loginUrl = "${uiState.selectedSchool.domain}login?isMobile=true"

            LoginBottomSheet(
                loginUrl = loginUrl,
                schoolName = uiState.selectedSchool.name,
                onDismiss = { onEvent(SchoolSelectionEvent.OnLoginDismissed) },
                onTokenReceived = { token ->
                    onEvent(SchoolSelectionEvent.OnTokenReceived(token))
                }
            )
        }
    }
}
