package com.example.qluvx.ui.live

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qluvx.model.CommunityPost
import com.example.qluvx.model.LiveStream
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
import kotlin.math.roundToInt

private val streamCategories = listOf("Chat", "Music", "Q&A", "Talent", "Pride")
private val postTags = listOf("Moment", "Pride", "Style", "Music", "Advice")

@Composable
fun LiveAndPostsScreen(
    viewModel: QoraViewModel,
    onOpenGiftForStream: (LiveStream) -> Unit,
    onOpenGiftForPost: (CommunityPost) -> Unit
) {
    var selectedSegment by remember { mutableIntStateOf(0) } // 0 = Live Video, 1 = Live Posts

    Column(modifier = Modifier.fillMaxSize()) {
        // Segmented Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(QoraColors.SurfaceGlass)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Live Video", "Live Posts").forEachIndexed { idx, label ->
                val active = selectedSegment == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) QoraColors.PrimaryGradient else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                        .clickable { selectedSegment = idx }
                        .testTag("live_segment_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) Color.White else QoraColors.TextSecondary
                    )
                }
            }
        }

        if (selectedSegment == 0) {
            LiveStreamsPane(viewModel = viewModel, onOpenGiftForStream = onOpenGiftForStream)
        } else {
            CommunityPostsPane(viewModel = viewModel, onOpenGiftForPost = onOpenGiftForPost)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveStreamsPane(
    viewModel: QoraViewModel,
    onOpenGiftForStream: (LiveStream) -> Unit
) {
    val streamsState by viewModel.liveStreamsState.collectAsStateWithLifecycle()
    val accountState by viewModel.myAccountState.collectAsStateWithLifecycle()
    val blocked = (accountState as? UiState.Success)?.data?.blockedUids.orEmpty()
    val scope = rememberCoroutineScope()

    var showStartDialog by remember { mutableStateOf(false) }
    var activeStream by remember { mutableStateOf<LiveStream?>(null) }
    var reportStream by remember { mutableStateOf<LiveStream?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val state = streamsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = QoraColors.Coral)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    EmptyStateCard(icon = Icons.Rounded.LiveTv, title = "Couldn't load live streams", message = state.message)
                }
            }
            is UiState.Success -> {
                val streams = remember(state.data, blocked) { state.data.filter { it.hostUid !in blocked } }
                if (streams.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp), contentAlignment = Alignment.TopCenter) {
                        EmptyStateCard(
                            icon = Icons.Rounded.LiveTv,
                            title = "No live sessions right now",
                            message = "Go Live to host a real-time chat stream with reactions, comments, and gifts.",
                            actionLabel = "Go Live",
                            onAction = { showStartDialog = true }
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 128.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(streams, key = { it.id }) { stream ->
                            LiveStreamCard(
                                stream = stream,
                                isHost = stream.hostUid == viewModel.uid,
                                onOpenComments = { activeStream = stream },
                                onLike = { scope.launch { viewModel.repository.likeLiveStream(stream.id) } },
                                onGift = { onOpenGiftForStream(stream) },
                                onReport = { reportStream = stream },
                                onEndStream = {
                                    scope.launch {
                                        viewModel.repository.endLiveStream(stream.id)
                                            .onSuccess { viewModel.notify("Live session ended.") }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showStartDialog = true },
            containerColor = QoraColors.Coral,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 110.dp)
                .testTag("go_live_fab")
        ) {
            Icon(Icons.Rounded.LiveTv, contentDescription = "Go Live")
        }
    }

    if (showStartDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Chat") }
        AlertDialog(
            onDismissRequest = { showStartDialog = false },
            containerColor = QoraColors.SurfaceElevated,
            title = { Text("Go Live", color = QoraColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = { Text("Session title") },
                        singleLine = true,
                        colors = qoraFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(streamCategories) { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                        }
                    }
                    Text(
                        "Live sessions broadcast real-time comments, heart reactions, and gifts synced via Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = QoraColors.TextMuted
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val me = viewModel.currentProfile() ?: return@Button
                        showStartDialog = false
                        scope.launch {
                            viewModel.repository.startLiveStream(title.trim(), category, me)
                                .onSuccess { viewModel.notify("You are live!") }
                                .onFailure { viewModel.notify(it.message ?: "Could not start live session.") }
                        }
                    },
                    enabled = title.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = QoraColors.Coral)
                ) { Text("Start") }
            },
            dismissButton = {
                TextButton(onClick = { showStartDialog = false }) { Text("Cancel", color = QoraColors.TextSecondary) }
            }
        )
    }

    activeStream?.let { stream ->
        val commentsFlow = remember(stream.id) { viewModel.repository.observeStreamComments(stream.id) }
        val comments by commentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
        var input by remember { mutableStateOf("") }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeStream = null },
            sheetState = sheetState,
            containerColor = QoraColors.SurfaceElevated,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(18.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Live Chat · ${stream.hostName}", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                    IconButton(onClick = { activeStream = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = QoraColors.TextSecondary)
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(comments, key = { it.id.ifBlank { "${it.senderUid}_${it.text.hashCode()}" } }) { c ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (c.type == "gift") QoraColors.Amber.copy(alpha = 0.16f) else QoraColors.Surface
                        ) {
                            Text(
                                text = "${c.senderName}: ${c.text}",
                                color = if (c.type == "gift") QoraColors.Amber else QoraColors.TextPrimary,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it.take(260) },
                        placeholder = { Text("Write a live comment...", color = QoraColors.TextMuted) },
                        singleLine = true,
                        colors = qoraFieldColors(),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        val me = viewModel.currentProfile() ?: return@IconButton
                        val clean = input.trim()
                        if (clean.isNotEmpty()) {
                            input = ""
                            scope.launch { viewModel.repository.sendStreamComment(stream.id, me.displayName, clean) }
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = QoraColors.Coral)
                    }
                }
            }
        }
    }

    reportStream?.let { stream ->
        ReportDialog(
            targetName = stream.title,
            onDismiss = { reportStream = null },
            onSubmitReport = { reason -> viewModel.submitReport(stream.id, "live_stream", reason) },
            onBlock = if (stream.hostUid != viewModel.uid) { { viewModel.blockUser(stream.hostUid, stream.hostName) } } else null
        )
    }
}

