package com.example.qluvx.ui.guest

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.qluvx.R
import com.example.qluvx.auth.GoogleAuthHelper
import com.example.qluvx.ui.components.GlassCard
import com.example.qluvx.ui.components.GradientButton
import com.example.qluvx.ui.components.qoraAmbientBackdrop
import com.example.qluvx.ui.theme.QoraColors
import kotlinx.coroutines.launch
import kotlin.random.Random

private enum class GuestTab(val label: String, val icon: ImageVector, val tag: String) {
    NEARBY("Nearby", Icons.Rounded.Explore, "guest_tab_nearby"),
    VOICE("Voice", Icons.Rounded.GraphicEq, "guest_tab_voice"),
    LIVE("Go Live", Icons.Rounded.LiveTv, "guest_tab_live"),
    MESSAGES("Messages", Icons.Rounded.ChatBubble, "guest_tab_messages")
}

private val guestWheelSlices = listOf(
    "Share your anthem" to 15L,
    "Compliment someone" to 20L,
    "Drop 3 emojis" to 10L,
    "Funniest date story" to 25L,
    "Weekend dream plan" to 15L,
    "Bonus Jackpot!" to 35L
)

private val guestWheelColors = listOf(
    QoraColors.Coral,
    QoraColors.Violet,
    QoraColors.Teal,
    QoraColors.Amber,
    Color(0xFFEC4899),
    Color(0xFF6366F1)
)

private val guestTruthOrDare = listOf(
    "TRUTH" to "What's a green flag that instantly wins you over?",
    "DARE" to "Send a warm hello to a new friend when you join a Voice Room.",
    "TRUTH" to "Which fictional queer icon do you relate to most?",
    "DARE" to "Pick the song you've had on repeat all week.",
    "TRUTH" to "What's your ideal first hangout spot?"
)

private data class GuestTrivia(val question: String, val options: List<String>, val correctIndex: Int)

private val guestTrivia = listOf(
    GuestTrivia("Which year saw the Stonewall uprising in New York?", listOf("1965", "1969", "1974"), 1),
    GuestTrivia("What does the teal stripe traditionally symbolize in modern queer design?", listOf("Magic & art", "Serenity", "Nature"), 0),
    GuestTrivia("Which month is celebrated globally as Pride Month?", listOf("May", "June", "August"), 1),
    GuestTrivia("Who designed the original 1978 rainbow Pride flag?", listOf("Gilbert Baker", "Harvey Milk", "Marsha P. Johnson"), 0)
)

