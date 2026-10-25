package com.android.feature.roombooking.domain.model

data class Room(
    val id: String,
    val name: String,
    val type: RoomType,
    val code: String?,
    val floor: Int?,
    val capacity: Int?,
    val imageUrl: String?,
    val buildingName: String?,
    val locationName: String?,
)

enum class RoomType {
    CLASSROOM,
    PRINCIPAL_TEACHER_ROOM,
    LABORATORY,
    LIBRARY,
    RESTROOM,
    SUPPORTING_ROOM,
    OTHER;

    val label: String
        get() = when (this) {
            CLASSROOM -> "Ruang Kelas"
            PRINCIPAL_TEACHER_ROOM -> "Ruang Guru"
            LABORATORY -> "Laboratorium"
            LIBRARY -> "Perpustakaan"
            RESTROOM -> "Toilet"
            SUPPORTING_ROOM -> "Ruang Penunjang"
            OTHER -> "Lainnya"
        }

    companion object {
        fun fromApiKey(raw: String?): RoomType = when (raw?.trim()?.uppercase()) {
            "CLASSROOM" -> CLASSROOM
            "PRINCIPAL_TEACHER_ROOM" -> PRINCIPAL_TEACHER_ROOM
            "LABORATORY" -> LABORATORY
            "LIBRARY" -> LIBRARY
            "RESTROOM" -> RESTROOM
            "SUPPORTING_ROOM" -> SUPPORTING_ROOM
            else -> OTHER
        }
    }
}
