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
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.LoadingAnimation
import com.android.core.designsystem.components.paging.LoadMoreEffect
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.notification.domain.model.AppNotification
import com.android.core.notification.domain.model.PushNotificationType
import com.android.coreapp.R
import com.android.coreapp.ui.components.CoreDropdownMenuItem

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

    var confirmingClear by remember { mutableStateOf(false) }

    LoadMoreEffect(
        listState = listState,
        rowCount = uiState.notifications.size,
        loaded = uiState.notifications.size,
        hasMore = !uiState.isEndReached,
        loading = uiState.isLoading || uiState.isLoadingMore,
        threshold = LOAD_MORE_THRESHOLD,
        onLoadMore = onLoadMore,
    )

    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                // Actions share the title slot: TopAppBar measures actions first, and at the largest font the title wrapped per letter (SG-102).
                title = {
                    TitleWithActions(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Notifikasi",
                                    fontFamily = CustomFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 18.sp,
                                    color = TextPrimaryLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (uiState.unreadCount > 0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    NotificationCountBadge(
                                        count = uiState.unreadCount,
                                        minSize = 16.dp,
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                        },
                        actions = {
                            NotificationActions(
                                canMarkAllRead = uiState.unreadCount > 0,
                                canClear = uiState.notifications.isNotEmpty(),
                                onMarkAllRead = onMarkAllRead,
                                onClear = { confirmingClear = true },
                            )
                        },
                        overflow = {
                            NotificationActionsMenu(
                                canMarkAllRead = uiState.unreadCount > 0,
                                canClear = uiState.notifications.isNotEmpty(),
                                onMarkAllRead = onMarkAllRead,
                                onClear = { confirmingClear = true },
                            )
                        },
                    )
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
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

                    // A scroll asks again after a failure, but a reader who stays still at the bottom needs
                    // a button.
                    val loadMoreError = uiState.loadMoreError
                    if (loadMoreError != null && !uiState.isLoadingMore) {
                        item(key = "load-more-error") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = loadMoreError,
                                    fontFamily = CustomFontFamily,
                                    fontSize = 12.sp,
                                    color = TextSecondaryLight,
                                    textAlign = TextAlign.Center,
                                )
                                TextButton(onClick = onLoadMore) {
                                    Text(text = "Coba lagi", fontFamily = CustomFontFamily)
                                }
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

/** Hand-rolled instead of AppBarRow, which throws when a menu item disappears while the menu is closing ("Tandai semua"). */
@Composable
private fun TitleWithActions(
    title: @Composable () -> Unit,
    actions: @Composable () -> Unit,
    overflow: @Composable () -> Unit,
) {
    Layout(
        contents = listOf(title, actions, overflow),
    ) { (titleMeasurables, actionMeasurables, overflowMeasurables), constraints ->
        val titleMeasurable = titleMeasurables.single()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val fitsInline = !constraints.hasBoundedWidth ||
            titleMeasurable.maxIntrinsicWidth(constraints.maxHeight) +
            actionMeasurables.single().maxIntrinsicWidth(constraints.maxHeight) <= constraints.maxWidth
        val trailing = (if (fitsInline) actionMeasurables else overflowMeasurables).single().measure(loose)
        val leading = titleMeasurable.measure(
            if (constraints.hasBoundedWidth) {
                loose.copy(maxWidth = (constraints.maxWidth - trailing.width).coerceAtLeast(0))
            } else {
                loose
            },
        )
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else leading.width + trailing.width
        val height = constraints.constrainHeight(maxOf(leading.height, trailing.height))
        layout(width, height) {
            leading.placeRelative(x = 0, y = (height - leading.height) / 2)
            trailing.placeRelative(x = width - trailing.width, y = (height - trailing.height) / 2)
        }
    }
}

@Composable
private fun NotificationActions(
    canMarkAllRead: Boolean,
    canClear: Boolean,
    onMarkAllRead: () -> Unit,
    onClear: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (canMarkAllRead) {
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

        if (canClear) {
            Text(
                text = "Kosongkan",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CustomFontFamily,
                color = Error,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onClear() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun NotificationActionsMenu(
    canMarkAllRead: Boolean,
    canClear: Boolean,
    onMarkAllRead: () -> Unit,
    onClear: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(canMarkAllRead, canClear) { expanded = false }

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                painter = painterResource(id = R.drawable.ic_dots_three_vertical_24),
                contentDescription = "Aksi lainnya",
                tint = TextPrimaryLight,
                modifier = Modifier.size(20.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = BackgroundPaperLight,
        ) {
            if (canMarkAllRead) {
                CoreDropdownMenuItem(
                    icon = painterResource(id = R.drawable.ic_check_24),
                    title = "Tandai semua",
                    onClick = {
                        expanded = false
                        onMarkAllRead()
                    },
                )
            }
            if (canClear) {
                CoreDropdownMenuItem(
                    icon = painterResource(id = R.drawable.ic_trash_24),
                    title = "Kosongkan",
                    onClick = {
                        expanded = false
                        onClear()
                    },
                    isDestructive = true,
                )
            }
        }
    }
}

@Composable
private fun NotificationRow(
    notification: AppNotification,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val display = notificationDisplay(notification.type)
    val isOpenable = notification.type != PushNotificationType.UNKNOWN

    Row(
        modifier = Modifier
            .fillMaxWidth()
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

private const val LOAD_MORE_THRESHOLD = 3
