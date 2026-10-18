package com.android.feature.profile.domain.usecase

import com.android.core.common.Resource
import com.android.feature.profile.domain.model.Passkey
import com.android.feature.profile.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.flow.Flow

/** Renames one passkey. Answers the stored row, which is what the list should show. */
class RenamePasskeyUseCase(private val repository: AccountSecurityRepository) {
    operator fun invoke(passkeyId: String, name: String): Flow<Resource<Passkey?>> = repository.renamePasskey(passkeyId, name.trim())
}
