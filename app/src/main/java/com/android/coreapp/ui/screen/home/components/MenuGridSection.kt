package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color.Companion.White
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.MenuItemCard
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.home.MenuItem
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Info
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.Warning

@Composable
fun MenuGridSection(
    modifier: Modifier = Modifier,
    onMenuClick: (MenuItem) -> Unit,
    onFeatureComingSoon: () -> Unit
) {
    val menuItems = listOf(
        MenuItem(R.drawable.ic_mail_24, "Surat", Warning, Screen.LetterList.route),
        MenuItem(R.drawable.ic_absence, "Absen", Success, ""),
        MenuItem(R.drawable.ic_task, "Nilai", Info, ""),
        MenuItem(R.drawable.ic_pending_24, "Jadwal", Error, ""),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = White),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "Menu",
                    fontFamily = CustomFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight
                )

                Spacer(modifier = Modifier.height(16.dp))

                val chunkedItems = menuItems.chunked(4)
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    chunkedItems.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            rowItems.forEach { item ->
                                MenuItemCard(
                                    menuItem = item,
                                    onClick = {
                                        if (item.route.isNotEmpty()) {
                                            onMenuClick(item)
                                        } else {
                                            onFeatureComingSoon()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            val remainingSpace = 4 - rowItems.size
                            repeat(remainingSpace) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}