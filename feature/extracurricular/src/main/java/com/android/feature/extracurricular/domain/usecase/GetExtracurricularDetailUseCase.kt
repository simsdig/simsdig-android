package com.android.feature.extracurricular.domain.usecase

import com.android.core.common.Resource
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetExtracurricularDetailUseCase(
    private val repository: ExtracurricularRepository,
) {
    /** [id] lets an advisor, whom the slug route refuses, be answered by the club's own record. */
    operator fun invoke(slug: String, id: String? = null): Flow<Resource<ExtracurricularDetail>> = flow {
        emit(Resource.Loading())
        emit(repository.getExtracurricularDetail(slug, id))
    }
}
