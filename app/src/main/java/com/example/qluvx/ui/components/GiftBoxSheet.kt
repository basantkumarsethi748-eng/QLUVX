package com.example.qluvx.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qluvx.model.GiftCatalog
import com.example.qluvx.model.GiftItem
import com.example.qluvx.ui.theme.QoraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GiftBoxSheet(
    recipientLabel: String,
    coinsBalance: Long,
    onDismiss: () -> Unit,
    onClaimDaily: () -> Unit,
    onSendGift: (GiftItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = QoraColors.SurfaceElevated,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = QoraColors.Amber, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Gift Box", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                        Text("To: $recipientLabel", style = MaterialTheme.typography.bodySmall, color = QoraColors.TextSecondary)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = QoraColors.Amber.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, QoraColors.Amber.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = QoraColors.Amber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("$coinsBalance", style = MaterialTheme.typography.labelLarge, color = QoraColors.Amber)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(GiftCatalog.items, key = { it.id }) { gift ->
                    val affordable = coinsBalance >= gift.coinCost
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = QoraColors.Surface,
                        border = BorderStroke(1.dp, if (affordable) QoraColors.Border else QoraColors.Border.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSendGift(gift) }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(gift.emoji, fontSize = 30.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                gift.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (affordable) QoraColors.TextPrimary else QoraColors.TextMuted,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${gift.coinCost} coins",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (affordable) QoraColors.Amber else QoraColors.TextMuted
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(QoraColors.Teal.copy(alpha = 0.16f))
                    .clickable(onClick = onClaimDaily),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Claim Daily Bonus (+50 coins)",
                    style = MaterialTheme.typography.labelLarge,
                    color = QoraColors.Teal
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
