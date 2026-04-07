package com.android.coreapp.ui.screen.profile.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.WhiteNeutral

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBarProfile(
    modifier: Modifier = Modifier,
    onSettingsClick: () -> Unit = {}
) {
    TopAppBar(
        title = {
            Text(
                text = "Profil",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight
            )
        },
//        actions = {
//            IconButton(
//                onClick = onSettingsClick,
//                modifier = Modifier
//                    .size(40.dp)
//            ) {
//                Icon(
//                    painter = painterResource(id = R.drawable.ic_settings_24),
//                    contentDescription = "Pengaturan",
//                    tint = TextPrimaryLight,
//                    modifier = Modifier.size(24.dp)
//                )
//            }
//
//            Spacer(modifier = Modifier.width(8.dp))
//        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = BackgroundPaperLight
        ),
        modifier = modifier,
        windowInsets = TopAppBarDefaults.windowInsets,
    )
}

