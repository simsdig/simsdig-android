package com.android.coreapp.di

import com.android.domain.usecase.announcement.GetAnnouncementByIdUseCase
import com.android.domain.usecase.announcement.GetAnnouncementsUseCase
import com.android.domain.usecase.attendance.ClockInUseCase
import com.android.domain.usecase.attendance.ClockOutUseCase
import com.android.domain.usecase.attendance.GetAttendanceRecordsUseCase
import com.android.domain.usecase.attendance.GetAttendanceSummaryUseCase
import com.android.domain.usecase.attendance.GetTodayAttendanceUseCase
import com.android.domain.usecase.auth.GetSessionUseCase
import com.android.domain.usecase.auth.SignOutUseCase
import com.android.domain.usecase.letter.CreateLetterUseCase
import com.android.domain.usecase.letter.CreatePresignedUrlUseCase
import com.android.domain.usecase.letter.GetAvailableLetterTypesUseCase
import com.android.domain.usecase.letter.GetLetterDetailUseCase
import com.android.domain.usecase.letter.GetListrecipientsUseCase
import com.android.domain.usecase.letter.GetUserLettersUseCase
import com.android.domain.usecase.letter.UpdateLetterUseCase
import com.android.domain.usecase.location.GetCountriesUseCase
import com.android.domain.usecase.location.GetDistrictsUseCase
import com.android.domain.usecase.location.GetProvincesUseCase
import com.android.domain.usecase.location.GetRegenciesUseCase
import com.android.domain.usecase.location.GetVillagesUseCase
import com.android.domain.usecase.settings.GetSchoolSettingsUseCase
import com.android.domain.usecase.user.GetCurrentUserUseCase
import com.android.domain.usecase.user.UpdateCurrentUserUseCase
import com.android.domain.usecase.user.UploadImageUseCase
import org.koin.dsl.module

val useCaseModule = module {

    factory { GetSessionUseCase(get()) }
    factory { SignOutUseCase(get(), get()) }
    factory { GetCurrentUserUseCase(get()) }
    factory { UpdateCurrentUserUseCase(get()) }
    factory { UploadImageUseCase(get()) }
    factory { GetAvailableLetterTypesUseCase(get()) }

    factory { CreateLetterUseCase(get()) }
    factory { GetUserLettersUseCase(get()) }
    factory { CreatePresignedUrlUseCase(get()) }
    factory { GetLetterDetailUseCase(get()) }
    factory { GetListrecipientsUseCase(get()) }
    factory { UpdateLetterUseCase(get()) }

    factory { GetAnnouncementsUseCase(get()) }
    factory { GetAnnouncementByIdUseCase(get()) }

    factory { ClockInUseCase(get()) }
    factory { ClockOutUseCase(get()) }
    factory { GetAttendanceRecordsUseCase(get()) }
    factory { GetTodayAttendanceUseCase(get()) }
    factory { GetAttendanceSummaryUseCase(get()) }

    factory { GetSchoolSettingsUseCase(get()) }

    factory { GetProvincesUseCase(get()) }
    factory { GetRegenciesUseCase(get()) }
    factory { GetDistrictsUseCase(get()) }
    factory { GetVillagesUseCase(get()) }
    factory { GetCountriesUseCase(get()) }
}