@Composable
fun GuestAppShell(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableStateOf(GuestTab.NEARBY) }
    var showGames by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var ageConfirmed by remember { mutableStateOf(false) }
    var sessionPoints by remember { mutableLongStateOf(0L) }

    // Attempt silent auto sign-in for returning Google users
    LaunchedEffect(Unit) {
        GoogleAuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { }
        )
    }

    val startGoogleSignIn: () -> Unit = {
        if (!ageConfirmed) {
            scope.launch {
                snackbarHostState.showSnackbar("Please confirm you are 18+ first to connect your account.")
            }
        } else if (!isSigningIn) {
            isSigningIn = true
            GoogleAuthHelper.signInWithGoogle(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                    isSigningIn = false
                    onAuthSuccess()
                },
                onAuthCancelled = { isSigningIn = false },
                onAuthError = { msg ->
                    isSigningIn = false
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            )
        }
    }

    if (showGames) {
        GuestGamesScreen(
            sessionPoints = sessionPoints,
            onAddPoints = { pts, label ->
                sessionPoints += pts
                scope.launch { snackbarHostState.showSnackbar("$label (+$pts local pts)") }
            },
            onBack = { showGames = false },
            onSignIn = {
                showGames = false
                if (!ageConfirmed) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Confirm 18+ and tap Connect with Google to save coins.")
                    }
                } else {
                    startGoogleSignIn()
                }
            },
            snackbarHostState = snackbarHostState
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize().qoraAmbientBackdrop()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar — opens straight into Qora with zero blocking login wall
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.qora_logo_mark),
                        contentDescription = "Qora logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Qora",
                            style = MaterialTheme.typography.headlineSmall,
                            color = QoraColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = QoraColors.Teal.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, QoraColors.Teal.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showGames = true }
                            .testTag("guest_open_games_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Casino, contentDescription = null, tint = QoraColors.Teal, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play", style = MaterialTheme.typography.labelLarge, color = QoraColors.Teal)
                        }
                    }
                    IconButton(
                        onClick = startGoogleSignIn,
                        modifier = Modifier.testTag("guest_profile_signin_button")
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = "Sign in", tint = QoraColors.TextPrimary)
                    }
                }
            }

            // Tab Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val (tabIcon, tabTitle, tabDescription) = when (selectedTab) {
                    GuestTab.NEARBY -> Triple(
                        Icons.Rounded.Explore,
                        "Nearby Discovery",
                        "Explore real LGBTQ+ members nearby with approximate Geohash distance in km, filters, and quick greetings."
                    )
                    GuestTab.VOICE -> Triple(
                        Icons.Rounded.GraphicEq,
                        "8-Seat Voice Rooms",
                        "Host or join synced 8-seat audio hangouts with mic controls, themes, live room chat, and virtual gifts."
                    )
                    GuestTab.LIVE -> Triple(
                        Icons.Rounded.LiveTv,
                        "Go Live & Live Posts",
                        "Start real-time live chat sessions with heart reactions, or share photos and updates in the community feed."
                    )
                    GuestTab.MESSAGES -> Triple(
                        Icons.Rounded.ChatBubble,
                        "Private Messages",
                        "Send 1-on-1 texts, emojis, photos, and gifts securely with built-in report and block protections."
                    )
                }

                // Hero preview card for the current tab
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = QoraColors.BorderBright,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(QoraColors.PrimaryGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(tabIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(tabTitle, style = MaterialTheme.typography.headlineSmall, color = QoraColors.TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(tabDescription, style = MaterialTheme.typography.bodyMedium, color = QoraColors.TextSecondary)
                    Spacer(Modifier.height(16.dp))

                    // 18+ confirmation toggle for live cloud access
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = QoraColors.Surface,
                        border = BorderStroke(1.dp, if (ageConfirmed) QoraColors.Teal else QoraColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { ageConfirmed = !ageConfirmed }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = ageConfirmed,
                                onCheckedChange = { ageConfirmed = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = QoraColors.Teal,
                                    uncheckedColor = QoraColors.TextSecondary
                                )
                            )
                            Text(
                                "I confirm I am 18+ to connect live profiles, rooms & messages.",
                                style = MaterialTheme.typography.bodySmall,
                                color = QoraColors.TextPrimary,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    if (isSigningIn) {
                        Box(modifier = Modifier.fillMaxWidth().height(50.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = QoraColors.Coral, modifier = Modifier.size(26.dp))
                        }
                    } else {
                        GradientButton(
                            text = "Connect with Google",
                            onClick = startGoogleSignIn,
                            modifier = Modifier.fillMaxWidth().testTag("guest_connect_google_button")
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = QoraColors.TextMuted, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Live Firebase features require a Google account to protect your chats, coins & blocks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = QoraColors.TextMuted
                        )
                    }
                }

                // Instant Play Card (Works immediately with no sign-in)
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = QoraColors.Teal.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Play Games Now", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "No sign-in needed · Spin the Wheel, Truth or Dare & Pride Trivia.",
                                style = MaterialTheme.typography.bodySmall,
                                color = QoraColors.TextSecondary
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = { showGames = true },
                            colors = ButtonDefaults.buttonColors(containerColor = QoraColors.Teal, contentColor = Color.Black),
                            modifier = Modifier.height(48.dp).testTag("guest_play_games_card_button")
                        ) {
                            Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open")
                        }
                    }
                }

                Spacer(Modifier.height(104.dp))
            }
        }

        // Snackbar Host
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 92.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                containerColor = QoraColors.SurfaceElevated,
                contentColor = QoraColors.TextPrimary,
                shape = RoundedCornerShape(16.dp)
            ) { Text(data.visuals.message) }
        }

        // Floating 4-tab bottom dock
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xE6141422),
            border = BorderStroke(1.dp, QoraColors.BorderBright),
            shadowElevation = 12.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GuestTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) QoraColors.Coral.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable { selectedTab = tab }
                            .testTag(tab.tag)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) QoraColors.Coral else QoraColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) QoraColors.TextPrimary else QoraColors.TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestGamesScreen(
    sessionPoints: Long,
    onAddPoints: (Long, String) -> Unit,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    snackbarHostState: SnackbarHostState
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    var spinResult by remember { mutableStateOf("Tap Spin to play right away!") }
    var deckIndex by remember { mutableIntStateOf(0) }
    var triviaIndex by remember { mutableIntStateOf(0) }
    var triviaFeedback by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize().qoraAmbientBackdrop()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("guest_games_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = QoraColors.TextPrimary)
                    }
                    Column {
                        Text("Games Hub", style = MaterialTheme.typography.headlineSmall, color = QoraColors.TextPrimary)
                        Text("Guest mode · Sign in to save coins", style = MaterialTheme.typography.bodySmall, color = QoraColors.TextSecondary)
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
                        Text("$sessionPoints", style = MaterialTheme.typography.labelLarge, color = QoraColors.Amber)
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
                            val sweep = 360f / guestWheelSlices.size
                            rotate(rotation.value) {
                                guestWheelSlices.indices.forEach { i ->
                                    drawArc(
                                        color = guestWheelColors[i % guestWheelColors.size],
                                        startAngle = i * sweep,
                                        sweepAngle = sweep,
                                        useCenter = true,
                                        topLeft = topLeft,
                                        size = Size(diameter, diameter)
                                    )
                                }
                            }
                            drawCircle(color = QoraColors.BgOled, radius = diameter * 0.14f)
                            drawCircle(color = Color.White, radius = diameter * 0.08f)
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
                    Text(spinResult, style = MaterialTheme.typography.bodyMedium, color = QoraColors.Amber, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    GradientButton(
                        text = if (spinning) "Spinning..." else "Spin & Play",
                        enabled = !spinning,
                        onClick = {
                            spinning = true
                            scope.launch {
                                val idx = Random.nextInt(guestWheelSlices.size)
                                val target = rotation.value + 1440f + idx * (360f / guestWheelSlices.size)
                                rotation.animateTo(target, tween(1800, easing = FastOutSlowInEasing))
                                val (prompt, reward) = guestWheelSlices[idx]
                                spinResult = "$prompt (+$reward pts)"
                                onAddPoints(reward, prompt)
                                spinning = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("guest_spin_button")
                    )
                }

                // Truth or Dare Deck
                val (cardType, cardPrompt) = guestTruthOrDare[deckIndex % guestTruthOrDare.size]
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
                        Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(cardType, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QoraColors.Amber)
                            Spacer(Modifier.height(6.dp))
                            Text(cardPrompt, style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary, textAlign = TextAlign.Center)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            deckIndex++
                            onAddPoints(10L, "Truth or Dare card")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = QoraColors.Violet),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Next Card")
                    }
                }

                // Pride Trivia
                val item = guestTrivia[triviaIndex % guestTrivia.size]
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
                                        triviaFeedback = "Correct! +20 pts"
                                        onAddPoints(20L, "Pride Trivia correct")
                                    } else {
                                        triviaFeedback = "Good try! Next question loaded."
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

                // Optional save prompt
                GradientButton(
                    text = "Sign in to save coins & join rooms",
                    onClick = onSignIn,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(18.dp))
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp)
        ) { data ->
            Snackbar(
                containerColor = QoraColors.SurfaceElevated,
                contentColor = QoraColors.TextPrimary,
                shape = RoundedCornerShape(16.dp)
            ) { Text(data.visuals.message) }
        }
    }
}
