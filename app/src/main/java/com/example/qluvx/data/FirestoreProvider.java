package com.example.qluvx.data;

import android.content.Context;
import androidx.annotation.NonNull;
import com.example.qluvx.R;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

/**
 * Centralized Firebase service accessor for Velvet.
 * Always connects to the provisioned named Cloud Firestore database ID from firebase_applet_config.xml.
 */
public final class FirestoreProvider {

    private static volatile FirebaseFirestore firestoreInstance;

    private FirestoreProvider() {
    }

    @NonNull
    public static FirebaseFirestore getDb(@NonNull Context context) {
        if (firestoreInstance == null) {
            synchronized (FirestoreProvider.class) {
                if (firestoreInstance == null) {
                    String databaseId = getDatabaseId(context);
                    firestoreInstance = FirebaseFirestore.getInstance(databaseId);
                }
            }
        }
        return firestoreInstance;
    }

    @NonNull
    public static FirebaseAuth getAuth() {
        return FirebaseAuth.getInstance();
    }

    @NonNull
    public static String getDatabaseId(@NonNull Context context) {
        return context.getApplicationContext().getString(R.string.firestore_database_id);
    }

    @NonNull
    public static String getProjectId() {
        try {
            FirebaseApp app = FirebaseApp.getInstance();
            String pid = app.getOptions().getProjectId();
            return pid != null ? pid : "Not configured";
        } catch (Exception e) {
            return "Not configured";
        }
    }
}
