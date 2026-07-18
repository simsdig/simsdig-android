package com.android.feature.profile.data.mapper

import com.android.core.common.user.remote.dto.response.LocationDto
import com.android.core.common.user.model.LocationItem

object LocationMapper {
    fun toDomain(dtoList: List<LocationDto>?): List<LocationItem> =
        dtoList.orEmpty().mapNotNull {
            val c = it.code ?: return@mapNotNull null
            val n = it.name ?: return@mapNotNull null
            LocationItem(code = c, name = n)
        }
}
