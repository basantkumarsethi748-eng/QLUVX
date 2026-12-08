package com.example.qluvx.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.firebase.auth.FirebaseUser;

/**
 * Manages configurable ADMIN_EMAIL stored in app preferences (defaulting to the owner email).
 * Editable inside the Firebase Setup / Admin Settings modal.
 */
public final class AdminConfig {

    private static final String PREFS = "velvet_admin_prefs";
    private static final String KEY_ADMIN_EMAIL = "admin_email";
    public static final String DEFAULT_ADMIN_EMAIL = "basantsethi46@gmail.com";

    private AdminConfig() {
    }

    @NonNull
    public static String getAdminEmail(@NonNull Context context) {
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String stored = prefs.getString(KEY_ADMIN_EMAIL, DEFAULT_ADMIN_EMAIL);
        return !TextUtils.isEmpty(stored) ? stored.trim() : DEFAULT_ADMIN_EMAIL;
    }

    public static void setAdminEmail(@NonNull Context context, @Nullable String email) {
        String clean = email != null ? email.trim() : "";
        if (clean.isEmpty()) clean = DEFAULT_ADMIN_EMAIL;
        context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ADMIN_EMAIL, clean)
                .apply();
    }

    public static boolean isCurrentUserAdmin(@NonNull Context context, @Nullable FirebaseUser user) {
        if (user == null || TextUtils.isEmpty(user.getEmail())) return false;
        return getAdminEmail(context).equalsIgnoreCase(user.getEmail().trim());
    }
}
