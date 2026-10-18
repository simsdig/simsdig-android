package com.android.feature.profile.ui.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.TabletAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.components.TextInputField
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.model.DeviceKind
import com.android.feature.profile.domain.model.LinkProvider
import com.android.feature.profile.domain.model.Passkey
import com.android.feature.profile.ui.components.LoadingOverlay
import com.android.feature.profile.ui.components.ProfileGroupFooter
import com.android.feature.profile.ui.components.ProfileMenuDivider
import com.android.feature.profile.ui.components.ProfileMenuGroup
import com.android.feature.profile.ui.components.SecurityChip
import com.android.feature.profile.ui.components.SecurityRow
import com.android.feature.profile.ui.components.TopBarGeneral
import java.time.Instant

/** Lambdas out of [AccountSecurityContent], one per intent on [AccountSecurityViewModel]. */
data class AccountSecurityActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onRevokeSession: (ActiveSession) -> Unit = {},
    val onRevokeOthers: () -> Unit = {},
    val onAddPasskey: () -> Unit = {},
    val onRenamePasskey: (Passkey) -> Unit = {},
    val onDeletePasskey: (Passkey) -> Unit = {},
    val onLinkedAccounts: () -> Unit = {},
    val onLoginHistory: () -> Unit = {},
    val onRenameValueChange: (String) -> Unit = {},
    val onConfirmRevokeSession: () -> Unit = {},
    val onConfirmRevokeOthers: () -> Unit = {},
    val onConfirmRename: () -> Unit = {},
    val onConfirmDeletePasskey: () -> Unit = {},
    val onDismissDialog: () -> Unit = {},
)

