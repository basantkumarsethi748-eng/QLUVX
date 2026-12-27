package com.example.qluvx.ui.auth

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.qluvx.R
import com.example.qluvx.auth.GoogleAuthHelper
import com.example.qluvx.ui.components.GlassCard
import com.example.qluvx.ui.components.GradientButton
import com.example.qluvx.ui.components.MemberAvatar
import com.example.qluvx.ui.components.qoraAmbientBackdrop
import com.example.qluvx.ui.components.qoraFieldColors
import com.example.qluvx.ui.theme.QoraColors
import com.example.qluvx.util.ImageBase64Util
import com.example.qluvx.util.LocationHelper
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var ageConfirmed by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        GoogleAuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .qoraAmbientBackdrop()
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(18.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(R.drawable.qora_logo_mark),
                    contentDescription = "Qora emblem",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(28.dp))
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Qora",
                    style = MaterialTheme.typography.displaySmall,
                    color = QoraColors.TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Your spectrum, nearby & live.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = QoraColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(28.dp))

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = QoraColors.Coral, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Built for our community", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "• Nearby Geohash discovery & real distance\n" +
                        "• 8-Seat Voice Rooms with live chat & gifts\n" +
                        "• Go Live streams, community Live Posts & Games\n" +
                        "• Private 1-on-1 Messages with safety controls",
                    style = MaterialTheme.typography.bodyMedium,
                    color = QoraColors.TextSecondary
                )

                Spacer(Modifier.height(18.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = QoraColors.Surface,
                    border = BorderStroke(1.dp, if (ageConfirmed) QoraColors.Teal else QoraColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { ageConfirmed = !ageConfirmed; errorMsg = null }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = ageConfirmed,
                            onCheckedChange = { ageConfirmed = it; errorMsg = null },
                            colors = CheckboxDefaults.colors(
                                checkedColor = QoraColors.Teal,
                                uncheckedColor = QoraColors.TextSecondary
                            )
                        )
                        Text(
                            "I confirm I am 18 years or older and agree to Qora's respectful community guidelines.",
                            style = MaterialTheme.typography.bodySmall,
                            color = QoraColors.TextPrimary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().height(50.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = QoraColors.Coral, modifier = Modifier.size(28.dp))
                    }
                } else {
                    GradientButton(
                        text = "Continue with Google",
                        onClick = {
                            if (!ageConfirmed) {
                                errorMsg = "Please confirm you are 18+ to continue."
                                return@GradientButton
                            }
                            errorMsg = null
                            isLoading = true
                            GoogleAuthHelper.signInWithGoogle(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthCancelled = { isLoading = false },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMsg = msg
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (errorMsg != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = QoraColors.Danger,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = QoraColors.TextMuted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Google Sign-In · Encrypted Cloud Firestore · 18+ Safe Space",
                    style = MaterialTheme.typography.bodySmall,
                    color = QoraColors.TextMuted
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialName: String,
    onCreateProfile: (
        name: String,
        age: Long,
        pronouns: String,
        orientation: String,
        city: String,
        bio: String,
        photoBase64: String,
        lat: Double?,
        lon: Double?,
        geohash: String?,
        onDone: (Boolean) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by remember { mutableStateOf(initialName.take(40)) }
    var ageText by remember { mutableStateOf("24") }
    var pronouns by remember { mutableStateOf("They/Them") }
    var orientation by remember { mutableStateOf("Queer") }
    var city by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var photoBase64 by remember { mutableStateOf("") }
    var ageVerified by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var lat by remember { mutableStateOf<Double?>(null) }
    var lon by remember { mutableStateOf<Double?>(null) }
    var geohash by remember { mutableStateOf<String?>(null) }

    val pronounsList = listOf("He/Him", "She/Her", "They/Them", "He/They", "She/They", "Any")

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = ImageBase64Util.uriToBase64(context, uri)
                if (encoded != null) photoBase64 = encoded
                else errorMsg = "Could not compress photo. Try another image."
            }
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                val loc = LocationHelper.getCoarseLocation(context)
                if (loc != null) {
                    lat = loc.latitude
                    lon = loc.longitude
                    geohash = loc.geohash
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .qoraAmbientBackdrop()
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Create Your Qora Profile", style = MaterialTheme.typography.headlineSmall, color = QoraColors.TextPrimary)
            Text(
                "Join Nearby Discovery, 8-seat Voice Rooms, Go Live, Games & Messages with 500 starter coins.",
                style = MaterialTheme.typography.bodyMedium,
                color = QoraColors.TextSecondary
            )

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        MemberAvatar(photoBase64 = photoBase64, name = displayName.ifBlank { "Q" }, size = 76.dp)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(QoraColors.Coral),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = "Pick photo", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Profile Photo", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                        Text(
                            if (photoBase64.isNotEmpty()) "Photo ready!" else "Optional · Zero-permission picker",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (photoBase64.isNotEmpty()) QoraColors.Teal else QoraColors.TextSecondary
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(40) },
                        label = { Text("Display Name") },
                        singleLine = true,
                        colors = qoraFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.7f)
                    )
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Age") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = qoraFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text("Pronouns", style = MaterialTheme.typography.labelSmall, color = QoraColors.TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    pronounsList.forEach { option ->
                        FilterChip(
                            selected = pronouns == option,
                            onClick = { pronouns = option },
                            label = { Text(option) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = QoraColors.Coral.copy(alpha = 0.25f),
                                selectedLabelColor = QoraColors.TextPrimary
                            )
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = orientation,
                        onValueChange = { orientation = it.take(32) },
                        label = { Text("Identity") },
                        singleLine = true,
                        colors = qoraFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it.take(50) },
                        label = { Text("City") },
                        singleLine = true,
                        colors = qoraFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(260) },
                    label = { Text("Bio") },
                    minLines = 2,
                    maxLines = 3,
                    colors = qoraFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = QoraColors.Surface,
                    border = BorderStroke(1.dp, if (geohash != null) QoraColors.Teal else QoraColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            locationLauncher.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = if (geohash != null) QoraColors.Teal else QoraColors.Coral,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (geohash != null) "Approximate location enabled (cell $geohash)"
                            else "Enable approximate location for Nearby km distance",
                            style = MaterialTheme.typography.bodySmall,
                            color = QoraColors.TextPrimary
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { ageVerified = !ageVerified }
                ) {
                    Checkbox(
                        checked = ageVerified,
                        onCheckedChange = { ageVerified = it },
                        colors = CheckboxDefaults.colors(checkedColor = QoraColors.Teal)
                    )
                    Text(
                        "I verify that I am 18 years of age or older.",
                        style = MaterialTheme.typography.bodySmall,
                        color = QoraColors.TextPrimary
                    )
                }

                if (errorMsg != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = QoraColors.Danger)
                }

                Spacer(Modifier.height(14.dp))
                GradientButton(
                    text = if (saving) "Creating Profile..." else "Enter Qora",
                    enabled = !saving,
                    onClick = {
                        val age = ageText.toLongOrNull() ?: 0L
                        when {
                            displayName.trim().length < 2 -> errorMsg = "Enter a display name (at least 2 chars)."
                            !ageVerified || age !in 18L..99L -> errorMsg = "You must be 18 or older to join Qora."
                            else -> {
                                errorMsg = null
                                saving = true
                                onCreateProfile(
                                    displayName, age, pronouns, orientation, city, bio,
                                    photoBase64, lat, lon, geohash
                                ) { ok -> if (!ok) saving = false }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
