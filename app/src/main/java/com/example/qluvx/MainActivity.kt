package com.example.qluvx

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.qluvx.auth.GoogleAuthHelper
import com.example.qluvx.data.QoraRepository
import com.example.qluvx.model.ChatThread
import com.example.qluvx.model.UiState
import com.example.qluvx.model.VoiceRoom
import com.example.qluvx.ui.QoraViewModel
import com.example.qluvx.ui.auth.OnboardingScreen
import com.example.qluvx.ui.components.EmptyStateCard
import com.example.qluvx.ui.components.GiftBoxSheet
import com.example.qluvx.ui.components.GiftBurstOverlay
import com.example.qluvx.ui.components.MemberAvatar
import com.example.qluvx.ui.components.qoraAmbientBackdrop
import com.example.qluvx.ui.games.GamesScreen
import com.example.qluvx.ui.guest.GuestAppShell
import com.example.qluvx.ui.live.LiveAndPostsScreen
import com.example.qluvx.ui.messages.MessagesScreen
import com.example.qluvx.ui.nearby.NearbyScreen
import com.example.qluvx.ui.profile.ProfileSettingsScreen
import com.example.qluvx.ui.theme.QoraColors
import com.example.qluvx.ui.theme.QoraTheme
import com.example.qluvx.ui.voice.VoiceRoomsScreen
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

private enum class QoraTab(val label: String, val icon: ImageVector, val tag: String) {
    NEARBY("Nearby", Icons.Rounded.Explore, "tab_nearby"),
    VOICE("Voice", Icons.Rounded.GraphicEq, "tab_voice"),
    LIVE("Go Live", Icons.Rounded.LiveTv, "tab_live"),
    MESSAGES("Messages", Icons.Rounded.ChatBubble, "tab_messages")
}

private data class GiftTarget(
    val recipientUid: String,
    val recipientName: String,
    val context: String,
    val targetId: String? = null
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QoraTheme {
                QoraRoot()
            }
        }
    }
}

