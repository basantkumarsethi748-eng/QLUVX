package com.example.qluvx.data;

import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.firestore.FirebaseFirestoreException;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Structured Firestore error logger outputting diagnostic JSON payloads to Logcat
 * while returning safe, user-friendly error messages for UI states.
 */
public final class FirestoreErrorHandler {

    public enum OperationType {
        CREATE("create"),
        UPDATE("update"),
        DELETE("delete"),
        LIST("list"),
        GET("get"),
        WRITE("write");

        public final String value;

        OperationType(String value) {
            this.value = value;
        }
    }

    private FirestoreErrorHandler() {
    }

    @NonNull
    public static String handleFirestoreError(
            @NonNull Throwable exception,
            @NonNull OperationType operationType,
            @Nullable String path
    ) {
        Throwable root = exception;
        Throwable cursor = exception;
        while (cursor != null) {
            if (cursor instanceof FirebaseFirestoreException) {
                root = cursor;
                break;
            }
            cursor = cursor.getCause();
        }

        try {
            FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
            JSONArray providerInfo = new JSONArray();
            if (currentUser != null) {
                for (UserInfo info : currentUser.getProviderData()) {
                    JSONObject p = new JSONObject();
                    p.put("providerId", info.getProviderId());
                    p.put("email", info.getEmail());
                    providerInfo.put(p);
                }
            }

            JSONObject authInfo = new JSONObject();
            authInfo.put("userId", currentUser != null ? currentUser.getUid() : JSONObject.NULL);
            authInfo.put("email", currentUser != null ? currentUser.getEmail() : JSONObject.NULL);
            authInfo.put("emailVerified", currentUser != null && currentUser.isEmailVerified());
            authInfo.put("tenantId", currentUser != null ? currentUser.getTenantId() : JSONObject.NULL);
            authInfo.put("providerInfo", providerInfo);

            JSONObject errorInfo = new JSONObject();
            errorInfo.put("error", root.getMessage() != null ? root.getMessage() : root.toString());
            errorInfo.put("operationType", operationType.value);
            errorInfo.put("path", path != null ? path : JSONObject.NULL);
            errorInfo.put("authInfo", authInfo);

            String jsonString = errorInfo.toString();
            Log.e("FirestoreError", "Firestore Error: " + jsonString);
            return jsonString;
        } catch (Exception loggingFailure) {
            Log.e("FirestoreError", "Firestore Error (" + operationType.value + " @ " + path + "): " + root.getMessage());
            return root.getMessage() != null ? root.getMessage() : "Firestore operation failed";
        }
    }

    @NonNull
    public static String getFriendlyMessage(@NonNull Throwable exception, @NonNull String fallback) {
        String msg = exception.getMessage();
        if (msg == null || msg.trim().isEmpty()) {
            return fallback;
        }
        if (msg.contains("PERMISSION_DENIED")) {
            return "Permission denied. Please ensure you are signed in and authorized.";
        }
        if (msg.contains("UNAVAILABLE") || msg.contains("Unable to resolve host")) {
            return "Network unavailable. Please check your internet connection.";
        }
        if (msg.contains("Quota exceeded")) {
            return "Firestore daily quota exceeded. Quota resets tomorrow.";
        }
        return msg;
    }

    @NonNull
    public static String handle(
            @NonNull android.content.Context context,
            @NonNull Throwable exception,
            @Nullable String path,
            @NonNull String opName
    ) {
        OperationType op = OperationType.WRITE;
        if ("get".equalsIgnoreCase(opName) || "listen".equalsIgnoreCase(opName)) {
            op = OperationType.GET;
        } else if ("list".equalsIgnoreCase(opName)) {
            op = OperationType.LIST;
        } else if ("create".equalsIgnoreCase(opName)) {
            op = OperationType.CREATE;
        } else if ("update".equalsIgnoreCase(opName)) {
            op = OperationType.UPDATE;
        } else if ("delete".equalsIgnoreCase(opName)) {
            op = OperationType.DELETE;
        }
        handleFirestoreError(exception, op, path);
        return getFriendlyMessage(exception, "Unable to sync with Cloud Firestore.");
    }
}
