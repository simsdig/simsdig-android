package com.android.coreapp.ui.screen.notification

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.LoadingAnimation
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.notification.domain.model.AppNotification
import com.android.core.notification.domain.model.PushNotificationType
import com.android.coreapp.R

/**
 * The stateless half of the Notifikasi screen.
 *
 * Being a destination rather than a popup is what buys the three things the dropdown could not
 * have: the next page arrives by scrolling to the end of the list like every other list in the app,
 * a pull refreshes it, and emptying the inbox asks in a real [AlertDialog] instead of rewriting its
 * own label into a second tap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationContent(
    uiState: NotificationUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onItemClick: (AppNotification) -> Unit,
    onMarkAllRead: () -> Unit,
    onDelete: (AppNotification) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    // Emptying the inbox cannot be undone, so it is asked in a dialog. Dismissing it — by the
    // Batal button, the scrim or back — leaves the inbox exactly as it was.
    var confirmingClear by remember { mutableStateOf(false) }

    val shouldLoadMore = remember {
        derivedStateOf {
            val totalItemsCount = listState.layoutInfo.totalItemsCount
            val lastVisibleItemIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisibleItemIndex >= totalItemsCount - 2
        }
    }

    LaunchedEffect(shouldLoadMore.value) {
        if (shouldLoadMore.value &&
            !uiState.isLoading &&
            !uiState.isLoadingMore &&
            !uiState.isEndReached
        ) {
            onLoadMore()
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Notifikasi",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            color = TextPrimaryLight,
                        )
                        if (uiState.unreadCount > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            // Sized a shade larger than the bell's badge to sit beside an 18sp title.
                            NotificationCountBadge(
                                count = uiState.unreadCount,
                                minSize = 18.dp,
                                fontSize = 11.sp,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                actions = {
                    // Offered only when it would do something — a "tandai semua" on an inbox with
                    // nothing unread is a control that reports success for having changed nothing.
                    if (uiState.unreadCount > 0) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onMarkAllRead() }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_check_24),
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Tandai semua",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CustomFontFamily,
                                color = Primary,
                            )
                        }
                    }

                    if (uiState.notifications.isNotEmpty()) {
                        Text(
                            text = "Kosongkan",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CustomFontFamily,
                            color = Error,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { confirmingClear = true }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            // The pull spinner stands in for the whole screen only while there is already a list
            // under it; a refresh with nothing loaded is shown by the loading animation below,
            // which replaces the empty state it was pulled from.
            isRefreshing = uiState.isLoading && uiState.notifications.isNotEmpty(),
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (uiState.isLoading && uiState.notifications.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingAnimation(modifier = Modifier.size(100.dp))
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    // The empty and error states are items of the list rather than a Box in its
                    // place, so the pull gesture still has something scrollable to grab and the
                    // screen can be refreshed when nothing is loaded.
                    if (uiState.notifications.isEmpty()) {
                        item(key = "message-state") {
                            NotificationMessage(
                                title = if (uiState.error != null) {
                                    "Gagal memuat notifikasi"
                                } else {
                                    "Belum ada notifikasi"
                                },
                                subtitle = uiState.error
                                    ?: "Kabar tentang surat, ruangan, tugas dan ujian kamu muncul di sini.",
                            )
                        }
                    }

                    itemsIndexed(
                        items = uiState.notifications,
                        key = { _, notification -> notification.id },
                    ) { index, notification ->
                        NotificationRow(
                            notification = notification,
                            onClick = { onItemClick(notification) },
                            onDelete = { onDelete(notification) },
                        )
                        if (index != uiState.notifications.lastIndex) {
                            NotificationDivider(startPadding = 60.dp)
                        }
                    }

                    if (uiState.isLoadingMore) {
                        item(key = "loading-more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp,
                                )
                            }
                        }
                    }

                    item(key = "bottom-spacer") {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (confirmingClear) {
        AlertDialog(
            onDismissRequest = { confirmingClear = false },
            title = {
                Text(
                    text = "Kosongkan notifikasi?",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextPrimaryLight,
                )
            },
            text = {
                Text(
                    text = "Semua notifikasi akan dihapus dan tidak bisa dikembalikan.",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    color = TextSecondaryLight,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingClear = false
                        onClearAll()
                    },
                ) {
                    Text(
                        text = "Kosongkan",
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = Error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClear = false }) {
                    Text(text = "Batal", fontFamily = CustomFontFamily)
                }
            },
            containerColor = BackgroundPaperLight,
        )
    }
}

@Composable
private fun NotificationRow(
    notification: AppNotification,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val display = notificationDisplay(notification.type)
    // An unknown type has nowhere to go, so it does not pretend to be tappable — it can still be
    // read and deleted, which is everything else a row offers.
    val isOpenable = notification.type != PushNotificationType.UNKNOWN

    Row(
        modifier = Modifier
            .fillMaxWidth()
            // Bounded per row rather than on the LazyColumn, so the list can still hold a
            // full-bleed item if it ever needs one — and the tap target stops at the row the user
            // can see instead of running the whole width of a tablet. No-op on a phone.
            .contentWidth()
            .then(if (isOpenable) Modifier.clickable { onClick() } else Modifier)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(display.color.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = display.icon),
                contentDescription = null,
                tint = display.color,
                modifier = Modifier.size(16.dp),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!notification.isRead) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Error),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = notification.title,
                    fontSize = 13.sp,
                    // Weight repeats what the dot says, so the unread state survives for a user who
                    // cannot pick the red out.
                    fontWeight = if (notification.isRead) FontWeight.Medium else FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    color = TextPrimaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = notification.body,
                fontSize = 12.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = formatNotificationTime(notification.createdAt),
                fontSize = 10.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
            )
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onDelete() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_close_24),
                contentDescription = "Hapus notifikasi",
                tint = TextSecondaryLight,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun NotificationDivider(startPadding: Dp = 0.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // Same cap as the rows it separates, or the rule runs past both ends of them.
            .contentWidth()
            .padding(start = startPadding)
            .height(1.dp)
            .background(DividerLight),
    )
}

@Composable
private fun NotificationMessage(
    title: String,
    subtitle: String?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Keeps the explanation a readable measure instead of one line across a tablet.
            .contentWidth()
            .padding(horizontal = 24.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_notification),
            contentDescription = null,
            tint = TextSecondaryLight.copy(alpha = 0.4f),
            modifier = Modifier.size(36.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CustomFontFamily,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * The inbox at each window width. The rows are capped and centred under a full-bleed app bar, so a
 * tablet shows a readable column instead of a title on one edge and a timestamp on the other.
 */
