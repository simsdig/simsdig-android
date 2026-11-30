package com.android.feature.letter.ui.request.form

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.android.core.common.files.PickedFile
import com.android.feature.letter.ui.upload.rememberDocumentScanner
import com.android.feature.letter.ui.upload.rememberFilePicker

/** The scanner and the file picker of a form, both remembering which requirement they were opened for. */
class FormUploadLaunchers(
    val onScan: (slot: String?) -> Unit,
    val onPick: (slot: String?) -> Unit,
)

@Composable
fun rememberFormUploadLaunchers(
    remainingSlots: Int,
    onFiles: (slot: String?, files: List<PickedFile>) -> Unit,
    onError: (String) -> Unit,
): FormUploadLaunchers {
    var slot by rememberSaveable { mutableStateOf<String?>(null) }
    val scan = rememberDocumentScanner(onPages = { onFiles(slot, it) }, onError = onError)
    val pick = rememberFilePicker(onPicked = { onFiles(slot, it) })
    return FormUploadLaunchers(
        onScan = { target ->
            slot = target
            scan(remainingSlots)
        },
        onPick = { target ->
            slot = target
            pick()
        },
    )
}

fun requestFormActions(
    editor: RequestFormEditor<*>,
    onSearchRecipients: (String) -> Unit,
    launchers: FormUploadLaunchers,
): RequestFormActions = RequestFormActions(
    onSubjectChange = editor::onSubject,
    onReasonChange = editor::onReason,
    onAnswerChange = editor::onAnswer,
    onBeginDateChange = editor::onBeginDate,
    onEndDateChange = editor::onEndDate,
    onUseHoursChange = editor::onUseHours,
    onStartTimeChange = editor::onStartTime,
    onEndTimeChange = editor::onEndTime,
    onRecipientsChange = editor::onRecipients,
    onSearchRecipients = onSearchRecipients,
    onScan = launchers.onScan,
    onPickFile = launchers.onPick,
    onRemoveAttachment = editor::onRemoveAttachment,
    onPrintedChange = editor::onPrinted,
)
