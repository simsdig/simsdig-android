package com.android.coreapp.ui.screen.home

import androidx.compose.ui.graphics.Color
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.violation.domain.model.OwnViolationPoints
import com.android.core.common.access.Access
import com.android.core.common.user.model.UserType
import com.android.coreapp.ui.screen.home.whatsnew.WhatsNewRelease
import java.time.Instant

data class HomeUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val userProfile: String? = null,
    val userType: UserType = UserType.GENERAL,
    val isSessionValid: Boolean = true,
    val isUpdateDetailVisible: Boolean = false,
    val todayAttendance: AttendanceSlot? = null,
    val attendanceTimeZone: String? = null,
    val isAttendanceLoading: Boolean = false,
    val attendanceError: String? = null,
    val todayHoliday: AttendanceHoliday? = null,
    /** Tap time of an offline punch still queued or replayed but not yet shown by a config read; the card must not offer it again. */
    val queuedCheckInAt: Long? = null,
    val queuedCheckOutAt: Long? = null,
    val todaySchedule: List<ScheduleEntry> = emptyList(),
    val isScheduleLoading: Boolean = false,
    val isScheduleFailed: Boolean = false,
    val todayEvents: List<CalendarEntry> = emptyList(),
    val isEventsLoading: Boolean = false,
    val isEventsFailed: Boolean = false,
    val canSubmitAttendance: Boolean = false,
    val announcements: List<Announcement> = emptyList(),
    val isAnnouncementsLoading: Boolean = false,
    val announcementsError: String? = null,
    val appShortName: String = "SIMSDIG",
    val schoolLogoUrl: String? = null,
    val whatsNew: WhatsNewRelease? = null,
    /** Null until it loads and for an account without a student record; a failed refresh keeps the last total. */
    val violationPoints: OwnViolationPoints? = null
) {
    /**
     * Students only, and only with points, as on iOS and the web: a teacher or staff account never
     * shows the card even with a total held, and a clean record's "0 / 100" would only take room.
     */
    val shownViolationPoints: OwnViolationPoints?
        get() = violationPoints?.takeIf { userType == UserType.STUDENT && it.totalPoints > 0 }

    /** Only with no post to show: a failed refresh keeps the ones on screen. */
    val shownAnnouncementsError: String?
        get() = announcementsError?.takeIf { !isAnnouncementsLoading && announcements.isEmpty() }

    /** Today's lessons could not be read, which the card must not call a day without agenda. */
    val showScheduleError: Boolean
        get() = isScheduleFailed && !isScheduleLoading && todaySchedule.isEmpty()

    val queuedCheckIn: Boolean
        get() = queuedCheckInAt != null

    val queuedCheckOut: Boolean
        get() = queuedCheckOutAt != null

    /** Today's slot as the card draws it: a queued tap fills the time the server has not recorded yet. */
    val shownAttendance: AttendanceSlot?
        get() = todayAttendance?.copy(
            checkInAt = todayAttendance.checkInAt ?: queuedCheckInAt?.let { Instant.ofEpochMilli(it).toString() },
            checkOutAt = todayAttendance.checkOutAt ?: queuedCheckOutAt?.let { Instant.ofEpochMilli(it).toString() }
        )
}

sealed interface HomeEvent {
    data object LoadUserData : HomeEvent
    data object Refresh : HomeEvent
    data object LoadAttendanceStatus : HomeEvent
    data object RetryAnnouncements : HomeEvent
    data object OnLogoutClick : HomeEvent
    data object OnSettingsClick : HomeEvent
    data class OnMenuClick(val route: String) : HomeEvent
    data object OnFeatureComingSoon : HomeEvent
    data class ToggleUpdateDetail(val isVisible: Boolean) : HomeEvent
    data class OnAnnouncementClick(val slug: String) : HomeEvent
    data object OnSeeAllAnnouncements : HomeEvent
    data object DismissWhatsNew : HomeEvent
}

sealed interface HomeEffect {
    data class NavigateTo(val route: String, val isSingleTop: Boolean = true) : HomeEffect

    /** Sibling navigation in the dashboard's NavHost: must not use the root controller, which would restore the saved inner back stack instead of the new tab. */
    data class NavigateToTab(val route: String) : HomeEffect
    data class NavigateToLogin(val message: String? = null) : HomeEffect
    data class ShowToast(
        val message: String, 
        val type: ToastType = ToastType.INFO
    ) : HomeEffect
}

data class MenuItem(
    val icon: Int,
    val title: String,
    val iconTint: Color,
    val route: String,
    val requiredAccess: Access? = null,
    /** Literal grant instead of `Ability.can`, so the manage/all wildcards don't open the tile. */
    val exactAccess: Boolean = false,
    val subtitle: String? = null
)
