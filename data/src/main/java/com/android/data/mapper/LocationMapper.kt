package com.android.data.mapper

import com.android.data.source.remote.dto.response.common.LocationDto
import com.android.domain.model.currentuser.LocationItem

object LocationMapper {
    fun toDomain(dtoList: List<LocationDto>?): List<LocationItem> =
        dtoList.orEmpty().mapNotNull {
            val c = it.code ?: return@mapNotNull null
            val n = it.name ?: return@mapNotNull null
            LocationItem(code = c, name = n)
        }
}
