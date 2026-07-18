package com.android.feature.lms.di

import com.android.feature.lms.data.remote.LmsApiService
import com.android.feature.lms.data.repository.LmsRepositoryImpl
import com.android.feature.lms.domain.repository.LmsRepository
import com.android.feature.lms.domain.usecase.GetAssignmentDetailUseCase
import com.android.feature.lms.domain.usecase.GetCourseAssignmentsUseCase
import com.android.feature.lms.domain.usecase.GetCourseDetailUseCase
import com.android.feature.lms.domain.usecase.GetCourseMaterialsUseCase
import com.android.feature.lms.domain.usecase.GetCoursesUseCase
import com.android.feature.lms.domain.usecase.GetMaterialDetailUseCase
import com.android.feature.lms.domain.usecase.MarkMaterialCompleteUseCase
import com.android.feature.lms.domain.usecase.SubmitAssignmentUseCase
import com.android.feature.lms.ui.assignmentdetail.AssignmentDetailViewModel
import com.android.feature.lms.ui.coursedetail.CourseDetailViewModel
import com.android.feature.lms.ui.courses.CoursesViewModel
import com.android.feature.lms.ui.materialdetail.MaterialDetailViewModel
import okhttp3.OkHttpClient
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Koin wiring for the LMS feature. Aggregated by :app in [com.android.coreapp.CoreApplication].
 *
 * Reuses the shared network beans provided by :core:network's networkModule via runtime qualifiers —
 * `named("retrofit")` and `named("uploadOkHttpClient")` — so the feature never builds its own
 * Retrofit/OkHttp and inherits dynamic base-URL routing + bearer auth for free.
 */
val lmsModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(LmsApiService::class.java) }

    single<LmsRepository> {
        LmsRepositoryImpl(
            api = get(),
            uploadClient = get(qualifier = named("uploadOkHttpClient")),
        )
    }

    factory { GetCoursesUseCase(get()) }
    factory { GetCourseDetailUseCase(get()) }
    factory { GetCourseMaterialsUseCase(get()) }
    factory { GetMaterialDetailUseCase(get()) }
    factory { MarkMaterialCompleteUseCase(get()) }
    factory { GetCourseAssignmentsUseCase(get()) }
    factory { GetAssignmentDetailUseCase(get()) }
    factory { SubmitAssignmentUseCase(get()) }

    viewModel { CoursesViewModel(get()) }
    viewModel { CourseDetailViewModel(get(), get(), get()) }
    viewModel { MaterialDetailViewModel(get(), get()) }
    viewModel { AssignmentDetailViewModel(get(), get()) }
}
