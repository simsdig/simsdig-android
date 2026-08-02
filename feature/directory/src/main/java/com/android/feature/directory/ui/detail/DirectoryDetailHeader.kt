package com.android.feature.directory.ui.detail

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.common.Constant
import com.android.core.common.user.model.UserProfile
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.directory.domain.model.DirectoryRole
import com.android.feature.directory.domain.model.DirectoryUserDetail

/**
 * The identity block: who this is, which numbers the school files them under, and the two things a
 * reader usually wants to do with a directory record — call or email them.
 *
 * A school record is its numbers, so NISN/NIPD (or NIP/NUPTK) sit directly under the name in a
 * letter-spaced line rather than being buried eight rows into a section. The soft wash of primary
 * behind it is the only tinted surface on the screen: it anchors the top and lets the record below
 * stay plain.
 */
@Composable
fun DirectoryDetailHero(detail: DirectoryUserDetail, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val phone = detail.profile.phoneNumber()
    val email = detail.account.email
    val identifiers = detail.profile.identifierLine()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BackgroundPaperLight)
            .background(
                Brush.verticalGradient(
                    listOf(Primary.copy(alpha = 0.09f), Primary.copy(alpha = 0.0f)),
                ),
            )
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeroAvatar(imageUrl = detail.account.image, name = detail.account.name)

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = detail.headline(),
                    fontFamily = CustomFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = Primary,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = detail.account.name.ifBlank { "Tanpa nama" },
                    fontFamily = CustomFontFamily,
                    fontSize = 22.sp,
                    lineHeight = 27.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight,
                )
                if (identifiers != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = identifiers,
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        letterSpacing = 0.5.sp,
                        color = TextSecondaryLight,
                    )
                }
            }
        }

        if (!phone.isNullOrBlank() || !email.isNullOrBlank()) {
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!phone.isNullOrBlank()) {
                    ContactAction(label = "Telepon", icon = Icons.Filled.Call) {
                        context.launchOrIgnore(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phone.dialable()}")))
                    }
                }
                if (!email.isNullOrBlank()) {
                    ContactAction(label = "Email", icon = Icons.Filled.MailOutline) {
                        context.launchOrIgnore(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroAvatar(imageUrl: String?, name: String) {
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .background(BackgroundPaperLight)
            .background(Primary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = Constant.getAssetUrl(imageUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Initials identify the person; a generic silhouette at this size only says "no photo".
            Text(
                text = initialsOf(name),
                fontFamily = CustomFontFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Primary,
            )
        }
    }
}

@Composable
private fun ContactAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(BackgroundPaperLight)
            .border(width = 1.dp, color = Primary.copy(alpha = 0.28f), shape = RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Primary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Primary,
        )
    }
}

/**
 * A state that changes what the record *means* — the account cannot sign in, or there is no profile
 * behind it. Loud enough to be read before the data, quiet enough not to compete with the name.
 */
@Composable
fun DirectoryDetailNotice(
    title: String,
    message: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(BackgroundPaperLight)
            .padding(horizontal = 20.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.10f))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tint,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = message,
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = TextSecondaryLight,
                )
            }
        }
    }
}

@Composable
fun DeactivatedNotice(modifier: Modifier = Modifier) = DirectoryDetailNotice(
    title = "Akun nonaktif",
    message = "Pengguna ini tidak dapat masuk ke aplikasi.",
    icon = Icons.Filled.Block,
    tint = Error,
    modifier = modifier,
)

@Composable
fun NoProfileNotice(modifier: Modifier = Modifier) = DirectoryDetailNotice(
    title = "Belum punya profil",
    message = "Akun ini belum terhubung ke profil siswa, guru, atau tendik, jadi hanya data akun " +
        "yang tersedia.",
    icon = Icons.Outlined.Info,
    tint = Primary,
    modifier = modifier,
)

/**
 * Read-only. Membership is written on the role resource under `manage:role`, which stays on the
 * web, so there is deliberately no affordance here.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DirectoryRolesBlock(roles: List<DirectoryRole>, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().background(BackgroundPaperLight)) {
        SectionHeading("Peran")
        if (roles.isEmpty()) {
            Text(
                text = "Belum ada peran yang diberikan.",
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                color = TextSecondaryLight,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            )
        } else {
            FlowRow(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                roles.forEach { role -> RoleChip(role) }
            }
        }
    }
}

@Composable
private fun RoleChip(role: DirectoryRole) {
    val accent = roleColor(role.color) ?: Primary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.10f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent))
        Spacer(Modifier.width(8.dp))
        Text(
            text = role.name,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimaryLight,
        )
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

/** "SISWA · XII IPA 2", "GURU", or "TANPA PROFIL" — the one line that places the person. */
private fun DirectoryUserDetail.headline(): String = listOfNotNull(
    type?.title ?: "Tanpa profil",
    schoolClass?.name,
).joinToString(" · ").uppercase()

/** The numbers the school files this person under, in the order an operator reads them out. */
private fun UserProfile.identifierLine(): String? = when (this) {
    is UserProfile.Student -> listOfNotNull(
        nisn?.takeIf { it.isNotBlank() }?.let { "NISN $it" },
        nipd?.takeIf { it.isNotBlank() }?.let { "NIPD $it" },
    )

    is UserProfile.Teacher -> listOfNotNull(
        nip?.takeIf { it.isNotBlank() }?.let { "NIP $it" },
        nuptk?.takeIf { it.isNotBlank() }?.let { "NUPTK $it" },
    )

    is UserProfile.Staff -> listOfNotNull(
        nip?.takeIf { it.isNotBlank() }?.let { "NIP $it" },
        nuptk?.takeIf { it.isNotBlank() }?.let { "NUPTK $it" },
    )

    UserProfile.General -> emptyList()
}.takeIf { it.isNotEmpty() }?.joinToString("  ·  ")

private fun UserProfile.phoneNumber(): String? = when (this) {
    is UserProfile.Student -> phone
    is UserProfile.Teacher -> phone
    is UserProfile.Staff -> phone
    UserProfile.General -> null
}?.takeIf { it.isNotBlank() }

/** `tel:` accepts digits and a leading plus; strip the spaces and dashes people type. */
private fun String.dialable(): String = filter { it.isDigit() || it == '+' }

private fun initialsOf(name: String): String = name.trim()
    .split(Regex("\\s+"))
    .filter { it.isNotBlank() }
    .take(2)
    .joinToString("") { it.first().uppercase() }
    .ifBlank { "?" }

private fun android.content.Context.launchOrIgnore(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        // No dialer or mail client on the device — nothing useful to say, so stay put.
    }
}
