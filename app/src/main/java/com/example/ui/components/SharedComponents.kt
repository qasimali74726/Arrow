package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.GameCatalog
import com.example.domain.puzzle.Direction

@Composable
fun AvatarBadge(
    avatarId: String,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    val avatar = GameCatalog.findAvatar(avatarId)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(avatar.tint.copy(alpha = 0.85f), avatar.tint.copy(alpha = 0.25f))
                )
            )
            .border(1.5.dp, avatar.tint, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = avatar.badgeSymbol,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
fun ArrowVectorGraphic(
    direction: Direction,
    skinId: String,
    isGoldenBonus: Boolean = false,
    highContrast: Boolean = false,
    modifier: Modifier = Modifier
) {
    val skin = GameCatalog.findSkin(skinId)
    val primary = when {
        isGoldenBonus -> Color(0xFFFFD54F)
        highContrast -> Color(0xFF00FFFF)
        else -> skin.primaryColor
    }
    val accent = when {
        isGoldenBonus -> Color(0xFFFF8F00)
        highContrast -> Color.White
        else -> skin.accentColor
    }
    val angle = when (direction) {
        Direction.UP -> 0f
        Direction.RIGHT -> 90f
        Direction.DOWN -> 180f
        Direction.LEFT -> 270f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        rotate(degrees = angle, pivot = Offset(cx, cy)) {
            val shaftPath = Path().apply {
                moveTo(cx, h * 0.16f)
                lineTo(w * 0.80f, h * 0.50f)
                lineTo(w * 0.62f, h * 0.50f)
                lineTo(w * 0.62f, h * 0.84f)
                lineTo(w * 0.38f, h * 0.84f)
                lineTo(w * 0.38f, h * 0.50f)
                lineTo(w * 0.20f, h * 0.50f)
                close()
            }
            drawPath(
                path = shaftPath,
                brush = Brush.verticalGradient(listOf(primary, accent))
            )
            drawPath(
                path = shaftPath,
                color = Color.White.copy(alpha = if (highContrast) 0.95f else 0.45f),
                style = Stroke(
                    width = if (highContrast) 3.5f else 2f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
            if (isGoldenBonus) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = w * 0.07f,
                    center = Offset(cx, h * 0.52f)
                )
            }
        }
    }
}

@Composable
fun WalletStatusBar(
    coins: Int,
    gems: Int,
    streak: Int,
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatPill(
            icon = Icons.Filled.MonetizationOn,
            value = coins.toString(),
            tint = Color(0xFFFFB300),
            contentDescription = "Coins"
        )
        StatPill(
            icon = Icons.Filled.Diamond,
            value = gems.toString(),
            tint = Color(0xFF00E5FF),
            contentDescription = "Gems"
        )
        StatPill(
            icon = Icons.Filled.LocalFireDepartment,
            value = "${streak}d",
            tint = Color(0xFFFF6D00),
            contentDescription = "Daily streak"
        )
        Spacer(modifier = Modifier.weight(1f))
        Surface(
            shape = RoundedCornerShape(50),
            color = if (isOnline) Color(0xFF10B981).copy(alpha = 0.16f) else Color(0xFFFFB300).copy(alpha = 0.2f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (isOnline) Color(0xFF10B981).copy(alpha = 0.5f) else Color(0xFFFFB300).copy(alpha = 0.6f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                    contentDescription = if (isOnline) "Cloud Synced" else "Offline Mode",
                    tint = if (isOnline) Color(0xFF10B981) else Color(0xFFFFB300),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (isOnline) "SYNC" else "OFFLINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOnline) Color(0xFF10B981) else Color(0xFFFFB300)
                )
            }
        }
    }
}

@Composable
fun StatPill(
    icon: ImageVector,
    value: String,
    tint: Color,
    contentDescription: String
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