@AdaptivePreviews
@Composable
private fun NotificationContentPreview() {
    CoreAppTheme {
        NotificationContent(
            uiState = NotificationUiState(
                notifications = PreviewNotifications,
                unreadCount = 2,
            ),
            onBack = {},
            onRefresh = {},
            onLoadMore = {},
            onItemClick = {},
            onMarkAllRead = {},
            onDelete = {},
            onClearAll = {},
        )
    }
}

/** The empty inbox at each window width — the state most likely to look adrift on a wide window. */
@AdaptivePreviews
@Composable
private fun NotificationContentEmptyPreview() {
    CoreAppTheme {
        NotificationContent(
            uiState = NotificationUiState(),
            onBack = {},
            onRefresh = {},
            onLoadMore = {},
            onItemClick = {},
            onMarkAllRead = {},
            onDelete = {},
            onClearAll = {},
        )
    }
}

private val PreviewNotifications = listOf(
    AppNotification(
        id = "1",
        type = PushNotificationType.LETTER_APPROVED,
        title = "Surat izin disetujui",
        body = "Surat izin tidak masuk pada 4 September 2026 sudah disetujui wali kelas.",
        entityId = "letter-1",
        isRead = false,
        createdAt = "2026-09-04T02:30:00Z",
    ),
    AppNotification(
        id = "2",
        type = PushNotificationType.ASSIGNMENT_DEADLINE_REMINDER,
        title = "Tugas Matematika jatuh tempo besok",
        body = "Pengumpulan ditutup 5 September 2026 pukul 23.59.",
        entityId = "assignment-1",
        isRead = false,
        createdAt = "2026-09-03T09:00:00Z",
    ),
    AppNotification(
        id = "3",
        type = PushNotificationType.EXAM_RESULT_RELEASED,
        title = "Nilai Ujian Tengah Semester sudah bisa dilihat",
        body = "Hasil ujian Bahasa Indonesia sudah dirilis.",
        entityId = "exam-1",
        isRead = true,
        createdAt = "2026-09-01T04:15:00Z",
    ),
)
