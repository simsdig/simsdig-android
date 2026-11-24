package com.android.feature.letter.ui.request.form

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.ui.upload.AttachmentUploadResult
import com.android.feature.letter.ui.upload.AttachmentUploader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A screen state that carries a request form and its errors by key. */
interface FormHost<S : FormHost<S>> {
    val form: RequestFormState
    val errors: Map<String, String>
    fun withForm(form: RequestFormState, errors: Map<String, String> = this.errors): S
}

/**
 * What typing, picking and uploading do to a form held in [state]. Create and revise share it, so
 * the rules (error cleared on edit, ten files at most, uploads counted before they finish) live once.
 */
class RequestFormEditor<S : FormHost<S>>(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<S>,
    private val uploader: AttachmentUploader,
    private val notify: (message: String) -> Unit,
) {

    // Bumped when the form is replaced (another type, back to the picker): an upload that was started on the
    // old form lands in neither the new form's files nor its pending counter, which the new form never had.
    private var generation = 0

    /** Drops every upload still running: its result is ignored when it arrives. Call it when the form is swapped. */
    fun discardUploads() {
        generation++
    }

    fun onSubject(value: String) = edit(FormKeys.SUBJECT) { it.copy(subject = value) }

    fun onReason(value: String) = edit(FormKeys.REASON) { it.copy(reason = value) }

    fun onAnswer(key: String, value: String) =
        edit(key.removeSuffix(".start").removeSuffix(".end")) { it.withAnswer(key, value) }

    fun onBeginDate(value: String) = edit(FormKeys.BEGIN_DATE, FormKeys.END_DATE) { it.copy(beginDate = value) }

    fun onEndDate(value: String) = edit(FormKeys.END_DATE) { it.copy(endDate = value) }

    fun onUseHours(value: Boolean) = edit(FormKeys.HOURS) { it.copy(useHours = value) }

    fun onStartTime(value: String) = edit(FormKeys.HOURS) { it.copy(startTime = value) }

    fun onEndTime(value: String) = edit(FormKeys.HOURS) { it.copy(endTime = value) }

    fun onRecipients(value: List<DropdownOption<String>>) = edit(FormKeys.RECIPIENTS) { it.copy(recipients = value) }

    fun onPrinted(value: Boolean) = edit { it.copy(isPrinted = value) }

    fun onRemoveAttachment(file: FormAttachment) = edit { form ->
        val index = form.attachments.indexOfFirst { it == file }
        if (index < 0) form else form.copy(attachments = form.attachments.filterIndexed { i, _ -> i != index })
    }

    /** Uploads each file into [slot] (a requirement key, null for an extra); the cap counts uploads still running. */
    fun addFiles(slot: String?, files: List<PickedFile>) {
        files.forEach { picked ->
            var reserved = false
            state.update { current ->
                reserved = current.form.remainingSlots > 0
                if (reserved) {
                    current.withForm(
                        current.form.withPending(slot, 1),
                        current.errors - FormKeys.ATTACHMENTS - (slot?.let(FormKeys::upload) ?: FormKeys.ATTACHMENTS),
                    )
                } else {
                    current
                }
            }
            if (!reserved) return notify("Maksimal ${RequestFormState.MAX_ATTACHMENTS} lampiran")
            val startedOn = generation
            scope.launch {
                val result = uploader.upload(picked)
                if (startedOn != generation) return@launch
                when (result) {
                    is AttachmentUploadResult.Uploaded -> edit { form ->
                        val file = result.file
                        form.withPending(slot, -1)
                            .copy(attachments = form.attachments + FormAttachment(file.fileName, file.key, file.type, slot))
                    }
                    is AttachmentUploadResult.Refused -> {
                        edit { it.withPending(slot, -1) }
                        notify(result.message)
                    }
                }
            }
        }
    }

    /** Runs the validator and shows what it found; true when the form may be sent. */
    fun validate(): Boolean {
        val found = RequestFormValidator.validate(state.value.form)
        state.update { it.withForm(it.form, found) }
        return found.isEmpty()
    }

    /**
     * Shows a refused send: field errors land on their inputs, and anything the form does not render (a key
     * of a field this type has no input for) goes to a toast with the server's own words, so the user is
     * never left with a refusal that points at nothing.
     */
    fun reportServerError(error: Resource.Error<*>, fallback: String) {
        showServerErrors(error.fieldErrors)
        val form = state.value.form
        val hidden = RequestFormValidator.serverErrors(error.fieldErrors)
            .entries.firstOrNull { (key, _) -> !isRendered(form, key) }
        notify(hidden?.value?.takeIf { it.isNotBlank() } ?: error.message?.takeIf { it.isNotBlank() } ?: fallback)
    }

    private fun isRendered(form: RequestFormState, key: String): Boolean = when {
        key == FormKeys.SUBJECT || key == FormKeys.REASON || key == FormKeys.ATTACHMENTS -> true
        key == FormKeys.BEGIN_DATE || key == FormKeys.END_DATE -> form.datesRequired
        key == FormKeys.HOURS -> form.offersHours
        key == FormKeys.RECIPIENTS -> form.namesPeople
        key.startsWith("attachments.") ->
            form.type?.uploadRequirements?.any { FormKeys.upload(it.key) == key } == true
        else -> form.type?.fields?.any { it.key == key } == true
    }

    fun showServerErrors(fieldErrors: List<FieldError>) {
        if (fieldErrors.isEmpty()) return
        val mapped = RequestFormValidator.serverErrors(fieldErrors)
        state.update { it.withForm(it.form, it.errors + mapped) }
    }

    fun edit(vararg clear: String, block: (RequestFormState) -> RequestFormState) {
        state.update { it.withForm(block(it.form), it.errors - clear.toSet()) }
    }
}