@Composable
private fun LiveStreamCard(
    stream: LiveStream,
    isHost: Boolean,
    onOpenComments: () -> Unit,
    onLike: () -> Unit,
    onGift: () -> Unit,
    onReport: () -> Unit,
    onEndStream: () -> Unit
) {
    val hostBitmap = remember(stream.hostPhotoBase64) { ImageBase64Util.decode(stream.hostPhotoBase64) }
    val hearts = remember { mutableStateListOf<Int>() }
    var nextHeartId by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(QoraColors.SunsetStage)
            .clickable {
                hearts.add(nextHeartId++)
                onLike()
            }
    ) {
        if (hostBitmap != null) {
            Image(
                bitmap = hostBitmap.asImageBitmap(),
                contentDescription = stream.hostName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.72f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0x660A0A0F), Color.Transparent, Color(0xEA0A0A0F))))
        )

        // Top badges
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(999.dp), color = QoraColors.Coral) {
                    Text("LIVE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
                Surface(shape = RoundedCornerShape(999.dp), color = Color(0x990A0A0F)) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${stream.viewerCount}", color = Color.White, fontSize = 11.sp)
                    }
                }
            }
            if (isHost) {
                IconButton(onClick = onEndStream) {
                    Icon(Icons.Rounded.StopCircle, contentDescription = "End live", tint = QoraColors.Danger)
                }
            } else {
                IconButton(onClick = onReport) {
                    Icon(Icons.Rounded.Shield, contentDescription = "Report", tint = Color.White)
                }
            }
        }

        // Floating heart bursts
        hearts.forEach { id ->
            FloatingHeart(
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 26.dp, bottom = 74.dp),
                onFinished = { hearts.remove(id) }
            )
        }

        // Bottom info + actions
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MemberAvatar(photoBase64 = stream.hostPhotoBase64, name = stream.hostName, size = 38.dp, ringGradient = QoraColors.PrimaryGradient)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(stream.hostName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("${stream.category} · ${stream.hostPronouns}", color = QoraColors.TextSecondary, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(stream.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (stream.giftTotal > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text("${stream.giftTotal} gift coins received", color = QoraColors.Amber, style = MaterialTheme.typography.bodySmall)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = {
                    hearts.add(nextHeartId++)
                    onLike()
                }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Favorite, contentDescription = "Like stream", tint = QoraColors.Coral)
                        Text("${stream.likeCount}", color = Color.White, fontSize = 10.sp)
                    }
                }
                IconButton(onClick = onOpenComments) {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Comments", tint = Color.White)
                }
                IconButton(onClick = onGift) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = "Send gift", tint = QoraColors.Amber)
                }
            }
        }
    }
}

