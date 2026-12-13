package com.example.photoselect.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.photoselect.ui.calendar.MonthCalendarView

enum class FilterTab {
    DATE, TYPE, RATE, SORT
}

@Composable
fun FilterStatusBar(
    activeTab: FilterTab?,
    onTabSelected: (FilterTab) -> Unit,
    uiState: GalleryUiState,
    modifier: Modifier = Modifier
) {
    val dateText = uiState.selectedDateFilter?.toString() ?: "日付"
    val typeText = when (uiState.filterOption) {
        GalleryFilter.PHOTOS_ONLY -> "写真のみ"
        GalleryFilter.VIDEOS_ONLY -> "動画のみ"
        GalleryFilter.RAW_AVAILABLE -> "RAWあり"
        else -> "種別"
    }
    val rateText = if (uiState.isRatingFilterActive) {
        val opSymbol = when (uiState.ratingOperator) {
            "=" -> "＝"
            ">=" -> "≧"
            "<=" -> "≦"
            else -> ""
        }
        "$opSymbol ${uiState.ratingValue}★"
    } else {
        "評価"
    }

    val sortText = when (uiState.sortOption) {
        GallerySort.DATE_DESC -> "日時 ↓"
        GallerySort.DATE_ASC -> "日時 ↑"
        GallerySort.NAME_ASC -> "名前 A-Z"
        GallerySort.NAME_DESC -> "名前 Z-A"
        GallerySort.SIZE_DESC -> "サイズ 大"
        GallerySort.RATING_DESC -> "評価 高"
        else -> "並び替え"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = activeTab == FilterTab.DATE || uiState.selectedDateFilter != null,
            onClick = { onTabSelected(FilterTab.DATE) },
            label = { Text(dateText) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Date",
                    modifier = Modifier.size(16.dp)
                )
            }
        )
        FilterChip(
            selected = activeTab == FilterTab.TYPE || (uiState.filterOption in listOf(GalleryFilter.PHOTOS_ONLY, GalleryFilter.VIDEOS_ONLY, GalleryFilter.RAW_AVAILABLE)),
            onClick = { onTabSelected(FilterTab.TYPE) },
            label = { Text(typeText) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Category,
                    contentDescription = "Type",
                    modifier = Modifier.size(16.dp)
                )
            }
        )
        FilterChip(
            selected = activeTab == FilterTab.RATE || uiState.isRatingFilterActive,
            onClick = { onTabSelected(FilterTab.RATE) },
            label = { Text(rateText) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.StarRate,
                    contentDescription = "Rating",
                    modifier = Modifier.size(16.dp)
                )
            }
        )
        FilterChip(
            selected = activeTab == FilterTab.SORT,
            onClick = { onTabSelected(FilterTab.SORT) },
            label = { Text(sortText) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.SortByAlpha,
                    contentDescription = "Sort",
                    modifier = Modifier.size(16.dp)
                )
            }
        )
    }
}

@Composable
fun InlineFilterPanel(
    activeTab: FilterTab?,
    uiState: GalleryUiState,
    viewModel: GalleryViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (activeTab == null) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Panel Header with title and close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val title = when (activeTab) {
                    FilterTab.DATE -> "日付で絞り込み"
                    FilterTab.TYPE -> "メディア種別で絞り込み"
                    FilterTab.RATE -> "評価で絞り込み"
                    FilterTab.SORT -> "並び替え"
                }
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                TextButton(onClick = onClose) {
                    Text("閉じる")
                }
            }

            // Panel Content based on activeTab
            when (activeTab) {
                FilterTab.DATE -> {
                    MonthCalendarView(
                        mediaGroups = uiState.rawMediaGroups,
                        selectedDate = uiState.selectedDateFilter,
                        onDateSelected = { date ->
                            viewModel.setDateFilter(date)
                        }
                    )
                    if (uiState.selectedDateFilter != null) {
                        TextButton(
                            onClick = { viewModel.setDateFilter(null) },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("日付フィルターを解除")
                        }
                    }
                }
                FilterTab.TYPE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val types = listOf(
                            GalleryFilter.ALL to "すべて",
                            GalleryFilter.PHOTOS_ONLY to "写真のみ",
                            GalleryFilter.VIDEOS_ONLY to "動画のみ",
                            GalleryFilter.RAW_AVAILABLE to "RAWあり"
                        )
                        types.forEach { (filter, label) ->
                            FilterChip(
                                selected = uiState.filterOption == filter,
                                onClick = { viewModel.setFilter(filter) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                FilterTab.RATE -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Operator selector (=, >=, <=)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("条件:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            val operators = listOf(">=" to "≧ (以上)", "=" to "＝ (一致)", "<=" to "≦ (以下)")
                            operators.forEach { (op, label) ->
                                FilterChip(
                                    selected = uiState.ratingOperator == op && uiState.isRatingFilterActive,
                                    onClick = { viewModel.setRatingFilter(op, uiState.ratingValue, true) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        // Star value selector (1 to 5 stars)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("星評価:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                (1..5).forEach { star ->
                                    IconButton(
                                        onClick = {
                                            val op = if (uiState.isRatingFilterActive) uiState.ratingOperator else ">="
                                            viewModel.setRatingFilter(op, star, true)
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Text(
                                            text = if (star <= uiState.ratingValue && uiState.isRatingFilterActive) "★" else "☆",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (star <= uiState.ratingValue && uiState.isRatingFilterActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.isRatingFilterActive) {
                            TextButton(
                                onClick = { viewModel.clearRatingFilter() },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("評価フィルターを解除")
                            }
                        }
                    }
                }
                FilterTab.SORT -> {
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        val sorts = listOf(
                            GallerySort.DATE_DESC to "撮影日時 (新しい順)",
                            GallerySort.DATE_ASC to "撮影日時 (古い順)",
                            GallerySort.NAME_ASC to "ファイル名 (昇順)",
                            GallerySort.NAME_DESC to "ファイル名 (降順)",
                            GallerySort.SIZE_DESC to "ファイルサイズ (大きい順)",
                            GallerySort.RATING_DESC to "評価 (高い順)"
                        )
                        sorts.forEach { (sort, label) ->
                            Row(
                                modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setSort(sort) }
                                .padding(vertical = 2.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = label, style = MaterialTheme.typography.bodyMedium)
                                RadioButton(
                                    selected = uiState.sortOption == sort,
                                    onClick = { viewModel.setSort(sort) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