@Composable
private fun QoraRoot() {
    val auth = remember { FirebaseAuth.getInstance() }
    var currentUid by remember { mutableStateOf(auth.currentUser?.uid) }
    var currentDisplayName by remember { mutableStateOf(auth.currentUser?.displayName.orEmpty()) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUid = firebaseAuth.currentUser?.uid
            currentDisplayName = firebaseAuth.currentUser?.displayName.orEmpty()
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val uid = currentUid
    if (uid.isNullOrBlank()) {
        GuestAppShell(
            onAuthSuccess = {
                currentUid = auth.currentUser?.uid
                currentDisplayName = auth.currentUser?.displayName.orEmpty()
            }
        )
        return
    }

    val context = LocalContext.current
    val appContext = context.applicationContext
    key(uid) {
        val qoraViewModel: QoraViewModel = viewModel(
            key = uid,
            factory = viewModelFactory {
                initializer { QoraViewModel(uid, QoraRepository(appContext)) }
            }
        )
        QoraAuthenticatedHost(
            viewModel = qoraViewModel,
            initialName = currentDisplayName
        )
    }
}

@Composable
private fun QoraAuthenticatedHost(
    viewModel: QoraViewModel,
    initialName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val accountState by viewModel.myAccountState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val giftBurst by viewModel.lastGiftBurst.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    // Track online presence only when signed in with an existing profile
    val hasProfile = (profileState as? UiState.Success)?.data != null
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, hasProfile) {
        val observer = LifecycleEventObserver { _, event ->
            if (!hasProfile) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> scope.launch { viewModel.repository.setOnlinePresence(true) }
                Lifecycle.Event.ON_STOP -> scope.launch { viewModel.repository.setOnlinePresence(false) }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var selectedTab by remember { mutableStateOf(QoraTab.NEARBY) }
    var activeVoiceRoom by remember { mutableStateOf<VoiceRoom?>(null) }
    var activeChat by remember { mutableStateOf<ChatThread?>(null) }
    var showGames by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }
    var giftTarget by remember { mutableStateOf<GiftTarget?>(null) }

    val handleSignOut: () -> Unit = {
        GoogleAuthHelper.signOut(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = {
                if (hasProfile) {
                    viewModel.repository.setOnlinePresence(false)
                }
            },
            onComplete = {
                activeVoiceRoom = null
                activeChat = null
                showGames = false
                showProfile = false
                giftTarget = null
            }
        )
    }

    val coinsBalance = (accountState as? UiState.Success)?.data?.coins ?: 0L
    val myProfile = (profileState as? UiState.Success)?.data

    val hideChrome = showGames || showProfile ||
        (selectedTab == QoraTab.VOICE && activeVoiceRoom != null) ||
        (selectedTab == QoraTab.MESSAGES && activeChat != null)

    Box(modifier = Modifier.fillMaxSize()) {
        when (val state = profileState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize().qoraAmbientBackdrop(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = QoraColors.Coral)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize().qoraAmbientBackdrop().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Explore,
                        title = "Couldn't open your profile",
                        message = state.message,
                        actionLabel = "Sign Out",
                        onAction = handleSignOut
                    )
                }
            }
            is UiState.Success -> {
                if (state.data == null) {
                    OnboardingScreen(
                        initialName = initialName,
                        onCreateProfile = { name, age, pronouns, orientation, city, bio, photoBase64, lat, lon, geohash, onDone ->
                            viewModel.createProfile(
                                displayName = name,
                                age = age,
                                pronouns = pronouns,
                                orientation = orientation,
                                city = city,
                                bio = bio,
                                photoBase64 = photoBase64,
                                lat = lat,
                                lon = lon,
                                geohash = geohash,
                                onDone = onDone
                            )
                        }
                    )
                } else {
                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier.navigationBarsPadding().padding(bottom = if (hideChrome) 12.dp else 88.dp)
                            ) { data ->
                                Snackbar(
                                    containerColor = QoraColors.SurfaceElevated,
                                    contentColor = QoraColors.TextPrimary,
                                    shape = RoundedCornerShape(16.dp)
                                ) { Text(data.visuals.message) }
                            }
                        }
                    ) { _ ->
                        Box(modifier = Modifier.fillMaxSize().qoraAmbientBackdrop()) {
                            when {
                                showGames -> GamesScreen(viewModel = viewModel, onBack = { showGames = false })
                                showProfile -> ProfileSettingsScreen(
                                    viewModel = viewModel,
                                    onBack = { showProfile = false },
                                    onSignOut = handleSignOut
                                )
                                else -> {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        if (!hideChrome) {
                                            QoraTopBar(
                                                coinsBalance = coinsBalance,
                                                profilePhotoBase64 = myProfile?.photoBase64.orEmpty(),
                                                profileName = myProfile?.displayName.orEmpty(),
                                                onOpenCoinsGift = {
                                                    giftTarget = GiftTarget(
                                                        recipientUid = viewModel.uid,
                                                        recipientName = "Qora Community",
                                                        context = "wallet"
                                                    )
                                                },
                                                onOpenGames = { showGames = true },
                                                onOpenProfile = { showProfile = true }
                                            )
                                        }
                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                            when (selectedTab) {
                                                QoraTab.NEARBY -> NearbyScreen(
                                                    viewModel = viewModel,
                                                    onMessageUser = { peer ->
                                                        viewModel.openChat(peer) { thread ->
                                                            activeChat = thread
                                                            selectedTab = QoraTab.MESSAGES
                                                        }
                                                    },
                                                    onOpenGiftFor = { peer ->
                                                        giftTarget = GiftTarget(
                                                            recipientUid = peer.uid,
                                                            recipientName = peer.displayName,
                                                            context = "profile",
                                                            targetId = peer.uid
                                                        )
                                                    }
                                                )
                                                QoraTab.VOICE -> VoiceRoomsScreen(
                                                    viewModel = viewModel,
                                                    activeRoom = activeVoiceRoom,
                                                    onSelectRoom = { activeVoiceRoom = it },
                                                    onOpenGiftForRoom = { room ->
                                                        giftTarget = GiftTarget(
                                                            recipientUid = room.hostUid,
                                                            recipientName = room.hostName,
                                                            context = "voice_room",
                                                            targetId = room.id
                                                        )
                                                    }
                                                )
                                                QoraTab.LIVE -> LiveAndPostsScreen(
                                                    viewModel = viewModel,
                                                    onOpenGiftForStream = { stream ->
                                                        giftTarget = GiftTarget(
                                                            recipientUid = stream.hostUid,
                                                            recipientName = stream.hostName,
                                                            context = "live_stream",
                                                            targetId = stream.id
                                                        )
                                                    },
                                                    onOpenGiftForPost = { post ->
                                                        giftTarget = GiftTarget(
                                                            recipientUid = post.authorUid,
                                                            recipientName = post.authorName,
                                                            context = "post",
                                                            targetId = post.id
                                                        )
                                                    }
                                                )
                                                QoraTab.MESSAGES -> MessagesScreen(
                                                    viewModel = viewModel,
                                                    activeChat = activeChat,
                                                    onSelectChat = { activeChat = it },
                                                    onOpenGiftForPeer = { peerUid, peerName ->
                                                        giftTarget = GiftTarget(
                                                            recipientUid = peerUid,
                                                            recipientName = peerName,
                                                            context = "chat",
                                                            targetId = activeChat?.id
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // Floating 4-tab bottom dock
                                    AnimatedVisibility(
                                        visible = !hideChrome,
                                        enter = fadeIn(),
                                        exit = fadeOut(),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .navigationBarsPadding()
                                            .padding(horizontal = 16.dp, vertical = 14.dp)
                                    ) {
                                        FloatingNavDock(
                                            selectedTab = selectedTab,
                                            onSelectTab = { selectedTab = it }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        giftTarget?.let { target ->
            GiftBoxSheet(
                recipientLabel = target.recipientName,
                coinsBalance = coinsBalance,
                onDismiss = { giftTarget = null },
                onClaimDaily = { viewModel.claimDailyCheckIn() },
                onSendGift = { gift ->
                    giftTarget = null
                    viewModel.sendGift(
                        gift = gift,
                        recipientUid = target.recipientUid,
                        recipientName = target.recipientName,
                        context = target.context,
                        targetId = target.targetId,
                        onSuccess = {
                            val chat = activeChat
                            val me = myProfile
                            if (target.context == "chat" && chat != null && me != null) {
                                scope.launch {
                                    viewModel.repository.sendChatMessage(
                                        chat = chat,
                                        senderName = me.displayName,
                                        text = "Sent ${gift.emoji} ${gift.name} (${gift.coinCost} coins)",
                                        type = "gift"
                                    )
                                }
                            }
                        }
                    )
                }
            )
        }

        GiftBurstOverlay(gift = giftBurst, onDone = { viewModel.clearGiftBurst() })
    }
}

@Composable
private fun QoraTopBar(
    coinsBalance: Long,
    profilePhotoBase64: String,
    profileName: String,
    onOpenCoinsGift: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenProfile: () -> Unit
) {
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
            Text(
                text = "Qora",
                style = MaterialTheme.typography.headlineSmall,
                color = QoraColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = QoraColors.Amber.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, QoraColors.Amber.copy(alpha = 0.5f)),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onOpenCoinsGift)
                    .testTag("top_coins_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = QoraColors.Amber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("$coinsBalance", style = MaterialTheme.typography.labelLarge, color = QoraColors.Amber)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = "Gift Box", tint = QoraColors.Amber, modifier = Modifier.size(15.dp))
                }
            }
            IconButton(onClick = onOpenGames, modifier = Modifier.testTag("top_games_button")) {
                Icon(Icons.Rounded.Casino, contentDescription = "Games Hub", tint = QoraColors.Teal)
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenProfile)
                    .testTag("top_profile_button"),
                contentAlignment = Alignment.Center
            ) {
                MemberAvatar(
                    photoBase64 = profilePhotoBase64,
                    name = profileName.ifBlank { "Me" },
                    size = 34.dp,
                    ringGradient = QoraColors.PrimaryGradient
                )
            }
        }
    }
}

@Composable
private fun FloatingNavDock(
    selectedTab: QoraTab,
    onSelectTab: (QoraTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xE6141422),
        border = BorderStroke(1.dp, QoraColors.BorderBright),
        shadowElevation = 12.dp,
        modifier = Modifier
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
            QoraTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (selected) QoraColors.Coral.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable { onSelectTab(tab) }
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