@Composable
private fun FloatingHeart(modifier: Modifier, onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(900))
        onFinished()
    }
    Text(
        text = "💖",
        fontSize = 26.sp,
        modifier = modifier
            .offset { IntOffset(0, (-120f * progress.value).roundToInt()) }
            .alpha(1f - progress.value)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommunityPostsPane(
    viewModel: QoraViewModel,
    onOpenGiftForPost: (CommunityPost) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val postsState by viewModel.communityPostsState.collectAsStateWithLifecycle()
    val accountState by viewModel.myAccountState.collectAsStateWithLifecycle()
    val blocked = (accountState as? UiState.Success)?.data?.blockedUids.orEmpty()

    var showComposer by remember { mutableStateOf(false) }
    var activeCommentsPost by remember { mutableStateOf<CommunityPost?>(null) }
    var reportPost by remember { mutableStateOf<CommunityPost?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val state = postsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = QoraColors.Coral)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    EmptyStateCard(icon = Icons.Rounded.Image, title = "Couldn't load posts", message = state.message)
                }
            }
            is UiState.Success -> {
                val posts = remember(state.data, blocked) { state.data.filter { it.authorUid !in blocked } }
                if (posts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp), contentAlignment = Alignment.TopCenter) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Image,
                            title = "No live posts yet",
                            message = "Share a moment, pride update, or favorite photo with the community.",
                            actionLabel = "Create Post",
                            onAction = { showComposer = true }
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 128.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(posts, key = { it.id }) { post ->
                            CommunityPostCard(
                                post = post,
                                onLike = { scope.launch { viewModel.repository.likePost(post.id) } },
                                onComment = { activeCommentsPost = post },
                                onGift = { onOpenGiftForPost(post) },
                                onShare = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "${post.authorName} on Qora: ${post.caption}")
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share post"))
                                },
                                onReport = { reportPost = post }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showComposer = true },
            containerColor = QoraColors.Teal,
            contentColor = Color.Black,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 110.dp)
                .testTag("create_post_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create post")
        }
    }

    if (showComposer) {
        var caption by remember { mutableStateOf("") }
        var tag by remember { mutableStateOf("Moment") }
        var photoBase64 by remember { mutableStateOf("") }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    val encoded = ImageBase64Util.uriToBase64(context, uri)
                    if (encoded != null) photoBase64 = encoded
                }
            }
        }
        AlertDialog(
            onDismissRequest = { showComposer = false },
            containerColor = QoraColors.SurfaceElevated,
            title = { Text("New Live Post", color = QoraColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it.take(600) },
                        label = { Text("Share something...") },
                        minLines = 3,
                        colors = qoraFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(postTags) { t ->
                            FilterChip(selected = tag == t, onClick = { tag = t }, label = { Text(t) })
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = QoraColors.Surface,
                        border = BorderStroke(1.dp, QoraColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = QoraColors.Teal, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (photoBase64.isNotBlank()) "Photo attached ✓" else "Attach photo", color = QoraColors.TextPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val me = viewModel.currentProfile() ?: return@Button
                        showComposer = false
                        scope.launch {
                            viewModel.repository.createPost(caption, tag, photoBase64, me)
                                .onSuccess { viewModel.notify("Posted to Live Posts!") }
                                .onFailure { viewModel.notify(it.message ?: "Could not publish post.") }
                        }
                    },
                    enabled = caption.trim().isNotEmpty() || photoBase64.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = QoraColors.Teal, contentColor = Color.Black)
                ) { Text("Post") }
            },
            dismissButton = {
                TextButton(onClick = { showComposer = false }) { Text("Cancel", color = QoraColors.TextSecondary) }
            }
        )
    }

    activeCommentsPost?.let { post ->
        val commentsFlow = remember(post.id) { viewModel.repository.observePostComments(post.id) }
        val comments by commentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
        var input by remember { mutableStateOf("") }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeCommentsPost = null },
            sheetState = sheetState,
            containerColor = QoraColors.SurfaceElevated,
            dragHandle = null
        ) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(18.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Comments · ${post.authorName}", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                    IconButton(onClick = { activeCommentsPost = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = QoraColors.TextSecondary)
                    }
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().height(250.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(comments, key = { it.id.ifBlank { "${it.authorUid}_${it.text.hashCode()}" } }) { c ->
                        Surface(shape = RoundedCornerShape(12.dp), color = QoraColors.Surface) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(c.authorName, style = MaterialTheme.typography.labelSmall, color = QoraColors.Coral)
                                Spacer(Modifier.height(2.dp))
                                Text(c.text, style = MaterialTheme.typography.bodySmall, color = QoraColors.TextPrimary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it.take(300) },
                        placeholder = { Text("Add a comment...", color = QoraColors.TextMuted) },
                        singleLine = true,
                        colors = qoraFieldColors(),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        val me = viewModel.currentProfile() ?: return@IconButton
                        val clean = input.trim()
                        if (clean.isNotEmpty()) {
                            input = ""
                            scope.launch { viewModel.repository.addPostComment(post.id, me.displayName, clean) }
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Post comment", tint = QoraColors.Coral)
                    }
                }
            }
        }
    }

    reportPost?.let { post ->
        ReportDialog(
            targetName = "${post.authorName}'s post",
            onDismiss = { reportPost = null },
            onSubmitReport = { reason -> viewModel.submitReport(post.id, "post", reason) },
            onBlock = if (post.authorUid != viewModel.uid) { { viewModel.blockUser(post.authorUid, post.authorName) } } else null
        )
    }
}

