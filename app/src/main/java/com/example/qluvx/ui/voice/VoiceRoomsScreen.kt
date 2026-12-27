package com.example.qluvx.ui.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qluvx.model.RoomMessage
import com.example.qluvx.model.UiState
import com.example.qluvx.model.VoiceRoom
import com.example.qluvx.model.VoiceSeat
import com.example.qluvx.ui.QoraViewModel
import com.example.qluvx.ui.components.EmptyStateCard
import com.example.qluvx.ui.components.GlassCard
import com.example.qluvx.ui.components.MemberAvatar
import com.example.qluvx.ui.components.ReportDialog
import com.example.qluvx.ui.components.qoraFieldColors
import com.example.qluvx.ui.theme.QoraColors
import kotlinx.coroutines.launch

private val roomCategories = listOf("All", "Hangout", "Music", "Dating", "Support", "Late Night")
private val roomThemes = listOf(
    "aurora" to "Aurora",
    "sunset" to "Sunset",
    "ocean" to "Ocean",
    "midnight" to "Midnight"
)

private fun stageBrushFor(theme: String): Brush = when (theme) {
    "sunset" -> QoraColors.SunsetStage
    "ocean" -> QoraColors.OceanStage
    "midnight" -> QoraColors.MidnightStage
    else -> QoraColors.AuroraStage
}

@Composable
fun VoiceRoomsScreen(
    viewModel: QoraViewModel,
    activeRoom: VoiceRoom?,
    onSelectRoom: (VoiceRoom?) -> Unit,
    onOpenGiftForRoom: (VoiceRoom) -> Unit
) {
    if (activeRoom != null) {
        ActiveVoiceRoomScreen(
            viewModel = viewModel,
            room = activeRoom,
            onBack = { onSelectRoom(null) },
            onOpenGift = { onOpenGiftForRoom(activeRoom) }
        )
        return
    }

    val roomsState by viewModel.voiceRoomsState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var selectedCategory by remember { mutableStateOf("All") }
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(roomCategories) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = QoraColors.Violet.copy(alpha = 0.28f),
                            selectedLabelColor = QoraColors.TextPrimary,
                            containerColor = QoraColors.SurfaceGlass,
                            labelColor = QoraColors.TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedCategory == category,
                            borderColor = QoraColors.Border,
                            selectedBorderColor = QoraColors.Violet
                        )
                    )
                }
            }

            when (val state = roomsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = QoraColors.Violet)
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        EmptyStateCard(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Couldn't load voice rooms",
                            message = state.message
                        )
                    }
                }
                is UiState.Success -> {
                    val filtered = remember(state.data, selectedCategory) {
                        if (selectedCategory == "All") state.data
                        else state.data.filter { it.category.equals(selectedCategory, ignoreCase = true) }
                    }
                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 24.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            EmptyStateCard(
                                icon = Icons.Rounded.GraphicEq,
                                title = "No active voice rooms yet",
                                message = "Start an 8-seat audio hangout for conversations, music, or late-night vibes.",
                                actionLabel = "Create Room",
                                onAction = { showCreateDialog = true }
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 128.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { room ->
                                VoiceRoomCard(room = room, onClick = { onSelectRoom(room) })
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = QoraColors.Violet,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 110.dp)
                .testTag("create_voice_room_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create voice room")
        }
    }

    if (showCreateDialog) {
        CreateVoiceRoomDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { title, category, theme ->
                val me = viewModel.currentProfile() ?: return@CreateVoiceRoomDialog
                showCreateDialog = false
                scope.launch {
                    viewModel.repository.createVoiceRoom(title, category, theme, me)
                        .onSuccess { newId ->
                            val created = VoiceRoom(
                                id = newId,
                                title = title,
                                category = category,
                                theme = theme,
                                hostUid = me.uid,
                                hostName = me.displayName,
                                hostPhotoBase64 = me.photoBase64
                            )
                            viewModel.notify("Voice room opened!")
                            onSelectRoom(created)
                        }
                        .onFailure { viewModel.notify(it.message ?: "Could not open room.") }
                }
            }
        )
    }
}

