package com.example.qluvx.ui.profile

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qluvx.model.UiState
import com.example.qluvx.ui.QoraViewModel
import com.example.qluvx.ui.components.GlassCard
import com.example.qluvx.ui.components.GradientButton
import com.example.qluvx.ui.components.MemberAvatar
import com.example.qluvx.ui.components.qoraAmbientBackdrop
import com.example.qluvx.ui.components.qoraFieldColors
import com.example.qluvx.ui.theme.QoraColors
import com.example.qluvx.util.ImageBase64Util
import kotlinx.coroutines.launch

@Composable
fun ProfileSettingsScreen(
    viewModel: QoraViewModel,
    onBack: () -> Unit,
    onSignOut: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val profileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val accountState by viewModel.myAccountState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val account = (accountState as? UiState.Success)?.data

    var displayName by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("24") }
    var pronouns by remember { mutableStateOf("They/Them") }
    var orientation by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var hideLocation by remember { mutableStateOf(false) }
    var showOnline by remember { mutableStateOf(true) }
    var pendingPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var hydrated by remember { mutableStateOf(false) }

    var showDeleteStep1 by remember { mutableStateOf(false) }
    var showDeleteStep2 by remember { mutableStateOf(false) }

    LaunchedEffect(profile?.uid) {
        if (!hydrated && profile != null) {
            displayName = profile.displayName
            ageText = profile.age.toString()
            pronouns = profile.pronouns
            orientation = profile.orientation
            city = profile.city
            bio = profile.bio
            hideLocation = profile.hideLocation
            showOnline = profile.showOnline
            hydrated = true
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = ImageBase64Util.uriToBase64(context, uri)
                if (encoded != null) {
                    pendingPhotoBase64 = encoded
                    viewModel.notify("Photo ready — tap Save Profile.")
                }
            }
        }
    }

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
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = QoraColors.TextPrimary)
            }
            Text("Profile & Settings", style = MaterialTheme.typography.headlineSmall, color = QoraColors.TextPrimary)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Avatar + Wallet Card
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MemberAvatar(
                        photoBase64 = pendingPhotoBase64 ?: profile?.photoBase64.orEmpty(),
                        name = displayName.ifBlank { "Qora" },
                        size = 72.dp,
                        ringGradient = QoraColors.SpectrumGradient,
                        modifier = Modifier.clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(displayName.ifBlank { "Your Profile" }, style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                        Text(account?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = QoraColors.TextSecondary)
                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = QoraColors.Coral, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Change photo", color = QoraColors.Coral)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    WalletStat("Coins", "${account?.coins ?: 0L}", QoraColors.Amber)
                    WalletStat("Gifts Sent", "${account?.giftsSent ?: 0L}", QoraColors.Coral)
                    WalletStat("Games", "${account?.gamesPlayed ?: 0L}", QoraColors.Teal)
                }
            }

            // Profile Fields
            GlassCard {
                Text("Edit Profile", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(40) },
                    label = { Text("Display name") },
                    singleLine = true,
                    colors = qoraFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Age (18+)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = qoraFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.4f)
                    )
                    OutlinedTextField(
                        value = pronouns,
                        onValueChange = { pronouns = it.take(24) },
                        label = { Text("Pronouns") },
                        singleLine = true,
                        colors = qoraFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.6f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = orientation,
                    onValueChange = { orientation = it.take(32) },
                    label = { Text("Orientation (optional)") },
                    singleLine = true,
                    colors = qoraFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it.take(50) },
                    label = { Text("City / Area") },
                    singleLine = true,
                    colors = qoraFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(260) },
                    label = { Text("Bio") },
                    minLines = 3,
                    colors = qoraFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                GradientButton(
                    text = "Save Profile",
                    onClick = {
                        val age = ageText.toLongOrNull() ?: 18L
                        viewModel.updateProfile(
                            displayName = displayName,
                            age = age,
                            pronouns = pronouns,
                            orientation = orientation,
                            city = city,
                            bio = bio,
                            photoBase64 = pendingPhotoBase64,
                            hideLocation = hideLocation,
                            showOnline = showOnline
                        )
                        pendingPhotoBase64 = null
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_profile_button")
                )
            }

            // Privacy & Preferences
            GlassCard {
                Text("Privacy & Alerts", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "Hide approximate location",
                    subtitle = "Hide your distance in km on Nearby.",
                    checked = hideLocation,
                    onCheckedChange = { hideLocation = it }
                )
                ToggleRow(
                    title = "Show online status",
                    subtitle = "Display a green dot when you're active.",
                    checked = showOnline,
                    onCheckedChange = { showOnline = it }
                )
                ToggleRow(
                    title = "Notifications",
                    subtitle = "Enable alerts for messages, gifts, and rooms.",
                    checked = account?.notificationsEnabled ?: true,
                    onCheckedChange = { viewModel.toggleNotifications(it) }
                )
            }

            // Blocked Users
            val blocked = account?.blockedUids.orEmpty()
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Block, contentDescription = null, tint = QoraColors.TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Blocked Users (${blocked.size})", style = MaterialTheme.typography.titleMedium, color = QoraColors.TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                if (blocked.isEmpty()) {
                    Text("You haven't blocked anyone.", style = MaterialTheme.typography.bodySmall, color = QoraColors.TextMuted)
                } else {
                    blocked.forEach { blockedUid ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("User ${blockedUid.take(8)}…", color = QoraColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { viewModel.unblockUser(blockedUid) }) {
                                Text("Unblock", color = QoraColors.Teal)
                            }
                        }
                    }
                }
            }

            // Sign Out & Account Deletion (Play Store Policy Compliant)
            OutlinedButton(
                onClick = onSignOut,
                border = BorderStroke(1.dp, QoraColors.Coral.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = QoraColors.Coral),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = { showDeleteStep1 = true },
                border = BorderStroke(1.dp, QoraColors.Danger.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = QoraColors.Danger),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("delete_account_button")
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Delete Account", fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDeleteStep1) {
        AlertDialog(
            onDismissRequest = { showDeleteStep1 = false },
            containerColor = QoraColors.SurfaceElevated,
            title = { Text("Delete Account?", color = QoraColors.TextPrimary) },
            text = {
                Text(
                    "This removes your Qora public profile, coins, and account settings permanently. You will be signed out immediately.",
                    color = QoraColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteStep1 = false
                        showDeleteStep2 = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = QoraColors.Danger, contentColor = Color.Black)
                ) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteStep1 = false }) { Text("Cancel", color = QoraColors.TextSecondary) }
            }
        )
    }

    if (showDeleteStep2) {
        AlertDialog(
            onDismissRequest = { showDeleteStep2 = false },
            containerColor = QoraColors.SurfaceElevated,
            title = { Text("Final Confirmation", color = QoraColors.Danger) },
            text = {
                Text(
                    "Deleting your account cannot be undone. Confirm to permanently erase your profile and authentication record.",
                    color = QoraColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteStep2 = false
                        viewModel.deleteAccount(onDeleted = onSignOut)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = QoraColors.Danger, contentColor = Color.Black)
                ) { Text("Delete Forever") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteStep2 = false }) { Text("Keep Account", color = QoraColors.TextSecondary) }
            }
        )
    }
}

@Composable
private fun WalletStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (label == "Coins") {
                Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(3.dp))
            }
            Text(value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = QoraColors.TextSecondary)
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = QoraColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = QoraColors.TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = QoraColors.Coral)
        )
    }
}
