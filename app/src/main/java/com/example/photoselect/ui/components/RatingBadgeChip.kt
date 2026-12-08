package com.example.photoselect.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * メディアの EXIF Rating (★0 〜 ★5) を表示するバッジチップコンポーザブル
 *
 * @param rating 評価値 (0 〜 5)
 * @param modifier モディファイア
 * @param onClick バッジタップ時の操作（Rating変更ダイアログの表示等）
 */
@Composable
fun RatingBadgeChip(
    rating: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val containerColor = if (rating > 0) {
        Color(0xFFFFB300) // Amber / Gold 系統
    } else {
        Color.Black.copy(alpha = 0.5f)
    }

    val textColor = if (rating > 0) Color.Black else Color.White

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(4.dp),
        shadowElevation = 1.dp,
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable { onClick() } else Modifier
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = "Rating $rating",
                tint = textColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = rating.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                ),
                modifier = Modifier.padding(start = 2.dp)
            )
        }
    }
}
