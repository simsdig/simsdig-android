package com.android.core.common.files

import com.android.core.common.Resource

class ResolveAssetUrlUseCase(
    private val resolver: AssetUrlResolver
) {
    suspend operator fun invoke(reference: String): Resource<String> = resolver.resolve(reference)
}
