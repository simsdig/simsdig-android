package com.android.feature.attendance.ui.preview

import com.android.feature.attendance.data.local.AttendancePunchEvidence
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSchedule
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.AttendanceZone
import com.android.feature.attendance.domain.model.GeofencePoint
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.domain.model.SubmittableStatus
import com.android.feature.attendance.ui.AttendanceUiState
import com.android.feature.attendance.ui.LeaveUi
import com.android.feature.attendance.ui.LocationFetchState
import com.android.feature.attendance.ui.QueuedPunchUi

internal object AttendancePreviewData {

    const val DATE = "Senin, 20 September 2026"

    val window = SlotWindow(
        checkInOpenAt = "06:00",
        startAt = "07:00",
        checkInCloseAt = "10:00",
        checkOutOpenAt = "14:00",
        endAt = "15:00",
        checkOutCloseAt = "18:00"
    )

    val periodicWindow = window.copy(periodicTapIntervalMinutes = 30)

    private val zone = AttendanceZone(
        id = "zone-1",
        name = "SMAN 1 Samarinda",
        points = listOf(
            GeofencePoint(-0.4945, 117.1440),
            GeofencePoint(-0.4945, 117.1460),
            GeofencePoint(-0.4965, 117.1460),
            GeofencePoint(-0.4965, 117.1440)
        )
    )

    private val submittable = listOf(
        SubmittableStatus(AttendanceOutcome.EXCUSED, "Izin", requiresEvidence = true, allowsRange = false),
        SubmittableStatus(AttendanceOutcome.SICK, "Sakit", requiresEvidence = true, allowsRange = true)
    )

    fun slot(
        state: SlotState,
        checkInAt: String? = null,
        checkOutAt: String? = null,
        photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL,
        window: SlotWindow = this.window
    ) = AttendanceSlot(
        slotId = "group-1",
        code = "GURU",
        label = "Guru",
        kind = SlotKind.DAILY,
        requiresCheckOut = true,
        requiresGeofence = true,
        photoPolicy = photoPolicy,
        window = window,
        state = state,
        outcome = null,
        checkInAt = checkInAt,
        checkOutAt = checkOutAt,
        schedules = listOf(AttendanceSchedule("schedule-1", window))
    )

    fun record(
        outcome: AttendanceOutcome = AttendanceOutcome.PRESENT,
        date: String = "2026-09-20",
        checkInAt: String? = null,
        checkOutAt: String? = null,
        lateMinutes: Int = 0,
        earlyLeaveMinutes: Int = 0,
        note: String? = null,
        statusSource: StatusSource = StatusSource.TAP,
        letterNumber: String? = null
    ) = AttendanceRecord(
        id = "record-$date",
        date = date,
        slotId = "group-1",
        outcome = outcome,
        checkInAt = checkInAt,
        checkOutAt = checkOutAt,
        isLate = lateMinutes > 0,
        lateMinutes = lateMinutes,
        isEarlyLeave = earlyLeaveMinutes > 0,
        earlyLeaveMinutes = earlyLeaveMinutes,
        missingCheckIn = checkInAt == null,
        missingCheckOut = checkOutAt == null,
        workMinutes = null,
        note = note,
        statusSource = statusSource,
        letterNumber = letterNumber
    )

    private fun config(slot: AttendanceSlot?, holiday: AttendanceHoliday? = null) = AttendanceConfig(
        serverTime = "2026-09-20T01:30:00Z",
        timeZone = "Asia/Makassar",
        holiday = holiday,
        zones = listOf(zone),
        slots = listOfNotNull(slot),
        submittableStatuses = submittable
    )

    fun state(
        slot: AttendanceSlot?,
        clock: String = "07:10",
        clockInTime: String? = slot?.checkInAt?.let { "07:14" },
        clockOutTime: String? = slot?.checkOutAt?.let { "15:32" },
        record: AttendanceRecord? = null,
        holiday: AttendanceHoliday? = null,
        insideZone: Boolean = true
    ): AttendanceUiState {
        val (hours, minutes) = clock.split(":").map { it.toInt() }
        return AttendanceUiState(
            isInitialLoading = false,
            hasLoadedConfig = true,
            hasLoadedLocation = true,
            currentDate = DATE,
            nowSecondOfDay = hours * 3600 + minutes * 60,
            config = config(slot, holiday),
            activeSlot = slot,
            hasClockedIn = slot?.checkInAt != null,
            hasClockedOut = slot?.checkOutAt != null,
            clockInTime = clockInTime,
            clockOutTime = clockOutTime,
            todayRecord = record,
            locationState = LocationFetchState.Success,
            latitude = -0.4955,
            longitude = 117.1450,
            isUserInsideZone = insideZone,
            isWithinClockInWindow = slot?.state == SlotState.CHECK_IN,
            isWithinClockOutWindow = slot?.state == SlotState.CHECK_OUT,
            hasEnteredClockOutPeriod = slot?.state == SlotState.CHECK_OUT
        )
    }

