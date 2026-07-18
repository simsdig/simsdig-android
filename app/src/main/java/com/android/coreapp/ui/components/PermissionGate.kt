package com.android.coreapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.android.core.common.session.SessionRepository
import org.koin.compose.koinInject

@Composable
fun PermissionGate(
    permission: String,
    sessionRepository: SessionRepository = koinInject(),
    fallback: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val hasPermission by sessionRepository.hasPermission(permission)
        .collectAsState(initial = false)

    if (hasPermission) {
        content()
    } else {
        fallback?.invoke()
    }
}

@Composable
fun PermissionGate(
    permissions: List<String>,
    requireAll: Boolean = false,
    sessionRepository: SessionRepository = koinInject(),
    fallback: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val userPermissions by sessionRepository.getPermissionsFlow()
        .collectAsState(initial = emptyList())

    val hasAccess = when {
        "manage:all" in userPermissions -> true
        requireAll -> permissions.all { it in userPermissions }
        else -> permissions.any { it in userPermissions }
    }

    if (hasAccess) {
        content()
    } else {
        fallback?.invoke()
    }
}
