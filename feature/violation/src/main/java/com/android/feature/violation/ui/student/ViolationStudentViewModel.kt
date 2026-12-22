package com.android.feature.violation.ui.student

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.time.SchoolTimeZone
import com.android.feature.violation.data.repository.ViolationErrorKind
import com.android.feature.violation.domain.model.NewPointReduction
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.usecase.GetReductionAchievementOptionsUseCase
import com.android.feature.violation.domain.usecase.GetStudentPointsDetailUseCase
import com.android.feature.violation.domain.usecase.RecordPointReductionUseCase
import com.android.feature.violation.navigation.ViolationRoutes
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class ViolationStudentViewModel(
    savedStateHandle: SavedStateHandle,
    private val getDetail: GetStudentPointsDetailUseCase,
    private val getAchievementOptions: GetReductionAchievementOptionsUseCase,
    private val recordReduction: RecordPointReductionUseCase,
    private val schoolTimeZone: SchoolTimeZone,
    private val newIdempotencyKey: () -> String = { UUID.randomUUID().toString() }
) : ViewModel() {

    private val studentId: String = savedStateHandle.get<String>(ViolationRoutes.ARG_STUDENT_ID).orEmpty()

    private val _uiState = MutableStateFlow(ViolationStudentUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ViolationStudentEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null
    private var achievementsJob: Job? = null

    init {
        load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            getDetail(studentId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        if (it.detail == null) it.copy(isLoading = true, error = null) else it
                    }
                    is Resource.Success -> {
                        val detail = resource.data
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                detail = detail,
                                timeline = detail?.timeline(schoolTimeZone.zone()).orEmpty(),
                                error = null,
                                unavailableMessage = null
                            )
                        }
                    }
                    is Resource.Error -> onLoadFailed(resource)
                    else -> {}
                }
            }
        }
    }

    /** A report opened from the history was decided or deleted there, which can move this total. */
    fun onReportChanged() {
        load()
        send(ViolationStudentEffect.PointsAreStale)
        send(ViolationStudentEffect.ReportListIsStale)
    }

    private fun onLoadFailed(error: Resource.Error<*>) {
        val message = error.message ?: "Gagal mengambil riwayat pelanggaran"
        val gone = ViolationErrorKind.of(error.code) == ViolationErrorKind.STUDENT_NOT_FOUND_SINGLE || error.isRefused
        _uiState.update {
            when {
                gone -> it.copy(
                    isLoading = false,
                    detail = null,
                    timeline = emptyList(),
                    unavailableMessage = message,
                    error = null,
                    reduction = ReductionDialogState()
                )
                else -> it.copy(isLoading = false, error = message)
            }
        }
        if (!gone && _uiState.value.detail != null) send(ViolationStudentEffect.ShowToast(message))
    }

    fun openReport(violationId: String) {
        if (violationId.isBlank()) return
        send(ViolationStudentEffect.NavigateToReport(violationId))
    }

    fun openReduction() {
        if (!_uiState.value.canReduce || _uiState.value.reduction.isVisible) return
        _uiState.update {
            it.copy(reduction = ReductionDialogState(isVisible = true, idempotencyKey = newIdempotencyKey()))
        }
        loadAchievements()
    }

    /** Asked on every opening: an achievement approved or rejected since the last one changes what may be linked. */
    fun loadAchievements() {
        achievementsJob?.cancel()
        achievementsJob = viewModelScope.launch {
            getAchievementOptions(studentId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> updateDialog { it.copy(achievementsLoading = true, achievementsLoadError = null) }
                    is Resource.Success -> updateDialog { dialog ->
                        val options = resource.data.orEmpty()
                        val picked = dialog.form.achievementId?.takeIf { id -> options.any { it.id == id } }
                        dialog.copy(
                            achievements = options,
                            achievementsLoading = false,
                            achievementsLoaded = true,
                            achievementsLoadError = null,
                            form = dialog.form.copy(achievementId = picked)
                        )
                    }
                    is Resource.Error -> updateDialog {
                        it.copy(
                            achievementsLoading = false,
                            achievementsLoadError = resource.message ?: "Daftar prestasi siswa gagal dimuat."
                        )
                    }
                    else -> {}
                }
            }
        }
    }

    fun onPointsChange(text: String) {
        if (!_uiState.value.reduction.canEdit) return
        if (!text.all(Char::isDigit) || text.length > MAX_POINTS_DIGITS) return
        updateDialog { it.copy(form = it.form.copy(pointsText = text), pointsError = null) }
    }

    fun onReasonChange(text: String) {
        if (!_uiState.value.reduction.canEdit) return
        if (text.length > ViolationRules.MAX_REDUCTION_REASON_LENGTH) return
        updateDialog { it.copy(form = it.form.copy(reason = text), reasonError = null) }
    }

    fun onAchievementSelected(achievementId: String?) {
        if (!_uiState.value.reduction.canEdit) return
        updateDialog { it.copy(form = it.form.copy(achievementId = achievementId), achievementError = null) }
    }

    fun dismissReduction() {
        val dialog = _uiState.value.reduction
        if (dialog.isSaving) return
        achievementsJob?.cancel()
        _uiState.update { it.copy(reduction = ReductionDialogState()) }
        // Closing gives up the key, so the total on screen has to show whether the unanswered one landed
        // before a fresh form could take the same points off again.
        if (dialog.isLocked) {
            send(ViolationStudentEffect.PointsAreStale)
            load()
        }
    }

    fun submitReduction() {
        val state = _uiState.value
        val dialog = state.reduction
        val total = state.detail?.student?.points ?: return
        if (!dialog.isVisible || dialog.isSaving) return

        // Not checked against the total again: if the first attempt landed, the total already dropped by it.
        dialog.unconfirmed?.let { pending -> return submit(pending) }

        val pointsError = dialog.form.pointsError(total)
        val reasonError = dialog.form.reasonError()
        if (pointsError != null || reasonError != null) {
            updateDialog { it.copy(pointsError = pointsError, reasonError = reasonError) }
            return
        }
        val reduction = dialog.form.toReduction(
            currentTotal = total,
            idempotencyKey = dialog.idempotencyKey,
            linkable = !dialog.hasNoAchievements
        ) ?: return
        submit(reduction)
    }

    private fun submit(reduction: NewPointReduction) {
        viewModelScope.launch {
            recordReduction(studentId, reduction).collect { resource ->
                when (resource) {
                    is Resource.Loading -> updateDialog { it.copy(isSaving = true) }
                    is Resource.Success -> {
                        // Closed before the reload, so the filled form is never left open to be sent a second time.
                        achievementsJob?.cancel()
                        _uiState.update { it.copy(reduction = ReductionDialogState()) }
                        _effect.send(ViolationStudentEffect.ShowSuccess("Pengurangan poin berhasil dicatat"))
                        _effect.send(ViolationStudentEffect.PointsAreStale)
                        load()
                    }
                    is Resource.Error -> onReductionFailed(resource, reduction)
                    else -> {}
                }
            }
        }
    }

    private suspend fun onReductionFailed(error: Resource.Error<*>, sent: NewPointReduction) {
        val message = error.message ?: "Gagal mencatat pengurangan poin"
        fun field(name: String) = error.fieldErrors.firstOrNull { it.field == name }?.message

        // No envelope came back, so nothing says whether Core recorded it.
        if (error.isOffline || (error.code == null && !error.isRefused && error.fieldErrors.isEmpty())) {
            updateDialog { it.copy(isSaving = false, unconfirmed = sent) }
            _effect.send(ViolationStudentEffect.ShowToast(message))
            return
        }

        // Core refused it outright and rolled it back: what is sent next is a new submission with its own key.
        updateDialog { it.copy(unconfirmed = null, idempotencyKey = newIdempotencyKey()) }

        when (ViolationErrorKind.of(error.code)) {
            // Someone else took points off meanwhile: the total on screen is old, and Core's message names the real one.
            ViolationErrorKind.REDUCTION_EXCEEDS_TOTAL -> {
                updateDialog { it.copy(isSaving = false, pointsError = field("points") ?: message) }
                _effect.send(ViolationStudentEffect.PointsAreStale)
                load()
            }
            ViolationErrorKind.REDUCTION_ACHIEVEMENT_INVALID -> {
                updateDialog {
                    it.copy(
                        isSaving = false,
                        achievementError = field("achievementId") ?: message,
                        form = it.form.copy(achievementId = null)
                    )
                }
                loadAchievements()
            }
            ViolationErrorKind.STUDENT_NOT_FOUND_SINGLE -> {
                _uiState.update {
                    it.copy(
                        detail = null,
                        timeline = emptyList(),
                        unavailableMessage = message,
                        reduction = ReductionDialogState()
                    )
                }
                _effect.send(ViolationStudentEffect.PointsAreStale)
            }
            else -> {
                updateDialog {
                    it.copy(
                        isSaving = false,
                        pointsError = field("points") ?: it.pointsError,
                        reasonError = field("reason") ?: it.reasonError,
                        achievementError = field("achievementId") ?: it.achievementError
                    )
                }
                _effect.send(ViolationStudentEffect.ShowToast(message))
            }
        }
    }

    fun navigateBack() = send(ViolationStudentEffect.NavigateBack)

    private fun updateDialog(change: (ReductionDialogState) -> ReductionDialogState) {
        _uiState.update { if (it.reduction.isVisible) it.copy(reduction = change(it.reduction)) else it }
    }

    private fun send(effect: ViolationStudentEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }

    private companion object {
        /** Far past any real total, and short enough that the text always fits in an Int. */
        const val MAX_POINTS_DIGITS = 6
    }
}
