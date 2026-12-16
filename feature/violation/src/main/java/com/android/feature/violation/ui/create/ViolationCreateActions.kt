package com.android.feature.violation.ui.create

import com.android.feature.violation.domain.model.StudentOption
import java.time.LocalDate

data class ViolationCreateActions(
    val onStudentQueryChange: (String) -> Unit,
    val onToggleStudent: (StudentOption) -> Unit,
    val onSelectType: (String) -> Unit,
    val onReloadTypes: () -> Unit,
    val onSelectDate: (LocalDate) -> Unit,
    val onDatePickerOpened: () -> Unit,
    val onDescriptionChange: (String) -> Unit,
    val onPickPhoto: () -> Unit,
    val onRetryPhoto: (Int) -> Unit,
    val onRemovePhoto: (Int) -> Unit,
    val onSubmit: () -> Unit,
    val onNavigateBack: () -> Unit
)
