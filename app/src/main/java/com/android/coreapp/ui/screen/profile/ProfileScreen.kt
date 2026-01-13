package com.android.coreapp.ui.screen.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.utils.UserUtils
import com.android.domain.model.currentuser.UserProfile
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: ProfileViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Profil Diri",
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
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_refresh_24),
                            contentDescription = "Refresh",
                            tint = TextPrimaryLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight)
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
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
                        .padding(innerPadding)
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

            uiState.currentUser != null -> {
                val currentUser = uiState.currentUser!!
                val userInfo = currentUser.user
                val profile = currentUser.profile

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .background(BackgroundDefaultLight)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    ProfileHeader(
                        name = userInfo.name,
                        email = userInfo.email,
                        imageUrl = userInfo.image,
                        userType = currentUser.type,
                        onEditClick = {
                            navController.navigate(Screen.EditProfile.route) {
                                launchSingleTop = true
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    ProfileSection(title = "Informasi Akun") {
                        ProfileInfoItem(
                            icon = painterResource(id = R.drawable.ic_email_24),
                            label = "Email",
                            value = userInfo.email
                        )
                        ProfileInfoItem(
                            icon = painterResource(id = R.drawable.ic_email_24),
                            label = "Email Sekunder",
                            value = userInfo.secondaryEmail,
                            showDivider = false
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    when (profile) {
                        is UserProfile.Student -> {
                            StudentProfileContent(profile = profile)
                        }
                        is UserProfile.Teacher -> {
                            TeacherProfileContent(profile = profile)
                        }
                        is UserProfile.Staff -> {
                            StaffProfileContent(profile = profile)
                        }
                        is UserProfile.Unknown -> {
                            // Tidak ada data tambahan
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

@Composable
private fun StudentProfileContent(profile: UserProfile.Student) {
    // Section: Data Diri
    ProfileSection(title = "Data Diri") {
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_badge_24),
            label = "NISN",
            value = profile.nisn
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_badge_24),
            label = "NIPD",
            value = profile.nipd
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_card_24),
            label = "NIK",
            value = profile.nik
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_person_24),
            label = "Jenis Kelamin",
            value = UserUtils.genderTypeMapper(profile.gender)
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_calendar_24),
            label = "Tempat, Tanggal Lahir",
            value = "${profile.birthPlace ?: "-"}, ${UserUtils.formatToIndonesianDate(profile.birthDate) ?: "-"}"
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_favorite_24),
            label = "Golongan Darah",
            value = profile.bloodType
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_church_24),
            label = "Agama",
            value = UserUtils.religionTypeMapper(profile.religion)
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_phone_24),
            label = "No. Telepon",
            value = profile.phone,
            showDivider = false
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    profile.address?.let { address ->
        ProfileSection(title = "Alamat") {
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Jalan",
                value = address.street
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "RT/RW",
                value = "${address.rt ?: "-"}/${address.rw ?: "-"}"
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kelurahan/Desa",
                value = address.subDistrict
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kecamatan",
                value = address.district
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kota/Kabupaten",
                value = address.city
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Provinsi",
                value = address.province
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kode Pos",
                value = address.postalCode,
                showDivider = false
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    ProfileSection(title = "Data Fisik") {
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_height_24),
            label = "Tinggi Badan",
            value = profile.height?.let { "$it cm" }
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_weight_24),
            label = "Berat Badan",
            value = profile.weight?.let { "$it kg" },
            showDivider = false
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    ProfileSection(title = "Informasi Lainnya") {
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_home_24),
            label = "Jenis Tinggal",
            value = profile.residenceType
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_directions_24),
            label = "Moda Transportasi",
            value = UserUtils.transportationTypeMapper(profile.transportationMode)
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_distance_24),
            label = "Jarak ke Sekolah",
            value = profile.distance?.let { "$it km" }
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_time_24),
            label = "Waktu Tempuh",
            value = profile.travelTime?.let { "$it menit" }
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_sports_24),
            label = "Hobi",
            value = profile.hobby
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_star_24),
            label = "Cita-cita",
            value = profile.dream,
            showDivider = false
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    ProfileSection(title = "Data Keluarga") {
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_family_24),
            label = "Jumlah Saudara",
            value = profile.siblings?.toString()
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_family_24),
            label = "Anak ke-",
            value = profile.birthOrder?.toString()
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_person_24),
            label = "Nama Ayah",
            value = profile.father?.name
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_person_24),
            label = "Nama Ibu",
            value = profile.mother?.name,
            showDivider = false
        )
    }

    profile.father?.let { father ->
        Spacer(modifier = Modifier.height(20.dp))

        ProfileSection(title = "Data Ayah") {
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_person_24),
                label = "Nama",
                value = father.name
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_card_24),
                label = "NIK",
                value = father.nik
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_work_24),
                label = "Pekerjaan",
                value = father.occupation
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_school_24),
                label = "Pendidikan",
                value = father.education
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_money_24),
                label = "Penghasilan",
                value = father.income
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_phone_24),
                label = "No. Telepon",
                value = father.phone,
                showDivider = false
            )
        }
    }

    profile.mother?.let { mother ->
        Spacer(modifier = Modifier.height(20.dp))

        ProfileSection(title = "Data Ibu") {
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_person_24),
                label = "Nama",
                value = mother.name
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_card_24),
                label = "NIK",
                value = mother.nik
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_work_24),
                label = "Pekerjaan",
                value = mother.occupation
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_school_24),
                label = "Pendidikan",
                value = mother.education
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_money_24),
                label = "Penghasilan",
                value = mother.income
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_phone_24),
                label = "No. Telepon",
                value = mother.phone,
                showDivider = false
            )
        }
    }

    profile.guardian?.let { guardian ->
        Spacer(modifier = Modifier.height(20.dp))

        ProfileSection(title = "Data Wali") {
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_person_24),
                label = "Nama Wali",
                value = guardian.name
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_card_24),
                label = "NIK Wali",
                value = guardian.nik
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_work_24),
                label = "Pekerjaan",
                value = guardian.occupation
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_school_24),
                label = "Pendidikan",
                value = guardian.education
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_money_24),
                label = "Penghasilan",
                value = guardian.income
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_phone_24),
                label = "No. Telepon",
                value = guardian.phone,
                showDivider = false
            )
        }
    }
}

