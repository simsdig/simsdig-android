package com.android.core.assessment.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.core.assessment.integrity.rememberInMultiWindowMode
import com.android.core.designsystem.components.Dimens

/**
 * Covers a strict attempt while another app shares the screen with it (SG-272). In split screen or a
 * floating window the attempt is never stopped, so no leave is counted, and the other app could be
 * used to look the answers up. The questions stay hidden instead, until the attempt has the screen
 * to itself again.
 *
 * The guard itself counts nothing, and neither does the activity recreation that moves an attempt
 * into, out of or between windows ([com.android.core.assessment.integrity.AppLeaveObserver]), so
 * entering or leaving split screen never costs a warning of its own. Going through Recents to get
 * there is still a leave, counted as before. Accepting the pin confirmation closes split screen on a
 * phone, but a tablet may keep it, so the cover stays until the split is closed by hand.
 *
 * [content] stays composed underneath, so answers, scroll and dialogs are where the student left
 * them. Only its semantics are cleared while covered, so TalkBack cannot read the questions out.
 *
 * [noun] names the assessment in the message ("Kuis", "Ujian"). [onLeave] is the screen's own back.
 */
@Composable
fun SplitScreenGuard(
    active: Boolean,
    noun: String,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val covered = active && rememberInMultiWindowMode()
    Box(modifier = modifier) {
        Box(modifier = if (covered) Modifier.clearAndSetSemantics {} else Modifier) { content() }
        if (covered) SplitScreenNotice(noun = noun, onLeave = onLeave, modifier = Modifier.matchParentSize())
    }
}

/** An opaque Surface, which also swallows every touch meant for the attempt beneath it. */
@Composable
private fun SplitScreenNotice(noun: String, onLeave: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.HEADER_SPACING),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Splitscreen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(Dimens.SECTION_SPACING))
            Text(
                text = "Tutup layar terbagi untuk melanjutkan",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "$noun ini hanya bisa dikerjakan dalam layar penuh. Tutup layar terbagi atau " +
                    "jendela mengambang, soal akan tampil lagi. Waktu pengerjaan tetap berjalan.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Dimens.HEADER_SPACING))
            OutlinedButton(onClick = onLeave) { Text("Keluar") }
        }
    }
}
