package com.android.feature.directory.ui.detail

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.directory.domain.model.DirectoryRole
import com.android.feature.directory.domain.model.DirectoryUserDetail
import com.android.feature.directory.ui.components.DirectoryErrorState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectoryDetailContent(
    uiState: DirectoryDetailUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Pengguna",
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            PullToRefreshBox(
                isRefreshing = uiState.refreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    uiState.loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Primary)
                    }

                    uiState.showError -> DirectoryErrorState(
                        message = uiState.error ?: "Terjadi kesalahan",
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxSize(),
                    )

                    uiState.detail != null -> DetailBody(detail = uiState.detail)
                }
            }
        }
    }
}

@Composable
private fun DetailBody(detail: DirectoryUserDetail, modifier: Modifier = Modifier) {
    val sections = buildDetailSections(detail)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { DetailHeader(detail) }

        if (!detail.account.active) {
            item { DeactivatedBanner() }
        }

        if (detail.type == null) {
            item {
                NoticeCard(
                    text = "Akun ini belum terhubung ke profil siswa, guru, atau tendik, " +
                        "jadi hanya data akun yang tersedia.",
                )
            }
        }

        if (detail.rolesAvailable) {
            item { RolesCard(detail.roles) }
        }

        items(sections, key = { it.title }) { section ->
            SectionCard(section)
        }

        item { Spacer(Modifier.height(60.dp)) }
    }
}

@Composable
private fun DetailHeader(detail: DirectoryUserDetail) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(Primary.copy(alpha = 0.10f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                val image = detail.account.image
                if (!image.isNullOrBlank()) {
                    AsyncImage(
                        model = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color.Transparent, CircleShape),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }

            Column(modifier = Modifier.padding(start = 14.dp)) {
                Text(
                    text = detail.account.name.ifBlank { "Tanpa nama" },
                    fontFamily = CustomFontFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                )
                Text(
                    text = detail.type?.title ?: "Tanpa profil",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    color = TextSecondaryLight,
                )
                detail.account.email?.let {
                    Text(
                        text = it,
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        color = TextSecondaryLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * A deactivated account is the single most consequential thing on this screen — it explains why the
 * person cannot sign in — so it gets its own banner rather than a row two sections down.
 */
@Composable
private fun DeactivatedBanner() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Error.copy(alpha = 0.10f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Block,
                contentDescription = null,
                tint = Error,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "Akun nonaktif",
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Error,
                )
                Text(
                    text = "Pengguna ini tidak dapat masuk ke aplikasi.",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = Error,
                )
            }
        }
    }
}

@Composable
private fun NoticeCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Text(
            text = text,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            color = TextSecondaryLight,
            modifier = Modifier.padding(14.dp),
        )
    }
}

/**
 * Read-only. Membership is written on the role resource under `manage:role`, which stays on the
 * web, so there is deliberately no affordance here.
 */
@Composable
private fun RolesCard(roles: List<DirectoryRole>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Peran",
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
            )
            Spacer(Modifier.height(8.dp))
            if (roles.isEmpty()) {
                Text(
                    text = "Belum ada peran yang diberikan.",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    color = TextSecondaryLight,
                )
            } else {
                roles.forEach { role ->
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(roleColor(role.color) ?: Primary, CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = role.name,
                            fontFamily = CustomFontFamily,
                            fontSize = 13.sp,
                            color = TextPrimaryLight,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Roles carry the web's colour token (a hex string, or a name like "primary"). Only hex is
 * meaningful on Android; anything else falls back to the app's primary.
 */
private fun roleColor(raw: String?): Color? {
    val hex = raw?.trim()?.removePrefix("#")?.takeIf { it.length == 6 || it.length == 8 } ?: return null
    return runCatching {
        val value = hex.toLong(16)
        if (hex.length == 6) Color(value or 0xFF000000L) else Color(value)
    }.getOrNull()
}

@Composable
private fun SectionCard(section: DetailSection) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = section.title,
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
            )
            Spacer(Modifier.height(8.dp))
            section.rows.forEach { row ->
                Row(modifier = Modifier.padding(vertical = 5.dp)) {
                    Text(
                        text = row.label,
                        fontFamily = CustomFontFamily,
                        fontSize = 13.sp,
                        color = TextSecondaryLight,
                        modifier = Modifier.weight(0.9f),
                    )
                    Text(
                        text = row.value.orEmpty(),
                        fontFamily = CustomFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimaryLight,
                        modifier = Modifier.weight(1.1f),
                    )
                }
            }
        }
    }
}
