package com.android.feature.lms.di

import com.android.core.assessment.integrity.PlayIntegrityProvider
import com.android.core.assessment.location.LocationService
import com.android.core.common.device.DevicePreferences
import com.android.core.common.session.SessionRepository
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.lms.data.remote.LmsApiService
import com.android.feature.lms.data.remote.TeacherLmsApiService
import com.android.feature.lms.data.repository.LmsRepositoryImpl
import com.android.feature.lms.data.repository.TeacherLmsRepositoryImpl
import com.android.feature.lms.domain.repository.LmsRepository
import com.android.feature.lms.domain.repository.TeacherLmsRepository
import com.android.feature.lms.domain.usecase.AddSubmissionFileUseCase
import com.android.feature.lms.domain.usecase.AddSubmissionLinkUseCase
import com.android.feature.lms.domain.usecase.CreateSubmissionDraftUseCase
import com.android.feature.lms.domain.usecase.ExportCourseReportUseCase
import com.android.feature.lms.domain.usecase.GetAssignmentDetailUseCase
import com.android.feature.lms.domain.usecase.GetCourseAssignmentsUseCase
import com.android.feature.lms.domain.usecase.GetCourseDetailUseCase
import com.android.feature.lms.domain.usecase.GetCourseGradebookUseCase
import com.android.feature.lms.domain.usecase.GetCourseMaterialsUseCase
import com.android.feature.lms.domain.usecase.GetCourseMembersUseCase
import com.android.feature.lms.domain.usecase.GetCourseProgressUseCase
import com.android.feature.lms.domain.usecase.GetCourseQuizzesUseCase
import com.android.feature.lms.domain.usecase.GetCourseTopicsUseCase
import com.android.feature.lms.domain.usecase.GetCoursesUseCase
import com.android.feature.lms.domain.usecase.GetMaterialDetailUseCase
import com.android.feature.lms.domain.usecase.GetQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.GetQuizAttemptsUseCase
import com.android.feature.lms.domain.usecase.GetQuizDetailUseCase
import com.android.feature.lms.domain.usecase.GetTeacherCourseDetailUseCase
import com.android.feature.lms.domain.usecase.GetTeacherCoursesUseCase
import com.android.feature.lms.domain.usecase.GetTeacherDashboardUseCase
import com.android.feature.lms.domain.usecase.MarkMaterialCompleteUseCase
import com.android.feature.lms.domain.usecase.PerformCourseActionUseCase
import com.android.feature.lms.domain.usecase.RemoveSubmissionAttachmentUseCase
import com.android.feature.lms.domain.usecase.ReorderClassworkUseCase
import com.android.feature.lms.domain.usecase.ReportQuizAppSwitchUseCase
import com.android.feature.lms.domain.usecase.ReportQuizLocationUseCase
import com.android.feature.lms.domain.usecase.SaveQuizAnswersUseCase
import com.android.feature.lms.domain.usecase.SaveSubmissionTextUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.SubmitQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.SubmitSubmissionUseCase
import com.android.feature.lms.domain.usecase.UnsubmitSubmissionUseCase
import com.android.feature.lms.domain.usecase.UpdateCourseUseCase
import com.android.feature.lms.ui.assignmentdetail.AssignmentDetailViewModel
import com.android.feature.lms.ui.coursedetail.CourseDetailViewModel
import com.android.feature.lms.ui.courses.CoursesViewModel
import com.android.feature.lms.ui.materialdetail.MaterialDetailViewModel
import com.android.feature.lms.ui.quizattempt.QuizAttemptViewModel
import com.android.feature.lms.ui.quizdetail.QuizDetailViewModel
import com.android.feature.lms.ui.teacher.coursedetail.TeacherCourseDetailViewModel
import com.android.feature.lms.ui.teacher.coursesettings.TeacherCourseSettingsViewModel
import com.android.feature.lms.ui.teacher.courses.TeacherCoursesViewModel
import com.android.feature.lms.ui.teacher.dashboard.TeacherDashboardViewModel
import okhttp3.OkHttpClient
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val lmsModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(LmsApiService::class.java) }

    single<LmsRepository> {
        val sessionRepository = get<SessionRepository>()
        val devicePreferences = get<DevicePreferences>()
        val locationService = get<LocationService>()
        val playIntegrity = get<PlayIntegrityProvider>()
        LmsRepositoryImpl(
            api = get(),
            uploadClient = get(qualifier = named("uploadOkHttpClient")),
            currentUserId = { sessionRepository.getCachedUserId() },
            deviceId = { devicePreferences.getOrCreateDeviceId() },
            integrityToken = { playIntegrity.requestToken(it) },
            startLocation = { refreshMock -> locationService.getStartLocation(refreshMock) },
        )
    }

    factory { GetCoursesUseCase(get()) }
    factory { GetCourseDetailUseCase(get()) }
    factory { GetCourseMaterialsUseCase(get()) }
    factory { GetMaterialDetailUseCase(get()) }
    factory { MarkMaterialCompleteUseCase(get()) }
    factory { GetCourseAssignmentsUseCase(get()) }
    factory { GetCourseTopicsUseCase(get()) }
    factory { ReorderClassworkUseCase(get()) }
    factory { GetAssignmentDetailUseCase(get()) }
    factory { CreateSubmissionDraftUseCase(get()) }
    factory { SaveSubmissionTextUseCase(get()) }
    factory { AddSubmissionFileUseCase(get()) }
    factory { AddSubmissionLinkUseCase(get()) }
    factory { RemoveSubmissionAttachmentUseCase(get()) }
    factory { SubmitSubmissionUseCase(get()) }
    factory { UnsubmitSubmissionUseCase(get()) }
    factory { GetCourseQuizzesUseCase(get()) }
    factory { GetQuizDetailUseCase(get()) }
    factory { GetQuizAttemptsUseCase(get()) }
    factory { StartQuizAttemptUseCase(get()) }
    factory { GetQuizAttemptUseCase(get()) }
    factory { SaveQuizAnswersUseCase(get()) }
    factory { SubmitQuizAttemptUseCase(get()) }
    factory { ReportQuizAppSwitchUseCase(get()) }
    factory { ReportQuizLocationUseCase(get()) }

    viewModel { CoursesViewModel(get()) }
    viewModel { CourseDetailViewModel(get(), get(), get(), get(), get()) }
    viewModel { MaterialDetailViewModel(get(), get()) }
    viewModel {
        AssignmentDetailViewModel(
            getAssignmentDetailUseCase = get(),
            createSubmissionDraft = get(),
            saveSubmissionText = get(),
            addSubmissionFile = get(),
            addSubmissionLink = get(),
            removeSubmissionAttachment = get(),
            submitSubmission = get(),
            unsubmitSubmission = get(),
        )
    }
    viewModel {
        QuizDetailViewModel(
            getQuizDetailUseCase = get(),
            getQuizAttemptsUseCase = get(),
            sessionRepository = get(),
            startQuizAttempt = get(),
            locationService = get(),
        )
    }
    viewModel {
        QuizAttemptViewModel(
            startQuizAttempt = get(),
            getQuizAttempt = get(),
            saveQuizAnswers = get(),
            submitQuizAttempt = get(),
            reportAppSwitch = get(),
            reportLocation = get(),
            locationService = get(),
            serverClock = get(),
            savedStateHandle = get(),
        )
    }

    single { get<Retrofit>(qualifier = named("retrofit")).create(TeacherLmsApiService::class.java) }

    single<TeacherLmsRepository> { TeacherLmsRepositoryImpl(api = get()) }

    factory { GetTeacherCoursesUseCase(get()) }
    factory { GetTeacherCourseDetailUseCase(get()) }
    factory { UpdateCourseUseCase(get()) }
    factory { PerformCourseActionUseCase(get()) }
    factory { GetCourseMembersUseCase(get()) }
    factory { GetCourseProgressUseCase(get()) }
    factory { GetCourseGradebookUseCase(get()) }
    factory { ExportCourseReportUseCase(get()) }
    factory { GetTeacherDashboardUseCase(get()) }

    viewModel { TeacherCoursesViewModel(get()) }
    viewModel { TeacherDashboardViewModel(get()) }
    viewModel {
        TeacherCourseDetailViewModel(
            getCourseDetailUseCase = get(),
            getCourseMembersUseCase = get(),
            getCourseProgressUseCase = get(),
            getCourseGradebookUseCase = get(),
            exportCourseReportUseCase = get(),
            getCourseMaterialsUseCase = get(),
            getCourseAssignmentsUseCase = get(),
            getCourseTopicsUseCase = get(),
            getCourseQuizzesUseCase = get(),
            reorderClassworkUseCase = get(),
        )
    }
    viewModel {
        TeacherCourseSettingsViewModel(
            getCourseDetailUseCase = get(),
            updateCourseUseCase = get(),
            performCourseActionUseCase = get(),
            createPresignedUrlUseCase = get<CreatePresignedUrlUseCase>(),
            uploadOkHttpClient = get(qualifier = named("uploadOkHttpClient")),
        )
    }
}
