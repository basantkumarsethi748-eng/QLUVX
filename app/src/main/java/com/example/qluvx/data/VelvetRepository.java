package com.example.qluvx.data;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.qluvx.model.UserReport;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.util.VanityCatalog;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Core Velvet Firestore repository:
 * - Authenticated user profile CRUD (500 starter coins, Base64 JPEG photo, privacy flags)
 * - Real-time Discovery query (incognito == false)
 * - Reciprocal Likes -> automatic Mutual Match creation
 * - Vanity Mall purchases & equipping (users/{uid}.inventory & users/{uid}.equipped)
 * - Safety Block / Unblock, Reports, and Owner Admin moderation controls
 */
public class VelvetRepository {

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(@NonNull String message);
    }

    public interface LikeResultCallback {
        void onSuccess(boolean isMutualMatch, @Nullable String matchId);
        void onError(@NonNull String message);
    }

    private final Context appContext;
    private final FirebaseFirestore db;

    public VelvetRepository(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.db = FirestoreProvider.getDb(this.appContext);
    }

    @Nullable
    public String getCurrentUid() {
        FirebaseUser user = FirestoreProvider.getAuth().getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    private VelvetUser hydrateUser(@NonNull DocumentSnapshot doc) {
        VelvetUser user = doc.toObject(VelvetUser.class);
        if (user != null) {
            user.uid = doc.getId();
            if (user.blockedUsers == null) user.blockedUsers = new ArrayList<>();
            if (user.inventory == null) user.inventory = new ArrayList<>();
            if (user.equipped == null) user.equipped = new HashMap<>();
        }
        return user;
    }

    public void getUserById(@NonNull String uid, @NonNull Callback<VelvetUser> callback) {
        db.collection("users").document(uid).get()
                .addOnSuccessListener(doc -> callback.onSuccess(doc.exists() ? hydrateUser(doc) : null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "users/" + uid, "get")));
    }

    public ListenerRegistration listenToCurrentUser(@NonNull Callback<VelvetUser> callback) {
        String uid = getCurrentUid();
        if (uid == null) {
            callback.onError("Please sign in to continue.");
            return null;
        }
        return db.collection("users").document(uid).addSnapshotListener((doc, e) -> {
            if (e != null) {
                callback.onError(FirestoreErrorHandler.handle(appContext, e, "users/" + uid, "listen"));
                return;
            }
            if (doc != null && doc.exists()) {
                callback.onSuccess(hydrateUser(doc));
            } else {
                callback.onSuccess(null);
            }
        });
    }

    public void createProfile(
            @NonNull String displayName,
            int age,
            @NonNull String pronouns,
            @NonNull String orientation,
            @NonNull String lookingFor,
            @NonNull String city,
            @NonNull String bio,
            @NonNull String photoBase64,
            @NonNull Callback<Void> callback
    ) {
        FirebaseUser fbUser = FirestoreProvider.getAuth().getCurrentUser();
        if (fbUser == null) {
            callback.onError("Not signed in.");
            return;
        }
        String uid = fbUser.getUid();
        String email = fbUser.getEmail() != null ? fbUser.getEmail() : "";
        int safeAge = Math.max(18, Math.min(99, age));
        String safeLooking = ("Long-term".equals(lookingFor) || "Friends".equals(lookingFor)) ? lookingFor : "Dating";

        Map<String, String> equipped = new HashMap<>();
        equipped.put("frame", "");
        equipped.put("vehicle", "");
        equipped.put("bubble", "");

        Map<String, Object> data = new HashMap<>();
        data.put("uid", uid);
        data.put("email", trimLimit(email, 120));
        data.put("displayName", trimLimit(displayName, 40));
        data.put("age", safeAge);
        data.put("pronouns", trimLimit(pronouns.isEmpty() ? "They/Them" : pronouns, 30));
        data.put("orientation", trimLimit(orientation, 40));
        data.put("lookingFor", safeLooking);
        data.put("city", trimLimit(city, 50));
        data.put("bio", trimLimit(bio, 240));
        data.put("photoBase64", photoBase64);
        data.put("vip", false);
        data.put("verified", false);
        data.put("banned", false);
        data.put("coinsBalance", 500);
        data.put("online", true);
        data.put("incognito", false);
        data.put("hideDistance", false);
        data.put("showOnline", true);
        data.put("blockedUsers", new ArrayList<String>());
        data.put("inventory", new ArrayList<String>());
        data.put("equipped", equipped);
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("users").document(uid).set(data)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "users/" + uid, "create")));
    }

    public void updateProfile(
            @NonNull String displayName,
            int age,
            @NonNull String pronouns,
            @NonNull String orientation,
            @NonNull String lookingFor,
            @NonNull String city,
            @NonNull String bio,
            @Nullable String photoBase64,
            @NonNull Callback<Void> callback
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            callback.onError("Not signed in.");
            return;
        }
        int safeAge = Math.max(18, Math.min(99, age));
        String safeLooking = ("Long-term".equals(lookingFor) || "Friends".equals(lookingFor)) ? lookingFor : "Dating";

        Map<String, Object> updates = new HashMap<>();
        updates.put("displayName", trimLimit(displayName, 40));
        updates.put("age", safeAge);
        updates.put("pronouns", trimLimit(pronouns.isEmpty() ? "They/Them" : pronouns, 30));
        updates.put("orientation", trimLimit(orientation, 40));
        updates.put("lookingFor", safeLooking);
        updates.put("city", trimLimit(city, 50));
        updates.put("bio", trimLimit(bio, 240));
        if (photoBase64 != null) {
            updates.put("photoBase64", photoBase64);
        }
        updates.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("users").document(uid).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "users/" + uid, "update")));
    }

    public void updatePrivacy(
            boolean incognito,
            boolean hideDistance,
            boolean showOnline,
            @NonNull Callback<Void> callback
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            callback.onError("Not signed in.");
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put("incognito", incognito);
        updates.put("hideDistance", hideDistance);
        updates.put("showOnline", showOnline);
        updates.put("online", showOnline);
        updates.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("users").document(uid).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "users/" + uid, "update")));
    }

    public void setOnlineStatus(boolean isOnline) {
        String uid = getCurrentUid();
        if (uid == null) return;
        Map<String, Object> updates = new HashMap<>();
        updates.put("online", isOnline);
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection("users").document(uid).update(updates);
    }

    // ==================== VANITY MALL ====================

    @SuppressWarnings("unchecked")
    public void purchaseMallItem(@NonNull VanityCatalog.MallItem item, @NonNull Callback<Long> callback) {
        String uid = getCurrentUid();
        if (uid == null) {
            callback.onError("Not signed in.");
            return;
        }
        DocumentReference userRef = db.collection("users").document(uid);
        db.runTransaction(tx -> {
            DocumentSnapshot snap = tx.get(userRef);
            if (!snap.exists()) throw new IllegalStateException("Profile not found.");

            Long coinsObj = snap.getLong("coinsBalance");
            long balance = coinsObj != null ? coinsObj : 0L;

            List<String> inventory = new ArrayList<>();
            Object rawInv = snap.get("inventory");
            if (rawInv instanceof List<?>) {
                for (Object o : (List<?>) rawInv) {
                    if (o instanceof String) inventory.add((String) o);
                }
            }
            if (inventory.contains(item.id)) {
                throw new IllegalStateException("You already own " + item.name + ".");
            }
            if (balance < item.price) {
                throw new IllegalStateException("Need " + item.price + " coins (" + balance + " available).");
            }

            long nextBalance = balance - item.price;
            inventory.add(item.id);

            Map<String, String> equipped = new HashMap<>();
            equipped.put("frame", "");
            equipped.put("vehicle", "");
            equipped.put("bubble", "");
            Object rawEq = snap.get("equipped");
            if (rawEq instanceof Map<?, ?>) {
                Map<?, ?> m = (Map<?, ?>) rawEq;
                for (String key : Arrays.asList("frame", "vehicle", "bubble")) {
                    Object v = m.get(key);
                    if (v instanceof String) equipped.put(key, (String) v);
                }
            }
            equipped.put(item.category, item.id);

            Map<String, Object> updates = new HashMap<>();
            updates.put("coinsBalance", nextBalance);
            updates.put("inventory", inventory);
            updates.put("equipped", equipped);
            updates.put("updatedAt", FieldValue.serverTimestamp());
            tx.update(userRef, updates);
            return nextBalance;
        }).addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(e -> callback.onError(
                        e.getMessage() != null ? e.getMessage() : "Purchase failed."));
    }

    public void equipMallItem(
            @NonNull String category,
            @NonNull String itemId,
            @NonNull Callback<Void> callback
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            callback.onError("Not signed in.");
            return;
        }
        DocumentReference userRef = db.collection("users").document(uid);
        db.runTransaction(tx -> {
            DocumentSnapshot snap = tx.get(userRef);
            Map<String, String> equipped = new HashMap<>();
            equipped.put("frame", "");
            equipped.put("vehicle", "");
            equipped.put("bubble", "");
            Object rawEq = snap.get("equipped");
            if (rawEq instanceof Map<?, ?>) {
                Map<?, ?> m = (Map<?, ?>) rawEq;
                for (String key : Arrays.asList("frame", "vehicle", "bubble")) {
                    Object v = m.get(key);
                    if (v instanceof String) equipped.put(key, (String) v);
                }
            }
            equipped.put(category, itemId);
            Map<String, Object> updates = new HashMap<>();
            updates.put("equipped", equipped);
            updates.put("updatedAt", FieldValue.serverTimestamp());
            tx.update(userRef, updates);
            return null;
        }).addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "users/" + uid, "update")));
    }

    // ==================== DISCOVER & LIKES ====================

    public ListenerRegistration listenToDiscoverUsers(@NonNull Callback<List<VelvetUser>> callback) {
        return db.collection("users")
                .whereEqualTo("incognito", false)
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        callback.onError(FirestoreErrorHandler.handle(appContext, e, "users", "list"));
                        return;
                    }
                    List<VelvetUser> list = new ArrayList<>();
                    if (snap != null) {
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            VelvetUser u = hydrateUser(doc);
                            if (u != null && !u.banned) {
                                list.add(u);
                            }
                        }
                    }
                    Collections.sort(list, (a, b) -> {
                        boolean aOnline = a.online && a.showOnline;
                        boolean bOnline = b.online && b.showOnline;
                        if (aOnline != bOnline) return aOnline ? -1 : 1;
                        long ta = a.updatedAt != null ? a.updatedAt.getSeconds() : 0;
                        long tb = b.updatedAt != null ? b.updatedAt.getSeconds() : 0;
                        return Long.compare(tb, ta);
                    });
                    callback.onSuccess(list);
                });
    }

    public ListenerRegistration listenToMyLikedUids(@NonNull Callback<Set<String>> callback) {
        String uid = getCurrentUid();
        if (uid == null) {
            callback.onSuccess(new HashSet<>());
            return null;
        }
        return db.collection("likes")
                .whereEqualTo("fromUid", uid)
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        callback.onError(FirestoreErrorHandler.handle(appContext, e, "likes", "list"));
                        return;
                    }
                    Set<String> liked = new HashSet<>();
                    if (snap != null) {
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            String toUid = doc.getString("toUid");
                            if (toUid != null && !toUid.isEmpty()) {
                                liked.add(toUid);
                            }
                        }
                    }
                    callback.onSuccess(liked);
                });
    }

    public void likeUser(
            @NonNull VelvetUser currentUser,
            @NonNull VelvetUser targetUser,
            boolean superLike,
            @NonNull LikeResultCallback callback
    ) {
        String myUid = currentUser.uid;
        String targetUid = targetUser.uid;
        if (myUid.isEmpty() || targetUid.isEmpty() || myUid.equals(targetUid)) {
            callback.onError("Invalid member selection.");
            return;
        }

        String likeId = myUid + "_" + targetUid;
        Map<String, Object> likeDoc = new HashMap<>();
        likeDoc.put("fromUid", myUid);
        likeDoc.put("toUid", targetUid);
        likeDoc.put("superLike", superLike);
        likeDoc.put("createdAt", FieldValue.serverTimestamp());

        db.collection("likes").document(likeId).set(likeDoc)
                .addOnSuccessListener(unused -> {
                    String reciprocalId = targetUid + "_" + myUid;
                    db.collection("likes").document(reciprocalId).get()
                            .addOnSuccessListener(reciprocalDoc -> {
                                if (reciprocalDoc.exists()) {
                                    createMutualMatch(currentUser, targetUser, callback);
                                } else {
                                    callback.onSuccess(false, null);
                                }
                            })
                            .addOnFailureListener(e -> callback.onSuccess(false, null));
                })
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "likes/" + likeId, "create")));
    }

    private void createMutualMatch(
            @NonNull VelvetUser me,
            @NonNull VelvetUser target,
            @NonNull LikeResultCallback callback
    ) {
        List<String> sorted = new ArrayList<>(Arrays.asList(me.uid, target.uid));
        Collections.sort(sorted);
        String matchId = sorted.get(0) + "_" + sorted.get(1);

        Map<String, String> memberNames = new HashMap<>();
        memberNames.put(me.uid, me.displayName);
        memberNames.put(target.uid, target.displayName);

        Map<String, Object> matchData = new HashMap<>();
        matchData.put("matchId", matchId);
        matchData.put("memberUids", sorted);
        matchData.put("memberNames", memberNames);
        matchData.put("lastMessage", "It's a match! Say hi.");
        matchData.put("lastSenderName", me.displayName);
        matchData.put("createdAt", FieldValue.serverTimestamp());
        matchData.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("matches").document(matchId).set(matchData, SetOptions.merge())
                .addOnSuccessListener(unused -> callback.onSuccess(true, matchId))
                .addOnFailureListener(e -> callback.onSuccess(true, matchId));
    }

    // ==================== SAFETY & ADMIN CONTROLS ====================

    public void blockUser(@NonNull String targetUid, @NonNull Callback<Void> callback) {
        String uid = getCurrentUid();
        if (uid == null) {
            callback.onError("Not signed in.");
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put("blockedUsers", FieldValue.arrayUnion(targetUid));
        updates.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("users").document(uid).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "users/" + uid, "update")));
    }

    public void unblockUser(@NonNull String targetUid, @NonNull Callback<Void> callback) {
        String uid = getCurrentUid();
        if (uid == null) {
            callback.onError("Not signed in.");
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put("blockedUsers", FieldValue.arrayRemove(targetUid));
        updates.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("users").document(uid).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "users/" + uid, "update")));
    }

    public void reportUser(
            @NonNull String targetUid,
            @NonNull String targetName,
            @NonNull String reason,
            @NonNull String details,
            @NonNull Callback<Void> callback
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            callback.onError("Not signed in.");
            return;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("reporterUid", uid);
        data.put("targetUid", targetUid);
        data.put("targetName", trimLimit(targetName, 40));
        data.put("reason", trimLimit(reason, 120));
        data.put("details", trimLimit(details, 300));
        data.put("status", "open");
        data.put("createdAt", FieldValue.serverTimestamp());

        db.collection("reports").add(data)
                .addOnSuccessListener(ref -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "reports", "create")));
    }

    public ListenerRegistration adminListenAllUsers(@NonNull Callback<List<VelvetUser>> callback) {
        return db.collection("users").addSnapshotListener((snap, e) -> {
            if (e != null) {
                callback.onError(FirestoreErrorHandler.handle(appContext, e, "users", "list"));
                return;
            }
            List<VelvetUser> users = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    VelvetUser u = hydrateUser(doc);
                    if (u != null) users.add(u);
                }
            }
            Collections.sort(users, (a, b) -> {
                long ta = a.createdAt != null ? a.createdAt.getSeconds() : 0;
                long tb = b.createdAt != null ? b.createdAt.getSeconds() : 0;
                return Long.compare(tb, ta);
            });
            callback.onSuccess(users);
        });
    }

    public void adminUpdateUser(
            @NonNull String targetUid,
            long coinsBalance,
            boolean vip,
            boolean verified,
            boolean banned,
            @NonNull Callback<Void> callback
    ) {
        long safeCoins = Math.max(0L, Math.min(10_000_000L, coinsBalance));
        Map<String, Object> updates = new HashMap<>();
        updates.put("coinsBalance", safeCoins);
        updates.put("vip", vip);
        updates.put("verified", verified);
        updates.put("banned", banned);
        updates.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("users").document(targetUid).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "users/" + targetUid, "update")));
    }

    public ListenerRegistration adminListenReports(@NonNull Callback<List<UserReport>> callback) {
        return db.collection("reports").addSnapshotListener((snap, e) -> {
            if (e != null) {
                callback.onError(FirestoreErrorHandler.handle(appContext, e, "reports", "list"));
                return;
            }
            List<UserReport> list = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    UserReport r = doc.toObject(UserReport.class);
                    if (r != null) {
                        r.reportId = doc.getId();
                        if (r.status == null || r.status.isEmpty()) r.status = "open";
                        list.add(r);
                    }
                }
            }
            Collections.sort(list, (a, b) -> {
                long ta = a.createdAt != null ? a.createdAt.getSeconds() : 0;
                long tb = b.createdAt != null ? b.createdAt.getSeconds() : 0;
                return Long.compare(tb, ta);
            });
            callback.onSuccess(list);
        });
    }

    public void adminUpdateReportStatus(
            @NonNull String reportId,
            @NonNull String status,
            @NonNull Callback<Void> callback
    ) {
        Map<String, Object> update = new HashMap<>();
        update.put("status", status);
        db.collection("reports").document(reportId).update(update)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirestoreErrorHandler.handle(appContext, e, "reports/" + reportId, "update")));
    }

    private static String trimLimit(@Nullable String input, int maxLen) {
        if (input == null) return "";
        String t = input.trim();
        return t.length() > maxLen ? t.substring(0, maxLen) : t;
    }
}
