package com.example.qluvx.ui.common;

import android.content.Context;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.qluvx.R;
import com.example.qluvx.data.FirestoreProvider;
import com.example.qluvx.util.AdminConfig;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseUser;

/**
 * Firebase Setup & Connection modal accessible from Auth, Main Header, and Profile.
 * Displays live connected Project ID / Firestore DB ID and lets the owner configure ADMIN_EMAIL.
 */
public final class FirebaseStatusDialog {

    private FirebaseStatusDialog() {
    }

    public static void show(@NonNull Context context) {
        show(context, null);
    }

    public static void show(@NonNull Context context, @Nullable Runnable onAdminEmailUpdated) {
        String projectId = FirestoreProvider.getProjectId();
        String dbId = FirestoreProvider.getDatabaseId(context);
        FirebaseUser user = FirestoreProvider.getAuth().getCurrentUser();
        String authLine = user != null
                ? "Signed in (" + (user.getEmail() != null ? user.getEmail() : user.getUid()) + ")"
                : "Not signed in yet";

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        TextView tvInfo = new TextView(context);
        tvInfo.setTextColor(context.getResources().getColor(R.color.velvet_text_secondary, null));
        tvInfo.setTextSize(12.5f);
        tvInfo.setText("Status: Connected (Live Cloud Firestore)\n"
                + "Project ID: " + projectId + "\n"
                + "Database ID: " + dbId + "\n"
                + "Auth Session: " + authLine + "\n\n"
                + "Configurable ADMIN_EMAIL (unlocks Owner Admin Panel):");
        container.addView(tvInfo);

        EditText etAdminEmail = new EditText(context);
        etAdminEmail.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        etAdminEmail.setHint("owner@example.com");
        etAdminEmail.setText(AdminConfig.getAdminEmail(context));
        etAdminEmail.setTextColor(context.getResources().getColor(R.color.velvet_text_primary, null));
        etAdminEmail.setHintTextColor(context.getResources().getColor(R.color.velvet_text_muted, null));
        container.addView(etAdminEmail);

        new MaterialAlertDialogBuilder(context, R.style.VelvetDialog)
                .setTitle(R.string.auth_firebase_status)
                .setView(container)
                .setPositiveButton("Save Admin Email", (d, w) -> {
                    String nextEmail = etAdminEmail.getText().toString().trim();
                    AdminConfig.setAdminEmail(context, nextEmail);
                    Toast.makeText(context, "ADMIN_EMAIL saved: " + AdminConfig.getAdminEmail(context), Toast.LENGTH_SHORT).show();
                    if (onAdminEmailUpdated != null) onAdminEmailUpdated.run();
                })
                .setNegativeButton(R.string.action_close, null)
                .show();
    }
}
