package com.example.photoselect.ui.calendar

import android.view.ContextThemeWrapper
import android.widget.NumberPicker
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.fujimotok.photoselect.R
import com.example.photoselect.data.model.MediaGroup
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun MonthCalendarView(
    mediaGroups: List<MediaGroup>,
    selectedDate: LocalDate?,
    onDateSelected: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier
) {
    var currentYearMonth by remember { mutableStateOf(YearMonth.now()) }
    var showYearMonthPicker by remember { mutableStateOf(false) }

    // Initialize to media date if selectedDate is provided, or latest media date
    LaunchedEffect(selectedDate) {
        if (selectedDate != null) {
            currentYearMonth = YearMonth.from(selectedDate)
        } else if (mediaGroups.isNotEmpty() && currentYearMonth == YearMonth.now()) {
            val latestGroup = mediaGroups.maxByOrNull { it.lastModified }
            if (latestGroup != null && latestGroup.lastModified > 0) {
                val latestDate = Instant.ofEpochMilli(latestGroup.lastModified)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                currentYearMonth = YearMonth.from(latestDate)
            }
        }
    }

    // Map of dates that have media
    val mediaDates = remember(mediaGroups) {
        mediaGroups.mapNotNull { group ->
            if (group.lastModified > 0) {
                Instant.ofEpochMilli(group.lastModified)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
            } else null
        }.toSet()
    }

    if (showYearMonthPicker) {
        YearMonthWheelPickerDialog(
            initialYearMonth = currentYearMonth,
            onDismiss = { showYearMonthPicker = false },
            onConfirm = { ym ->
                currentYearMonth = ym
                showYearMonthPicker = false
            }
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            // Month header with prev/next buttons and clickable title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { currentYearMonth = currentYearMonth.minusMonths(1) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous Month",
                        modifier = Modifier.size(18.dp)
                    )
                }

                Surface(
                    onClick = { showYearMonthPicker = true },
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                    modifier = Modifier.height(28.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${currentYearMonth.year}年 ${currentYearMonth.monthValue}月 ▾",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = { currentYearMonth = currentYearMonth.plusMonths(1) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next Month",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Day of week headers (Sun - Sat)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                val daysOfWeek = listOf(
                    DayOfWeek.SUNDAY,
                    DayOfWeek.MONDAY,
                    DayOfWeek.TUESDAY,
                    DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY,
                    DayOfWeek.SATURDAY
                )
                daysOfWeek.forEach { dayOfWeek ->
                    Text(
                        text = dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when (dayOfWeek) {
                            DayOfWeek.SUNDAY -> MaterialTheme.colorScheme.error
                            DayOfWeek.SATURDAY -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Calendar grid days
            val days = remember(currentYearMonth) {
                val firstDayOfMonth = currentYearMonth.atDay(1)
                val daysInMonth = currentYearMonth.lengthOfMonth()
                val firstDayOfWeekIndex = firstDayOfMonth.dayOfWeek.value % 7 // Sunday = 0
                
                val list = mutableListOf<LocalDate?>()
                repeat(firstDayOfWeekIndex) {
                    list.add(null)
                }
                for (day in 1..daysInMonth) {
                    list.add(currentYearMonth.atDay(day))
                }
                while (list.size % 7 != 0) {
                    list.add(null)
                }
                list
            }

            // Render grid in chunks of 7
            days.chunked(7).forEach { weekDays ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    weekDays.forEach { date ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (date != null) {
                                val hasMedia = mediaDates.contains(date)
                                val isSelected = date == selectedDate

                                val backgroundModifier = when {
                                    isSelected -> Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                    hasMedia -> Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                    else -> Modifier
                                }

                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .then(backgroundModifier)
                                        .clickable {
                                            if (isSelected) {
                                                onDateSelected(null)
                                            } else if (hasMedia) {
                                                onDateSelected(date)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${date.dayOfMonth}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSelected || hasMedia) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            hasMedia -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun YearMonthWheelPickerDialog(
    initialYearMonth: YearMonth,
    onDismiss: () -> Unit,
    onConfirm: (YearMonth) -> Unit
) {
    val currentYear = LocalDate.now().year
    val minYear = currentYear - 95
    val maxYear = currentYear + 5

    var selectedYear by remember { mutableStateOf(initialYearMonth.year) }
    var selectedMonth by remember { mutableStateOf(initialYearMonth.monthValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("年月を選択", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Year Picker
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("年", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        AndroidView(
                            factory = { context ->
                                val themedContext = ContextThemeWrapper(context, R.style.Theme_PhotoSelect)
                                NumberPicker(themedContext).apply {
                                    minValue = minYear
                                    maxValue = maxYear
                                    value = selectedYear
                                    setWrapSelectorWheel(false)
                                    setOnValueChangedListener { _, _, newVal ->
                                        selectedYear = newVal
                                    }
                                }
                            },
                            update = { view ->
                                view.minValue = minYear
                                view.maxValue = maxYear
                                view.setWrapSelectorWheel(false)
                                if (view.value != selectedYear) {
                                    view.value = selectedYear
                                }
                            },
                            modifier = Modifier
                                .width(110.dp)
                                .height(160.dp)
                        )
                    }

                    // Month Picker
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("月", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        AndroidView(
                            factory = { context ->
                                val themedContext = ContextThemeWrapper(context, R.style.Theme_PhotoSelect)
                                NumberPicker(themedContext).apply {
                                    minValue = 1
                                    maxValue = 12
                                    value = selectedMonth
                                    setWrapSelectorWheel(false)
                                    setOnValueChangedListener { _, _, newVal ->
                                        selectedMonth = newVal
                                    }
                                }
                            },
                            update = { view ->
                                view.minValue = 1
                                view.maxValue = 12
                                view.setWrapSelectorWheel(false)
                                if (view.value != selectedMonth) {
                                    view.value = selectedMonth
                                }
                            },
                            modifier = Modifier
                                .width(90.dp)
                                .height(160.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(YearMonth.of(selectedYear, selectedMonth))
            }) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL")
            }
        }
    )
}
