package com.example.qluvx.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.qluvx.data.QoraRepository
import com.example.qluvx.data.unwrapFirestoreMessage
import com.example.qluvx.model.ChatThread
import com.example.qluvx.model.CommunityPost
import com.example.qluvx.model.GiftItem
import com.example.qluvx.model.LiveStream
import com.example.qluvx.model.PublicProfile
import com.example.qluvx.model.UiState
import com.example.qluvx.model.UserAccount
import com.example.qluvx.model.VoiceRoom
import com.example.qluvx.util.GeoHashUtil
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class QoraViewModel(
    val uid: String,
    val repository: QoraRepository
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val myProfileState: StateFlow<UiState<PublicProfile?>> = repository.observeMyProfile(uid)
        .map<PublicProfile?, UiState<PublicProfile?>> { UiState.Success(it) }
        .catch { e -> emitErrorOrRethrow(e, "Failed to load your profile.") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myAccountState: StateFlow<UiState<UserAccount?>> = repository.observeMyAccount(uid)
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .catch { e -> emitErrorOrRethrow(e, "Failed to load your account.") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val nearbyProfilesState: StateFlow<UiState<List<PublicProfile>>> = repository.observeNearbyProfiles()
        .map<List<PublicProfile>, UiState<List<PublicProfile>>> { UiState.Success(it) }
        .catch { e -> emitErrorOrRethrow(e, "Failed to load nearby members.") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val voiceRoomsState: StateFlow<UiState<List<VoiceRoom>>> = repository.observeVoiceRooms()
        .map<List<VoiceRoom>, UiState<List<VoiceRoom>>> { UiState.Success(it) }
        .catch { e -> emitErrorOrRethrow(e, "Failed to load voice rooms.") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val liveStreamsState: StateFlow<UiState<List<LiveStream>>> = repository.observeLiveStreams()
        .map<List<LiveStream>, UiState<List<LiveStream>>> { UiState.Success(it) }
        .catch { e -> emitErrorOrRethrow(e, "Failed to load live streams.") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val communityPostsState: StateFlow<UiState<List<CommunityPost>>> = repository.observeCommunityPosts()
        .map<List<CommunityPost>, UiState<List<CommunityPost>>> { UiState.Success(it) }
        .catch { e -> emitErrorOrRethrow(e, "Failed to load community posts.") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val chatThreadsState: StateFlow<UiState<List<ChatThread>>> = repository.observeChatThreads()
        .map<List<ChatThread>, UiState<List<ChatThread>>> { UiState.Success(it) }
        .catch { e -> emitErrorOrRethrow(e, "Failed to load messages.") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _lastGiftBurst = MutableStateFlow<GiftItem?>(null)
    val lastGiftBurst: StateFlow<GiftItem?> = _lastGiftBurst.asStateFlow()

    fun notify(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun clearGiftBurst() {
        _lastGiftBurst.value = null
    }

    fun distanceKmTo(other: PublicProfile): Double? {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return null
        if (me.hideLocation || other.hideLocation) return null
        if (me.latitude == 0.0 && me.longitude == 0.0) return null
        if (other.latitude == 0.0 && other.longitude == 0.0) return null
        return GeoHashUtil.haversineKm(me.latitude, me.longitude, other.latitude, other.longitude)
    }

    fun currentProfile(): PublicProfile? = (myProfileState.value as? UiState.Success)?.data
    fun currentAccount(): UserAccount? = (myAccountState.value as? UiState.Success)?.data

    fun createProfile(
        displayName: String,
        age: Long,
        pronouns: String,
        orientation: String,
        city: String,
        bio: String,
        photoBase64: String,
        lat: Double?,
        lon: Double?,
        geohash: String?,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.createInitialProfile(
                displayName, age, pronouns, orientation, city, bio, photoBase64, lat, lon, geohash
            )
            res.onSuccess {
                notify("Welcome to Qora! 500 starter coins added.")
                onDone(true)
            }.onFailure {
                notify(it.message ?: "Could not save profile.")
                onDone(false)
            }
        }
    }

    fun updateProfile(
        displayName: String,
        age: Long,
        pronouns: String,
        orientation: String,
        city: String,
        bio: String,
        photoBase64: String?,
        hideLocation: Boolean,
        showOnline: Boolean
    ) {
        viewModelScope.launch {
            repository.updateProfile(displayName, age, pronouns, orientation, city, bio, photoBase64, hideLocation, showOnline)
                .onSuccess { notify("Profile saved.") }
                .onFailure { notify(it.message ?: "Failed to update profile.") }
        }
    }

    fun updateLocation(lat: Double, lon: Double, geohash: String) {
        viewModelScope.launch {
            repository.updateLocation(lat, lon, geohash)
                .onSuccess { notify("Nearby location updated.") }
                .onFailure { notify(it.message ?: "Failed to update location.") }
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateNotifications(enabled)
                .onSuccess { notify(if (enabled) "Notifications enabled." else "Notifications muted.") }
                .onFailure { notify(it.message ?: "Failed to update notifications.") }
        }
    }

    fun blockUser(targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.blockUser(targetUid)
                .onSuccess { notify("Blocked $targetName.") }
                .onFailure { notify(it.message ?: "Could not block user.") }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            repository.unblockUser(targetUid)
                .onSuccess { notify("User unblocked.") }
                .onFailure { notify(it.message ?: "Could not unblock user.") }
        }
    }

    fun submitReport(targetId: String, targetType: String, reason: String) {
        viewModelScope.launch {
            repository.submitReport(targetId, targetType, reason)
                .onSuccess { notify("Report sent. Thank you for keeping Qora safe.") }
                .onFailure { notify(it.message ?: "Could not send report.") }
        }
    }

    fun sendGift(
        gift: GiftItem,
        recipientUid: String,
        recipientName: String,
        context: String,
        targetId: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        val me = currentProfile() ?: run {
            notify("Please finish setting up your profile first.")
            return
        }
        viewModelScope.launch {
            repository.sendGift(gift, me, recipientUid, recipientName, context, targetId)
                .onSuccess {
                    _lastGiftBurst.value = gift
                    notify("Sent ${gift.emoji} ${gift.name} to $recipientName!")
                    onSuccess()
                }
                .onFailure {
                    notify(it.message ?: "Could not send gift.")
                }
        }
    }

    fun claimDailyCheckIn() {
        viewModelScope.launch {
            repository.claimDailyCheckIn()
                .onSuccess { bonus -> notify("Claimed +$bonus daily coins!") }
                .onFailure { notify(it.message ?: "Already claimed today.") }
        }
    }

    fun recordGameReward(coins: Long, label: String) {
        viewModelScope.launch {
            repository.recordGameReward(coins)
                .onSuccess {
                    notify(if (coins > 0) "$label · +$coins coins!" else label)
                }
                .onFailure { notify(it.message ?: "Could not save game reward.") }
        }
    }

    fun openChat(peer: PublicProfile, onOpened: (ChatThread) -> Unit) {
        val me = currentProfile() ?: run {
            notify("Please complete your profile first.")
            return
        }
        viewModelScope.launch {
            repository.getOrCreateChatThread(me, peer)
                .onSuccess(onOpened)
                .onFailure { notify(it.message ?: "Could not open chat.") }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAccountDataAndAuth()
                .onSuccess {
                    notify("Account deleted.")
                    onDeleted()
                }
                .onFailure {
                    notify(it.message ?: "Please sign in again before deleting your account.")
                }
        }
    }

    private suspend inline fun emitErrorOrRethrow(
        error: Throwable,
        fallback: String,
        crossinline emitError: suspend (UiState.Error) -> Unit
    ) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        emitError(UiState.Error(unwrapFirestoreMessage(fsError ?: error, fallback)))
    }
}
