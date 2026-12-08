package com.example.qluvx.auth;

import android.content.Intent;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.example.qluvx.MainActivity;
import com.example.qluvx.R;
import com.example.qluvx.data.FirestoreProvider;
import com.example.qluvx.data.VelvetRepository;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.ui.common.FirebaseStatusDialog;
import com.example.qluvx.util.ImageBase64Util;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseUser;
import java.util.concurrent.Executors;

/**
 * Velvet Auth, Branded Logout & Onboarding Activity:
 * 1) Full-bleed 2-column staggered portrait collage login & branded Safely Logged Out screens
 * 2) Mandatory Google Sign-In via Jetpack Credential Manager (GetSignInWithGoogleOption)
 * 3) Profile identity creation stored in Cloud Firestore users/{uid} with 500 starter coins
 *    and zero-permission compressed Base64 JPEG profile photo.
 */
public class AuthActivity extends AppCompatActivity {

    public static final String EXTRA_BANNED_NOTICE = "extra_banned_notice";
    public static final String EXTRA_LOGGED_OUT = "extra_logged_out";
    public static final String EXTRA_LAST_USER_NAME = "extra_last_user_name";

    private static final String[] PRONOUN_OPTIONS = new String[]{
            "He/Him", "She/Her", "They/Them", "He/They", "She/They", "Any Pronouns"
    };

    private GoogleAuthHelper googleAuthHelper;
    private VelvetRepository velvetRepository;

    private LinearLayout layoutSignIn;
    private LinearLayout layoutLoggedOut;
    private LinearLayout layoutOnboarding;
    private TextView tvLoggedOutTitle;
    private ProgressBar progressAuth;
    private ProgressBar progressOnboarding;
    private TextView tvAuthError;
    private TextView tvOnboardingError;
    private TextView tvPhotoStatus;
    private ImageView ivOnboardingAvatar;

    private EditText etDisplayName;
    private EditText etAge;
    private Spinner spPronouns;
    private EditText etOrientation;
    private RadioGroup rgLookingFor;
    private EditText etCity;
    private EditText etBio;