@Composable
private fun TeacherProfileContent(profile: UserProfile.Teacher) {
    ProfileSection(title = "Data Diri") {
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_badge_24),
            label = "NUPTK",
            value = profile.nuptk
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_card_24),
            label = "NIK",
            value = profile.nik
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_card_24),
            label = "NPWP",
            value = profile.npwp
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_person_24),
            label = "Jenis Kelamin",
            value = UserUtils.genderTypeMapper(profile.gender)
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_calendar_24),
            label = "Tanggal Lahir",
            value = UserUtils.formatToIndonesianDate(profile.birthDate)
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_favorite_24),
            label = "Golongan Darah",
            value = profile.bloodType
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_church_24),
            label = "Agama",
            value = UserUtils.religionTypeMapper(profile.religion)
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_phone_24),
            label = "No. Telepon",
            value = profile.phone,
            showDivider = false
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    ProfileSection(title = "Informasi Kepegawaian") {
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_work_24),
            label = "Jenis PTK",
            value = profile.ptkType
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_work_24),
            label = "Jabatan",
            value = profile.ptkPosition
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_verified_24),
            label = "Status",
            value = profile.ptkStatus
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_calendar_24),
            label = "Tanggal Penugasan",
            value = profile.assignmentDate,
            showDivider = false
        )
    }

    profile.address?.let { address ->
        Spacer(modifier = Modifier.height(20.dp))

        ProfileSection(title = "Alamat") {
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Jalan",
                value = address.street
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "RT/RW",
                value = "${address.rt ?: "-"}/${address.rw ?: "-"}"
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kelurahan/Desa",
                value = address.subDistrict
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kecamatan",
                value = address.district
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kota/Kabupaten",
                value = address.city
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Provinsi",
                value = address.province
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kode Pos",
                value = address.postalCode,
                showDivider = false
            )
        }
    }
}

@Composable
private fun StaffProfileContent(profile: UserProfile.Staff) {
    ProfileSection(title = "Data Diri") {
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_badge_24),
            label = "NUPTK",
            value = profile.nuptk
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_card_24),
            label = "NIK",
            value = profile.nik
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_card_24),
            label = "NPWP",
            value = profile.npwp
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_person_24),
            label = "Jenis Kelamin",
            value = UserUtils.genderTypeMapper(profile.gender)
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_calendar_24),
            label = "Tanggal Lahir",
            value = UserUtils.formatToIndonesianDate(profile.birthDate)
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_favorite_24),
            label = "Golongan Darah",
            value = profile.bloodType
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_church_24),
            label = "Agama",
            value = UserUtils.religionTypeMapper(profile.religion)
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_phone_24),
            label = "No. Telepon",
            value = profile.phone,
            showDivider = false
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    ProfileSection(title = "Informasi Kepegawaian") {
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_work_24),
            label = "Jenis PTK",
            value = profile.ptkType
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_work_24),
            label = "Jabatan",
            value = profile.ptkPosition
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_verified_24),
            label = "Status",
            value = profile.ptkStatus
        )
        ProfileInfoItem(
            icon = painterResource(id = R.drawable.ic_calendar_24),
            label = "Tanggal Penugasan",
            value = profile.assignmentDate,
            showDivider = false
        )
    }

    profile.address?.let { address ->
        Spacer(modifier = Modifier.height(20.dp))

        ProfileSection(title = "Alamat") {
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Jalan",
                value = address.street
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "RT/RW",
                value = "${address.rt ?: "-"}/${address.rw ?: "-"}"
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kelurahan/Desa",
                value = address.subDistrict
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kecamatan",
                value = address.district
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kota/Kabupaten",
                value = address.city
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Provinsi",
                value = address.province
            )
            ProfileInfoItem(
                icon = painterResource(id = R.drawable.ic_location_24),
                label = "Kode Pos",
                value = address.postalCode,
                showDivider = false
            )
        }
    }
}

