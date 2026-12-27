package com.example.qluvx.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qluvx.model.GiftItem
import com.example.qluvx.ui.theme.QoraColors
import com.example.qluvx.util.ImageBase64Util
import kotlinx.coroutines.delay

fun Modifier.qoraAmbientBackdrop(): Modifier = this.drawBehind {
    drawRect(color = QoraColors.BgOled)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(QoraColors.Coral.copy(alpha = 0.16f), Color.Transparent),
            center = Offset(size.width * 0.15f, size.height * 0.06f),
            radius = size.width * 0.9f
        )
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(QoraColors.Violet.copy(alpha = 0.15f), Color.Transparent),
            center = Offset(size.width * 0.92f, size.height * 0.22f),
            radius = size.width * 0.85f
        )
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(QoraColors.Teal.copy(alpha = 0.09f), Color.Transparent),
            center = Offset(size.width * 0.5f, size.height * 0.95f),
            radius = size.width * 0.8f
        )
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    borderColor: Color = QoraColors.Border,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = QoraColors.SurfaceGlass,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val brush = if (enabled) QoraColors.PrimaryGradient else Brush.horizontalGradient(
        listOf(QoraColors.Border, QoraColors.Border)
    )
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) Color.White else QoraColors.TextMuted
            )
        }
    }
}

@Composable
fun MemberAvatar(
    photoBase64: String,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
    showOnline: Boolean = false,
    online: Boolean = false,
    ringGradient: Brush? = null
) {
    val bitmap = remember(photoBase64) { ImageBase64Util.decode(photoBase64) }
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Q"
    val fallbackBrush = remember(name) {
        val hue = (name.hashCode() and 0x7FFFFFFF) % 3
        when (hue) {
            0 -> Brush.linearGradient(listOf(QoraColors.Coral, QoraColors.Violet))
            1 -> Brush.linearGradient(listOf(QoraColors.Violet, QoraColors.Teal))
            else -> Brush.linearGradient(listOf(QoraColors.Teal, QoraColors.Coral))
        }
    }

    Box(modifier = modifier.size(size)) {
        val innerModifier = Modifier
            .fillMaxSize()
            .then(
                if (ringGradient != null) Modifier
                    .border(2.5.dp, ringGradient, CircleShape)
                    .padding(3.dp)
                else Modifier
            )
            .clip(CircleShape)
            .background(fallbackBrush)

        Box(modifier = innerModifier, contentAlignment = Alignment.Center) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = initial,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.38f).sp
                )
            }
        }
        if (showOnline && online) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size.value * 0.27f).coerceIn(10f, 16f).dp)
                    .clip(CircleShape)
                    .background(QoraColors.OnlineGreen)
                    .border(2.dp, QoraColors.BgOled, CircleShape)
            )
        }
    }
}

@Composable
fun qoraFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = QoraColors.Coral,
    unfocusedBorderColor = QoraColors.Border,
    focusedTextColor = QoraColors.TextPrimary,
    unfocusedTextColor = QoraColors.TextPrimary,
    focusedLabelColor = QoraColors.Coral,
    unfocusedLabelColor = QoraColors.TextSecondary,
    cursorColor = QoraColors.Coral,
    focusedContainerColor = Color(0xFF141422),
    unfocusedContainerColor = Color(0xFF11111C)
)

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(QoraColors.PrimaryGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = QoraColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = QoraColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                GradientButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

@Composable
fun ReportDialog(
    targetName: String,
    onDismiss: () -> Unit,
    onSubmitReport: (String) -> Unit,
    onBlock: (() -> Unit)? = null
) {
    var reason by remember { mutableStateOf("") }
    val quickReasons = listOf("Harassment", "Spam or scam", "Underage concern", "Inappropriate content")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = QoraColors.SurfaceElevated,
        title = {
            Text("Safety · $targetName", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Select a reason to report or block this account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = QoraColors.TextSecondary
                )
                quickReasons.forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (reason == preset) QoraColors.Coral.copy(alpha = 0.22f) else QoraColors.Surface,
                        border = BorderStroke(1.dp, if (reason == preset) QoraColors.Coral else QoraColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { reason = preset }
                    ) {
                        Text(
                            text = preset,
                            color = QoraColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(200) },
                    label = { Text("Details (required)") },
                    colors = qoraFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (onBlock != null) {
                    TextButton(onClick = { onBlock(); onDismiss() }) {
                        Icon(Icons.Rounded.Block, contentDescription = null, tint = QoraColors.Danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Block $targetName", color = QoraColors.Danger)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (reason.trim().length >= 3) {
                        onSubmitReport(reason.trim())
                        onDismiss()
                    }
                },
                enabled = reason.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = QoraColors.Coral)
            ) {
                Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = QoraColors.TextSecondary)
            }
        }
    )
}

@Composable
fun GiftBurstOverlay(gift: GiftItem?, onDone: () -> Unit) {
    LaunchedEffect(gift) {
        if (gift != null) {
            delay(1800)
            onDone()
        }
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = gift != null,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = scaleOut() + fadeOut()
        ) {
            if (gift != null) {
                GlassCard(
                    cornerRadius = 28.dp,
                    borderColor = QoraColors.Amber.copy(alpha = 0.7f),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 22.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = gift.emoji, fontSize = 58.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = gift.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = QoraColors.Amber
                        )
                        Text(
                            text = "${gift.coinCost} coins",
                            style = MaterialTheme.typography.bodySmall,
                            color = QoraColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}
