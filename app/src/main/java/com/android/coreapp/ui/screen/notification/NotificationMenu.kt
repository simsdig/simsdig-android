package com.android.coreapp.ui.screen.notification

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/**
 * Everything the bell's dropdown can do, bundled so the header bars can pass it through without
 * growing six parameters each.
 */
data class NotificationMenuActions(
    val onOpen: () -> Unit,
    val onItemClick: (AppNotification) -> Unit,
    val onMarkAllRead: () -> Unit,
    val onDelete: (AppNotification) -> Unit,
    val onClearAll: () -> Unit,
    val onLoadMore: () -> Unit,
)

/**
 * The bell's contents, rendered inside the `DropdownMenu` that
 * [com.android.coreapp.ui.screen.home.components.HomeNotificationButton] anchors to the icon —
 * the same popup shape the profile avatar next to it opens, so both header buttons behave alike.
 *
 * The next page is fetched by an explicit "Muat lebih banyak" rather than by scrolling: a
 * `DropdownMenu` already scrolls its own content column, and a lazy list nested inside that would
 * be two vertical scrolls fighting over the same drag.
 */
@Composable
fun NotificationMenuContent(
    uiState: NotificationUiState,
    actions: NotificationMenuActions,
    onDismiss: () -> Unit,
) {
    // Emptying the inbox is destructive and cannot be undone, so the label asks first. Kept inline
    // instead of in an AlertDialog: a dialog opened from a dropdown dismisses the dropdown under it.
    var confirmingClear by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        NotificationMenuHeader(
            unreadCount = uiState.unreadCount,
            onMarkAllRead = actions.onMarkAllRead,
        )

        MenuDivider()

        when {
            uiState.isLoading && uiState.notifications.isEmpty() -> MenuBusy()

            uiState.error != null && uiState.notifications.isEmpty() -> MenuMessage(
                title = "Gagal memuat notifikasi",
                subtitle = uiState.error,
            )

            uiState.isEmpty -> MenuMessage(
                title = "Belum ada notifikasi",
                subtitle = "Kabar tentang surat, ruangan, tugas dan ujian kamu muncul di sini.",
            )

            else -> {
                uiState.notifications.forEachIndexed { index, notification ->
                    NotificationRow(
                        notification = notification,
                        onClick = {
                            actions.onItemClick(notification)
                            onDismiss()
                        },
                        onDelete = { actions.onDelete(notification) },
                    )
                    if (index != uiState.notifications.lastIndex) MenuDivider(startPadding = 60.dp)
                }

                if (uiState.isLoadingMore) {
                    MenuBusy(height = 48.dp)
                } else if (!uiState.isEndReached) {
                    MenuDivider()
                    MenuTextAction(
                        text = "Muat lebih banyak",
                        color = Primary,
                        onClick = actions.onLoadMore,
                    )
                }

                MenuDivider()
                MenuTextAction(
                    text = if (confirmingClear) "Yakin? Ketuk lagi untuk menghapus semua" else "Kosongkan",
                    color = Error,
                    onClick = {
                        if (confirmingClear) {
                            actions.onClearAll()
                            confirmingClear = false
                            onDismiss()
                        } else {
                            confirmingClear = true
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun NotificationMenuHeader(
    unreadCount: Int,
    onMarkAllRead: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Notifikasi",
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = CustomFontFamily,
            color = TextPrimaryLight,
        )

        if (unreadCount > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CustomFontFamily,
                color = BackgroundPaperLight,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Error)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // Offered only when it would do something — a "tandai semua" on an inbox with nothing
        // unread is a control that reports success for having changed nothing.
        if (unreadCount > 0) {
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
private fun MenuTextAction(
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = CustomFontFamily,
        color = color,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
    )
}

@Composable
private fun MenuDivider(startPadding: Dp = 0.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding)
            .height(1.dp)
            .background(DividerLight),
    )
}

@Composable
private fun MenuBusy(height: Dp = 140.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun MenuMessage(
    title: String,
    subtitle: String?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_notification),
            contentDescription = null,
            tint = TextSecondaryLight.copy(alpha = 0.4f),
            modifier = Modifier.size(28.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CustomFontFamily,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 11.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center,
            )
        }
    }
}
