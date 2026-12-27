package com.example.qluvx.data

import android.content.Context
import com.example.qluvx.R
import com.example.qluvx.model.ChatMessage
import com.example.qluvx.model.ChatThread
import com.example.qluvx.model.CommunityPost
import com.example.qluvx.model.GiftItem
import com.example.qluvx.model.LiveStream
import com.example.qluvx.model.PostComment
import com.example.qluvx.model.PublicProfile
import com.example.qluvx.model.RoomMessage
import com.example.qluvx.model.StreamComment
import com.example.qluvx.model.UserAccount
import com.example.qluvx.model.VoiceRoom
import com.example.qluvx.model.VoiceSeat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

class QoraRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    private fun currentEmail(): String = auth.currentUser?.email.orEmpty()

    private fun chatDocId(uidA: String, uidB: String): String {
        return if (uidA <= uidB) "${uidA}_$uidB" else "${uidB}_$uidA"
    }

    // ---- Observations ----

    fun observeMyProfile(uid: String): Flow<PublicProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "publicProfiles/$uid"
        emitAll(
            db.collection("publicProfiles").document(uid)
                .snapshots()
                .map { it.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.GET, path)
                    throw e
                }
        )
    }

    fun observeMyAccount(uid: String): Flow<UserAccount?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.GET, path)
                    throw e
                }
        )
    }

    fun observeNearbyProfiles(geohashPrefix: String = ""): Flow<List<PublicProfile>> = flow {
        val uid = requireUserId()
        val path = "publicProfiles"
        val query: Query = if (geohashPrefix.isNotBlank()) {
            db.collection(path)
                .orderBy("geohash")
                .startAt(geohashPrefix)
                .endAt(geohashPrefix + "\uf8ff")
                .limit(60)
        } else {
            db.collection(path)
                .limit(60)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.uid != uid }
                }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    fun observeVoiceRooms(): Flow<List<VoiceRoom>> = flow {
        val uid = requireUserId()
        val path = "voiceRooms"
        emitAll(
            db.collection(path)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { it.toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    fun observeRoomSeats(roomId: String): Flow<List<VoiceSeat>> = flow {
        val uid = requireUserId()
        val path = "voiceRooms/$roomId/seats"
        emitAll(
            db.collection("voiceRooms").document(roomId).collection("seats")
                .orderBy("seatIndex")
                .snapshots()
                .map { it.toObjects(VoiceSeat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>> = flow {
        val uid = requireUserId()
        val path = "voiceRooms/$roomId/messages"
        emitAll(
            db.collection("voiceRooms").document(roomId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(80)
                .snapshots()
                .map { it.toObjects(RoomMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    fun observeLiveStreams(): Flow<List<LiveStream>> = flow {
        val uid = requireUserId()
        val path = "liveStreams"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveStream::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    fun observeStreamComments(streamId: String): Flow<List<StreamComment>> = flow {
        val uid = requireUserId()
        val path = "liveStreams/$streamId/comments"
        emitAll(
            db.collection("liveStreams").document(streamId).collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(60)
                .snapshots()
                .map { it.toObjects(StreamComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    fun observeCommunityPosts(): Flow<List<CommunityPost>> = flow {
        val uid = requireUserId()
        val path = "communityPosts"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { it.toObjects(CommunityPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    fun observePostComments(postId: String): Flow<List<PostComment>> = flow {
        val uid = requireUserId()
        val path = "communityPosts/$postId/comments"
        emitAll(
            db.collection("communityPosts").document(postId).collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(60)
                .snapshots()
                .map { it.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    fun observeChatThreads(): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    fun observeChatMessages(chatId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    if (auth.currentUser?.uid == uid) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    // ---- Onboarding & Profile Mutations ----

    suspend fun createInitialProfile(
        displayName: String,
        age: Long,
        pronouns: String,
        orientation: String,
        city: String,
        bio: String,
        photoBase64: String,
        latitude: Double? = null,
        longitude: Double? = null,
        geohash: String? = null
    ): Result<Unit> = runCatchingFs(OperationType.CREATE, "publicProfiles") {
        val uid = requireUserId()
        val trimmedName = displayName.trim().take(40)
        require(trimmedName.length >= 2) { "Display name must be at least 2 characters." }
        require(age in 18L..99L) { "You must be 18 or older to join Qora." }

        val publicMap = mutableMapOf<String, Any>(
            "uid" to uid,
            "displayName" to trimmedName,
            "age" to age,
            "pronouns" to pronouns.trim().ifBlank { "They/Them" }.take(24),
            "orientation" to orientation.trim().take(32),
            "bio" to bio.trim().take(260),
            "city" to city.trim().take(50),
            "photoBase64" to photoBase64.take(180_000),
            "hideLocation" to false,
            "showOnline" to true,
            "online" to true,
            "vip" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (latitude != null && longitude != null && !geohash.isNullOrBlank()) {
            publicMap["latitude"] = latitude
            publicMap["longitude"] = longitude
            publicMap["geohash"] = geohash.take(12)
        }

        val accountMap = mutableMapOf<String, Any>(
            "uid" to uid,
            "email" to currentEmail().take(160),
            "ageVerified18" to true,
            "coins" to 500L,
            "gamesPlayed" to 0L,
            "giftsSent" to 0L,
            "lastCheckInDate" to "",
            "notificationsEnabled" to true,
            "blockedUids" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        val batch = db.batch()
        batch.set(db.collection("publicProfiles").document(uid), publicMap)
        batch.set(db.collection("users").document(uid), accountMap)
        batch.commit().await()
    }

    suspend fun updateProfile(
        displayName: String,
        age: Long,
        pronouns: String,
        orientation: String,
        city: String,
        bio: String,
        photoBase64: String? = null,
        hideLocation: Boolean,
        showOnline: Boolean
    ): Result<Unit> = runCatchingFs(OperationType.UPDATE, "publicProfiles") {
        val uid = requireUserId()
        val trimmedName = displayName.trim().take(40)
        require(trimmedName.length >= 2) { "Display name must be at least 2 characters." }
        require(age in 18L..99L) { "Age must be between 18 and 99." }

        val updates = mutableMapOf<String, Any>(
            "displayName" to trimmedName,
            "age" to age,
            "pronouns" to pronouns.trim().ifBlank { "They/Them" }.take(24),
            "orientation" to orientation.trim().take(32),
            "city" to city.trim().take(50),
            "bio" to bio.trim().take(260),
            "hideLocation" to hideLocation,
            "showOnline" to showOnline,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (photoBase64 != null) {
            updates["photoBase64"] = photoBase64.take(180_000)
        }
        db.collection("publicProfiles").document(uid).update(updates).await()
    }

    suspend fun updateLocation(lat: Double, lon: Double, geohash: String): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "publicProfiles") {
            val uid = requireUserId()
            db.collection("publicProfiles").document(uid).update(
                mapOf(
                    "latitude" to lat,
                    "longitude" to lon,
                    "geohash" to geohash.take(12),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun setOnlinePresence(online: Boolean): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "publicProfiles") {
            val uid = auth.currentUser?.uid ?: return@runCatchingFs
            db.collection("publicProfiles").document(uid).update(
                mapOf(
                    "online" to online,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun updateNotifications(enabled: Boolean): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "users") {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "notificationsEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun blockUser(targetUid: String): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "users") {
            val uid = requireUserId()
            if (targetUid.isBlank() || targetUid == uid) return@runCatchingFs
            db.collection("users").document(uid).update(
                mapOf(
                    "blockedUids" to FieldValue.arrayUnion(targetUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun unblockUser(targetUid: String): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "users") {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "blockedUids" to FieldValue.arrayRemove(targetUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun submitReport(targetId: String, targetType: String, reason: String): Result<Unit> =
        runCatchingFs(OperationType.CREATE, "reports") {
            val uid = requireUserId()
            val cleanReason = reason.trim().take(200)
            require(cleanReason.length >= 3) { "Please provide a brief reason." }
            db.collection("reports").document().set(
                mapOf(
                    "reporterUid" to uid,
                    "targetId" to targetId.take(128),
                    "targetType" to targetType,
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun deleteAccountDataAndAuth(): Result<Unit> =
        runCatchingFs(OperationType.DELETE, "users") {
            val user = auth.currentUser ?: throw IllegalStateException("Not signed in.")
            val uid = user.uid
            val batch = db.batch()
            batch.delete(db.collection("publicProfiles").document(uid))
            batch.delete(db.collection("users").document(uid))
            batch.commit().await()
            user.delete().await()
        }

    // ---- Voice Rooms ----

    suspend fun createVoiceRoom(
        title: String,
        category: String,
        theme: String,
        me: PublicProfile
    ): Result<String> = runCatchingFsWithReturn(OperationType.CREATE, "voiceRooms") {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(60)
        require(cleanTitle.length >= 2) { "Room title must be at least 2 characters." }
        val roomRef = db.collection("voiceRooms").document()
        val batch = db.batch()
        batch.set(
            roomRef,
            mapOf(
                "title" to cleanTitle,
                "category" to category.take(24),
                "theme" to theme.take(16),
                "hostUid" to uid,
                "hostName" to me.displayName.ifBlank { "Host" }.take(40),
                "hostPhotoBase64" to me.photoBase64.take(180_000),
                "listenerCount" to 1L,
                "giftTotal" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        for (i in 0..7) {
            val isHost = i == 0
            batch.set(
                roomRef.collection("seats").document(i.toString()),
                mapOf(
                    "seatIndex" to i.toLong(),
                    "occupantUid" to if (isHost) uid else "",
                    "occupantName" to if (isHost) me.displayName.ifBlank { "Host" }.take(40) else "",
                    "occupantPhotoBase64" to if (isHost) me.photoBase64.take(180_000) else "",
                    "muted" to false,
                    "locked" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.set(
            roomRef.collection("messages").document(),
            mapOf(
                "senderUid" to uid,
                "senderName" to me.displayName.ifBlank { "Host" }.take(40),
                "text" to "opened the room — tap any open seat to join!",
                "type" to "system",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        roomRef.id
    }

    suspend fun joinSeat(roomId: String, seatIndex: Int, me: PublicProfile): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "voiceRooms/$roomId/seats/$seatIndex") {
            val uid = requireUserId()
            db.collection("voiceRooms").document(roomId)
                .collection("seats").document(seatIndex.toString())
                .set(
                    mapOf(
                        "seatIndex" to seatIndex.toLong(),
                        "occupantUid" to uid,
                        "occupantName" to me.displayName.ifBlank { "Guest" }.take(40),
                        "occupantPhotoBase64" to me.photoBase64.take(180_000),
                        "muted" to false,
                        "locked" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    suspend fun leaveSeat(roomId: String, seatIndex: Int): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "voiceRooms/$roomId/seats/$seatIndex") {
            requireUserId()
            db.collection("voiceRooms").document(roomId)
                .collection("seats").document(seatIndex.toString())
                .update(
                    mapOf(
                        "occupantUid" to "",
                        "occupantName" to "",
                        "occupantPhotoBase64" to "",
                        "muted" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    suspend fun toggleSeatMute(roomId: String, seatIndex: Int, muted: Boolean): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "voiceRooms/$roomId/seats/$seatIndex") {
            requireUserId()
            db.collection("voiceRooms").document(roomId)
                .collection("seats").document(seatIndex.toString())
                .update(
                    mapOf(
                        "muted" to muted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    suspend fun toggleSeatLock(roomId: String, seatIndex: Int, locked: Boolean): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "voiceRooms/$roomId/seats/$seatIndex") {
            requireUserId()
            db.collection("voiceRooms").document(roomId)
                .collection("seats").document(seatIndex.toString())
                .update(
                    mapOf(
                        "locked" to locked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    suspend fun sendRoomMessage(roomId: String, senderName: String, text: String, type: String = "text"): Result<Unit> =
        runCatchingFs(OperationType.CREATE, "voiceRooms/$roomId/messages") {
            val uid = requireUserId()
            val clean = text.trim().take(300)
            require(clean.isNotEmpty())
            db.collection("voiceRooms").document(roomId)
                .collection("messages").document()
                .set(
                    mapOf(
                        "senderUid" to uid,
                        "senderName" to senderName.ifBlank { "Member" }.take(40),
                        "text" to clean,
                        "type" to type,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    suspend fun updateRoomTheme(roomId: String, theme: String): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "voiceRooms/$roomId") {
            requireUserId()
            db.collection("voiceRooms").document(roomId).update(
                mapOf(
                    "theme" to theme,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    // ---- Live Streams ----

    suspend fun startLiveStream(title: String, category: String, me: PublicProfile): Result<String> =
        runCatchingFsWithReturn(OperationType.CREATE, "liveStreams") {
            val uid = requireUserId()
            val clean = title.trim().take(80)
            require(clean.length >= 2) { "Stream title must be at least 2 characters." }
            val ref = db.collection("liveStreams").document()
            ref.set(
                mapOf(
                    "title" to clean,
                    "category" to category.take(24),
                    "hostUid" to uid,
                    "hostName" to me.displayName.ifBlank { "Creator" }.take(40),
                    "hostPronouns" to me.pronouns.take(24),
                    "hostPhotoBase64" to me.photoBase64.take(180_000),
                    "active" to true,
                    "viewerCount" to 1L,
                    "likeCount" to 0L,
                    "giftTotal" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            ref.id
        }

    suspend fun endLiveStream(streamId: String): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "liveStreams/$streamId") {
            requireUserId()
            db.collection("liveStreams").document(streamId).update(
                mapOf("active" to false, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun likeLiveStream(streamId: String): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "liveStreams/$streamId") {
            requireUserId()
            db.collection("liveStreams").document(streamId).update(
                mapOf(
                    "likeCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun sendStreamComment(streamId: String, senderName: String, text: String, type: String = "text"): Result<Unit> =
        runCatchingFs(OperationType.CREATE, "liveStreams/$streamId/comments") {
            val uid = requireUserId()
            val clean = text.trim().take(260)
            require(clean.isNotEmpty())
            db.collection("liveStreams").document(streamId)
                .collection("comments").document()
                .set(
                    mapOf(
                        "senderUid" to uid,
                        "senderName" to senderName.ifBlank { "Viewer" }.take(40),
                        "text" to clean,
                        "type" to type,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    // ---- Community Live Posts ----

    suspend fun createPost(caption: String, tag: String, photoBase64: String, me: PublicProfile): Result<Unit> =
        runCatchingFs(OperationType.CREATE, "communityPosts") {
            val uid = requireUserId()
            val cleanCaption = caption.trim().take(600)
            require(cleanCaption.isNotEmpty() || photoBase64.isNotEmpty()) { "Write something or attach a photo." }
            db.collection("communityPosts").document().set(
                mapOf(
                    "authorUid" to uid,
                    "authorName" to me.displayName.ifBlank { "Member" }.take(40),
                    "authorPronouns" to me.pronouns.take(24),
                    "authorPhotoBase64" to me.photoBase64.take(180_000),
                    "caption" to cleanCaption,
                    "photoBase64" to photoBase64.take(180_000),
                    "tag" to tag.ifBlank { "Moment" }.take(24),
                    "likeCount" to 0L,
                    "commentCount" to 0L,
                    "giftCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun likePost(postId: String): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "communityPosts/$postId") {
            requireUserId()
            db.collection("communityPosts").document(postId).update(
                mapOf(
                    "likeCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun addPostComment(postId: String, authorName: String, text: String): Result<Unit> =
        runCatchingFs(OperationType.CREATE, "communityPosts/$postId/comments") {
            val uid = requireUserId()
            val clean = text.trim().take(300)
            require(clean.isNotEmpty())
            val postRef = db.collection("communityPosts").document(postId)
            val batch = db.batch()
            batch.set(
                postRef.collection("comments").document(),
                mapOf(
                    "authorUid" to uid,
                    "authorName" to authorName.ifBlank { "Member" }.take(40),
                    "text" to clean,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "commentCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        }

    // ---- Private 1-on-1 Messages ----

    suspend fun getOrCreateChatThread(me: PublicProfile, peer: PublicProfile): Result<ChatThread> =
        runCatchingFsWithReturn(OperationType.WRITE, "chats") {
            val uid = requireUserId()
            val chatId = chatDocId(uid, peer.uid)
            val ref = db.collection("chats").document(chatId)
            val snap = ref.get().await()
            if (snap.exists()) {
                snap.toObject(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: ChatThread(id = chatId, participantUids = listOf(uid, peer.uid))
            } else {
                val participants = listOf(uid, peer.uid).sorted()
                val names = mapOf(uid to me.displayName, peer.uid to peer.displayName)
                val photos = mapOf(uid to me.photoBase64, peer.uid to peer.photoBase64)
                ref.set(
                    mapOf(
                        "participantUids" to participants,
                        "participantNames" to names,
                        "participantPhotos" to photos,
                        "lastMessage" to "Say hello!",
                        "lastSenderUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                ChatThread(
                    id = chatId,
                    participantUids = participants,
                    participantNames = names,
                    participantPhotos = photos,
                    lastMessage = "Say hello!",
                    lastSenderUid = uid
                )
            }
        }

    suspend fun sendChatMessage(
        chat: ChatThread,
        senderName: String,
        text: String,
        photoBase64: String = "",
        type: String = "text"
    ): Result<Unit> = runCatchingFs(OperationType.CREATE, "chats/${chat.id}/messages") {
        val uid = requireUserId()
        val cleanText = text.trim().take(600)
        val preview = when (type) {
            "photo" -> "📷 Photo"
            "gift" -> cleanText.take(200)
            else -> cleanText.take(200)
        }
        val chatRef = db.collection("chats").document(chat.id)
        val msgPayload = mutableMapOf<String, Any>(
            "participantUids" to chat.participantUids,
            "senderUid" to uid,
            "senderName" to senderName.ifBlank { "Member" }.take(40),
            "text" to cleanText,
            "type" to type,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (photoBase64.isNotBlank()) {
            msgPayload["photoBase64"] = photoBase64.take(180_000)
        }
        val batch = db.batch()
        batch.set(chatRef.collection("messages").document(), msgPayload)
        batch.update(
            chatRef,
            mapOf(
                "lastMessage" to preview,
                "lastSenderUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    // ---- Gift Box, Coins & Games ----

    suspend fun sendGift(
        gift: GiftItem,
        sender: PublicProfile,
        recipientUid: String,
        recipientName: String,
        context: String,
        targetId: String? = null
    ): Result<Unit> = runCatchingFs(OperationType.WRITE, "gifts") {
        val uid = requireUserId()
        val accountRef = db.collection("users").document(uid)
        val snap = accountRef.get().await()
        val currentCoins = snap.getLong("coins") ?: 0L
        val currentGiftsSent = snap.getLong("giftsSent") ?: 0L
        require(currentCoins >= gift.coinCost) {
            "Not enough coins. Play a quick game or claim your daily bonus!"
        }

        val batch = db.batch()
        batch.update(
            accountRef,
            mapOf(
                "coins" to (currentCoins - gift.coinCost),
                "giftsSent" to (currentGiftsSent + 1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("gifts").document(),
            mapOf(
                "senderUid" to uid,
                "senderName" to sender.displayName.ifBlank { "Member" }.take(40),
                "recipientUid" to recipientUid.ifBlank { uid }.take(128),
                "recipientName" to recipientName.ifBlank { "Qora" }.take(40),
                "giftId" to gift.id,
                "giftName" to gift.name,
                "coinCost" to gift.coinCost,
                "context" to context.take(40),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        when (context) {
            "voice_room" -> if (!targetId.isNullOrBlank()) {
                val roomRef = db.collection("voiceRooms").document(targetId)
                batch.update(roomRef, mapOf("giftTotal" to FieldValue.increment(gift.coinCost), "updatedAt" to FieldValue.serverTimestamp()))
                batch.set(
                    roomRef.collection("messages").document(),
                    mapOf(
                        "senderUid" to uid,
                        "senderName" to sender.displayName.ifBlank { "Member" }.take(40),
                        "text" to "sent ${gift.emoji} ${gift.name} to $recipientName (+${gift.coinCost}c)",
                        "type" to "gift",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            "live_stream" -> if (!targetId.isNullOrBlank()) {
                val streamRef = db.collection("liveStreams").document(targetId)
                batch.update(streamRef, mapOf("giftTotal" to FieldValue.increment(gift.coinCost), "updatedAt" to FieldValue.serverTimestamp()))
                batch.set(
                    streamRef.collection("comments").document(),
                    mapOf(
                        "senderUid" to uid,
                        "senderName" to sender.displayName.ifBlank { "Member" }.take(40),
                        "text" to "sent ${gift.emoji} ${gift.name}!",
                        "type" to "gift",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            "post" -> if (!targetId.isNullOrBlank()) {
                val postRef = db.collection("communityPosts").document(targetId)
                batch.update(postRef, mapOf("giftCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
            }
        }
        batch.commit().await()
    }

    suspend fun claimDailyCheckIn(): Result<Long> = runCatchingFsWithReturn(OperationType.UPDATE, "users") {
        val uid = requireUserId()
        val today = LocalDate.now().toString()
        val ref = db.collection("users").document(uid)
        val snap = ref.get().await()
        val last = snap.getString("lastCheckInDate").orEmpty()
        require(last != today) { "Daily check-in already claimed today! Come back tomorrow." }
        val coins = snap.getLong("coins") ?: 0L
        val bonus = 50L
        ref.update(
            mapOf(
                "coins" to (coins + bonus),
                "lastCheckInDate" to today,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        bonus
    }

    suspend fun recordGameReward(coinsEarned: Long): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "users") {
            val uid = requireUserId()
            val capped = coinsEarned.coerceIn(0L, 50L)
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            val coins = snap.getLong("coins") ?: 0L
            val played = snap.getLong("gamesPlayed") ?: 0L
            ref.update(
                mapOf(
                    "coins" to (coins + capped),
                    "gamesPlayed" to (played + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    // ---- Helpers ----

    private suspend inline fun runCatchingFs(
        op: OperationType,
        path: String,
        crossinline block: suspend () -> Unit
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(Exception(unwrapFirestoreMessage(e, "Request failed. Please try again.")))
    }

    private suspend inline fun <T> runCatchingFsWithReturn(
        op: OperationType,
        path: String,
        crossinline block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(Exception(unwrapFirestoreMessage(e, "Request failed. Please try again.")))
    }
}
