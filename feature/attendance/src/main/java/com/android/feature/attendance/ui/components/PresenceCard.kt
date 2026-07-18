package com.android.feature.attendance.ui.components

import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.AttendanceUiState
import com.android.feature.attendance.ui.LocationFetchState
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.Warning

// ============================================================================
// PRESENCE CARD — the "Kartu Presensi" hero.
//
// One institutional-navy card that fuses the two attendance gates (place + time)
// into a single verdict, stamps the day's two times, and is torn by a real
// perforation. The card is intentionally dark in both light & dark themes: an
// attendance card is a physical object that doesn't change colour with the room.
// ============================================================================

// Ink palette (screen-local, derived from brand Primary900). Shared with the
// stamp row in AttendanceStatusCard.kt — hence internal, not private.
internal val PresenceInkTop = Color(0xFF0A2A54)
internal val PresenceInkBottom = Color(0xFF04162F)
internal val PresenceOnInk = Color(0xFFEAF1FB)
internal val PresenceOnInkDim = Color(0xB3EAF1FB)   // ~70%
internal val PresenceOnInkMuted = Color(0x80EAF1FB) // ~50%
internal val PresenceOnInkGhost = Color(0x47EAF1FB) // ~28%
internal val PresenceEyebrow = Color(0xFF8FB6E8)
internal val PresenceHairline = Color(0x14FFFFFF)

private data class PresenceVerdict(
    val label: String,
    val color: Color,
    val live: Boolean
)

@Composable
fun PresenceCard(
    uiState: AttendanceUiState,
    modifier: Modifier = Modifier
) {
    val bodyBg = BackgroundBodySolid
    val verdict = presenceVerdict(uiState)

    // Split "HH:mm:ss" so the seconds tick quietly behind the stamped HH:mm.
    val time = uiState.currentTime
    val lastColon = time.lastIndexOf(':')
    val hourMinute = if (lastColon > 0) time.substring(0, lastColon) else time
    val seconds = if (lastColon > 0) time.substring(lastColon) else ""

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(PresenceInkTop, PresenceInkBottom)))
            .border(1.dp, PresenceHairline, RoundedCornerShape(28.dp))
    ) {
        // ---- Upper half: date · live clock · verdict · window countdown ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 18.dp)
        ) {
            // Stacked so neither the (long) date nor the (long) status label
            // ever squeezes the other: date, then clock, then status caption.
            Text(
                text = uiState.currentDate.uppercase(),
                fontFamily = CustomFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.6.sp,
                color = PresenceEyebrow,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = hourMinute,
                    fontFamily = CustomFontFamily,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.5).sp,
                    color = PresenceOnInk
                )
                if (seconds.isNotEmpty()) {
                    Text(
                        text = seconds,
                        fontFamily = CustomFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = PresenceOnInkGhost,
                        modifier = Modifier.padding(bottom = 6.dp, start = 2.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            VerdictPill(verdict)

            uiState.activeCountdownText?.let { countdown ->
                Spacer(Modifier.height(12.dp))
                CountdownRow(countdown)
            }
        }

        Perforation(bodyBg = bodyBg)

        // ---- Lower half: the two stamp slots ----
        val activeMasuk = !uiState.hasClockedIn && !uiState.hasClockedOut
        val activeKeluar = uiState.hasClockedIn && !uiState.hasClockedOut
        PresenceStampRow(
            clockInTime = uiState.clockInTime,
            clockOutTime = uiState.clockOutTime,
            checkInMemo = uiState.checkInMemo,
            checkOutMemo = uiState.checkOutMemo,
            activeMasuk = activeMasuk,
            activeKeluar = activeKeluar,
            accent = verdict.color,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 22.dp)
        )
    }
}

@Composable
private fun VerdictPill(verdict: PresenceVerdict, modifier: Modifier = Modifier) {
    val reduceMotion = rememberReducedMotion()
    val dotScale = if (verdict.live && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "verdict-dot")
        transition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900),
                repeatMode = RepeatMode.Reverse
            ),
            label = "verdict-dot-scale"
        ).value
    } else 1f

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x1AFFFFFF))
            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(50))
            .padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .scale(dotScale)
                .clip(CircleShape)
                .background(verdict.color)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = verdict.label,
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = PresenceOnInk
        )
    }
}

@Composable
private fun CountdownRow(countdown: String) {
    // Format is "Sisa waktu presensi masuk: MM:SS" — split the value out so it
    // reads as label + a tabular time rather than one flat sentence.
    val sep = countdown.indexOf(": ")
    val label = if (sep > 0) countdown.substring(0, sep) else countdown
    val value = if (sep > 0) countdown.substring(sep + 2) else null

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_time_24),
            contentDescription = null,
            tint = PresenceOnInkMuted,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = PresenceOnInkMuted
        )
        if (value != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = PresenceOnInk
            )
        }
    }
}