/**
 * Keamanan Akun, stateless: four groups in the shape of Profil's own menu. Perangkat and Passkey
 * list things the user can end, Akun Terhubung and Riwayat Masuk lead somewhere else.
 *
 * [now] is a parameter so a preview renders the same words every time.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSecurityContent(
    uiState: AccountSecurityUiState,
    actions: AccountSecurityActions,
    modifier: Modifier = Modifier,
    now: Instant = Instant.now(),
) {
    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            topBar = { TopBarGeneral(title = "Keamanan Akun", onBackClick = actions.onBack) },
            containerColor = BackgroundDefaultLight,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { innerPadding ->
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = actions.onRefresh,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when {
                    uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Primary, modifier = Modifier.size(48.dp))
                    }

                    uiState.error != null -> LoadError(message = uiState.error, onRetry = actions.onRetry)

                    else -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                    ) {
                        DevicesGroup(uiState = uiState, actions = actions, now = now)
                        if (uiState.showPasskeys) {
                            Spacer(Modifier.height(GROUP_SPACING))
                            PasskeysGroup(passkeys = uiState.passkeys.orEmpty(), actions = actions, now = now)
                        }
                        if (uiState.showLinkedAccounts) {
                            Spacer(Modifier.height(GROUP_SPACING))
                            LinkedAccountsGroup(uiState = uiState, onClick = actions.onLinkedAccounts)
                        }
                        Spacer(Modifier.height(GROUP_SPACING))
                        ProfileMenuGroup(title = "Riwayat") {
                            SecurityRow(
                                icon = Icons.Outlined.History,
                                title = "Riwayat Masuk",
                                subtitle = "Waktu, cara masuk, perangkat dan alamat IP",
                                onClick = actions.onLoginHistory,
                            ) { Chevron() }
                        }
                        Spacer(Modifier.height(32.dp))
                    }
                }
            }
        }

        SecurityDialogs(uiState = uiState, actions = actions)

        LoadingOverlay(isLoading = uiState.isWorking, message = "Memproses...")
    }
}

@Composable
private fun DevicesGroup(uiState: AccountSecurityUiState, actions: AccountSecurityActions, now: Instant) {
    ProfileMenuGroup(title = "Perangkat") {
        uiState.sessions.forEachIndexed { index, session ->
            if (index > 0) ProfileMenuDivider()
            SecurityRow(
                icon = session.kind.icon,
                title = session.deviceLabel,
                subtitle = SecurityFormat.sessionDetail(session),
                caption = SecurityFormat.sessionActivity(session, now),
                titleBadge = if (session.current) {
                    { SecurityChip(label = "Sesi ini") }
                } else {
                    null
                },
            ) {
                IconButton(onClick = { actions.onRevokeSession(session) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = if (session.current) "Keluar dari akun" else "Keluarkan perangkat ini",
                        tint = Error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        if (uiState.hasOtherSessions) {
            ProfileMenuDivider()
            SecurityRow(
                icon = Icons.AutoMirrored.Outlined.Logout,
                title = "Keluar dari Semua Perangkat Lain",
                tint = Error,
                titleColor = Error,
                onClick = actions.onRevokeOthers,
            )
        }
    }
    ProfileGroupFooter("Perangkat yang masih masuk ke akunmu. Waktu aktif diperbarui paling sering sekali sehari.")
}

@Composable
private fun PasskeysGroup(passkeys: List<Passkey>, actions: AccountSecurityActions, now: Instant) {
    ProfileMenuGroup(title = "Passkey") {
        if (passkeys.isEmpty()) {
            Text(
                text = "Belum ada passkey.",
                fontSize = 13.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
                modifier = Modifier.padding(vertical = 14.dp),
            )
        }
        passkeys.forEach { passkey ->
            SecurityRow(
                icon = Icons.Outlined.Fingerprint,
                title = passkey.displayName,
                subtitle = passkey.provider?.takeIf { passkey.name != null },
                caption = SecurityFormat.passkeyActivity(passkey, now),
            ) {
                PasskeyMenu(
                    onRename = { actions.onRenamePasskey(passkey) },
                    onDelete = { actions.onDeletePasskey(passkey) },
                )
            }
            ProfileMenuDivider()
        }
        SecurityRow(
            icon = Icons.Outlined.Add,
            title = "Tambah Passkey",
            onClick = actions.onAddPasskey,
        ) { OpenInBrowserMark() }
    }
    ProfileGroupFooter("Passkey ditambahkan lewat halaman keamanan di browser. Masuk di sana dulu, lalu kembali ke aplikasi.")
}

@Composable
private fun PasskeyMenu(onRename: () -> Unit, onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = "Pilihan passkey", tint = TextSecondaryLight)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = BackgroundPaperLight,
        ) {
            DropdownMenuItem(
                text = { Text("Ubah Nama", fontFamily = CustomFontFamily, color = TextPrimaryLight) },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, tint = TextSecondaryLight) },
                onClick = {
                    expanded = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text("Hapus", fontFamily = CustomFontFamily, color = Error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = Error) },
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun LinkedAccountsGroup(uiState: AccountSecurityUiState, onClick: () -> Unit) {
    ProfileMenuGroup(title = "Akun Terhubung") {
        LinkProvider.entries.forEachIndexed { index, provider ->
            if (index > 0) ProfileMenuDivider()
            SecurityRow(
                icon = Icons.Outlined.Link,
                title = provider.label,
                subtitle = SecurityFormat.linkStatus(uiState.linksFor(provider)),
                onClick = onClick,
            ) { OpenInBrowserMark() }
        }
    }
    ProfileGroupFooter("Menghubungkan dan memutuskan akun Google atau Apple dilakukan di halaman koneksi di browser.")
}

@Composable
private fun SecurityDialogs(uiState: AccountSecurityUiState, actions: AccountSecurityActions) {
    when (val dialog = uiState.dialog) {
        is SecurityDialog.RevokeSession -> ConfirmDialog(
            // Ending the session you are holding is a sign-out, and the title has to say so.
            title = if (dialog.session.current) "Keluar dari akun?" else "Keluarkan perangkat ini?",
            text = if (dialog.session.current) {
                "Kamu akan keluar dari aplikasi di perangkat ini."
            } else {
                "${dialog.session.deviceLabel} harus masuk lagi untuk memakai akunmu."
            },
            confirmLabel = "Keluar",
            onConfirm = actions.onConfirmRevokeSession,
            onDismiss = actions.onDismissDialog,
        )

        SecurityDialog.RevokeOthers -> ConfirmDialog(
            title = "Keluar dari semua perangkat lain?",
            text = "Semua perangkat lain harus masuk lagi. Perangkat ini tetap masuk.",
            confirmLabel = "Keluar Semua",
            onConfirm = actions.onConfirmRevokeOthers,
            onDismiss = actions.onDismissDialog,
        )

        is SecurityDialog.DeletePasskey -> ConfirmDialog(
            title = "Hapus passkey ini?",
            text = if (uiState.isLastPasskey) {
                "Ini passkey terakhirmu. Setelah dihapus, kamu hanya bisa masuk dengan kata sandi, Google atau Apple."
            } else {
                "Passkey yang dihapus tidak dapat dikembalikan."
            },
            confirmLabel = "Hapus",
            onConfirm = actions.onConfirmDeletePasskey,
            onDismiss = actions.onDismissDialog,
        )

        is SecurityDialog.RenamePasskey -> AlertDialog(
            onDismissRequest = actions.onDismissDialog,
            containerColor = BackgroundPaperLight,
            title = { Text("Ubah Nama Passkey", fontFamily = CustomFontFamily, color = TextPrimaryLight) },
            text = {
                TextInputField(
                    value = dialog.name,
                    onValueChange = actions.onRenameValueChange,
                    label = "Nama",
                    helperText = "Nama yang mengingatkanmu pada perangkat tempat passkey ini disimpan",
                    isError = dialog.trimmed.length > SecurityDialog.RenamePasskey.MAX_PASSKEY_NAME,
                    errorMessage = "Maksimal ${SecurityDialog.RenamePasskey.MAX_PASSKEY_NAME} karakter",
                )
            },
            confirmButton = {
                TextButton(onClick = actions.onConfirmRename, enabled = dialog.canSave) {
                    Text(
                        "Simpan",
                        color = if (dialog.canSave) Primary else TextDisabledLight,
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = { DismissButton(onClick = actions.onDismissDialog) },
        )

        null -> Unit
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BackgroundPaperLight,
        title = { Text(title, fontFamily = CustomFontFamily, color = TextPrimaryLight) },
        text = { Text(text, fontFamily = CustomFontFamily, color = TextSecondaryLight) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = Error, fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { DismissButton(onClick = onDismiss) },
    )
}

@Composable
private fun DismissButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text("Batal", color = Primary, fontFamily = CustomFontFamily, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun LoadError(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(120.dp))
        Text(
            text = "Gagal Memuat",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CustomFontFamily,
            color = TextPrimaryLight,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            fontSize = 14.sp,
            fontFamily = CustomFontFamily,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        ButtonCustom(text = "Coba Lagi", onClick = onRetry, modifier = Modifier.fillMaxWidth(0.6f))
    }
}

@Composable
private fun Chevron() {
    Icon(
        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = TextDisabledLight,
        modifier = Modifier.size(20.dp),
    )
}

/** Says the row leaves the app for the browser, where a chevron would promise a screen in it. */
@Composable
private fun OpenInBrowserMark() {
    Icon(
        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
        contentDescription = "Buka di browser",
        tint = TextDisabledLight,
        modifier = Modifier.size(18.dp),
    )
}

private val DeviceKind.icon: ImageVector
    get() = when (this) {
        DeviceKind.PHONE -> Icons.Outlined.PhoneAndroid
        DeviceKind.TABLET -> Icons.Outlined.TabletAndroid
        DeviceKind.COMPUTER -> Icons.Outlined.Computer
    }

private val LinkProvider.label: String
    get() = when (this) {
        LinkProvider.GOOGLE -> "Google"
        LinkProvider.APPLE -> "Apple"
    }

private val GROUP_SPACING = 20.dp
