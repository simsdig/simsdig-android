package com.android.feature.roombooking.ui.create

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.RoomType
import com.android.feature.roombooking.ui.components.BookingFormat
import com.android.feature.roombooking.ui.components.ButtonCustom
import com.android.feature.roombooking.ui.components.DatePickerField
import com.android.feature.roombooking.ui.components.DropdownField
import com.android.feature.roombooking.ui.components.DropdownOption
import com.android.feature.roombooking.ui.components.TextInputField
import com.android.core.designsystem.components.TimePickerField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomBookingCreateContent(
    uiState: RoomBookingCreateUiState,
    onRoomChange: (Room) -> Unit,
    onStartDateChange: (String) -> Unit,
    onEndDateChange: (String) -> Unit,
    onStartTimeChange: (String) -> Unit,
    onEndTimeChange: (String) -> Unit,
    onPurposeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRetryLoad: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Ajukan Peminjaman",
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
        when {
            uiState.loadingRooms && uiState.rooms.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Primary)
            }

            uiState.loadError != null && uiState.rooms.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .contentWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = uiState.loadError,
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    color = TextSecondaryLight,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onRetryLoad) {
                    Text("Coba lagi", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
                }
            }

            // One bounded column for the whole form, the same choice as the letter forms: the room
            // summary card and the helper paragraphs are part of the form and have to travel with
            // the fields, and the date|date and time|time pairs already read as two columns on a
            // phone, so there is nothing here worth pairing up only on a wide window.
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .contentWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                uiState.selectedRoom?.let { room ->
                    RoomSummaryCard(room = room)
                    Spacer(modifier = Modifier.height(20.dp))
                }

                DropdownField(
                    label = "Ruangan",
                    selectedValue = uiState.selectedRoom,
                    options = uiState.rooms.map { DropdownOption(value = it, label = it.name) },
                    onValueSelected = onRoomChange,
                    placeholder = "Pilih ruangan",
                    isError = uiState.roomError != null,
                    errorMessage = uiState.roomError,
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Booking window: today .. one year ahead (matches the API's 1-year limit). The
                // range can span more than one day — end date only needs to be on/after start —
                // and each of its days is submitted as its own booking for the same clock window.
                val today = remember { LocalDate.now() }
                val maxDate = remember(today) { today.plusYears(1) }
                val todayMillis = remember(today) {
                    today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                }
                val maxDateMillis = remember(maxDate) {
                    maxDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                }
                val yearRange = remember(today, maxDate) { today.year..maxDate.year }

                val parsedStartDate = remember(uiState.startDate) {
                    uiState.startDate.takeIf { it.isNotBlank() }
                        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                }
                val endMinDateMillis = remember(parsedStartDate, today) {
                    val base = parsedStartDate?.takeIf { !it.isBefore(today) } ?: today
                    base.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                }
                val endInitialDate = uiState.endDate.ifBlank { uiState.startDate }.takeIf { it.isNotBlank() }

                val parsedEndDate = remember(uiState.endDate) {
                    uiState.endDate.takeIf { it.isNotBlank() }
                        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                }
                val dayCount = remember(parsedStartDate, parsedEndDate) {
                    if (parsedStartDate == null || parsedEndDate == null || parsedEndDate.isBefore(parsedStartDate)) {
                        0
                    } else {
                        (ChronoUnit.DAYS.between(parsedStartDate, parsedEndDate) + 1).toInt()
                    }
                }

                val startDateDisplay = remember(uiState.startDate) { BookingFormat.friendlyDateCompact(uiState.startDate) }
                val endDateDisplay = remember(uiState.endDate) { BookingFormat.friendlyDateCompact(uiState.endDate) }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DatePickerField(
                        label = "Tanggal Mulai",
                        value = uiState.startDate,
                        onDateSelected = onStartDateChange,
                        displayText = startDateDisplay,
                        minDateMillis = todayMillis,
                        maxDateMillis = maxDateMillis,
                        yearRange = yearRange,
                        isError = uiState.startDateError != null,
                        errorMessage = uiState.startDateError,
                        modifier = Modifier.weight(1f),
                    )
                    DatePickerField(
                        label = "Tanggal Selesai",
                        value = uiState.endDate,
                        onDateSelected = onEndDateChange,
                        displayText = endDateDisplay,
                        initialDate = endInitialDate,
                        minDateMillis = endMinDateMillis,
                        maxDateMillis = maxDateMillis,
                        yearRange = yearRange,
                        isError = uiState.endDateError != null,
                        errorMessage = uiState.endDateError,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Bisa lebih dari 1 hari — jam yang sama dipakai tiap harinya. " +
                        "Hanya bisa pilih hari ini s/d 1 tahun ke depan.",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = TextSecondaryLight,
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimePickerField(
                        label = "Jam Mulai",
                        value = uiState.startTime,
                        onTimeSelected = onStartTimeChange,
                        isError = uiState.startTimeError != null,
                        errorMessage = uiState.startTimeError,
                        modifier = Modifier.weight(1f),
                    )
                    TimePickerField(
                        label = "Jam Selesai",
                        value = uiState.endTime,
                        onTimeSelected = onEndTimeChange,
                        isError = uiState.endTimeError != null,
                        errorMessage = uiState.endTimeError,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Spells out what a multi-day range actually submits, so the separate rows that
                // show up afterwards in "Peminjaman Saya" aren't a surprise.
                if (dayCount > 1 && uiState.startTime.isNotBlank() && uiState.endTime.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Diajukan sebagai $dayCount peminjaman terpisah, " +
                            "masing-masing pukul ${uiState.startTime}–${uiState.endTime}.",
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        color = TextSecondaryLight,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                TextInputField(
                    value = uiState.purpose,
                    onValueChange = onPurposeChange,
                    label = "Keperluan",
                    placeholder = "Contoh: rapat wali kelas, kegiatan ekskul, dsb.",
                    singleLine = false,
                    minLines = 3,
                    isError = uiState.purposeError != null,
                    errorMessage = uiState.purposeError,
                    helperText = "${uiState.purpose.length}/500",
                )

                Spacer(modifier = Modifier.height(28.dp))

                ButtonCustom(
                    text = if (uiState.submitting) "Mengajukan…" else "Ajukan Peminjaman",
                    onClick = onSubmit,
                    isFullWidth = true,
                    enabled = uiState.canSubmit,
                    animatedText = true,
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun RoomSummaryCard(room: Room) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                if (!room.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = room.imageUrl,
                        contentDescription = room.name,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.MeetingRoom,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = room.name,
                    fontFamily = CustomFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(
                    listOfNotNull(room.buildingName, room.locationName).joinToString(" · ").ifBlank { null },
                    room.capacity?.let { "$it orang" },
                ).joinToString(" · ")
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        fontFamily = CustomFontFamily,
                        fontSize = 13.sp,
                        color = TextSecondaryLight,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@AdaptivePreviews
@Composable
private fun RoomBookingCreateContentPreview() {
    val room = Room(
        id = "r1",
        name = "Laboratorium Komputer 1",
        type = RoomType.LABORATORY,
        code = "LAB-01",
        floor = 2,
        capacity = 36,
        imageUrl = null,
        buildingName = "Gedung A",
        locationName = "Sayap Utara",
    )
    CoreAppTheme(darkTheme = false) {
        RoomBookingCreateContent(
            uiState = RoomBookingCreateUiState(
                rooms = listOf(room),
                selectedRoom = room,
                startDate = "2026-08-12",
                endDate = "2026-08-13",
                startTime = "09:00",
                endTime = "11:00",
                purpose = "Pelatihan olimpiade informatika untuk kelas XI dan XII.",
            ),
            onRoomChange = {},
            onStartDateChange = {},
            onEndDateChange = {},
            onStartTimeChange = {},
            onEndTimeChange = {},
            onPurposeChange = {},
            onSubmit = {},
            onRetryLoad = {},
            onBack = {},
        )
    }
}
