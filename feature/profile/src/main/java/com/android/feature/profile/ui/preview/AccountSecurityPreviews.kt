package com.android.feature.profile.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.model.LinkProvider
import com.android.feature.profile.domain.model.LinkedAccount
import com.android.feature.profile.domain.model.LoginHistoryEntry
import com.android.feature.profile.domain.model.Passkey
import com.android.feature.profile.domain.model.SignInMethod
import com.android.feature.profile.ui.loginhistory.LoginHistoryContent
import com.android.feature.profile.ui.loginhistory.LoginHistoryUiState
import com.android.feature.profile.ui.security.AccountSecurityActions
import com.android.feature.profile.ui.security.AccountSecurityContent
import com.android.feature.profile.ui.security.AccountSecurityUiState
import java.time.Instant

/*
 * Keamanan Akun and Riwayat Masuk, loaded and in the states the code adds. Profil's screens draw on
 * the light palette only, so these do too.
 */

private val now = Instant.parse("2026-10-18T03:00:00Z")

private fun session(id: String, current: Boolean, vendor: String?, model: String?, os: String, browser: String?, hoursAgo: Long) =
    ActiveSession(
        id = id,
        current = current,
        ip = "10.3.0.21",
        browserName = browser,
        osName = os,
        deviceType = if (vendor != null) "mobile" else null,
        deviceVendor = vendor,
        deviceModel = model,
        signedInAt = now.minusSeconds(hoursAgo * 3_600 * 24),
        lastActiveAt = now.minusSeconds(hoursAgo * 3_600),
    )

private val loaded = AccountSecurityUiState(
    isLoading = false,
    sessions = listOf(
        session("s-1", current = true, vendor = "Infinix", model = "X6739", os = "Android", browser = null, hoursAgo = 1),
        session("s-2", current = false, vendor = null, model = null, os = "Windows", browser = "Chrome", hoursAgo = 30),
    ),
    passkeys = listOf(
        Passkey("pk-1", "Laptop kantor", "Windows Hello", now.minusSeconds(864_000), now.minusSeconds(7_200)),
        Passkey("pk-2", null, "Google Password Manager", now.minusSeconds(86_400), null),
    ),
    linkedAccounts = listOf(LinkedAccount(LinkProvider.GOOGLE, "budi@gmail.com", now)),
)

@Preview(name = "Keamanan Akun", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
private fun AccountSecurityLoadedPreview() = CoreAppTheme {
    AccountSecurityContent(uiState = loaded, actions = AccountSecurityActions(), now = now)
}

@Preview(name = "Keamanan Akun, server without passkeys", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
private fun AccountSecurityNoPasskeyRoutePreview() = CoreAppTheme {
    AccountSecurityContent(
        uiState = loaded.copy(passkeys = null, linkedAccounts = null, sessions = loaded.sessions.take(1)),
        actions = AccountSecurityActions(),
        now = now,
    )
}

@Preview(name = "Keamanan Akun, failed", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
private fun AccountSecurityErrorPreview() = CoreAppTheme {
    AccountSecurityContent(
        uiState = AccountSecurityUiState(isLoading = false, error = "Masalah koneksi internet"),
        actions = AccountSecurityActions(),
        now = now,
    )
}

@Preview(name = "Riwayat Masuk", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
private fun LoginHistoryPreview() = CoreAppTheme {
    val entries = SignInMethod.entries.mapIndexed { index, method ->
        LoginHistoryEntry(
            id = "h-$index",
            ip = "10.3.0.2$index",
            country = "ID",
            browserName = if (index % 2 == 0) null else "Chrome",
            osName = if (index % 2 == 0) "Android" else "Windows",
            osVersion = if (index % 2 == 0) "14" else "11",
            deviceType = if (index % 2 == 0) "mobile" else null,
            deviceVendor = if (index % 2 == 0) "Infinix" else null,
            deviceModel = if (index % 2 == 0) "X6739" else null,
            method = method,
            timestamp = now.minusSeconds(index * 86_400L),
        )
    }
    LoginHistoryContent(
        uiState = LoginHistoryUiState(isLoading = false, entries = entries, total = entries.size, page = 1),
        onBack = {},
        onRefresh = {},
        onRetry = {},
        onLoadMore = {},
        onRetryLoadMore = {},
    )
}
