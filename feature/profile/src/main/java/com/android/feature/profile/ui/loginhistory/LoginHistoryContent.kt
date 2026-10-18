package com.android.feature.profile.ui.loginhistory

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.TabletAndroid
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.profile.domain.model.DeviceKind
import com.android.feature.profile.domain.model.LoginHistoryEntry
import com.android.feature.profile.domain.model.SignInMethod
import com.android.feature.profile.ui.components.ProfileGroupFooter
import com.android.feature.profile.ui.components.ProfileGroupHeader
import com.android.feature.profile.ui.components.ProfileMenuDivider
import com.android.feature.profile.ui.components.SecurityRow
import com.android.feature.profile.ui.components.TopBarGeneral
import com.android.feature.profile.ui.security.SecurityFormat

/**
 * Riwayat Masuk, stateless. One card, a row per successful sign-in: the device, then the method,
 * address and country, then the time. Reaching the last row asks for the next page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginHistoryContent(
    uiState: LoginHistoryUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onRetryLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        topBar = { TopBarGeneral(title = "Riwayat Masuk", onBackClick = onBack) },
        containerColor = BackgroundDefaultLight,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier,
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Primary, modifier = Modifier.size(48.dp))
                }

                uiState.error != null -> CenteredMessage(
                    title = "Gagal Memuat",
                    message = uiState.error,
                    action = { ButtonCustom(text = "Coba Lagi", onClick = onRetry, modifier = Modifier.fillMaxWidth(0.6f)) },
                )

                uiState.isEmpty -> CenteredMessage(
                    title = "Belum Ada Riwayat",
                    message = "Setiap kali akunmu berhasil masuk, catatannya muncul di sini.",
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    item { ProfileGroupHeader(title = "Masuk berhasil") }
                    // One item per row, so a year of history is composed only as it scrolls into
                    // view. Each row draws its own slice of the card: rounded top on the first,
                    // rounded bottom on the last.
                    itemsIndexed(uiState.entries, key = { _, entry -> entry.id }) { index, entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardSlice(isFirst = index == 0, isLast = index == uiState.entries.lastIndex))
                                .background(BackgroundPaperLight)
                                .padding(horizontal = 16.dp),
                        ) {
                            if (index > 0) ProfileMenuDivider()
                            HistoryRow(entry)
                        }
                    }
                    item { HistoryFooter(uiState = uiState, onLoadMore = onLoadMore, onRetryLoadMore = onRetryLoadMore) }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(entry: LoginHistoryEntry) {
    SecurityRow(
        icon = entry.icon,
        title = entry.deviceLabel,
        subtitle = SecurityFormat.historyDetail(entry),
        caption = SecurityFormat.dateTime(entry.timestamp),
    )
}

@Composable
private fun HistoryFooter(uiState: LoginHistoryUiState, onLoadMore: () -> Unit, onRetryLoadMore: () -> Unit) {
    when {
        uiState.loadMoreError != null -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(uiState.loadMoreError, fontSize = 12.sp, fontFamily = CustomFontFamily, color = TextSecondaryLight)
            TextButton(onClick = onRetryLoadMore) {
                Text("Coba Lagi", color = Primary, fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
            }
        }

        uiState.hasMore -> {
            // Composed only when the list has been scrolled to its end, which is the moment to ask.
            // Keyed on the page, not the row count: a page that brought only rows already shown
            // changes no count, and the next one would never be asked for.
            LaunchedEffect(uiState.page) { onLoadMore() }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Primary, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }

        else -> ProfileGroupFooter("Hanya masuk yang berhasil yang dicatat. Catatan lama dihapus otomatis oleh sekolah.")
    }
}

@Composable
private fun CenteredMessage(title: String, message: String, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(120.dp))
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = CustomFontFamily, color = TextPrimaryLight)
        Spacer(Modifier.height(8.dp))
        Text(message, fontSize = 14.sp, fontFamily = CustomFontFamily, color = TextSecondaryLight, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

private fun cardSlice(isFirst: Boolean, isLast: Boolean) = RoundedCornerShape(
    topStart = if (isFirst) CARD_RADIUS else 0.dp,
    topEnd = if (isFirst) CARD_RADIUS else 0.dp,
    bottomStart = if (isLast) CARD_RADIUS else 0.dp,
    bottomEnd = if (isLast) CARD_RADIUS else 0.dp,
)

/** The radius [com.android.feature.profile.ui.components.ProfileMenuGroup] draws its card with. */
private val CARD_RADIUS = 12.dp

/** The method's mark when there is one, so a passkey or a Google sign-in stands out; else the device. */
private val LoginHistoryEntry.icon: ImageVector
    get() = when (method) {
        SignInMethod.PASSKEY -> Icons.Outlined.Fingerprint
        SignInMethod.PASSWORD -> Icons.Outlined.Key
        // Material has no brand marks; the provider's name is on the line below.
        SignInMethod.GOOGLE, SignInMethod.APPLE -> Icons.Outlined.Link
        null -> when (kind) {
            DeviceKind.PHONE -> Icons.Outlined.PhoneAndroid
            DeviceKind.TABLET -> Icons.Outlined.TabletAndroid
            DeviceKind.COMPUTER -> Icons.Outlined.Computer
        }
    }
