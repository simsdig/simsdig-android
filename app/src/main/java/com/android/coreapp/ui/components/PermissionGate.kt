package com.android.coreapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.android.core.common.access.Ability
import com.android.core.common.access.Access
import com.android.core.common.session.SessionRepository
import org.koin.compose.koinInject

/**
 * Shows [content] only if the signed-in user's [com.android.core.common.access.Ability] grants
 * [access] (`manage`/`all` wildcards included, e.g. `manage:all` or `manage:letter` both satisfy
 * `submit:letter`) — mirrors iOS/web's CASL-style gating. Falls back to [fallback] (or nothing)
 * otherwise.
 */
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

/**
 * Shows [content] if the user's ability grants [requireAll] (every access) or any one of
 * [accesses] (default: any).
 */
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
