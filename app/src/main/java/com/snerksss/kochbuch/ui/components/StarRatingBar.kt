package com.snerksss.kochbuch.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun StarRatingBar(
    rating: Double?,
    count: Int? = null,
    starSize: Dp = 18.dp,
    interactive: Boolean = false,
    onRate: ((Int) -> Unit)? = null
) {
    val filledCount = (rating ?: 0.0).roundToInt()
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..5) {
            val isFilled = i <= filledCount
            Icon(
                imageVector = if (isFilled) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = "$i Sterne",
                tint = if (isFilled) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outline,
                modifier = Modifier
                    .size(starSize)
                    .then(
                        if (interactive && onRate != null) {
                            Modifier.clickable { onRate(i) }
                        } else {
                            Modifier
                        }
                    )
            )
        }
        if (rating != null) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (count != null) String.format("%.1f (%d)", rating, count) else String.format("%.1f", rating),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
