package com.example.qluvx.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val age: Long = 18L,
    val pronouns: String = "They/Them",
    val orientation: String = "",
    val bio: String = "",
    val city: String = "",
    val photoBase64: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val geohash: String = "",
    val hideLocation: Boolean = false,
    val showOnline: Boolean = true,
    val online: Boolean = false,
    val vip: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val ageVerified18: Boolean = false,
    val coins: Long = 500L,
    val gamesPlayed: Long = 0L,
    val giftsSent: Long = 0L,
    val lastCheckInDate: String = "",
    val notificationsEnabled: Boolean = true,
    val blockedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceRoom(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "Hangout",
    val theme: String = "aurora",
    val hostUid: String = "",
    val hostName: String = "",
    val hostPhotoBase64: String = "",
    val listenerCount: Long = 1L,
    val giftTotal: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceSeat(
    @DocumentId val id: String = "",
    val seatIndex: Long = 0L,
    val occupantUid: String = "",
    val occupantName: String = "",
    val occupantPhotoBase64: String = "",
    val muted: Boolean = false,
    val locked: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val type: String = "text",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveStream(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "Chat",
    val hostUid: String = "",
    val hostName: String = "",
    val hostPronouns: String = "",
    val hostPhotoBase64: String = "",
    val active: Boolean = true,
    val viewerCount: Long = 1L,
    val likeCount: Long = 0L,
    val giftTotal: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StreamComment(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val type: String = "text",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorPronouns: String = "",
    val authorPhotoBase64: String = "",
    val caption: String = "",
    val photoBase64: String = "",
    val tag: String = "Moment",
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val giftCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val photoBase64: String = "",
    val type: String = "text",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GiftItem(
    val id: String,
    val name: String,
    val emoji: String,
    val coinCost: Long,
    val tagline: String
)

object GiftCatalog {
    val items = listOf(
        GiftItem("rose", "Rose", "🌹", 10L, "Warm hello"),
        GiftItem("spectrum_heart", "Spectrum Heart", "💖", 25L, "Pure pride"),
        GiftItem("disco", "Disco Ball", "🪩", 50L, "Party vibe"),
        GiftItem("crown", "Aura Crown", "👑", 100L, "Main character"),
        GiftItem("comet", "Neon Comet", "☄️", 250L, "Showstopper")
    )
}

@Keep
@IgnoreExtraProperties
data class GiftEvent(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val recipientUid: String = "",
    val recipientName: String = "",
    val giftId: String = "",
    val giftName: String = "",
    val coinCost: Long = 0L,
    val context: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
