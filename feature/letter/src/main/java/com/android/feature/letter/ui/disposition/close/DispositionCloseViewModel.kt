package com.android.feature.letter.ui.disposition.close

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.letter.domain.model.disposition.Decision
import com.android.feature.letter.domain.model.disposition.DispositionFileType
import com.android.feature.letter.domain.model.disposition.DispositionResult
import com.android.feature.letter.domain.model.disposition.Person
import com.android.feature.letter.domain.usecase.disposition.CloseDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetIncomingLetterUseCase
import com.android.feature.letter.domain.usecase.disposition.GetLetterDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetRecipientOptionsUseCase
import com.android.feature.letter.navigation.LetterRoutes
import com.android.feature.letter.ui.disposition.DispositionUploadResult
import com.android.feature.letter.ui.disposition.DispositionUploader
import com.android.feature.letter.ui.disposition.components.RecipientPickerController
import com.android.feature.letter.util.DispositionImage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.atomic.AtomicInteger

internal const val PROOF_PDF_TOO_LARGE = "Ukuran PDF maksimal 2 MB"
private const val PDF_MIME = "application/pdf"
private val IMAGE_MIMES = setOf("image/jpeg", "image/jpg", "image/png")

class DispositionCloseViewModel(
    savedStateHandle: SavedStateHandle,
    private val getIncomingLetter: GetIncomingLetterUseCase,
    private val getLetterDisposition: GetLetterDispositionUseCase,
    private val closeDisposition: CloseDispositionUseCase,
    getRecipientOptions: GetRecipientOptionsUseCase,
    createPresignedUrl: CreatePresignedUrlUseCase,
    uploadOkHttpClient: OkHttpClient,
    private val workDispatcher: CoroutineDispatcher = Dispatchers.IO,
    // Android's bitmap codecs are out of reach on the JVM, so the tests swap this one.
    private val compressImage: (ByteArray) -> ByteArray? = DispositionImage::compress,
) : ViewModel() {

    private val incomingLetterId: String = savedStateHandle[LetterRoutes.INCOMING_LETTER_ID_ARG] ?: ""

    private val _uiState = MutableStateFlow(DispositionCloseUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<DispositionCloseEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    val assigneePicker = RecipientPickerController(viewModelScope, getRecipientOptions, withPositions = false)

    private val uploader = DispositionUploader(createPresignedUrl, uploadOkHttpClient, workDispatcher)
    private val nextProofId = AtomicInteger(0)

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            val (letter, view) = coroutineScope {
                val letterCall = async { getIncomingLetter(incomingLetterId) }
                val viewCall = async { getLetterDisposition(incomingLetterId) }
                letterCall.await() to viewCall.await()
            }
            val letterData = letter.data
            val viewData = view.data
            val disposition = viewData?.disposition
            when {
                letter !is Resource.Success || letterData == null -> fail(letter.message ?: "Gagal memuat surat")
                view !is Resource.Success || viewData == null -> fail(view.message ?: "Gagal memuat disposisi")
                disposition == null || !viewData.can.close -> fail("Disposisi ini tidak bisa Anda tutup")
                else -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        dispositionId = disposition.id,
                        letter = letterData,
                        result = DispositionResult.REPLIED,
                    )
                }
            }
        }
    }

    fun onResultChange(result: DispositionResult) {
        if (result !in _uiState.value.resultOptions) return
        _uiState.update { it.copy(result = result, errors = emptyMap()) }
    }

    fun onPointsChange(points: String) {
        _uiState.update { it.copy(points = points.take(POINTS_MAX), errors = it.errors - CloseField.POINTS) }
    }

    fun onNoteChange(note: String) {
        _uiState.update { it.copy(note = note.take(CLOSE_NOTE_MAX), errors = it.errors - CloseField.NOTE) }
    }

    fun onDecisionChange(decision: Decision) {
        _uiState.update { it.copy(decision = decision, errors = it.errors - CloseField.DECISION) }
    }

    fun onAssigneeToggle(person: Person) {
        val current = _uiState.value.assignees
        if (current.any { it.id == person.id }) {
            _uiState.update { it.copy(assignees = it.assignees.filterNot { p -> p.id == person.id }) }
        } else if (current.size >= MAX_ASSIGNEES) {
            send(DispositionCloseEffect.ShowToast("Maksimal $MAX_ASSIGNEES petugas"))
        } else {
            _uiState.update { it.copy(assignees = it.assignees + person, errors = it.errors - CloseField.ASSIGNEES) }
        }
    }

    fun onAssigneeRemove(person: Person) {
        _uiState.update { it.copy(assignees = it.assignees.filterNot { p -> p.id == person.id }) }
    }

    fun onProofRemove(id: Int) {
        _uiState.update { it.copy(proofs = it.proofs.filterNot { proof -> proof.id == id }) }
    }

    /** A scanned page or a picked file; it uploads at once so the submit only has to send keys. */
    fun onFilePicked(picked: PickedFile) {
        if (_uiState.value.remainingProofSlots <= 0) {
            send(DispositionCloseEffect.ShowToast("Maksimal $MAX_PROOFS berkas"))
            return
        }
        val read = when (picked) {
            is PickedFile.Unreadable ->
                return toast("File tidak bisa dibaca. Pastikan file tersedia di perangkat, lalu coba lagi.")
            is PickedFile.TooLarge -> return toast(
                if (picked.mimeType == PDF_MIME) PROOF_PDF_TOO_LARGE else "Ukuran berkas terlalu besar",
            )
            is PickedFile.Read -> picked
        }
        val mime = read.mimeType.orEmpty()
        when {
            mime == PDF_MIME -> {
                if (read.bytes.size > DispositionImage.MAX_BYTES) return toast(PROOF_PDF_TOO_LARGE)
                startUpload(read.bytes, read.name ?: "bukti.pdf", PDF_MIME, DispositionFileType.DOCUMENT, compress = false)
            }
            mime in IMAGE_MIMES -> startUpload(
                read.bytes,
                read.name ?: "bukti.jpg",
                if (mime == "image/png") "image/png" else "image/jpeg",
                DispositionFileType.PHOTO,
                compress = read.bytes.size > DispositionImage.MAX_BYTES,
            )
            else -> toast("Format file tidak didukung.")
        }
    }

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        val errors = state.validate()
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(errors = errors) }
            send(DispositionCloseEffect.ShowToast(errors[CloseField.PROOFS] ?: "Mohon lengkapi formulir dengan benar"))
            return
        }
        val dispositionId = state.dispositionId ?: return
        val payload = state.toPayload() ?: return
        _uiState.update { it.copy(isSubmitting = true, errors = emptyMap()) }
        viewModelScope.launch {
            when (val result = closeDisposition(dispositionId, payload)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    send(DispositionCloseEffect.ShowToast("Disposisi berhasil diproses", isError = false))
                    send(DispositionCloseEffect.Done)
                }
                is Resource.Error -> {
                    val known = setOf(
                        CloseField.POINTS, CloseField.ASSIGNEES, CloseField.NOTE, CloseField.DECISION, CloseField.PROOFS,
                    )
                    val server = result.fieldErrors.filter { it.field in known }.associate { it.field to it.message }
                    _uiState.update { it.copy(isSubmitting = false, errors = it.errors + server) }
                    send(DispositionCloseEffect.ShowToast(result.message ?: "Gagal menutup disposisi"))
                }
                else -> _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun navigateBack() = send(DispositionCloseEffect.NavigateBack)

    private fun startUpload(
        bytes: ByteArray,
        name: String,
        mime: String,
        type: DispositionFileType,
        compress: Boolean,
    ) {
        val id = nextProofId.getAndIncrement()
        var added = false
        // The slot check and the add share one atomic step, so concurrent picks cannot overshoot the cap.
        _uiState.update {
            added = it.remainingProofSlots > 0
            if (!added) it else it.copy(
                proofs = it.proofs + ProofFile(id, name, type, ProofStatus.UPLOADING),
                errors = it.errors - CloseField.PROOFS,
            )
        }
        if (!added) return toast("Maksimal $MAX_PROOFS berkas")
        viewModelScope.launch {
            var payload = bytes
            var uploadName = name
            var uploadMime = mime
            if (compress) {
                val compressed = withContext(workDispatcher) { compressImage(bytes) }
                if (compressed == null) {
                    dropProof(id)
                    toast("Gambar tidak bisa dikecilkan sampai di bawah 2 MB")
                    return@launch
                }
                payload = compressed
                // A re-encoded picture is a JPEG whatever it was, and its name should say so.
                uploadMime = "image/jpeg"
                uploadName = name.substringBeforeLast('.', name) + ".jpg"
            }
            when (val result = uploader.upload(payload, uploadName, uploadMime)) {
                is DispositionUploadResult.Done -> _uiState.update { state ->
                    state.copy(proofs = state.proofs.map {
                        if (it.id == id) it.copy(status = ProofStatus.DONE, key = result.key, name = uploadName) else it
                    })
                }
                is DispositionUploadResult.Failed -> {
                    dropProof(id)
                    toast(result.message)
                }
            }
        }
    }

    private fun dropProof(id: Int) {
        _uiState.update { it.copy(proofs = it.proofs.filterNot { proof -> proof.id == id }) }
    }

    private fun toast(message: String) = send(DispositionCloseEffect.ShowToast(message))

    private fun fail(message: String) {
        _uiState.update { it.copy(isLoading = false, loadError = message) }
    }

    private fun send(effect: DispositionCloseEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }
}
