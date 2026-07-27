package com.android.feature.classroster.di

import com.android.feature.classroster.data.remote.ClassRosterApiService
import com.android.feature.classroster.data.repository.ClassRosterRepositoryImpl
import com.android.feature.classroster.domain.repository.ClassRosterRepository
import com.android.feature.classroster.domain.usecase.AssignStudentsToClassUseCase
import com.android.feature.classroster.domain.usecase.GetAvailableStudentsUseCase
import com.android.feature.classroster.domain.usecase.GetClassAcademicYearsUseCase
import com.android.feature.classroster.domain.usecase.GetClassDetailUseCase
import com.android.feature.classroster.domain.usecase.GetClassesUseCase
import com.android.feature.classroster.domain.usecase.MoveStudentsUseCase
import com.android.feature.classroster.domain.usecase.UnassignStudentsFromClassUseCase
import com.android.feature.classroster.ui.detail.ClassRosterDetailViewModel
import com.android.feature.classroster.ui.list.ClassRosterListViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Koin wiring for the Kelola Kelas (class roster) admin feature. Aggregated by :app in
 * [com.android.coreapp.CoreApplication].
 *
 * Reuses the shared network bean via the runtime qualifier `named("retrofit")` — the feature never
 * builds its own Retrofit/OkHttp and inherits dynamic base-URL routing + bearer auth for free.
 */
val classRosterModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(ClassRosterApiService::class.java) }

    single<ClassRosterRepository> { ClassRosterRepositoryImpl(api = get()) }

    factory { GetClassesUseCase(get()) }
    factory { GetClassAcademicYearsUseCase(get()) }
    factory { GetClassDetailUseCase(get()) }
    factory { GetAvailableStudentsUseCase(get()) }
    factory { AssignStudentsToClassUseCase(get()) }
    factory { MoveStudentsUseCase(get()) }
    factory { UnassignStudentsFromClassUseCase(get()) }

    viewModel { ClassRosterListViewModel(get(), get()) }
    viewModel {
        ClassRosterDetailViewModel(
            getClassDetail = get(),
            getAvailableStudents = get(),
            getClasses = get(),
            assignStudentsToClass = get(),
            moveStudents = get(),
            unassignStudentsFromClass = get(),
        )
    }
}
