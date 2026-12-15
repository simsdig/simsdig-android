package com.android.feature.letter.domain.model

enum class ChipTone { INFO, WARNING, SUCCESS, ERROR, NEUTRAL }

data class StatusChip(val label: String, val tone: ChipTone)