@Composable
private fun VoiceRoomCard(room: VoiceRoom, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, QoraColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(stageBrushFor(room.theme))
            .clickable(onClick = onClick)
            .testTag("voice_room_card_${room.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = QoraColors.Violet.copy(alpha = 0.25f)
                ) {
                    Text(
                        text = room.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = QoraColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = QoraColors.Teal, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${room.listenerCount} in room · 8 seats",
                        style = MaterialTheme.typography.bodySmall,
                        color = QoraColors.TextSecondary
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = room.title,
                style = MaterialTheme.typography.titleMedium,
                color = QoraColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MemberAvatar(
                        photoBase64 = room.hostPhotoBase64,
                        name = room.hostName,
                        size = 34.dp,
                        ringGradient = QoraColors.PrimaryGradient
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = room.hostName.ifBlank { "Host" },
                            style = MaterialTheme.typography.labelLarge,
                            color = QoraColors.TextPrimary
                        )
                        Text(
                            text = "Host · Tap to join",
                            style = MaterialTheme.typography.bodySmall,
                            color = QoraColors.TextSecondary
                        )
                    }
                }
                if (room.giftTotal > 0L) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = QoraColors.Amber.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = QoraColors.Amber, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${room.giftTotal}", style = MaterialTheme.typography.labelSmall, color = QoraColors.Amber)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveVoiceRoomScreen(
    viewModel: QoraViewModel,
    room: VoiceRoom,
    onBack: () -> Unit,
    onOpenGift: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me = viewModel.currentProfile()
    val isHost = room.hostUid == viewModel.uid

    val seatsFlow = remember(room.id) { viewModel.repository.observeRoomSeats(room.id) }
    val messagesFlow = remember(room.id) { viewModel.repository.observeRoomMessages(room.id) }
    val roomsState by viewModel.voiceRoomsState.collectAsStateWithLifecycle()

    val seats by seatsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val messages by messagesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val liveRoom = (roomsState as? UiState.Success)?.data?.firstOrNull { it.id == room.id } ?: room
    val mySeat = seats.firstOrNull { it.occupantUid == viewModel.uid }

    var chatText by remember { mutableStateOf("") }
    var speakerOn by remember { mutableStateOf(true) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var manageSeat by remember { mutableStateOf<VoiceSeat?>(null) }
    var showReport by remember { mutableStateOf(false) }

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    val applySpeakerMode: (Boolean) -> Unit = { enable ->
        audioManager?.let { am ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (enable) {
                        val spk = am.availableCommunicationDevices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                        }
                        if (spk != null) am.setCommunicationDevice(spk)
                    } else {
                        am.clearCommunicationDevice()
                    }
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = enable
                }
            }
        }
        speakerOn = enable
    }

    var pendingSeatIndex by remember { mutableStateOf<Int?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val idx = pendingSeatIndex
        pendingSeatIndex = null
        if (granted && idx != null && me != null) {
            scope.launch {
                viewModel.repository.joinSeat(room.id, idx, me)
                    .onFailure { viewModel.notify(it.message ?: "Could not take seat.") }
            }
        } else if (!granted) {
            viewModel.notify("Microphone permission is needed to take a speaker seat.")
        }
    }

    val requestSeat: (Int) -> Unit = { seatIdx ->
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic && me != null) {
            scope.launch {
                mySeat?.let { existing ->
                    if (existing.seatIndex.toInt() != seatIdx) {
                        viewModel.repository.leaveSeat(room.id, existing.seatIndex.toInt())
                    }
                }
                viewModel.repository.joinSeat(room.id, seatIdx, me)
                    .onFailure { viewModel.notify(it.message ?: "Could not take seat.") }
            }
        } else {
            pendingSeatIndex = seatIdx
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val displaySeats = remember(seats) {
        (0..7).map { idx ->
            seats.firstOrNull { it.seatIndex.toInt() == idx }
                ?: VoiceSeat(id = idx.toString(), seatIndex = idx.toLong())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(stageBrushFor(liveRoom.theme))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Room Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("voice_room_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Leave room", tint = QoraColors.TextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        liveRoom.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = QoraColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Synced room seats · ${liveRoom.category} · ${if (mySeat != null) "Seated" else "Listening"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = QoraColors.TextSecondary,
                        maxLines = 1
                    )
                }
                if (isHost) {
                    IconButton(onClick = { showThemeDialog = true }) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Change theme", tint = QoraColors.Amber)
                    }
                }
                IconButton(onClick = { showReport = true }) {
                    Icon(Icons.Rounded.Shield, contentDescription = "Report room", tint = QoraColors.TextSecondary)
                }
            }

            // 8-Seat Audio Grid (2 rows × 4 seats)
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    listOf(displaySeats.subList(0, 4), displaySeats.subList(4, 8)).forEach { rowSeats ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            rowSeats.forEach { seat ->
                                SeatAvatarCell(
                                    seat = seat,
                                    isHostSeat = seat.occupantUid == liveRoom.hostUid && seat.occupantUid.isNotBlank(),
                                    onClick = {
                                        when {
                                            seat.occupantUid == viewModel.uid -> {
                                                manageSeat = seat
                                            }
                                            isHost -> {
                                                if (seat.occupantUid.isBlank() && !seat.locked) {
                                                    manageSeat = seat
                                                } else {
                                                    manageSeat = seat
                                                }
                                            }
                                            seat.occupantUid.isBlank() && !seat.locked -> {
                                                requestSeat(seat.seatIndex.toInt())
                                            }
                                            seat.locked -> {
                                                viewModel.notify("Seat ${seat.seatIndex + 1} is locked by the host.")
                                            }
                                            else -> {
                                                viewModel.notify("${seat.occupantName} is on seat ${seat.seatIndex + 1}.")
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Honest status note
            Text(
                text = "Tap any open seat to join. Voice room seats, mute state, and chat sync live across devices via Firestore.",
                style = MaterialTheme.typography.bodySmall,
                color = QoraColors.TextMuted,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
            )

            // Live Room Chat
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(messages, key = { it.id.ifBlank { "${it.senderUid}_${it.text.hashCode()}" } }) { msg ->
                    RoomChatBubble(msg)
                }
            }

            // Bottom Control Bar
            Surface(
                color = Color(0xCC11111C),
                border = BorderStroke(1.dp, QoraColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = chatText,
                            onValueChange = { chatText = it.take(300) },
                            placeholder = { Text("Say something...", color = QoraColors.TextMuted) },
                            singleLine = true,
                            colors = qoraFieldColors(),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_room_chat_input")
                        )
                        IconButton(
                            onClick = {
                                val text = chatText.trim()
                                if (text.isNotEmpty() && me != null) {
                                    chatText = ""
                                    scope.launch {
                                        viewModel.repository.sendRoomMessage(room.id, me.displayName, text)
                                            .onFailure { viewModel.notify(it.message ?: "Failed to send.") }
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = QoraColors.Coral)
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val seat = mySeat
                                    if (seat == null) {
                                        viewModel.notify("Take an open seat first to control your mic.")
                                    } else {
                                        scope.launch {
                                            viewModel.repository.toggleSeatMute(room.id, seat.seatIndex.toInt(), !seat.muted)
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("voice_mute_button")
                            ) {
                                val isMuted = mySeat?.muted ?: true
                                Icon(
                                    imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = if (mySeat != null && !isMuted) QoraColors.Teal else QoraColors.TextSecondary
                                )
                            }
                            IconButton(
                                onClick = { applySpeakerMode(!speakerOn) },
                                modifier = Modifier.testTag("voice_speaker_button")
                            ) {
                                Icon(
                                    imageVector = if (speakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.Headphones,
                                    contentDescription = if (speakerOn) "Speaker on" else "Earpiece",
                                    tint = if (speakerOn) QoraColors.Coral else QoraColors.TextSecondary
                                )
                            }
                            if (mySeat != null) {
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            viewModel.repository.leaveSeat(room.id, mySeat.seatIndex.toInt())
                                        }
                                    }
                                ) {
                                    Text("Step Down", color = QoraColors.Danger)
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = QoraColors.Amber.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, QoraColors.Amber.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenGift)
                                .testTag("voice_gift_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = QoraColors.Amber, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Gift", style = MaterialTheme.typography.labelLarge, color = QoraColors.Amber)
                            }
                        }
                    }
                }
            }
        }
    }

    manageSeat?.let { seat ->
        val isMine = seat.occupantUid == viewModel.uid
        AlertDialog(
            onDismissRequest = { manageSeat = null },
            containerColor = QoraColors.SurfaceElevated,
            title = { Text("Seat ${seat.seatIndex + 1}", color = QoraColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (seat.occupantUid.isBlank()) {
                        if (!seat.locked) {
                            TextButton(onClick = { manageSeat = null; requestSeat(seat.seatIndex.toInt()) }) {
                                Text("Take this seat", color = QoraColors.Teal)
                            }
                        }
                        if (isHost) {
                            TextButton(onClick = {
                                manageSeat = null
                                scope.launch {
                                    viewModel.repository.toggleSeatLock(room.id, seat.seatIndex.toInt(), !seat.locked)
                                }
                            }) {
                                Text(if (seat.locked) "Unlock seat" else "Lock seat", color = QoraColors.Amber)
                            }
                        }
                    } else {
                        Text(
                            "${seat.occupantName} · ${if (seat.muted) "Muted" else "Mic ready"}",
                            color = QoraColors.TextSecondary
                        )
                        if (isMine || isHost) {
                            TextButton(onClick = {
                                manageSeat = null
                                scope.launch {
                                    viewModel.repository.toggleSeatMute(room.id, seat.seatIndex.toInt(), !seat.muted)
                                }
                            }) {
                                Text(if (seat.muted) "Unmute mic" else "Mute mic", color = QoraColors.Coral)
                            }
                            TextButton(onClick = {
                                manageSeat = null
                                scope.launch {
                                    viewModel.repository.leaveSeat(room.id, seat.seatIndex.toInt())
                                }
                            }) {
                                Text(if (isMine) "Leave seat" else "Remove from seat", color = QoraColors.Danger)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { manageSeat = null }) {
                    Text("Close", color = QoraColors.TextSecondary)
                }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = QoraColors.SurfaceElevated,
            title = { Text("Room Backdrop", color = QoraColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    roomThemes.forEach { (key, label) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.5.dp, if (liveRoom.theme == key) QoraColors.Coral else QoraColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(stageBrushFor(key))
                                .clickable {
                                    showThemeDialog = false
                                    scope.launch { viewModel.repository.updateRoomTheme(room.id, key) }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(label, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Done", color = QoraColors.TextSecondary) }
            }
        )
    }

    if (showReport) {
        ReportDialog(
            targetName = liveRoom.title,
            onDismiss = { showReport = false },
            onSubmitReport = { reason -> viewModel.submitReport(liveRoom.id, "voice_room", reason) },
            onBlock = if (!isHost) { { viewModel.blockUser(liveRoom.hostUid, liveRoom.hostName) } } else null
        )
    }
}

@Composable
private fun SeatAvatarCell(
    seat: VoiceSeat,
    isHostSeat: Boolean,
    onClick: () -> Unit
) {
    val occupied = seat.occupantUid.isNotBlank()
    val pulseTransition = rememberInfiniteTransition(label = "seatPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
        label = "scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (occupied && !seat.muted) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .border(2.dp, QoraColors.SpectrumGradient, CircleShape)
                )
            }
            if (occupied) {
                MemberAvatar(
                    photoBase64 = seat.occupantPhotoBase64,
                    name = seat.occupantName,
                    size = 52.dp
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (seat.muted) QoraColors.Danger else QoraColors.Teal)
                        .border(1.5.dp, QoraColors.BgOled, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (seat.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0x661C1C2E))
                        .border(1.dp, if (seat.locked) QoraColors.Amber.copy(alpha = 0.5f) else QoraColors.Border, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (seat.locked) Icons.Rounded.Lock else Icons.Rounded.Add,
                        contentDescription = if (seat.locked) "Locked seat" else "Open seat",
                        tint = if (seat.locked) QoraColors.Amber else QoraColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = when {
                isHostSeat -> "Host"
                occupied -> seat.occupantName
                seat.locked -> "Locked"
                else -> "Seat ${seat.seatIndex + 1}"
            },
            fontSize = 11.sp,
            color = if (isHostSeat) QoraColors.Amber else if (occupied) QoraColors.TextPrimary else QoraColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RoomChatBubble(msg: RoomMessage) {
    val bg = when (msg.type) {
        "gift" -> QoraColors.Amber.copy(alpha = 0.16f)
        "system" -> QoraColors.Violet.copy(alpha = 0.16f)
        else -> Color(0x661A1A2C)
    }
    Surface(shape = RoundedCornerShape(14.dp), color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = msg.senderName,
                style = MaterialTheme.typography.labelSmall,
                color = when (msg.type) {
                    "gift" -> QoraColors.Amber
                    "system" -> QoraColors.Violet
                    else -> QoraColors.Coral
                },
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = msg.text,
                style = MaterialTheme.typography.bodySmall,
                color = QoraColors.TextPrimary
            )
        }
    }
}

@Composable
private fun CreateVoiceRoomDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, category: String, theme: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Hangout") }
    var theme by remember { mutableStateOf("aurora") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = QoraColors.SurfaceElevated,
        title = { Text("Start Voice Room", color = QoraColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(60) },
                    label = { Text("Room title") },
                    singleLine = true,
                    colors = qoraFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Topic", style = MaterialTheme.typography.labelSmall, color = QoraColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(roomCategories.drop(1)) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Text("Stage Theme", style = MaterialTheme.typography.labelSmall, color = QoraColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(roomThemes) { (key, label) ->
                        FilterChip(
                            selected = theme == key,
                            onClick = { theme = key },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.trim().length >= 2) onCreate(title.trim(), category, theme) },
                enabled = title.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = QoraColors.Violet)
            ) {
                Text("Go Live")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = QoraColors.TextSecondary) }
        }
    )
}
