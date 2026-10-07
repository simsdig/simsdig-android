package com.android.coreapp.ui.screen.home

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.core.common.user.model.UserType
import com.android.core.designsystem.theme.AppBackgroundBrush
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.coreapp.ui.screen.home.components.homeServices
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.announcement.domain.model.PostCategory
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.jadwal.domain.model.ScheduleEntry
import java.time.LocalDate

/*
 * One preview per Figma state of Beranda, each in light and dark: "Awal" (267:6 / 270:4315),
 * "Digulir" (270:129 / 270:4383) and "Sudah presensi masuk" (270:4120 / 270:4421). The date is
 * pinned to the frames' Thursday 17 September 2026, 09.30. The bottom navigation belongs to the
 * host and is not drawn here.
 */

@Preview(name = "Light", widthDp = 412, heightDp = 863, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 863,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
private annotation class BerandaPreviews

private val FrameNow = LocalDate.of(2026, 9, 17) to 9 * 60 + 30

private val Window = SlotWindow(
    checkInOpenAt = "06:00",
    startAt = "07:00",
    checkInCloseAt = "10:00",
    checkOutOpenAt = "15:00",
    endAt = "15:00",
    checkOutCloseAt = "17:00",
    lateToleranceMinutes = 15
)

private fun slot(state: SlotState, outcome: AttendanceOutcome, checkInAt: String? = null) = AttendanceSlot(
    slotId = "slot-1",
    code = "DAILY",
    label = "Presensi Harian",
    kind = SlotKind.DAILY,
    requiresCheckOut = true,
    requiresGeofence = true,
    photoPolicy = PhotoPolicy.REQUIRED,
    window = Window,
    state = state,
    outcome = outcome,
    checkInAt = checkInAt,
    checkOutAt = null
)

private val Announcements = listOf(
    Triple("Upacara Rutin Senin, 27 Juli 2026", "Pengumuman", "2026-07-26T01:00:00.000Z"),
    Triple("Upacara Senin dan Pengukuhan Peserta MPLS", "Informasi", "2026-07-13T01:00:00.000Z"),
    Triple("Seleksi Akademik Kelas 10", "Informasi", "2026-07-09T01:00:00.000Z")
).mapIndexed { index, (title, category, date) ->
    Announcement(
        id = "$index",
        slug = "pengumuman-$index",
        title = title,
        excerpt = "",
        coverImageUrl = null,
        pinned = false,
        publishedAt = date,
        category = PostCategory(id = category, slug = category.lowercase(), name = category),
        tags = emptyList()
    )
}

private val Meeting = ScheduleEntry(
    id = "1",
    dayOfWeek = 4,
    classId = "",
    className = "",
    grade = null,
    subjectName = "Rapat Guru & Tendik",
    subjectCode = null,
    teacherName = null,
    timeSlotName = "",
    startTime = "13:00",
    endTime = "14:30",
    order = 1,
    academicPeriodName = null
)

private fun state(slot: AttendanceSlot, schedule: List<ScheduleEntry> = emptyList()) = HomeUiState(
    userName = "Developer Account",
    todayAttendance = slot,
    attendanceTimeZone = "Asia/Makassar",
    // A teacher, whose own periods Beranda lists (any other account has no lessons of its own).
    userType = UserType.TEACHER,
    todaySchedule = schedule,
    canSubmitAttendance = true,
    announcements = Announcements
)

private val Kegiatan = CalendarEntry(
    id = "kegiatan-1",
    kind = EntryKind.EVENT,
    title = "Class Meeting",
    startDate = FrameNow.first,
    endDate = FrameNow.first,
    target = null,
    hasStarted = false
)

/** A holiday for the reader's group: no slot today, the holiday and the Kegiatan in the agenda. */
@BerandaPreviews
@Composable
private fun BerandaLiburPreview() {
    BerandaPreview(
        HomeUiState(
            userName = "Developer Account",
            userType = UserType.TEACHER,
            attendanceTimeZone = "Asia/Makassar",
            todayHoliday = AttendanceHoliday(
                date = FrameNow.first.toString(),
                kind = HolidayKind.SCHOOL_HOLIDAY,
                title = "Libur Semester Ganjil"
            ),
            todaySchedule = listOf(Meeting),
            todayEvents = listOf(Kegiatan),
            canSubmitAttendance = true,
            announcements = Announcements
        )
    )
}

@Composable
private fun BerandaPreview(state: HomeUiState, scrolledBy: Int = 0) {
    CoreAppTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppBackgroundBrush)
        ) {
            HomeContent(
                uiState = state,
                onEvent = {},
                unreadCount = 1,
                onNotificationClick = {},
                services = homeServices(isStudent = false).take(8),
                scrollState = rememberScrollState(with(LocalDensity.current) { scrolledBy.dp.roundToPx() }),
                previewNow = FrameNow
            )
        }
    }
}

@BerandaPreviews
@Composable
private fun BerandaAwalPreview() {
    BerandaPreview(state(slot(SlotState.CHECK_IN, AttendanceOutcome.PENDING)))
}

@BerandaPreviews
@Composable
private fun BerandaDigulirPreview() {
    // Past the card and the "Layanan Utama" header, as the frame is.
    BerandaPreview(state(slot(SlotState.CHECK_IN, AttendanceOutcome.PENDING)), scrolledBy = 317)
}

@BerandaPreviews
@Composable
private fun BerandaSudahMasukPreview() {
    BerandaPreview(
        state(
            slot(SlotState.CHECK_IN, AttendanceOutcome.PRESENT, checkInAt = "2026-09-17T07:05:00+08:00"),
            schedule = listOf(Meeting)
        )
    )
}

@Preview(name = "Awal — font 200%", widthDp = 412, heightDp = 1400, showBackground = true, fontScale = 2f)
@Composable
private fun BerandaLargeFontPreview() {
    BerandaPreview(state(slot(SlotState.CHECK_IN, AttendanceOutcome.PENDING)))
}
