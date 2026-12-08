package com.example.photoselect.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 0〜5 の Rating (評価) を選択・変更するためのダイアログコンポーザブル
 *
 * @param currentRating 現在設定されている Rating (0〜5)
 * @param onRatingSelected 新しい Rating が決定された際のコールバック
 * @param onDismiss ダイアログが閉じられた際のコールバック
 */
@Composable
fun RatingPickerDialog(
    currentRating: Int,
    onRatingSelected: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRating by remember { mutableIntStateOf(currentRating.coerceIn(0, 5)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "評価を設定 (Rating)",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (selectedRating == 0) "未評価 (0)" else "★ $selectedRating",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (selectedRating > 0) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    (1..5).forEach { starIndex ->
                        val isSelected = starIndex <= selectedRating
                        Icon(
                            imageVector = if (isSelected) Icons.Default.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Star $starIndex",
                            tint = if (isSelected) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .size(40.dp)
                                .clickable {
                                    selectedRating = if (selectedRating == starIndex) {
                                        starIndex - 1 // 同じ星を再度タップすると減らす
                                    } else {
                                        starIndex
                                    }
                                }
                                .padding(4.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onRatingSelected(selectedRating)
                    onDismiss()
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            Row {
                if (selectedRating > 0) {
                    TextButton(
                        onClick = {
                            onRatingSelected(0)
                            onDismiss()
                        }
                    ) {
                        Text("評価をクリア")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("キャンセル")
                }
            }
        }
    )
}
