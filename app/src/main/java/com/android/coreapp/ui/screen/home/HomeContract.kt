package com.android.coreapp.ui.screen.home

import androidx.compose.ui.graphics.Color
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.core.common.access.Access
import com.android.core.common.user.model.UserType
import com.android.coreapp.ui.screen.home.whatsnew.WhatsNewRelease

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
    /**
     * The school's timezone, from the same config the slot came from. The window times are
     * wall-clock, so the widget needs it to read a stamp — and to tell on time from late — in the
     * zone the school reckons in rather than the one the phone happens to be set to.
     */
    val attendanceTimeZone: String? = null,
    val isAttendanceLoading: Boolean = false,
    val attendanceError: String? = null,
    /**
     * The holiday from the same config, as sent. The card checks its date against today before
     * letting it replace the lessons, so one kept from an earlier day's config never does. Null on
     * an ordinary day.
     */
    val todayHoliday: AttendanceHoliday? = null,
    /**
     * Whether today's arrival / departure for [todayAttendance]'s slot was tapped offline and is
     * either still in the offline queue or replayed but not yet shown by a config read, so the
     * server's slot may not show it yet and the card must not offer it again.
     */
    val queuedCheckIn: Boolean = false,
    val queuedCheckOut: Boolean = false,
    /** Today's lessons, in lesson order. Kept after a failed read only when they are today's. */
    val todaySchedule: List<ScheduleEntry> = emptyList(),
    val isScheduleLoading: Boolean = false,
    /** The last lessons read failed. */
    val isScheduleFailed: Boolean = false,
    /** Today's Kegiatan from the school calendar. Kept after a failed read only when today's. */
    val todayEvents: List<CalendarEntry> = emptyList(),
    val isEventsLoading: Boolean = false,
    /** The last calendar read failed. */
    val isEventsFailed: Boolean = false,
    /**
     * Permission gate for the attendance widget, which sits outside `MenuGridSection`'s tile
     * filter and so must be gated on the same permission its destination is. The schedule widget
     * has no counterpart: `GET /api/schedules` is ungated, so it shows for every signed-in user.
     */
    val canSubmitAttendance: Boolean = false,
    val announcements: List<Announcement> = emptyList(),
    val isAnnouncementsLoading: Boolean = false,
    val appShortName: String = "SIMSDIG",
    val schoolLogoUrl: String? = null,
    /**
     * The release note to greet the user with, or null - which is the answer almost every time:
     * this build has nothing to announce, the user has already seen it, or this is a fresh
     * install with no previous version to have updated from.
     */
    val whatsNew: WhatsNewRelease? = null
)

sealed interface HomeEvent {
    data object LoadUserData : HomeEvent
    data object Refresh : HomeEvent
    data object LoadAttendanceStatus : HomeEvent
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

    /**
     * Switch to another bottom-bar tab. This is a sibling navigation inside the
     * dashboard's own NavHost, so it must not go through the root controller:
     * the root is already sitting on "main_screen?tab={tab}" and re-navigating
     * there restores the saved inner back stack instead of honouring a new tab.
     */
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
    /** Icon tint, not a fill: the tile's card surface is the same for every service. */
    val iconTint: Color,
    val route: String,
    /**
     * Permission gate for this tile — `null` means universal (shown to every signed-in user,
     * a self-service surface), matching iOS/web's CASL-style menu gating. See [Access].
     */
    val requiredAccess: Access? = null,
    /**
     * Gate on the literal grant instead of `Ability.can`, so the `manage`/`all` wildcards don't
     * open the tile. For surfaces an admin administers but never uses themselves — see Ujian.
     */
    val exactAccess: Boolean = false,
    val subtitle: String? = null
)