    private String selectedPhotoBase64 = "";
    private boolean attemptedSilent = false;

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::handlePickedPhoto);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);

        googleAuthHelper = new GoogleAuthHelper(this);
        velvetRepository = new VelvetRepository(this);

        bindViews();
        setupListeners();

        boolean bannedNotice = getIntent().getBooleanExtra(EXTRA_BANNED_NOTICE, false);
        boolean loggedOut = getIntent().getBooleanExtra(EXTRA_LOGGED_OUT, false);
        String lastUserName = getIntent().getStringExtra(EXTRA_LAST_USER_NAME);

        if (bannedNotice) {
            tvAuthError.setText("This account has been suspended by an administrator.");
            tvAuthError.setVisibility(View.VISIBLE);
            attemptedSilent = true;
        }

        if (loggedOut && !bannedNotice) {
            attemptedSilent = true;
            showLoggedOutView(lastUserName);
            return;
        }

        FirebaseUser current = FirestoreProvider.getAuth().getCurrentUser();
        if (current != null) {
            checkExistingProfileAndRoute(current);
        } else if (!attemptedSilent) {
            attemptedSilent = true;
            attemptSilentSignIn();
        }
    }

    private void bindViews() {
        layoutSignIn = findViewById(R.id.layoutSignIn);
        layoutLoggedOut = findViewById(R.id.layoutLoggedOut);
        layoutOnboarding = findViewById(R.id.layoutOnboarding);
        tvLoggedOutTitle = findViewById(R.id.tvLoggedOutTitle);
        progressAuth = findViewById(R.id.progressAuth);
        progressOnboarding = findViewById(R.id.progressOnboarding);
        tvAuthError = findViewById(R.id.tvAuthError);
        tvOnboardingError = findViewById(R.id.tvOnboardingError);
        tvPhotoStatus = findViewById(R.id.tvPhotoStatus);
        ivOnboardingAvatar = findViewById(R.id.ivOnboardingAvatar);

        etDisplayName = findViewById(R.id.etDisplayName);
        etAge = findViewById(R.id.etAge);
        spPronouns = findViewById(R.id.spPronouns);
        etOrientation = findViewById(R.id.etOrientation);
        rgLookingFor = findViewById(R.id.rgLookingFor);
        etCity = findViewById(R.id.etCity);
        etBio = findViewById(R.id.etBio);

        TextView btnLegalTerms = findViewById(R.id.btnLegalTerms);
        TextView btnLegalPrivacy = findViewById(R.id.btnLegalPrivacy);
        btnLegalTerms.setPaintFlags(btnLegalTerms.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        btnLegalPrivacy.setPaintFlags(btnLegalPrivacy.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);

        ArrayAdapter<String> pronounAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, PRONOUN_OPTIONS);
        spPronouns.setAdapter(pronounAdapter);
        spPronouns.setSelection(2); // They/Them default
        ImageBase64Util.loadProfileImage(ivOnboardingAvatar, "", "V", true);
    }

    private void setupListeners() {
        findViewById(R.id.btnFirebaseStatus).setOnClickListener(v -> FirebaseStatusDialog.show(this));

        View.OnClickListener triggerGoogleSignIn = v -> startInteractiveGoogleSignIn();
        findViewById(R.id.btnGoogleSignIn).setOnClickListener(triggerGoogleSignIn);
        findViewById(R.id.btnGoogleCircle).setOnClickListener(triggerGoogleSignIn);

        findViewById(R.id.btnLogBackIn).setOnClickListener(v -> {
            showSignInView();
            startInteractiveGoogleSignIn();
        });
        findViewById(R.id.btnBackToLogin).setOnClickListener(v -> showSignInView());

        findViewById(R.id.btnLegalTerms).setOnClickListener(v -> showInfoDialog(
                getString(R.string.auth_legal_terms),
                "Welcome to Velvet. By creating an account, you confirm you are 18+ years old and agree to maintain a respectful, harassment-free LGBTQ+ community across Discover, 8-Seat Voice Rooms, Live PK Battles, and Private Chat. Abusive behavior or policy violations may result in immediate account suspension."
        ));

        findViewById(R.id.btnLegalPrivacy).setOnClickListener(v -> showInfoDialog(
                getString(R.string.auth_legal_privacy),
                "Velvet authenticates securely via Google Sign-In and stores your profile, privacy toggles (Incognito, Hide Distance, Online Status), matches, and encrypted chat threads in Cloud Firestore with zero-trust access controls. You may update your privacy preferences or sign out at any time from the Profile tab."
        ));

        findViewById(R.id.btnLoginHelp).setOnClickListener(v -> showInfoDialog(
                getString(R.string.auth_login_help),
                "Having trouble signing in?\n\n1. Ensure your device is connected to the internet and signed in with an active Google account.\n2. Tap 'Firebase Connection' in the top-right corner to inspect live backend status.\n3. If your sign-in prompt was dismissed, tap 'Continue with Google' or the Google icon below 'Last login' to try again."
        ));

        findViewById(R.id.btnPickPhoto).setOnClickListener(v ->
                photoPickerLauncher.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));

        findViewById(R.id.btnSaveOnboarding).setOnClickListener(v -> saveOnboardingProfile());
    }

    private void showSignInView() {
        layoutLoggedOut.setVisibility(View.GONE);
        layoutOnboarding.setVisibility(View.GONE);
        layoutSignIn.setVisibility(View.VISIBLE);
    }

    private void showLoggedOutView(String lastUserName) {
        layoutSignIn.setVisibility(View.GONE);
        layoutOnboarding.setVisibility(View.GONE);
        layoutLoggedOut.setVisibility(View.VISIBLE);
        if (!TextUtils.isEmpty(lastUserName)) {
            tvLoggedOutTitle.setText("See You Soon, " + lastUserName);
        } else {
            tvLoggedOutTitle.setText(R.string.auth_see_you_soon);
        }
    }

    private void showInfoDialog(@NonNull String title, @NonNull String message) {
        new MaterialAlertDialogBuilder(this, R.style.VelvetDialog)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.action_close, null)
                .show();
    }

    private void startInteractiveGoogleSignIn() {
        tvAuthError.setVisibility(View.GONE);
        progressAuth.setVisibility(View.VISIBLE);
        googleAuthHelper.signInWithGoogle(this, new GoogleAuthHelper.AuthCallback() {
            @Override
            public void onSuccess(@NonNull FirebaseUser user) {
                checkExistingProfileAndRoute(user);
            }

            @Override
            public void onCancelled() {
                progressAuth.setVisibility(View.GONE);
            }

            @Override
            public void onError(@NonNull String message) {
                progressAuth.setVisibility(View.GONE);
                tvAuthError.setText(message);
                tvAuthError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void attemptSilentSignIn() {
        progressAuth.setVisibility(View.VISIBLE);
        googleAuthHelper.attemptSilentAutoSignIn(this, new GoogleAuthHelper.AuthCallback() {
            @Override
            public void onSuccess(@NonNull FirebaseUser user) {
                checkExistingProfileAndRoute(user);
            }

            @Override
            public void onCancelled() {
                progressAuth.setVisibility(View.GONE);
            }

            @Override
            public void onError(@NonNull String message) {
                progressAuth.setVisibility(View.GONE);
            }
        });
    }

    private void checkExistingProfileAndRoute(@NonNull FirebaseUser user) {
        progressAuth.setVisibility(View.VISIBLE);
        velvetRepository.getUserById(user.getUid(), new VelvetRepository.Callback<VelvetUser>() {
            @Override
            public void onSuccess(VelvetUser result) {
                progressAuth.setVisibility(View.GONE);
                if (result != null && result.banned) {
                    googleAuthHelper.signOut(AuthActivity.this, () -> {
                        showSignInView();
                        tvAuthError.setText("This account has been suspended by an administrator.");
                        tvAuthError.setVisibility(View.VISIBLE);
                    });
                    return;
                }
                if (result != null && !TextUtils.isEmpty(result.displayName)) {
                    velvetRepository.setOnlineStatus(true);
                    launchMain();
                } else {
                    showOnboardingForm(user);
                }
            }

            @Override
            public void onError(@NonNull String message) {
                progressAuth.setVisibility(View.GONE);
                showOnboardingForm(user);
            }
        });
    }

    private void showOnboardingForm(@NonNull FirebaseUser user) {
        layoutSignIn.setVisibility(View.GONE);
        layoutLoggedOut.setVisibility(View.GONE);
        layoutOnboarding.setVisibility(View.VISIBLE);
        if (!TextUtils.isEmpty(user.getDisplayName()) && TextUtils.isEmpty(etDisplayName.getText())) {
            etDisplayName.setText(user.getDisplayName());
            ImageBase64Util.loadProfileImage(ivOnboardingAvatar, selectedPhotoBase64, user.getDisplayName(), true);
        }
        if (TextUtils.isEmpty(etAge.getText())) {
            etAge.setText("24");
        }
        if (TextUtils.isEmpty(etOrientation.getText())) {
            etOrientation.setText("Queer");
        }
    }

    private void handlePickedPhoto(Uri uri) {
        if (uri == null) return;
        tvPhotoStatus.setText("Compressing photo...");
        Executors.newSingleThreadExecutor().execute(() -> {
            String base64 = ImageBase64Util.uriToCompressedBase64(this, uri);
            runOnUiThread(() -> {
                if (!TextUtils.isEmpty(base64)) {
                    selectedPhotoBase64 = base64;
                    tvPhotoStatus.setText(R.string.auth_photo_selected);
                    ImageBase64Util.loadProfileImage(ivOnboardingAvatar, base64, etDisplayName.getText().toString(), true);
                } else {
                    tvPhotoStatus.setText("Could not process image. Try another photo.");
                }
            });
        });
    }

    private void saveOnboardingProfile() {
        tvOnboardingError.setVisibility(View.GONE);
        String name = etDisplayName.getText().toString().trim();
        String ageText = etAge.getText().toString().trim();
        String pronouns = PRONOUN_OPTIONS[Math.max(0, spPronouns.getSelectedItemPosition())];
        String orientation = etOrientation.getText().toString().trim();
        String city = etCity.getText().toString().trim();
        String bio = etBio.getText().toString().trim();

        if (name.length() < 2) {
            showOnboardingError("Please enter a display name (at least 2 characters).");
            return;
        }
        int age;
        try {
            age = Integer.parseInt(ageText);
        } catch (NumberFormatException e) {
            showOnboardingError("Please enter a valid age (18+).");
            return;
        }
        if (age < 18 || age > 99) {
            showOnboardingError("You must be 18 or older to join Velvet.");
            return;
        }

        int checkedId = rgLookingFor.getCheckedRadioButtonId();
        String lookingFor = "Dating";
        if (checkedId == R.id.rbLongTerm) {
            lookingFor = "Long-term";
        } else if (checkedId == R.id.rbFriends) {
            lookingFor = "Friends";
        }

        progressOnboarding.setVisibility(View.VISIBLE);
        velvetRepository.createProfile(
                name, age, pronouns, orientation, lookingFor, city, bio, selectedPhotoBase64,
                new VelvetRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        progressOnboarding.setVisibility(View.GONE);
                        launchMain();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        progressOnboarding.setVisibility(View.GONE);
                        showOnboardingError(message);
                    }
                }
        );
    }

    private void showOnboardingError(@NonNull String msg) {
        tvOnboardingError.setText(msg);
        tvOnboardingError.setVisibility(View.VISIBLE);
    }

    private void launchMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