/**
 * The signature tear: a dotted line across the card with two body-coloured
 * notches biting the left and right edges, so the card reads as a physical
 * ticket you stamp. Drawn edge-to-edge (no horizontal padding) so the notches
 * sit exactly on the card's sides.
 */
@Composable
private fun Perforation(bodyBg: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
    ) {
        val midY = size.height / 2f
        val notchR = 9.dp.toPx()
        // Edge notches — carve the card's sides.
        drawCircle(color = bodyBg, radius = notchR, center = Offset(0f, midY))
        drawCircle(color = bodyBg, radius = notchR, center = Offset(size.width, midY))
        // Dotted tear between the notches.
        val dotR = 1.6.dp.toPx()
        val gap = 9.dp.toPx()
        val start = notchR + gap
        val end = size.width - notchR - gap
        var x = start
        while (x <= end) {
            drawCircle(color = bodyBg, radius = dotR, center = Offset(x, midY))
            x += gap
        }
    }
}

// Computed directly (not remembered): the semantic colour shims are @Composable
// getters, so they must be read in composable scope, and this keeps the verdict
// correct across a theme switch.
@Composable
private fun presenceVerdict(uiState: AttendanceUiState): PresenceVerdict {
    val done = Color(0xFFAEB9CC)
    val isClockOutMode = uiState.hasClockedIn ||
        (!uiState.hasClockedOut && uiState.hasEnteredClockOutPeriod)

    return when {
        uiState.hasClockedOut ->
            PresenceVerdict("Presensi hari ini selesai", done, live = false)
        uiState.isMockLocationDetected ->
            PresenceVerdict("Lokasi palsu terdeteksi", Error, live = false)
        uiState.locationState == LocationFetchState.Error ->
            PresenceVerdict("Lokasi bermasalah", Error, live = false)
        uiState.locationState == LocationFetchState.Fetching ||
            uiState.locationState == LocationFetchState.Idle ->
            PresenceVerdict("Menentukan lokasi…", Info, live = true)
        !uiState.isUserInsideZone ->
            PresenceVerdict("Di luar zona sekolah", Warning, live = false)
        isClockOutMode && uiState.isWithinClockOutWindow ->
            PresenceVerdict("Siap presensi keluar", Success, live = true)
        isClockOutMode ->
            PresenceVerdict("Belum waktu presensi keluar", Warning, live = false)
        uiState.isWithinClockInWindow ->
            PresenceVerdict("Siap presensi masuk", Success, live = true)
        else ->
            PresenceVerdict("Di luar jam presensi masuk", Warning, live = false)
    }
}

@Composable
private fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale == 0f
    }
}

// ---------------------------------------------------------------------------
// Previews — the states that matter, side by side, on the real body colour.
// ---------------------------------------------------------------------------

private fun previewState(
    time: String = "06:42:15",
    date: String = "Selasa, 7 Juli 2026",
    location: LocationFetchState = LocationFetchState.Success,
    accuracy: Float? = 12f,
    insideZone: Boolean = true,
    clockedIn: Boolean = false,
    clockedOut: Boolean = false,
    clockInTime: String? = null,
    clockOutTime: String? = null,
    checkInMemo: String? = null,
    checkOutMemo: String? = null,
    withinIn: Boolean = true,
    withinOut: Boolean = false,
    enteredOut: Boolean = false,
    countdown: String? = null,
    mock: Boolean = false
) = AttendanceUiState(
    currentTime = time,
    currentDate = date,
    locationState = location,
    accuracy = accuracy,
    isUserInsideZone = insideZone,
    hasClockedIn = clockedIn,
    hasClockedOut = clockedOut,
    clockInTime = clockInTime,
    clockOutTime = clockOutTime,
    checkInMemo = checkInMemo,
    checkOutMemo = checkOutMemo,
    isWithinClockInWindow = withinIn,
    isWithinClockOutWindow = withinOut,
    hasEnteredClockOutPeriod = enteredOut,
    activeCountdownText = countdown,
    isMockLocationDetected = mock
)

@Preview(name = "Presence card — states", showBackground = true, widthDp = 380, heightDp = 1180)
@Composable
private fun PresenceCardPreview() {
    CoreAppTheme {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BackgroundBodySolid)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Ready to clock in
            PresenceCard(
                previewState(countdown = "Sisa waktu presensi masuk: 04:32")
            )
            // Clocked in, ready to clock out
            PresenceCard(
                previewState(
                    time = "12:08:44",
                    clockedIn = true,
                    clockInTime = "06:42",
                    withinIn = false,
                    withinOut = true,
                    countdown = "Sisa waktu presensi keluar: 12:07"
                )
            )
            // Outside the school zone
            PresenceCard(
                previewState(insideZone = false)
            )
            // Done for the day, with a note
            PresenceCard(
                previewState(
                    time = "15:04:20",
                    clockedIn = true,
                    clockedOut = true,
                    clockInTime = "06:42",
                    clockOutTime = "15:03",
                    checkInMemo = "Piket pagi, datang lebih awal.",
                    withinIn = false
                )
            )
        }
    }
}
