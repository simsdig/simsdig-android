package com.android.feature.lms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Visual identity (accent color + icon) derived from a subject/course name, so students can
 * recognize a class at a glance. Pure & deterministic — same name always yields the same look.
 *
 * [onAccent] is the legible ink to place on top of a solid [accent] fill (dark for light accents
 * like amber/lime, white otherwise), so the bold subject spines and hero band stay readable.
 */
data class SubjectIdentity(
    val accent: Color,
    val container: Color,
    val onAccent: Color,
    val icon: ImageVector,
)

private val SpineInkDark = Color(0xFF2E263D)

private data class SubjectStyle(val accent: Color, val icon: ImageVector)

// Curated accent palette — bright enough to read on both light & dark surfaces.
private val AccentBlue = Color(0xFF2E7CF6)
private val AccentIndigo = Color(0xFF7C5CFC)
private val AccentGreen = Color(0xFF12B76A)
private val AccentAmber = Color(0xFFF79009)
private val AccentRed = Color(0xFFF04438)
private val AccentCyan = Color(0xFF06AED4)
private val AccentPink = Color(0xFFEE46BC)
private val AccentSlate = Color(0xFF5D6B98)
private val AccentLime = Color(0xFF66C61C)
private val AccentOrange = Color(0xFFFB6514)

private val FallbackPalette = listOf(
    AccentBlue, AccentIndigo, AccentGreen, AccentAmber, AccentRed,
    AccentCyan, AccentPink, AccentSlate, AccentLime, AccentOrange,
)

// Keyword → style. First matching entry wins, so keep specific keys before generic ones
// (e.g. "indonesia"/"inggris" before the catch-all "bahasa").
private val SubjectStyles: List<Pair<List<String>, SubjectStyle>> = listOf(
    listOf("matematika", "mtk") to SubjectStyle(AccentBlue, Icons.Filled.Calculate),
    listOf("fisika") to SubjectStyle(AccentIndigo, Icons.Filled.Bolt),
    listOf("kimia") to SubjectStyle(AccentOrange, Icons.Filled.Science),
    listOf("biologi") to SubjectStyle(AccentGreen, Icons.Filled.Biotech),
    listOf("informatika", "tik", "komputer", "coding") to SubjectStyle(AccentCyan, Icons.Filled.Computer),
    listOf("inggris", "english") to SubjectStyle(AccentCyan, Icons.Filled.Translate),
    listOf("indonesia") to SubjectStyle(AccentRed, Icons.AutoMirrored.Filled.MenuBook),
    listOf("arab", "asing", "jerman", "jepang", "mandarin", "prancis", "korea") to
        SubjectStyle(AccentPink, Icons.Filled.Translate),
    listOf("bahasa", "sastra") to SubjectStyle(AccentRed, Icons.AutoMirrored.Filled.MenuBook),
    listOf("sejarah") to SubjectStyle(AccentAmber, Icons.Filled.HistoryEdu),
    listOf("geografi", "geo") to SubjectStyle(AccentGreen, Icons.Filled.Public),
    listOf("ekonomi", "akuntansi") to SubjectStyle(AccentGreen, Icons.Filled.Payments),
    listOf("sosiologi", "sosial") to SubjectStyle(AccentOrange, Icons.Filled.Groups),
    listOf("pkn", "ppkn", "pancasila", "kewarganegaraan") to SubjectStyle(AccentIndigo, Icons.Filled.Gavel),
    listOf("agama", "pai", "keagamaan", "budi pekerti") to SubjectStyle(AccentGreen, Icons.Filled.Mosque),
    listOf("seni", "budaya", "musik", "rupa", "tari") to SubjectStyle(AccentPink, Icons.Filled.Palette),
    listOf("pjok", "penjas", "olahraga", "jasmani", "kesehatan") to SubjectStyle(AccentLime, Icons.Filled.SportsSoccer),
    listOf("prakarya", "kewirausahaan", "wirausaha") to SubjectStyle(AccentOrange, Icons.Filled.Build),
)

/** Maps a subject/course name to a stable [SubjectIdentity]. */
fun subjectIdentity(name: String, subject: String = ""): SubjectIdentity {
    val haystack = "$subject $name".lowercase()
    val matched = SubjectStyles.firstOrNull { (keys, _) -> keys.any { haystack.contains(it) } }?.second
    val style = matched ?: run {
        val key = name.ifBlank { subject }.lowercase().trim()
        // String.hashCode is specified, so the fallback color stays stable across runs.
        val idx = ((key.hashCode() % FallbackPalette.size) + FallbackPalette.size) % FallbackPalette.size
        SubjectStyle(FallbackPalette[idx], Icons.Filled.School)
    }
    return SubjectIdentity(
        accent = style.accent,
        container = style.accent.copy(alpha = 0.14f),
        onAccent = if (style.accent.luminance() > 0.5f) SpineInkDark else Color.White,
        icon = style.icon,
    )
}

/** A rounded, subject-tinted tile holding the subject icon. Shared by cards and detail headers. */
@Composable
fun SubjectAvatar(
    identity: SubjectIdentity,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size / 3.6f))
            .background(identity.container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = identity.icon,
            contentDescription = null,
            tint = identity.accent,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}
