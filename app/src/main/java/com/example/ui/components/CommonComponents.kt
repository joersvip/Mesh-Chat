package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.PrimaryCyan

@Composable
fun PeerAvatar(
    avatarId: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    showOnlineIndicator: Boolean = false,
    onlineIndicatorColor: Color = AccentGreen
) {
    val char = when (avatarId) {
        "avatar_1" -> "🤖"
        "avatar_2" -> "🦊"
        "avatar_3" -> "👽"
        "avatar_4" -> "🐼"
        "avatar_5" -> "🦁"
        "avatar_6" -> "🐯"
        else -> "👤"
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, PrimaryCyan.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = char,
                fontSize = (size.value * 0.5f).sp
            )
        }

        if (showOnlineIndicator) {
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(onlineIndicatorColor)
                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
            )
        }
    }
}

@Composable
fun SignalStrengthIcon(rssi: Int, modifier: Modifier = Modifier) {
    val bars = when {
        rssi > -50 -> 4
        rssi > -70 -> 3
        rssi > -85 -> 2
        else -> 1
    }

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 1..4) {
            val barHeight = (i * 3.5).dp
            val color = if (i <= bars) {
                if (bars == 1) MaterialTheme.colorScheme.error else AccentGreen
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barHeight)
                    .background(color, RoundedCornerShape(1.dp))
            )
        }
    }
}

@Composable
fun NetworkStatusBadge(connectionType: String, modifier: Modifier = Modifier) {
    val color = when (connectionType) {
        "BLE" -> Color(0xFF2196F3)          // Sky Blue
        "WIFI_DIRECT" -> Color(0xFF4CAF50)   // Green
        "NEARBY" -> Color(0xFF9C27B0)        // Purple
        else -> Color.Gray
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.15f))
            .border(0.5.dp, color, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = connectionType,
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun AnimatedMeshRadar(
    modifier: Modifier = Modifier,
    isActive: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radar")
    
    val pulse1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse1"
    )

    val pulse2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, delayMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse2"
    )

    Box(
        modifier = modifier.size(120.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = PrimaryCyan,
                    radius = size.minDimension / 2 * pulse1,
                    alpha = 1f - pulse1,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = PrimaryCyan,
                    radius = size.minDimension / 2 * pulse2,
                    alpha = 1f - pulse2,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(2.dp, PrimaryCyan, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.BluetoothSearching,
                contentDescription = "Radar Signal",
                tint = PrimaryCyan,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}
