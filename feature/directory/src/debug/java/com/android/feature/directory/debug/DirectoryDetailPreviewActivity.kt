package com.android.feature.directory.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.ParentInfo
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserProfile
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.directory.domain.model.DirectoryAccount
import com.android.feature.directory.domain.model.DirectoryClass
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryRole
import com.android.feature.directory.domain.model.DirectoryUserDetail
import com.android.feature.directory.ui.detail.DirectoryDetailContent
import com.android.feature.directory.ui.detail.DirectoryDetailUiState

/**
 * Renders the Detail Pengguna screen against a fixed record so the layout can be reviewed on a
 * device without signing in. Debug source set only.
 */
class DirectoryDetailPreviewActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CoreAppTheme {
                DirectoryDetailContent(
                    uiState = DirectoryDetailUiState(detail = sampleStudent, canEdit = true),
                    onBack = { finish() },
                    onRefresh = {},
                    onRetry = {},
                    onEdit = {},
                )
            }
        }
    }
}

private val sampleStudent = DirectoryUserDetail(
    kind = DirectoryKind.STUDENT,
    profileId = "stu-1",
    account = DirectoryAccount(
        id = "usr-1",
        name = "Nadia Ayu Pratiwi Wijayanti",
        nickname = "Nadia",
        email = "nadia.ayu@sman1samarinda.sch.id",
        secondaryEmail = "nadiaayu@gmail.com",
        image = null,
        emailVerified = true,
        active = true,
        mustChangePassword = false,
        createdAt = "2024-07-15T02:11:00.000Z",
        updatedAt = "2026-05-02T09:00:00.000Z",
    ),
    type = DirectoryKind.STUDENT,
    profile = UserProfile.Student(
        id = "stu-1",
        userId = "usr-1",
        classId = "cls-1",
        nisn = "0071234567",
        nipd = "21220145",
        nik = "6472014509070002",
        birthPlace = "Samarinda",
        birthDate = "2007-09-05",
        gender = "FEMALE",
        bloodType = "O",
        religion = "ISLAM",
        phone = "6281234567890",
        landline = "05417712345",
        address = UserAddress(
            province = LocationItem("64", "Kalimantan Timur"),
            regency = LocationItem("6472", "Kota Samarinda"),
            district = LocationItem("647201", "Samarinda Ilir"),
            village = LocationItem("6472011002", "Sungai Dama"),
            street = "Jl. Pahlawan Gg. Melati No. 14",
            rt = "003",
            rw = "007",
            country = LocationItem("ID", "Indonesia"),
            postalCode = "75112",
        ),
        familyCardNumber = "6472010203040005",
        birthCertificateNumber = "AL 892134",
        specialNeeds = null,
        transportationMode = "MOTORCYCLE",
        residenceType = "WITH_PARENTS",
        distance = 4,
        travelTime = 20,
        weight = 52,
        height = 161,
        headCircumference = 54,
        siblings = 2,
        numberOfSiblings = 2,
        stepSiblings = 0,
        adoptedSiblings = 0,
        birthOrder = 1,
        hobby = "Membaca, basket",
        dream = "Dokter spesialis anak",
        nationality = "Indonesia",
        familyStatus = "BOTH_PARENTS",
        skhun = "SK-2022-11923",
        registrationType = "NEW",
        entryDate = "2022-07-18",
        hasFormalPaud = true,
        hasNonFormalPaud = false,
        languageAtHome = "Indonesia",
        elementarySchool = "SDN 004 Samarinda Ilir",
        juniorHighSchool = "SMPN 2 Samarinda",
        seniorHighSchool = null,
        kpsPkh = false,
        kip = true,
        pip = true,
        father = ParentInfo(
            name = "Bambang Wijayanto",
            nik = "6472010101800001",
            birthPlace = "Tenggarong",
            birthDate = "1980-01-01",
            education = "S1",
            occupation = "GOVERNMENT_OFFICIAL",
            income = "RANGE_5M_20M",
            phone = "6281355501122",
            specialNeeds = null,
        ),
        mother = ParentInfo(
            name = "Sri Handayani",
            nik = "6472014503830002",
            birthPlace = "Samarinda",
            birthDate = "1983-03-05",
            education = "D3",
            occupation = "PRIVATE_EMPLOYEE",
            income = "RANGE_2M_5M",
            phone = "6281355503344",
            specialNeeds = null,
        ),
        guardian = null,
    ),
    schoolClass = DirectoryClass(
        id = "cls-1",
        name = "XII IPA 2",
        grade = 12,
        academicYear = "2025/2026",
    ),
    roles = listOf(
        DirectoryRole(id = "r1", name = "Siswa", color = "#007AFF", icon = null),
        DirectoryRole(id = "r2", name = "Pengurus OSIS", color = "#34C759", icon = null),
        DirectoryRole(id = "r3", name = "Anggota Ekskul Basket", color = "#F5CC00", icon = null),
    ),
    rolesAvailable = true,
)

/**
 * The same record at all three window widths (see [AdaptivePreviews]), so the sheet's cap can be
 * reviewed without installing the debug build. Compact must look exactly as it does today; on the
 * two tablet frames the hero, the pinned index and every section share one centred page.
 */
@AdaptivePreviews
@Composable
private fun DirectoryDetailContentPreview() {
    CoreAppTheme(darkTheme = false) {
        DirectoryDetailContent(
            uiState = DirectoryDetailUiState(detail = sampleStudent, canEdit = true),
            onBack = {},
            onRefresh = {},
            onRetry = {},
            onEdit = {},
        )
    }
}
