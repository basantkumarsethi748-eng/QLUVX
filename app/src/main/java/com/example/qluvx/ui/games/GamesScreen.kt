package com.example.qluvx.ui.games

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qluvx.model.UiState
import com.example.qluvx.ui.QoraViewModel
import com.example.qluvx.ui.components.GlassCard
import com.example.qluvx.ui.components.GradientButton
import com.example.qluvx.ui.components.qoraAmbientBackdrop
import com.example.qluvx.ui.theme.QoraColors
import kotlinx.coroutines.launch
import kotlin.random.Random

private val wheelSlices = listOf(
    "Share your anthem" to 15L,
    "Compliment someone" to 20L,
    "Drop 3 emojis" to 10L,
    "Funniest date story" to 25L,
    "Weekend dream plan" to 15L,
    "Bonus Jackpot!" to 35L
)

private val wheelColors = listOf(
    QoraColors.Coral,
    QoraColors.Violet,
    QoraColors.Teal,
    QoraColors.Amber,
    Color(0xFFEC4899),
    Color(0xFF6366F1)
)

private val truthOrDareDeck = listOf(
    "TRUTH" to "What's a green flag that instantly wins you over?",
    "DARE" to "Send a warm hello to a new friend in Voice Rooms.",
    "TRUTH" to "Which fictional queer icon do you relate to most?",
    "DARE" to "Share the song you've had on repeat all week in Live Posts.",
    "TRUTH" to "What's your ideal first hangout spot?"
)

private data class TriviaItem(val question: String, val options: List<String>, val correctIndex: Int)

private val triviaItems = listOf(
    TriviaItem("Which year saw the Stonewall uprising in New York?", listOf("1965", "1969", "1974"), 1),
    TriviaItem("What does the teal/turquoise stripe traditionally symbolize in modern queer design?", listOf("Magic & art", "Serenity", "Nature"), 0),
    TriviaItem("Which month is celebrated globally as Pride Month?", listOf("May", "June", "August"), 1),
    TriviaItem("Who designed the original 1978 rainbow Pride flag?", listOf("Gilbert Baker", "Harvey Milk", "Marsha P. Johnson"), 0)
)

@Composable
fun GamesScreen(
    viewModel: QoraViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val accountState by viewModel.myAccountState.collectAsStateWithLifecycle()
    val account = (accountState as? UiState.Success)?.data
    val coins = account?.coins ?: 0L
    val gamesPlayed = account?.gamesPlayed ?: 0L

    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    var spinResult by remember { mutableStateOf("Tap Spin to break the ice & earn coins!") }

    var deckIndex by remember { mutableIntStateOf(0) }
    var triviaIndex by remember { mutableIntStateOf(0) }
    var triviaFeedback by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .qoraAmbientBackdrop()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("games_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = QoraColors.TextPrimary)
                }
                Column {
                    Text("Games Hub", style = MaterialTheme.typography.headlineSmall, color = QoraColors.TextPrimary)
                    Text("$gamesPlayed played · Earn coins for gifts", style = MaterialTheme.typography.bodySmall, color = QoraColors.TextSecondary)
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = QoraColors.Amber.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, QoraColors.Amber.copy(alpha = 0.55f)),
                modifier = Modifier.padding(end = 12.dp)
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = QoraColors.Amber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("$coins", style = MaterialTheme.typography.labelLarge, color = QoraColors.Amber)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Daily Check-in Card
            GlassCard(borderColor = QoraColors.Teal.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = QoraColors.Teal, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Daily Coin Check-In", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Claim +50 coins once a day to send gifts.", style = MaterialTheme.typography.bodySmall, color = QoraColors.TextSecondary)
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { viewModel.claimDailyCheckIn() },
                        colors = ButtonDefaults.buttonColors(containerColor = QoraColors.Teal, contentColor = Color.Black),
                        modifier = Modifier.height(48.dp).testTag("daily_checkin_button")
                    ) {
                        Text("+50", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Spin the Wheel
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Casino, contentDescription = null, tint = QoraColors.Coral, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Spin the Wheel", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                }
                Spacer(Modifier.height(14.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(196.dp)) {
                        val diameter = size.minDimension
                        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                        val sweep = 360f / wheelSlices.size
                        rotate(rotation.value) {
                            wheelSlices.indices.forEach { i ->
                                drawArc(
                                    color = wheelColors[i % wheelColors.size],
                                    startAngle = i * sweep,
                                    sweepAngle = sweep,
                                    useCenter = true,
                                    topLeft = topLeft,
                                    size = Size(diameter, diameter)
                                )
                            }
                        }
                        // Center hub
                        drawCircle(color = QoraColors.BgOled, radius = diameter * 0.14f)
                        drawCircle(color = Color.White, radius = diameter * 0.08f)
                        // Top pointer triangle
                        val pointer = Path().apply {
                            moveTo(size.width / 2f, topLeft.y + 12f)
                            lineTo(size.width / 2f - 14f, topLeft.y - 10f)
                            lineTo(size.width / 2f + 14f, topLeft.y - 10f)
                            close()
                        }
                        drawPath(pointer, color = Color.White)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    spinResult,
                    style = MaterialTheme.typography.bodyMedium,
                    color = QoraColors.Amber,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                GradientButton(
                    text = if (spinning) "Spinning..." else "Spin & Win",
                    enabled = !spinning,
                    onClick = {
                        spinning = true
                        scope.launch {
                            val idx = Random.nextInt(wheelSlices.size)
                            val target = rotation.value + 1440f + idx * (360f / wheelSlices.size)
                            rotation.animateTo(target, tween(1800, easing = FastOutSlowInEasing))
                            val (prompt, reward) = wheelSlices[idx]
                            spinResult = "$prompt (+$reward coins)"
                            viewModel.recordGameReward(reward, "Wheel: $prompt")
                            spinning = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("spin_wheel_button")
                )
            }

            // Truth or Dare Deck
            val (cardType, cardPrompt) = truthOrDareDeck[deckIndex % truthOrDareDeck.size]
            GlassCard(borderColor = QoraColors.Violet.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Style, contentDescription = null, tint = QoraColors.Violet, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Truth or Dare Deck", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                }
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = QoraColors.Violet.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, QoraColors.Violet.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(cardType, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QoraColors.Amber)
                        Spacer(Modifier.height(6.dp))
                        Text(cardPrompt, style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary, textAlign = TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        deckIndex++
                        viewModel.recordGameReward(10L, "Truth or Dare card drawn")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = QoraColors.Violet),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Next Card (+10 coins)")
                }
            }

            // Pride Trivia Quiz
            val item = triviaItems[triviaIndex % triviaItems.size]
            GlassCard(borderColor = QoraColors.Coral.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Quiz, contentDescription = null, tint = QoraColors.Coral, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pride Trivia", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                }
                Spacer(Modifier.height(10.dp))
                Text(item.question, style = MaterialTheme.typography.bodyMedium, color = QoraColors.TextPrimary)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item.options.forEachIndexed { idx, option ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = QoraColors.Surface,
                            border = BorderStroke(1.dp, QoraColors.Border),
                            onClick = {
                                if (idx == item.correctIndex) {
                                    triviaFeedback = "Correct! +20 coins"
                                    viewModel.recordGameReward(20L, "Pride Trivia correct")
                                } else {
                                    triviaFeedback = "Good try! Next question loaded."
                                    viewModel.recordGameReward(5L, "Trivia participation")
                                }
                                triviaIndex++
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(option, color = QoraColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                triviaFeedback?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = QoraColors.Teal)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
