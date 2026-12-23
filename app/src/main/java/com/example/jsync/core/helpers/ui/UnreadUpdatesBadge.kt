package com.example.jsync.core.helpers.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun UnreadUpdatesDot(
    count: Int,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp,
    borderColor: Color? = null
) {
    if (count <= 0) return

    val dotColor = when {
        count < 5 -> Color(0xFF4CAF50)
        count < 10 -> Color(0xFFFBC02D)
        else -> Color(0xFFE53935)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(dotColor)
            .then(
                if (borderColor != null) {
                    Modifier.border(width = 1.dp, color = borderColor, shape = CircleShape)
                } else {
                    Modifier
                }
            )
    )
}

@Composable
fun UnreadUpdatesBadge(
    count: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    if (count <= 0) return

    val suffix = if (count == 1) "new update" else "new updates"

    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            UnreadUpdatesDot(count = count)
            Text(
                text = "$count $suffix",
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Preview(name = "Unread Updates Badge States")
@Composable
private fun UnreadUpdatesBadgePreview() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UnreadUpdatesBadge(count = 2)
        UnreadUpdatesBadge(count = 7)
        UnreadUpdatesBadge(count = 12)
    }
}
