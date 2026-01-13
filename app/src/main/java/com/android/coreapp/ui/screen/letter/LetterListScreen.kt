package com.android.coreapp.ui.screen.letter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.android.coreapp.R
import com.android.coreapp.ui.screen.letter.components.CreateLetterFAB
import com.android.coreapp.ui.screen.letter.components.EmptyLetterState
import com.android.coreapp.ui.screen.letter.components.LetterCard
import com.android.coreapp.ui.screen.letter.components.LetterItemData
import com.android.coreapp.ui.screen.letter.components.LetterStatus
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.TextPrimaryLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterListScreen(
    modifier: Modifier = Modifier,
    navController: NavController
) {
    // TODO: Replace with ViewModel
    var letterList by remember {
        mutableStateOf(
            listOf(
                LetterItemData(
                    id = "1",
                    title = "Surat Izin Tidak Masuk Sekolah",
                    description = "Permohonan izin tidak masuk sekolah karena sakit",
                    date = "10 Jan 2026",
                    status = LetterStatus.APPROVED
                ),
                LetterItemData(
                    id = "2",
                    title = "Surat Permohonan Cuti",
                    description = "Permohonan cuti untuk keperluan keluarga",
                    date = "09 Jan 2026",
                    status = LetterStatus.PENDING
                ),
                LetterItemData(
                    id = "3",
                    title = "Surat Keterangan Aktif Kuliah",
                    description = "Permohonan surat keterangan masih aktif kuliah",
                    date = "08 Jan 2026",
                    status = LetterStatus.PROCESS
                ),
                LetterItemData(
                    id = "4",
                    title = "Surat Dispensasi Ujian",
                    description = "Permohonan dispensasi ujian karena sakit",
                    date = "05 Jan 2026",
                    status = LetterStatus.REJECTED
                ),
                LetterItemData(
                    id = "5",
                    title = "Surat Rekomendasi Beasiswa",
                    description = "Permohonan surat rekomendasi untuk beasiswa",
                    date = "04 Jan 2026",
                    status = LetterStatus.REVISION
                )
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Daftar Surat",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundPaperLight
                )
            )
        },
        floatingActionButton = {
            CreateLetterFAB(
                onClick = {
                    // TODO: Navigate to create letter screen
                }
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (letterList.isEmpty()) {
                // Empty State
                EmptyLetterState(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
            } else {
                // Letter List
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = 20.dp,
                        vertical = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(letterList) { letter ->
                        LetterCard(
                            letter = letter,
                            onClick = {
                                // TODO: Navigate to letter detail
                            }
                        )
                    }

                    // Bottom spacing for FAB
                    item {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }
    }
}