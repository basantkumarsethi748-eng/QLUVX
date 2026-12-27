package com.example.qluvx.ui.messages

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qluvx.model.ChatMessage
import com.example.qluvx.model.ChatThread
import com.example.qluvx.model.UiState
import com.example.qluvx.ui.QoraViewModel
import com.example.qluvx.ui.components.EmptyStateCard
import com.example.qluvx.ui.components.GlassCard
import com.example.qluvx.ui.components.MemberAvatar
import com.example.qluvx.ui.components.ReportDialog
import com.example.qluvx.ui.components.qoraFieldColors
import com.example.qluvx.ui.theme.QoraColors
import com.example.qluvx.util.ImageBase64Util
import kotlinx.coroutines.launch

private val quickEmojis = listOf("💜", "🌈", "🔥", "✨", "😍", "🥰", "👋", "🎉")

@Composable
fun MessagesScreen(
    viewModel: QoraViewModel,
    activeChat: ChatThread?,
    onSelectChat: (ChatThread?) -> Unit,
    onOpenGiftForPeer: (peerUid: String, peerName: String) -> Unit
) {
    if (activeChat != null) {
        ChatDetailScreen(
            viewModel = viewModel,
            chat = activeChat,
            onBack = { onSelectChat(null) },
            onOpenGift = { peerUid, peerName -> onOpenGiftForPeer(peerUid, peerName) }
        )
        return
    }

    val threadsState by viewModel.chatThreadsState.collectAsStateWithLifecycle()
    val accountState by viewModel.myAccountState.collectAsStateWithLifecycle()
    val blocked = (accountState as? UiState.Success)?.data?.blockedUids.orEmpty()

    when (val state = threadsState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = QoraColors.Coral)
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(icon = Icons.Rounded.ChatBubble, title = "Couldn't load messages", message = state.message)
            }
        }
        is UiState.Success -> {
            val threads = remember(state.data, blocked) {
                state.data.filter { thread ->
                    val peerUid = thread.participantUids.firstOrNull { it != viewModel.uid }
                    peerUid == null || peerUid !in blocked
                }
            }
            if (threads.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp), contentAlignment = Alignment.TopCenter) {
                    EmptyStateCard(
                        icon = Icons.Rounded.ChatBubble,
                        title = "Your inbox is quiet",
                        message = "Tap any member on Nearby to start a private conversation."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(threads, key = { it.id }) { thread ->
                        val peerUid = thread.participantUids.firstOrNull { it != viewModel.uid }.orEmpty()
                        val peerName = thread.participantNames[peerUid].orEmpty().ifBlank { "Member" }
                        val peerPhoto = thread.participantPhotos[peerUid].orEmpty()

                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectChat(thread) },
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                MemberAvatar(photoBase64 = peerPhoto, name = peerName, size = 48.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(peerName, style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary, maxLines = 1)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        thread.lastMessage.ifBlank { "Say hello!" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = QoraColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatDetailScreen(
    viewModel: QoraViewModel,
    chat: ChatThread,
    onBack: () -> Unit,
    onOpenGift: (peerUid: String, peerName: String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me = viewModel.currentProfile()

    val peerUid = chat.participantUids.firstOrNull { it != viewModel.uid }.orEmpty()
    val peerName = chat.participantNames[peerUid].orEmpty().ifBlank { "Member" }
    val peerPhoto = chat.participantPhotos[peerUid].orEmpty()

    val messagesFlow = remember(chat.id) { viewModel.repository.observeChatMessages(chat.id) }
    val messages by messagesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var text by remember { mutableStateOf("") }
    var showReport by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && me != null) {
            scope.launch {
                val encoded = ImageBase64Util.uriToBase64(context, uri)
                if (encoded != null) {
                    viewModel.repository.sendChatMessage(chat, me.displayName, "Photo", encoded, type = "photo")
                        .onFailure { viewModel.notify(it.message ?: "Could not send photo.") }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(QoraColors.BgOled)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Chat Header
        Surface(
            color = QoraColors.SurfaceGlass,
            border = BorderStroke(1.dp, QoraColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to messages", tint = QoraColors.TextPrimary)
                }
                MemberAvatar(photoBase64 = peerPhoto, name = peerName, size = 38.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    peerName,
                    style = MaterialTheme.typography.titleMedium,
                    color = QoraColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = { onOpenGift(peerUid, peerName) }) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = "Send gift", tint = QoraColors.Amber)
                }
                IconButton(onClick = { showReport = true }) {
                    Icon(Icons.Rounded.Shield, contentDescription = "Report or Block", tint = QoraColors.TextSecondary)
                }
            }
        }

        // Message List
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            items(messages, key = { it.id.ifBlank { "${it.senderUid}_${it.text.hashCode()}" } }) { msg ->
                ChatBubble(msg = msg, isMine = msg.senderUid == viewModel.uid)
            }
        }

        // Emoji quick-picker strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(quickEmojis) { emoji ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = QoraColors.SurfaceGlass,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { text += emoji }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(emoji, fontSize = 18.sp)
                    }
                }
            }
        }

        // Composer
        Surface(
            color = QoraColors.Surface,
            border = BorderStroke(1.dp, QoraColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Icon(Icons.Rounded.Image, contentDescription = "Attach photo", tint = QoraColors.Teal)
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(600) },
                    placeholder = { Text("Message $peerName...", color = QoraColors.TextMuted) },
                    singleLine = true,
                    colors = qoraFieldColors(),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f).testTag("chat_message_input")
                )
                IconButton(
                    onClick = {
                        val clean = text.trim()
                        if (clean.isNotEmpty() && me != null) {
                            text = ""
                            scope.launch {
                                viewModel.repository.sendChatMessage(chat, me.displayName, clean)
                                    .onFailure { viewModel.notify(it.message ?: "Failed to send.") }
                            }
                        }
                    },
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = QoraColors.Coral)
                }
            }
        }
    }

    if (showReport) {
        ReportDialog(
            targetName = peerName,
            onDismiss = { showReport = false },
            onSubmitReport = { reason -> viewModel.submitReport(peerUid, "user", reason) },
            onBlock = {
                viewModel.blockUser(peerUid, peerName)
                onBack()
            }
        )
    }
}

@Composable
private fun ChatBubble(msg: ChatMessage, isMine: Boolean) {
    val bmp = remember(msg.photoBase64) { ImageBase64Util.decode(msg.photoBase64) }
    val bgColor = when {
        msg.type == "gift" -> QoraColors.Amber.copy(alpha = 0.2f)
        isMine -> QoraColors.Coral
        else -> QoraColors.SurfaceElevated
    }
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp
            ),
            color = bgColor,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Shared photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    if (msg.text.isNotBlank() && msg.text != "Photo") Spacer(Modifier.height(6.dp))
                }
                if (msg.text.isNotBlank() && !(msg.type == "photo" && msg.text == "Photo")) {
                    Text(
                        text = msg.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (msg.type == "gift") QoraColors.Amber else Color.White
                    )
                }
            }
        }
    }
}
