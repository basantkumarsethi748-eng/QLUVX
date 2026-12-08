package com.example.qluvx.data;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.qluvx.model.DirectMessage;
import com.example.qluvx.model.MatchThread;
import com.example.qluvx.model.PartyRoom;
import com.example.qluvx.model.PartySeat;
import com.example.qluvx.model.PkBattle;
import com.example.qluvx.model.PkComment;
import com.example.qluvx.model.RoomMessage;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.util.VanityCatalog;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Real-time Velvet repository for:
 * 1) 1-on-1 Match Threads, Equipped Chat Bubbles & 5-Second Disappearing Photos
 * 2) 8-Seat Voice Party Room (seats with equipped Avatar Frames, speaking updates, Entrance Vehicles, Coin Gifts)
 * 3) Split-Screen Live PK Arena
 */
public class VelvetLiveRepository {

    public static final String MAIN_LOUNGE_ID = "main_lounge";
    public static final String ACTIVE_PK_ID = "active";
    public static final long PK_BOOST_COST = 20L;
    public static final long PK_BOOST_POINTS = 100L;

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(@NonNull String message);
    }

    private final Context appContext;
    private final FirebaseFirestore db;

    public VelvetLiveRepository(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.db = FirestoreProvider.getDb(this.appContext);
    }

    @Nullable
    private String getUid() {
        FirebaseUser user = FirestoreProvider.getAuth().getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    // ==================== 1-ON-1 MATCHES & 5S DISAPPEARING CHAT ====================

    public ListenerRegistration listenToMatches(@NonNull Callback<List<MatchThread>> callback) {
        String uid = getUid();
        if (uid == null) {
            callback.onSuccess(new ArrayList<>());
            return null;
        }
        return db.collection("matches")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        callback.onError(FirestoreErrorHandler.handle(appContext, e, "matches", "list"));
                        return;
                    }
                    List<MatchThread> threads = new ArrayList<>();
                    if (snap != null) {
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            MatchThread t = doc.toObject(MatchThread.class);
                            if (t != null) {
                                t.matchId = doc.getId();
                                threads.add(t);
                            }
                        }
                    }
                    Collections.sort(threads, (a, b) -> {
                        long ta = a.updatedAt != null ? a.updatedAt.getSeconds() : 0;
                        long tb = b.updatedAt != null ? b.updatedAt.getSeconds() : 0;
                        return Long.compare(tb, ta);
                    });
                    callback.onSuccess(threads);
                });
    }

    public ListenerRegistration listenToDirectMessages(
            @NonNull String matchId,
            @NonNull Callback<List<DirectMessage>> callback
    ) {
        String uid = getUid();
        if (uid == null) {
            callback.onSuccess(new ArrayList<>());
            return null;
        }
        return db.collection("matches").document(matchId)
                .collection("messages")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        callback.onError(FirestoreErrorHandler.handle(
                                appContext, e, "matches/" + matchId + "/messages", "list"));
                        return;
                    }
                    List<DirectMessage> list = new ArrayList<>();
                    if (snap != null) {
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            DirectMessage m = doc.toObject(DirectMessage.class);
                            if (m != null) {
                                m.messageId = doc.getId();
                                list.add(m);
                            }
                        }
                    }
                    Collections.sort(list, (a, b) -> {
                        long ta = a.createdAt != null ? a.createdAt.toDate().getTime() : Long.MAX_VALUE;
                        long tb = b.createdAt != null ? b.createdAt.toDate().getTime() : Long.MAX_VALUE;
                        return Long.compare(ta, tb);
                    });
                    callback.onSuccess(list);
                });
    }

    public void sendTextMessage(
            @NonNull String matchId,
            @NonNull List<String> memberUids,
            @NonNull String senderName,
            @NonNull String text,
            @NonNull String bubbleId,
            @NonNull Callback<Void> callback
    ) {
        String uid = getUid();
        if (uid == null) {
            callback.onError("Not signed in.");
            return;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return;
        if (trimmed.length() > 500) trimmed = trimmed.substring(0, 500);

        Map<String, Object> msg = new HashMap<>();
        msg.put("senderId", uid);
        msg.put("senderName", trimLimit(senderName, 40));
        msg.put("memberUids", memberUids);
        msg.put("type", "text");
        msg.put("text", trimmed);
        msg.put("photoBase64", "");
        msg.put("bubbleId", trimLimit(bubbleId, 40));
        msg.put("expired", false);
        msg.put("createdAt", FieldValue.serverTimestamp());

        Map<String, Object> threadUpdate = new HashMap<>();
        threadUpdate.put("lastMessage", trimLimit(trimmed, 300));
        threadUpdate.put("lastSenderName", trimLimit(senderName, 50));
        threadUpdate.put("updatedAt", FieldValue.serverTimestamp());

        WriteBatch batch = db.batch();
        DocumentReference msgRef = db.collection("matches").document(matchId).collection("messages").document();
        batch.set(msgRef, msg);
        batch.update(db.collection("matches").document(matchId), threadUpdate);
        batch.commit()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "matches/" + matchId + "/messages", "create")));
    }

    public void sendDisappearingPhoto(
            @NonNull String matchId,
            @NonNull List<String> memberUids,
            @NonNull String senderName,
            @NonNull String photoBase64,
            @NonNull Callback<Void> callback
    ) {
        String uid = getUid();
        if (uid == null) {
            callback.onError("Not signed in.");
            return;
        }
        Map<String, Object> msg = new HashMap<>();
        msg.put("senderId", uid);
        msg.put("senderName", trimLimit(senderName, 40));
        msg.put("memberUids", memberUids);
        msg.put("type", "disappearing");
        msg.put("text", "Sent a 5-second disappearing photo");
        msg.put("photoBase64", photoBase64);
        msg.put("bubbleId", "");
        msg.put("expired", false);
        msg.put("createdAt", FieldValue.serverTimestamp());

        Map<String, Object> threadUpdate = new HashMap<>();
        threadUpdate.put("lastMessage", "5s Disappearing Photo");
        threadUpdate.put("lastSenderName", trimLimit(senderName, 50));
        threadUpdate.put("updatedAt", FieldValue.serverTimestamp());

        WriteBatch batch = db.batch();
        DocumentReference msgRef = db.collection("matches").document(matchId).collection("messages").document();
        batch.set(msgRef, msg);
        batch.update(db.collection("matches").document(matchId), threadUpdate);
        batch.commit()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "matches/" + matchId + "/messages", "create")));
    }

    public void expireDisappearingPhoto(
            @NonNull String matchId,
            @NonNull String messageId,
            @NonNull Callback<Void> callback
    ) {
        Map<String, Object> update = new HashMap<>();
        update.put("expired", true);
        update.put("photoBase64", "");

        db.collection("matches").document(matchId)
                .collection("messages").document(messageId)
                .update(update)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "matches/" + matchId + "/messages/" + messageId, "update")));
    }

    // ==================== 8-SEAT VOICE PARTY ROOM ====================

    public void ensureMainLoungeExists() {
        DocumentReference roomRef = db.collection("rooms").document(MAIN_LOUNGE_ID);
        roomRef.get().addOnSuccessListener(doc -> {
            if (!doc.exists()) {
                WriteBatch batch = db.batch();
                Map<String, Object> room = new HashMap<>();
                room.put("title", "Velvet Midnight Lounge");
                room.put("theme", "obsidian");
                room.put("updatedAt", FieldValue.serverTimestamp());
                batch.set(roomRef, room);

                for (int i = 1; i <= 8; i++) {
                    batch.set(roomRef.collection("seats").document("seat_" + i), emptySeatMap(i));
                }
                batch.commit();
            }
        });
    }

    public ListenerRegistration listenToPartyRoom(@NonNull Callback<PartyRoom> callback) {
        return db.collection("rooms").document(MAIN_LOUNGE_ID)
                .addSnapshotListener((doc, e) -> {
                    if (e != null) {
                        callback.onError(FirestoreErrorHandler.handle(appContext, e, "rooms/" + MAIN_LOUNGE_ID, "get"));
                        return;
                    }
                    if (doc != null && doc.exists()) {
                        PartyRoom r = doc.toObject(PartyRoom.class);
                        if (r != null) callback.onSuccess(r);
                    }
                });
    }

    public void updateRoomTheme(@NonNull String theme, @NonNull Callback<Void> callback) {
        String safeTheme = ("neon".equals(theme) || "gold".equals(theme)) ? theme : "obsidian";
        Map<String, Object> update = new HashMap<>();
        update.put("title", "Velvet Midnight Lounge");
        update.put("theme", safeTheme);
        update.put("updatedAt", FieldValue.serverTimestamp());
        db.collection("rooms").document(MAIN_LOUNGE_ID).set(update)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "rooms/" + MAIN_LOUNGE_ID, "update")));
    }

    public ListenerRegistration listenToPartySeats(@NonNull Callback<List<PartySeat>> callback) {
        return db.collection("rooms").document(MAIN_LOUNGE_ID)
                .collection("seats")
                .orderBy("seatIndex", Query.Direction.ASCENDING)
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        callback.onError(FirestoreErrorHandler.handle(appContext, e, "rooms/" + MAIN_LOUNGE_ID + "/seats", "list"));
                        return;
                    }
                    List<PartySeat> seats = new ArrayList<>();
                    if (snap != null) {
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            PartySeat seat = doc.toObject(PartySeat.class);
                            if (seat != null) seats.add(seat);
                        }
                    }
                    if (seats.isEmpty()) {
                        for (int i = 1; i <= 8; i++) {
                            PartySeat placeholder = new PartySeat();
                            placeholder.seatIndex = i;
                            seats.add(placeholder);
                        }
                    }
                    callback.onSuccess(seats);
                });
    }

    public void claimSeat(
            int seatIndex,
            @NonNull VelvetUser user,
            @Nullable Integer previousSeatIndex,
            @NonNull Callback<Void> callback
    ) {
        DocumentReference seatsCol = db.collection("rooms").document(MAIN_LOUNGE_ID);
        DocumentReference targetSeatRef = seatsCol.collection("seats").document("seat_" + seatIndex);

        db.runTransaction(tx -> {
            DocumentSnapshot targetDoc = tx.get(targetSeatRef);
            if (targetDoc.exists()) {
                String currentOccupant = targetDoc.getString("userId");
                if (currentOccupant != null && !currentOccupant.isEmpty() && !currentOccupant.equals(user.uid)) {
                    throw new IllegalStateException("Seat is already occupied.");
                }
            }
            if (previousSeatIndex != null && previousSeatIndex != seatIndex) {
                DocumentReference prevRef = seatsCol.collection("seats").document("seat_" + previousSeatIndex);
                DocumentSnapshot prevDoc = tx.get(prevRef);
                if (prevDoc.exists() && user.uid.equals(prevDoc.getString("userId"))) {
                    tx.set(prevRef, emptySeatMap(previousSeatIndex));
                }
            }
            Map<String, Object> claimed = new HashMap<>();
            claimed.put("seatIndex", seatIndex);
            claimed.put("userId", user.uid);
            claimed.put("displayName", trimLimit(user.displayName, 40));
            claimed.put("pronouns", trimLimit(user.pronouns, 30));
            claimed.put("photoBase64", user.photoBase64 != null ? user.photoBase64 : "");
            claimed.put("frameId", user.getEquippedFrame());
            claimed.put("muted", false);
            claimed.put("speaking", false);
            claimed.put("updatedAt", FieldValue.serverTimestamp());
            tx.set(targetSeatRef, claimed);
            return null;
        }).addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        e.getMessage() != null ? e.getMessage() : "Unable to join seat."));
    }

    public void toggleMuteSeat(int seatIndex, boolean newMuted, @NonNull Callback<Void> callback) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("muted", newMuted);
        updates.put("speaking", false);
        updates.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("rooms").document(MAIN_LOUNGE_ID)
                .collection("seats").document("seat_" + seatIndex)
                .update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "rooms/main_lounge/seats/seat_" + seatIndex, "update")));
    }

    public void updateSeatSpeakingState(int seatIndex, boolean isSpeaking) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("speaking", isSpeaking);
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection("rooms").document(MAIN_LOUNGE_ID)
                .collection("seats").document("seat_" + seatIndex)
                .update(updates);
    }

    public void leaveSeat(int seatIndex, @NonNull Callback<Void> callback) {
        db.collection("rooms").document(MAIN_LOUNGE_ID)
                .collection("seats").document("seat_" + seatIndex)
                .update(emptySeatMap(seatIndex))
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "rooms/main_lounge/seats/seat_" + seatIndex, "update")));
    }

    private Map<String, Object> emptySeatMap(int seatIndex) {
        Map<String, Object> seat = new HashMap<>();
        seat.put("seatIndex", seatIndex);
        seat.put("userId", "");
        seat.put("displayName", "");
        seat.put("pronouns", "");
        seat.put("photoBase64", "");
        seat.put("frameId", "");
        seat.put("muted", false);
        seat.put("speaking", false);
        seat.put("updatedAt", FieldValue.serverTimestamp());
        return seat;
    }

    public ListenerRegistration listenToRoomMessages(@NonNull Callback<List<RoomMessage>> callback) {
        return db.collection("rooms").document(MAIN_LOUNGE_ID)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(40)
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        callback.onError(FirestoreErrorHandler.handle(appContext, e, "rooms/main_lounge/messages", "list"));
                        return;
                    }
                    List<RoomMessage> list = new ArrayList<>();
                    if (snap != null) {
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            RoomMessage m = doc.toObject(RoomMessage.class);
                            if (m != null) {
                                m.messageId = doc.getId();
                                list.add(m);
                            }
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    public void sendRoomMessage(
            @NonNull String senderName,
            @NonNull String text,
            @NonNull String type,
            @NonNull Callback<Void> callback
    ) {
        String uid = getUid();
        if (uid == null) {
            callback.onError("Not signed in.");
            return;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return;

        Map<String, Object> msg = new HashMap<>();
        msg.put("senderId", uid);
        msg.put("senderName", trimLimit(senderName, 40));
        msg.put("text", trimLimit(trimmed, 300));
        msg.put("type", type);
        msg.put("giftName", "");
        msg.put("giftCoins", 0);
        msg.put("vehicleId", "");
        msg.put("createdAt", FieldValue.serverTimestamp());

        db.collection("rooms").document(MAIN_LOUNGE_ID)
                .collection("messages").add(msg)
                .addOnSuccessListener(ref -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "rooms/main_lounge/messages", "create")));
    }

    public void sendEntranceVehicle(@NonNull VelvetUser user) {
        String vehicleId = user.getEquippedVehicle();
        VanityCatalog.MallItem vehicle = VanityCatalog.findById(vehicleId);
        if (vehicle == null) return;

        Map<String, Object> msg = new HashMap<>();
        msg.put("senderId", user.uid);
        msg.put("senderName", trimLimit(user.displayName, 40));
        msg.put("text", "arrived in " + vehicle.name + "!");
        msg.put("type", "entrance");
        msg.put("giftName", "");
        msg.put("giftCoins", 0);
        msg.put("vehicleId", vehicle.id);
        msg.put("createdAt", FieldValue.serverTimestamp());

        db.collection("rooms").document(MAIN_LOUNGE_ID)
                .collection("messages").add(msg);
    }

    public void sendRoomGift(
            @NonNull VelvetUser sender,
            @NonNull String giftName,
            long coinCost,
            @NonNull Callback<Long> callback
    ) {
        DocumentReference userRef = db.collection("users").document(sender.uid);
        DocumentReference msgRef = db.collection("rooms").document(MAIN_LOUNGE_ID)
                .collection("messages").document();

        db.runTransaction(tx -> {
            DocumentSnapshot userSnap = tx.get(userRef);
            Long currentCoins = userSnap.getLong("coinsBalance");
            long balance = currentCoins != null ? currentCoins : 0L;
            if (balance < coinCost) {
                throw new IllegalStateException("Insufficient coins (" + balance + " available, " + coinCost + " needed).");
            }
            long updatedBalance = balance - coinCost;
            tx.update(userRef, "coinsBalance", updatedBalance, "updatedAt", FieldValue.serverTimestamp());

            Map<String, Object> msg = new HashMap<>();
            msg.put("senderId", sender.uid);
            msg.put("senderName", trimLimit(sender.displayName, 40));
            msg.put("text", "sent " + giftName + " (" + coinCost + " coins) to the room!");
            msg.put("type", "gift");
            msg.put("giftName", trimLimit(giftName, 40));
            msg.put("giftCoins", coinCost);
            msg.put("vehicleId", "");
            msg.put("createdAt", FieldValue.serverTimestamp());
            tx.set(msgRef, msg);
            return updatedBalance;
        }).addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(e -> callback.onError(
                        e.getMessage() != null ? e.getMessage() : "Gift failed."));
    }

    // ==================== LIVE PK ARENA ====================

    public void ensurePkBattleExists() {
        DocumentReference pkRef = db.collection("pk_battles").document(ACTIVE_PK_ID);
        pkRef.get().addOnSuccessListener(doc -> {
            if (!doc.exists()) {
                Map<String, Object> battle = new HashMap<>();
                battle.put("leftHostName", "Nova");
                battle.put("leftHostTag", "Obsidian Vinyl DJ");
                battle.put("rightHostName", "Kai");
                battle.put("rightHostTag", "Midnight Velvet Host");
                battle.put("leftScore", 0);
                battle.put("rightScore", 0);
                battle.put("roundEndsAtMs", System.currentTimeMillis() + 180_000L);
                battle.put("lastBoosterName", "");
                battle.put("lastBoostSide", "");
                battle.put("updatedAt", FieldValue.serverTimestamp());
                pkRef.set(battle);
            }
        });
    }

    public ListenerRegistration listenToPkBattle(@NonNull Callback<PkBattle> callback) {
        return db.collection("pk_battles").document(ACTIVE_PK_ID)
                .addSnapshotListener((doc, e) -> {
                    if (e != null) {
                        callback.onError(FirestoreErrorHandler.handle(appContext, e, "pk_battles/" + ACTIVE_PK_ID, "get"));
                        return;
                    }
                    if (doc != null && doc.exists()) {
                        PkBattle battle = doc.toObject(PkBattle.class);
                        if (battle != null) callback.onSuccess(battle);
                    }
                });
    }

    public void boostPkHost(
            @NonNull VelvetUser booster,
            @NonNull String side,
            @NonNull Callback<Long> callback
    ) {
        boolean isLeft = "left".equals(side);
        DocumentReference userRef = db.collection("users").document(booster.uid);
        DocumentReference pkRef = db.collection("pk_battles").document(ACTIVE_PK_ID);
        DocumentReference commentRef = pkRef.collection("comments").document();

        db.runTransaction(tx -> {
            DocumentSnapshot userSnap = tx.get(userRef);
            DocumentSnapshot pkSnap = tx.get(pkRef);
            Long currentCoins = userSnap.getLong("coinsBalance");
            long balance = currentCoins != null ? currentCoins : 0L;
            if (balance < PK_BOOST_COST) {
                throw new IllegalStateException("Need " + PK_BOOST_COST + " coins to boost (" + balance + " left).");
            }
            if (!pkSnap.exists()) {
                throw new IllegalStateException("PK Arena is initializing. Try again.");
            }
            long leftScore = pkSnap.getLong("leftScore") != null ? pkSnap.getLong("leftScore") : 0L;
            long rightScore = pkSnap.getLong("rightScore") != null ? pkSnap.getLong("rightScore") : 0L;
            String hostName = isLeft ? pkSnap.getString("leftHostName") : pkSnap.getString("rightHostName");

            long updatedBalance = balance - PK_BOOST_COST;
            tx.update(userRef, "coinsBalance", updatedBalance, "updatedAt", FieldValue.serverTimestamp());

            Map<String, Object> pkUpdate = new HashMap<>();
            pkUpdate.put("leftScore", isLeft ? leftScore + PK_BOOST_POINTS : leftScore);
            pkUpdate.put("rightScore", isLeft ? rightScore : rightScore + PK_BOOST_POINTS);
            pkUpdate.put("lastBoosterName", trimLimit(booster.displayName, 50));
            pkUpdate.put("lastBoostSide", isLeft ? "left" : "right");
            pkUpdate.put("updatedAt", FieldValue.serverTimestamp());
            tx.update(pkRef, pkUpdate);

            Map<String, Object> shoutout = new HashMap<>();
            shoutout.put("senderId", booster.uid);
            shoutout.put("senderName", trimLimit(booster.displayName, 40));
            shoutout.put("text", "boosted " + (hostName != null ? hostName : side) + " +100 pts!");
            shoutout.put("boostSide", isLeft ? "left" : "right");
            shoutout.put("createdAt", FieldValue.serverTimestamp());
            tx.set(commentRef, shoutout);
            return updatedBalance;
        }).addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(e -> callback.onError(
                        e.getMessage() != null ? e.getMessage() : "Boost failed."));
    }

    public void startNextPkRound(@NonNull Callback<Void> callback) {
        Map<String, Object> update = new HashMap<>();
        update.put("leftScore", 0);
        update.put("rightScore", 0);
        update.put("roundEndsAtMs", System.currentTimeMillis() + 180_000L);
        update.put("lastBoosterName", "");
        update.put("lastBoostSide", "");
        update.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("pk_battles").document(ACTIVE_PK_ID).update(update)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "pk_battles/" + ACTIVE_PK_ID, "update")));
    }

    public ListenerRegistration listenToPkComments(@NonNull Callback<List<PkComment>> callback) {
        return db.collection("pk_battles").document(ACTIVE_PK_ID)
                .collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(40)
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        callback.onError(FirestoreErrorHandler.handle(appContext, e, "pk_battles/active/comments", "list"));
                        return;
                    }
                    List<PkComment> list = new ArrayList<>();
                    if (snap != null) {
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            PkComment c = doc.toObject(PkComment.class);
                            if (c != null) {
                                c.commentId = doc.getId();
                                list.add(c);
                            }
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    public void sendPkComment(
            @NonNull String senderName,
            @NonNull String text,
            @NonNull Callback<Void> callback
    ) {
        String uid = getUid();
        if (uid == null) {
            callback.onError("Not signed in.");
            return;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return;

        Map<String, Object> data = new HashMap<>();
        data.put("senderId", uid);
        data.put("senderName", trimLimit(senderName, 40));
        data.put("text", trimLimit(trimmed, 250));
        data.put("boostSide", "");
        data.put("createdAt", FieldValue.serverTimestamp());

        db.collection("pk_battles").document(ACTIVE_PK_ID)
                .collection("comments").add(data)
                .addOnSuccessListener(ref -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "pk_battles/active/comments", "create")));
    }

    private static String trimLimit(@Nullable String input, int maxLen) {
        if (input == null) return "";
        String t = input.trim();
        return t.length() > maxLen ? t.substring(0, maxLen) : t;
    }
}
