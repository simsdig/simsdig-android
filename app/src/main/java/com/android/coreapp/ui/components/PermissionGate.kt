package com.android.coreapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.android.core.common.access.Ability
import com.android.core.common.access.Access
import com.android.core.common.session.SessionRepository
import org.koin.compose.koinInject

@Composable
fun PermissionGate(
    access: Access,
    sessionRepository: SessionRepository = koinInject(),
    fallback: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val ability by sessionRepository.getAbilityFlow()
        .collectAsState(initial = Ability.EMPTY)

    if (ability.can(access)) {
        content()
    } else {
        fallback?.invoke()
    }
}

@Composable
fun PermissionGate(
    accesses: List<Access>,
    requireAll: Boolean = false,
    sessionRepository: SessionRepository = koinInject(),
    fallback: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val ability by sessionRepository.getAbilityFlow()
        .collectAsState(initial = Ability.EMPTY)

    val hasAccess = if (requireAll) {
        accesses.all { ability.can(it) }
    } else {
        accesses.any { ability.can(it) }
    }

    if (hasAccess) {
        content()
    } else {
        fallback?.invoke()
    }
}
