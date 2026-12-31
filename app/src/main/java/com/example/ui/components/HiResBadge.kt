package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Track
import com.example.ui.theme.HiResGold
import com.example.ui.theme.HiResGoldDark

@Composable
fun HiResBadge(
    track: Track,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false
) {
    if (track.isYouTube) {
        Box(
            modifier = modifier
                .background(
                    color = Color(0x22FF0033),
                    shape = RoundedCornerShape(6.dp)
                )
                .border(
                    width = 1.dp,
                    color = Color(0x66FF0033),
                    shape = RoundedCornerShape(6.dp)
                )
                .padding(horizontal = if (isCompact) 6.dp else 8.dp, vertical = 2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isCompact) "YT" else "YOUTUBE",
                    color = Color(0xFFFF0033),
                    fontSize = if (isCompact) 9.sp else 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp
                )
            }
        }
    } else if (track.isHiRes) {
        val goldGradient = Brush.horizontalGradient(
            colors = listOf(Color(0xFFFFDF00), Color(0xFFF59E0B))
        )
        Box(
            modifier = modifier
                .background(
                    color = Color(0x33F59E0B),
                    shape = RoundedCornerShape(6.dp)
                )
                .border(
                    width = 1.dp,
                    brush = goldGradient,
                    shape = RoundedCornerShape(6.dp)
                )
                .padding(horizontal = if (isCompact) 6.dp else 8.dp, vertical = 2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = "Hi-Res Audio",
                    tint = HiResGold,
                    modifier = Modifier.size(if (isCompact) 11.dp else 13.dp)
                )
                Text(
                    text = if (isCompact) "HI-RES" else "HI-RES AUDIO • ${track.formatTag}",
                    color = HiResGold,
                    fontSize = if (isCompact) 9.sp else 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(start = 3.dp)
                )
            }
        }
    } else {
        Box(
            modifier = modifier
                .background(
                    color = Color(0x2238BDF8),
                    shape = RoundedCornerShape(6.dp)
                )
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = track.formatTag,
                    color = Color(0xFF38BDF8),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 2.dp)
                )
            }
        }
    }
}
