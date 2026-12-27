package com.example.qluvx.ui.nearby

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qluvx.model.PublicProfile
import com.example.qluvx.model.UiState
import com.example.qluvx.ui.QoraViewModel
import com.example.qluvx.ui.components.EmptyStateCard
import com.example.qluvx.ui.components.GradientButton
import com.example.qluvx.ui.components.MemberAvatar
import com.example.qluvx.ui.components.ReportDialog
import com.example.qluvx.ui.theme.QoraColors
import com.example.qluvx.util.GeoHashUtil
import com.example.qluvx.util.ImageBase64Util
import com.example.qluvx.util.LocationHelper
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale

private enum class NearbyFilter(val label: String) {
    ALL("All"),
    ONLINE("Online Now"),
    WITHIN_5("Within 5 km"),
    WITHIN_25("Within 25 km")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyScreen(
    viewModel: QoraViewModel,
    onMessageUser: (PublicProfile) -> Unit,
    onOpenGiftFor: (PublicProfile) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val profilesState by viewModel.nearbyProfilesState.collectAsStateWithLifecycle()
    val accountState by viewModel.myAccountState.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()

    val blocked = (accountState as? UiState.Success)?.data?.blockedUids.orEmpty()
    val myProfile = (myProfileState as? UiState.Success)?.data

    var selectedFilter by remember { mutableStateOf(NearbyFilter.ALL) }
    var activeProfile by remember { mutableStateOf<PublicProfile?>(null) }
    var reportTarget by remember { mutableStateOf<PublicProfile?>(null) }

    val locLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                val loc = LocationHelper.getCoarseLocation(context)
                if (loc != null) {
                    viewModel.updateLocation(loc.latitude, loc.longitude, loc.geohash)
                } else {
                    viewModel.notify("Couldn't fetch coarse location right now.")
                }
            }
        } else {
            viewModel.notify("Location permission denied — showing community members.")
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Location & Filter Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = QoraColors.Teal, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                val locLabel = when {
                    myProfile == null -> "Nearby"
                    myProfile.geohash.isNotBlank() -> "Grid ${myProfile.geohash.uppercase()}"
                    myProfile.city.isNotBlank() -> myProfile.city
                    else -> "Enable location for km"
                }
                Text(locLabel, style = MaterialTheme.typography.bodySmall, color = QoraColors.TextSecondary)
            }
            IconButton(onClick = { locLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }) {
                Icon(Icons.Rounded.MyLocation, contentDescription = "Update location", tint = QoraColors.Coral, modifier = Modifier.size(20.dp))
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            items(NearbyFilter.entries) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = QoraColors.Coral.copy(alpha = 0.25f),
                        selectedLabelColor = QoraColors.TextPrimary,
                        containerColor = QoraColors.SurfaceGlass,
                        labelColor = QoraColors.TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedFilter == filter,
                        borderColor = QoraColors.Border,
                        selectedBorderColor = QoraColors.Coral
                    )
                )
            }
        }

        when (val state = profilesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = QoraColors.Coral)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Explore,
                        title = "Couldn't load Nearby",
                        message = state.message
                    )
                }
            }
            is UiState.Success -> {
                val filtered = remember(state.data, blocked, selectedFilter, myProfile) {
                    state.data
                        .filter { it.uid !in blocked }
                        .map { it to viewModel.distanceKmTo(it) }
                        .filter { (p, dist) ->
                            when (selectedFilter) {
                                NearbyFilter.ALL -> true
                                NearbyFilter.ONLINE -> p.online && p.showOnline
                                NearbyFilter.WITHIN_5 -> dist != null && dist <= 5.0
                                NearbyFilter.WITHIN_25 -> dist != null && dist <= 25.0
                            }
                        }
                        .sortedBy { it.second ?: Double.MAX_VALUE }
                }

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Explore,
                            title = if (selectedFilter == NearbyFilter.ALL) "No nearby members yet" else "No matches for this filter",
                            message = "Invite friends or enable approximate location to calculate distance in km using Geohash + Haversine.",
                            actionLabel = "Update Location",
                            onAction = { locLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 120.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.first.uid }) { (profile, distKm) ->
                            NearbyTile(
                                profile = profile,
                                distanceLabel = GeoHashUtil.formatDistance(distKm),
                                onClick = { activeProfile = profile }
                            )
                        }
                    }
                }
            }
        }
    }

    activeProfile?.let { profile ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val distLabel = GeoHashUtil.formatDistance(viewModel.distanceKmTo(profile))
        ModalBottomSheet(
            onDismissRequest = { activeProfile = null },
            sheetState = sheetState,
            containerColor = QoraColors.SurfaceElevated,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MemberAvatar(
                        photoBase64 = profile.photoBase64,
                        name = profile.displayName,
                        size = 72.dp,
                        showOnline = profile.showOnline,
                        online = profile.online,
                        ringGradient = QoraColors.SpectrumGradient
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${profile.displayName}, ${profile.age}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = QoraColors.TextPrimary
                        )
                        Text(
                            "${profile.pronouns}${if (profile.orientation.isNotBlank()) " · ${profile.orientation}" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = QoraColors.Coral
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "$distLabel${if (profile.city.isNotBlank()) " · ${profile.city}" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = QoraColors.Teal
                        )
                    }
                    IconButton(onClick = { reportTarget = profile }) {
                        Icon(Icons.Rounded.Shield, contentDescription = "Report or Block", tint = QoraColors.TextSecondary, modifier = Modifier.size(22.dp))
                    }
                }
                if (profile.bio.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Text(profile.bio, style = MaterialTheme.typography.bodyMedium, color = QoraColors.TextSecondary)
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    GradientButton(
                        text = "Message",
                        icon = Icons.Rounded.ChatBubble,
                        onClick = {
                            val target = profile
                            activeProfile = null
                            onMessageUser(target)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = QoraColors.Amber.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, QoraColors.Amber.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .height(50.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                val target = profile
                                activeProfile = null
                                onOpenGiftFor(target)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = QoraColors.Amber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gift", style = MaterialTheme.typography.labelLarge, color = QoraColors.Amber)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    reportTarget?.let { target ->
        ReportDialog(
            targetName = target.displayName,
            onDismiss = { reportTarget = null },
            onSubmitReport = { reason -> viewModel.submitReport(target.uid, "user", reason) },
            onBlock = {
                viewModel.blockUser(target.uid, target.displayName)
                activeProfile = null
            }
        )
    }
}

@Composable
private fun NearbyTile(
    profile: PublicProfile,
    distanceLabel: String,
    onClick: () -> Unit
) {
    val bmp = remember(profile.photoBase64) { ImageBase64Util.decode(profile.photoBase64) }
    val bgBrush = remember(profile.uid) {
        when ((profile.uid.hashCode() and 0x7FFFFFFF) % 3) {
            0 -> Brush.linearGradient(listOf(Color(0xFF3E1938), Color(0xFF19192A)))
            1 -> Brush.linearGradient(listOf(Color(0xFF1C2344), Color(0xFF131320)))
            else -> Brush.linearGradient(listOf(Color(0xFF123438), Color(0xFF141422)))
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.76f)
            .clip(RoundedCornerShape(16.dp))
            .background(bgBrush)
            .clickable(onClick = onClick)
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = profile.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = profile.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "Q",
                color = Color.White.copy(alpha = 0.28f),
                fontSize = 38.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Top badges
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (profile.showOnline && profile.online) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(QoraColors.OnlineGreen)
                )
                Spacer(Modifier.width(4.dp))
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0x990A0A0F)
            ) {
                Text(
                    distanceLabel,
                    color = QoraColors.TextPrimary,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // Bottom scrim
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE60A0A0F))))
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Column {
                Text(
                    "${profile.displayName}, ${profile.age}",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    profile.pronouns,
                    color = QoraColors.Coral,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
