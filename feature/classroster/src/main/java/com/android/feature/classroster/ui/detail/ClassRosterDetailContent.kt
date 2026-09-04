package com.android.feature.classroster.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.columns
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.adaptive.rememberWindowWidth
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.classroster.domain.model.UnassignStudentStatus
import com.android.feature.classroster.ui.components.AssignStudentsSheet
import com.android.feature.classroster.ui.components.ButtonCustom
import com.android.feature.classroster.ui.components.ClassRosterEmptyState
import com.android.feature.classroster.ui.components.ClassRosterErrorState
import com.android.feature.classroster.ui.components.MoveStudentsSheet
import com.android.feature.classroster.ui.components.RosterStudentRow
import com.android.feature.classroster.ui.components.UnassignConfirmDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassRosterDetailContent(
    uiState: ClassRosterDetailUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onToggleStudent: (String) -> Unit,
    onOpenAssignSheet: () -> Unit,
    onDismissAssignSheet: () -> Unit,
    onAvailableStudentsQueryChange: (String) -> Unit,
    onToggleAvailableStudent: (String) -> Unit,
    onConfirmAssign: () -> Unit,
    onOpenMoveSheet: () -> Unit,
    onDismissMoveSheet: () -> Unit,
    onMoveTargetQueryChange: (String) -> Unit,
    onSelectMoveTarget: (String) -> Unit,
    onConfirmMove: () -> Unit,
    onOpenUnassignDialog: () -> Unit,
    onDismissUnassignDialog: () -> Unit,
    onUnassignStatusChange: (UnassignStudentStatus?) -> Unit,
    onConfirmUnassign: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A student row is short — a checkbox, a name and an id — so a rombel of 36 collapses from 36
    // scrolling rows to 12 on a tablet in landscape, which is the whole point of opening it there.
    val studentColumns = rememberWindowWidth().columns(compact = 1, medium = 2, expanded = 3)

    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.classDetail?.name ?: "Detail Kelas",
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = TextPrimaryLight,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenAssignSheet) {
                        Icon(imageVector = Icons.Filled.Add, contentDescription = "Tambah Siswa", tint = Primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
        bottomBar = {
            if (uiState.hasSelection) {
                BottomAppBar(containerColor = BackgroundPaperLight) {
                    // The bar's surface stays full-bleed; the count and its two buttons stay
                    // together in a bounded, centred strip rather than being flung to opposite
                    // edges of a 1280dp window.
                    Row(
                        modifier = Modifier.fillMaxWidth().contentWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${uiState.selectedStudentIds.size} dipilih",
                            fontFamily = CustomFontFamily,
                            fontSize = 13.sp,
                            color = TextSecondaryLight,
                            modifier = Modifier.padding(start = 16.dp).weight(1f),
                        )
                        ButtonCustom(
                            text = "Pindahkan",
                            onClick = onOpenMoveSheet,
                            backgroundColor = Primary,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        ButtonCustom(
                            text = "Keluarkan",
                            onClick = onOpenUnassignDialog,
                            backgroundColor = Error,
                            modifier = Modifier.padding(end = 16.dp),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            when {
                uiState.loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Primary)
                }

                uiState.showError -> ClassRosterErrorState(
                    message = uiState.error ?: "Terjadi kesalahan",
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxSize(),
                )

                uiState.isEmpty -> ClassRosterEmptyState(
                    icon = Icons.Outlined.Groups,
                    title = "Belum ada siswa",
                    message = "Kelas ini belum punya siswa. Ketuk tombol tambah untuk mengisi rombel.",
                    modifier = Modifier.fillMaxSize(),
                )

                uiState.classDetail != null -> LazyVerticalGrid(
                    columns = GridCells.Fixed(studentColumns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) { ClassHeader(uiState) }
                    items(uiState.students, key = { it.id }) { student ->
                        RosterStudentRow(
                            student = student,
                            selected = student.id in uiState.selectedStudentIds,
                            onToggle = { onToggleStudent(student.id) },
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }

                else -> Unit
            }
        }
    }

    if (uiState.showAssignSheet) {
        AssignStudentsSheet(
            className = uiState.classDetail?.name.orEmpty(),
            query = uiState.availableStudentsQuery,
            loading = uiState.availableStudentsLoading,
            students = uiState.visibleAvailableStudents,
            selectedIds = uiState.selectedAvailableStudentIds,
            assigning = uiState.assigning,
            onQueryChange = onAvailableStudentsQueryChange,
            onToggle = onToggleAvailableStudent,
            onConfirm = onConfirmAssign,
            onDismiss = onDismissAssignSheet,
        )
    }

    if (uiState.showMoveSheet) {
        MoveStudentsSheet(
            selectedCount = uiState.selectedStudentIds.size,
            query = uiState.moveTargetQuery,
            loading = uiState.moveTargetClassesLoading,
            targetClasses = uiState.moveTargetClasses,
            selectedTargetClassId = uiState.selectedTargetClassId,
            moving = uiState.moving,
            onQueryChange = onMoveTargetQueryChange,
            onSelectTarget = onSelectMoveTarget,
            onConfirm = onConfirmMove,
            onDismiss = onDismissMoveSheet,
        )
    }

    if (uiState.showUnassignDialog) {
        UnassignConfirmDialog(
            selectedCount = uiState.selectedStudentIds.size,
            status = uiState.unassignStatus,
            unassigning = uiState.unassigning,
            onStatusChange = onUnassignStatusChange,
            onConfirm = onConfirmUnassign,
            onDismiss = onDismissUnassignDialog,
        )
    }
}

@Composable
private fun ClassHeader(uiState: ClassRosterDetailUiState) {
    val detail = uiState.classDetail ?: return
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(
            text = "Tingkat ${detail.grade} · TA ${detail.academicYear}",
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            color = TextSecondaryLight,
        )
        detail.homeRoomTeacherName?.let { teacher ->
            Text(
                text = "Wali kelas: $teacher",
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                color = TextSecondaryLight,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Icon(
                imageVector = Icons.Outlined.Groups,
                contentDescription = null,
                tint = TextSecondaryLight,
                modifier = Modifier.height(16.dp),
            )
            Text(
                text = " ${detail.students.size} siswa",
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight,
            )
        }
    }
}