@Composable
private fun CommunityPostCard(
    post: CommunityPost,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onGift: () -> Unit,
    onShare: () -> Unit,
    onReport: () -> Unit
) {
    val bmp = remember(post.photoBase64) { ImageBase64Util.decode(post.photoBase64) }
    GlassCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MemberAvatar(photoBase64 = post.authorPhotoBase64, name = post.authorName, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(post.authorName, style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                    Text("${post.authorPronouns} · ${post.tag}", style = MaterialTheme.typography.bodySmall, color = QoraColors.Teal)
                }
            }
            IconButton(onClick = onReport) {
                Icon(Icons.Rounded.Shield, contentDescription = "Report post", tint = QoraColors.TextMuted)
            }
        }
        if (post.caption.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(post.caption, style = MaterialTheme.typography.bodyMedium, color = QoraColors.TextPrimary)
        }
        if (bmp != null) {
            Spacer(Modifier.height(10.dp))
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = post.caption.ifBlank { "Community photo" },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onLike) {
                    Icon(Icons.Rounded.Favorite, contentDescription = "Like post", tint = QoraColors.Coral, modifier = Modifier.size(20.dp))
                }
                Text("${post.likeCount}", color = QoraColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onComment) {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Comment", tint = QoraColors.TextSecondary, modifier = Modifier.size(20.dp))
                }
                Text("${post.commentCount}", color = QoraColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onGift) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = "Gift post", tint = QoraColors.Amber, modifier = Modifier.size(20.dp))
                }
                if (post.giftCount > 0) {
                    Text("${post.giftCount}", color = QoraColors.Amber, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = QoraColors.TextSecondary, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
