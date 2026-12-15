package com.android.feature.letter.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.letter.domain.model.Person
import com.android.feature.letter.domain.model.outgoing.OutgoingCan
import com.android.feature.letter.domain.model.outgoing.OutgoingEvent
import com.android.feature.letter.domain.model.outgoing.OutgoingEventKind
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterListItem
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.model.outgoing.OutgoingSource
import com.android.feature.letter.domain.model.outgoing.OutgoingVersion
import com.android.feature.letter.domain.model.outgoing.VersionReason
import com.android.feature.letter.ui.components.ApprovalActionBar
import com.android.feature.letter.ui.components.ApprovalBarAction
import com.android.feature.letter.ui.components.ApprovalButtonStyle
import com.android.feature.letter.ui.components.ApprovalCheckIcon
import com.android.feature.letter.ui.components.ApprovalCloseIcon
import com.android.feature.letter.ui.components.ApprovalSendIcon
import com.android.feature.letter.ui.components.ApprovalUndoIcon
import com.android.feature.letter.ui.outgoing.components.ApprovalProgress
import com.android.feature.letter.ui.outgoing.detail.OutgoingLetterDetailActions
import com.android.feature.letter.ui.outgoing.detail.OutgoingLetterDetailContent
import com.android.feature.letter.ui.outgoing.detail.OutgoingLetterDetailUiState

@Preview(name = "Light", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
private annotation class OutgoingStatePreviews

@Composable
private fun Frame(content: @Composable () -> Unit) {
    CoreAppTheme {
        Box(modifier = Modifier.fillMaxSize().background(BackgroundBodySolid)) { content() }
    }
}

private val drafter = Person("u-2", "Developer Account")

private val item = OutgoingLetterListItem(
    id = "ol-1",
    source = OutgoingSource.SCHOOL_INITIATIVE,
    status = OutgoingLetterStatus.RETURNED_BY_COORDINATOR,
    subject = "Undangan rapat orang tua kelas X",
    recipient = "Orang Tua/Wali Murid Kelas X",
    number = null,
    letterDate = null,
    letterTypeId = "ltd-out-notice",
    letterTypeName = "Surat Pemberitahuan",
    createdBy = drafter,
    approvedBy = null,
    signedFile = null,
    dispositionId = null,
    letterId = null,
    completedAt = null,
    createdAt = "2026-11-22T01:00:00.000Z",
    updatedAt = "2026-11-23T07:09:00.000Z",
)

private val can = OutgoingCan(
    edit = false, submit = false, review = true, decide = false, number = false, changeSignature = false,
    complete = false, share = false, cancel = false, invalidate = false,
)

private val detail = OutgoingLetterDetail(
    item = item,
    body = "<p>Yth. Bapak/Ibu Orang Tua/Wali Murid</p><p>Dengan hormat, kami mengundang Bapak/Ibu pada rapat orang tua.</p>",
    draftFile = null,
    versions = listOf(
        OutgoingVersion("v-1", 1, VersionReason.SUBMITTED, "<p>V1</p>", null, null, drafter, "2026-11-22T01:00:00.000Z"),
        OutgoingVersion(
            "v-2", 2, VersionReason.COORDINATOR_NOTE, "<p>V2</p>", null,
            "Mohon perbaiki jadwal dan tambahkan lokasi rapat.", Person("u-3", "Koordinator"), "2026-11-23T05:00:00.000Z",
        ),
    ),
    events = listOf(
        OutgoingEvent("e-1", OutgoingEventKind.SUBMITTED, drafter, null, 1, "2026-11-22T01:00:00.000Z"),
        OutgoingEvent("e-2", OutgoingEventKind.RETURNED, Person("u-3", "Koordinator"), "Mohon perbaiki jadwal.", 2, "2026-11-23T05:00:00.000Z"),
    ),
    can = can,
)

@OutgoingStatePreviews
@Composable
private fun OutgoingDetailReturnedPreview() = Frame {
    OutgoingLetterDetailContent(
        uiState = OutgoingLetterDetailUiState(isLoading = false, detail = detail),
        actions = OutgoingLetterDetailActions(),
    )
}

@OutgoingStatePreviews
@Composable
private fun OutgoingDetailAwaitingApprovalPreview() = Frame {
    OutgoingLetterDetailContent(
        uiState = OutgoingLetterDetailUiState(
            isLoading = false,
            detail = detail.copy(
                item = item.copy(status = OutgoingLetterStatus.AWAITING_APPROVAL),
                can = can.copy(review = false, decide = true),
            ),
        ),
        actions = OutgoingLetterDetailActions(),
    )
}

@OutgoingStatePreviews
@Composable
private fun ApprovalProgressPreview() = Frame {
    Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp)) {
        listOf(
            OutgoingLetterStatus.AWAITING_REVIEW,
            OutgoingLetterStatus.RETURNED_BY_PRINCIPAL,
            OutgoingLetterStatus.REJECTED,
            OutgoingLetterStatus.AWAITING_SIGNATURE,
            OutgoingLetterStatus.COMPLETED,
        ).forEach { ApprovalProgress(it) }
    }
}

@OutgoingStatePreviews
@Composable
private fun ApprovalActionBarPreview() = Frame {
    Column {
        ApprovalActionBar(
            primary = ApprovalBarAction("a", "Setujui", ApprovalCheckIcon, ApprovalButtonStyle.PRIMARY) {},
            secondary = listOf(
                ApprovalBarAction("r", "Kembalikan", ApprovalUndoIcon, ApprovalButtonStyle.NEUTRAL) {},
                ApprovalBarAction("x", "Tolak", ApprovalCloseIcon, ApprovalButtonStyle.ERROR_OUTLINED) {},
            ),
        )
        ApprovalActionBar(
            primary = ApprovalBarAction("f", "Teruskan ke Kepsek", ApprovalSendIcon, ApprovalButtonStyle.PRIMARY) {},
            secondary = listOf(ApprovalBarAction("r", "Kembalikan", ApprovalUndoIcon, ApprovalButtonStyle.NEUTRAL) {}),
            isSubmitting = true,
            submittingId = "f",
        )
    }
}