    private const val CHECK_IN = "2026-09-19T23:14:00Z"
    private const val CHECK_OUT = "2026-09-20T07:32:00Z"

    val default = state(slot(SlotState.CHECK_IN))

    val photoRequired = state(slot(SlotState.CHECK_IN, photoPolicy = PhotoPolicy.REQUIRED))

    val checkedIn = state(
        slot(SlotState.CHECK_OUT, checkInAt = CHECK_IN),
        clock = "14:10"
    ).copy(
        checkInEvidence = AttendancePunchEvidence(
            date = "2026-09-20",
            slotId = "group-1",
            isCheckIn = true,
            photoFilePath = "preview.jpg",
            note = "Macet di Jl. M.T. Haryono",
            recordedAtEpochMillis = 0L
        )
    )

    val done = state(slot(SlotState.DONE, checkInAt = CHECK_IN, checkOutAt = CHECK_OUT), clock = "15:40")

    val doneEarly = state(
        slot(SlotState.DONE, checkInAt = CHECK_IN, checkOutAt = "2026-09-20T05:39:00Z"),
        clock = "13:45",
        clockOutTime = "13:39",
        record = record(checkInAt = CHECK_IN, checkOutAt = "2026-09-20T05:39:00Z", earlyLeaveMinutes = 111)
    ).copy(
        checkInEvidence = checkedIn.checkInEvidence,
        checkOutEvidence = AttendancePunchEvidence(
            date = "2026-09-20",
            slotId = "group-1",
            isCheckIn = false,
            photoFilePath = "preview.jpg",
            note = "Ada urusan keluarga",
            recordedAtEpochMillis = 0L
        )
    )

    val periodic = state(
        slot(SlotState.NOT_OPEN, checkInAt = CHECK_IN, window = periodicWindow),
        clock = "08:40"
    )

    val periodicPhoto = state(
        slot(SlotState.NOT_OPEN, checkInAt = CHECK_IN, window = periodicWindow, photoPolicy = PhotoPolicy.REQUIRED),
        clock = "08:40"
    )

    val loading = AttendanceUiState()

    val loadFailed = AttendanceUiState(
        isInitialLoading = false,
        hasLoadedConfig = true,
        configError = "Masalah koneksi internet"
    )

    val notOpenYet = state(slot(SlotState.NOT_OPEN), clock = "05:30")

    val betweenWindows = state(slot(SlotState.NOT_OPEN, checkInAt = CHECK_IN), clock = "11:00").copy(
        hasEnteredClockOutPeriod = false
    )

    val missedCheckIn = state(slot(SlotState.CHECK_OUT), clock = "14:20")

    val locationMissing = default.copy(
        isLocationPermissionMissing = true,
        locationState = LocationFetchState.Error,
        latitude = null,
        longitude = null
    )

    val outsideZone = state(slot(SlotState.CHECK_IN), insideZone = false)

    val leave = state(
        slot(SlotState.CHECK_IN),
        record = record(AttendanceOutcome.EXCUSED, note = "Acara keluarga", statusSource = StatusSource.SELF)
    ).copy(
        leave = LeaveUi(
            status = "Izin",
            dateRange = "20 – 22 September 2026",
            photo = "preview.jpg",
            note = "Acara keluarga",
            canCancel = true
        )
    )

    val leaveFromLetter = state(
        slot(SlotState.CHECK_IN),
        record = record(AttendanceOutcome.OFFICIAL_DUTY, statusSource = StatusSource.LETTER, letterNumber = "ST/041/IX/2026")
    ).copy(
        leave = LeaveUi(status = "Dinas Luar", dateRange = "20 – 22 September 2026", letterNumber = "ST/041/IX/2026")
    )

    val holiday = state(
        slot = null,
        holiday = AttendanceHoliday("2026-08-17", HolidayKind.NATIONAL_HOLIDAY, "Hari Kemerdekaan RI")
    ).copy(currentDate = "Senin, 17 Agustus 2026")

    val offline = state(slot(SlotState.CHECK_OUT), clock = "14:10").copy(
        queuedCheckIn = QueuedPunchUi(time = "07.14", note = "Macet di Jl. M.T. Haryono", photoPath = "preview.jpg")
    )

    val offlineSaved = state(slot(SlotState.CHECK_OUT, checkInAt = CHECK_IN), clock = "14:10").copy(savedDataTime = "07.05")

    val offlineCheckOutQueued = state(slot(SlotState.CHECK_OUT, checkInAt = CHECK_IN), clock = "15:05").copy(
        queuedCheckOut = QueuedPunchUi(time = "15.05", note = null, photoPath = null)
    )
}
