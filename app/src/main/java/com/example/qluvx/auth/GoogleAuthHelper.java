package com.example.qluvx.auth;

import android.app.Activity;
import android.content.Context;
import android.os.CancellationSignal;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import com.example.qluvx.R;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import java.util.concurrent.Executor;

/**
 * Pure Java Jetpack Credential Manager + Firebase Authentication Google Sign-In helper.
 * Strictly uses GetSignInWithGoogleOption for interactive sign-in and GetGoogleIdOption
 * for returning-user silent sign-in.
 */
public class GoogleAuthHelper {

    private static final String TAG = "Auth";

    public interface AuthCallback {
        void onSuccess(@NonNull FirebaseUser user);
        void onCancelled();
        void onError(@NonNull String message);
    }

    private final Context appContext;
    private final CredentialManager credentialManager;
    private final FirebaseAuth firebaseAuth;

    public GoogleAuthHelper(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.credentialManager = CredentialManager.create(context);
        this.firebaseAuth = FirebaseAuth.getInstance();
    }

    public void attemptSilentAutoSignIn(@NonNull Activity activity, @NonNull AuthCallback callback) {
        String webClientId = appContext.getString(R.string.default_web_client_id);
        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        Executor executor = ContextCompat.getMainExecutor(activity);
        credentialManager.getCredentialAsync(
                activity,
                request,
                new CancellationSignal(),
                executor,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        handleCredentialResponse(result, callback);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        Log.w(TAG, "Silent auto sign-in unavailable: " + e.getMessage());
                        callback.onCancelled();
                    }
                }
        );
    }

    public void signInWithGoogle(@NonNull Activity activity, @NonNull AuthCallback callback) {
        String webClientId = appContext.getString(R.string.default_web_client_id);
        GetSignInWithGoogleOption signInOption = new GetSignInWithGoogleOption.Builder(webClientId)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build();

        Executor executor = ContextCompat.getMainExecutor(activity);
        credentialManager.getCredentialAsync(
                activity,
                request,
                new CancellationSignal(),
                executor,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        handleCredentialResponse(result, callback);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) {
                            Log.w(TAG, "Google sign-in cancelled by user");
                            callback.onCancelled();
                        } else {
                            Log.e(TAG, "Google sign-in failed", e);
                            callback.onError(e.getMessage() != null
                                    ? e.getMessage()
                                    : "Google Sign-In failed. Ensure a Google account is active on this device.");
                        }
                    }
                }
        );
    }

    private void handleCredentialResponse(@NonNull GetCredentialResponse response, @NonNull AuthCallback callback) {
        Credential credential = response.getCredential();
        if (credential instanceof CustomCredential
                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            try {
                GoogleIdTokenCredential googleToken = GoogleIdTokenCredential.createFrom(credential.getData());
                AuthCredential firebaseCredential = GoogleAuthProvider.getCredential(googleToken.getIdToken(), null);
                firebaseAuth.signInWithCredential(firebaseCredential)
                        .addOnSuccessListener(authResult -> {
                            FirebaseUser user = authResult.getUser();
                            if (user != null) {
                                callback.onSuccess(user);
                            } else {
                                callback.onError("Firebase authentication returned no user.");
                            }
                        })
                        .addOnFailureListener(e -> {
                            Log.e(TAG, "Firebase credential sign-in failed", e);
                            callback.onError(e.getMessage() != null ? e.getMessage() : "Authentication failed.");
                        });
            } catch (Exception e) {
                Log.e(TAG, "Invalid Google ID token", e);
                callback.onError("Received invalid Google credential.");
            }
        } else {
            callback.onError("Unsupported credential type returned.");
        }
    }

    public void signOut(@NonNull Context context, @NonNull Runnable onComplete) {
        Executor executor = ContextCompat.getMainExecutor(context);
        credentialManager.clearCredentialStateAsync(
                new ClearCredentialStateRequest(),
                new CancellationSignal(),
                executor,
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void result) {
                        firebaseAuth.signOut();
                        onComplete.run();
                    }

                    @Override
                    public void onError(@NonNull ClearCredentialException e) {
                        Log.w(TAG, "Clear credential state failed, proceeding with Firebase signOut", e);
                        firebaseAuth.signOut();
                        onComplete.run();
                    }
                }
        );
    }
}
