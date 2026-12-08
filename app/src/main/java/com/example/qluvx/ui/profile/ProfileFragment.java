package com.example.qluvx.ui.profile;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.pm.ShortcutInfoCompat;
import androidx.core.content.pm.ShortcutManagerCompat;
import androidx.core.graphics.drawable.IconCompat;
import androidx.fragment.app.Fragment;
import com.example.qluvx.MainActivity;
import com.example.qluvx.R;
import com.example.qluvx.auth.AuthActivity;
import com.example.qluvx.auth.GoogleAuthHelper;
import com.example.qluvx.data.FirestoreProvider;
import com.example.qluvx.data.VelvetRepository;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.ui.admin.AdminDashboardActivity;
import com.example.qluvx.ui.common.FirebaseStatusDialog;
import com.example.qluvx.ui.mall.VanityMallActivity;
import com.example.qluvx.util.AdminConfig;
import com.example.qluvx.util.ImageBase64Util;
import com.example.qluvx.util.VanityCatalog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * Velvet Profile, Privacy & Safety Tab.
 */
public class ProfileFragment extends Fragment {

    private static final String[] PRONOUN_OPTIONS = new String[]{
            "He/Him", "She/Her", "They/Them", "He/They", "She/They", "Any Pronouns"
    };

    private VelvetRepository repository;
    private GoogleAuthHelper googleAuthHelper;

    private FrameLayout frameProfileAvatarRing;
    private ImageView ivAvatar;
    private TextView tvHeaderName;
    private TextView tvHeaderSub;
    private TextView tvCoins;
    private TextView btnManageBlocked;
    private TextView btnOpenAdmin;

    private EditText etName;
    private EditText etAge;
    private Spinner spPronouns;
    private EditText etOrientation;
    private RadioGroup rgLooking;
    private EditText etCity;
    private EditText etBio;

    private SwitchMaterial swIncognito;
    private SwitchMaterial swHideDistance;
    private SwitchMaterial swShowOnline;

    private boolean isBindingUser = false;
    private boolean initializedForm = false;
    @Nullable
    private String pendingPhotoBase64 = null;

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::handlePickedPhoto);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repository = new VelvetRepository(requireContext());
        googleAuthHelper = new GoogleAuthHelper(requireContext());

        frameProfileAvatarRing = view.findViewById(R.id.frameProfileAvatarRing);
        ivAvatar = view.findViewById(R.id.ivProfileAvatar);
        tvHeaderName = view.findViewById(R.id.tvProfileHeaderName);
        tvHeaderSub = view.findViewById(R.id.tvProfileHeaderSub);
        tvCoins = view.findViewById(R.id.tvProfileCoins);
        btnManageBlocked = view.findViewById(R.id.btnManageBlocked);
        btnOpenAdmin = view.findViewById(R.id.btnOpenAdmin);

        etName = view.findViewById(R.id.etProfName);
        etAge = view.findViewById(R.id.etProfAge);
        spPronouns = view.findViewById(R.id.spProfPronouns);
        etOrientation = view.findViewById(R.id.etProfOrientation);
        rgLooking = view.findViewById(R.id.rgProfLooking);
        etCity = view.findViewById(R.id.etProfCity);
        etBio = view.findViewById(R.id.etProfBio);

        swIncognito = view.findViewById(R.id.swIncognito);
        swHideDistance = view.findViewById(R.id.swHideDistance);
        swShowOnline = view.findViewById(R.id.swShowOnline);

        spPronouns.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, PRONOUN_OPTIONS));

        View.OnClickListener pickClick = v -> photoPicker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
        ivAvatar.setOnClickListener(pickClick);
        view.findViewById(R.id.btnChangeAvatar).setOnClickListener(pickClick);

        view.findViewById(R.id.btnOpenMall).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), VanityMallActivity.class)));
        btnOpenAdmin.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AdminDashboardActivity.class)));

        View installBanner = view.findViewById(R.id.cardInstallAppBanner);
        view.findViewById(R.id.btnInstallAppShortcut).setOnClickListener(v -> requestHomeScreenShortcut());
        view.findViewById(R.id.btnDismissInstallBanner).setOnClickListener(v -> installBanner.setVisibility(View.GONE));

        view.findViewById(R.id.btnSaveProfile).setOnClickListener(v -> saveProfileChanges());
        view.findViewById(R.id.btnSignOutPrimary).setOnClickListener(v -> performSignOut());
        btnManageBlocked.setOnClickListener(v -> showBlockedAccountsDialog());
        view.findViewById(R.id.btnProfileFirebaseStatus).setOnClickListener(v ->
                FirebaseStatusDialog.show(requireContext(), this::updateAdminVisibility));
        view.findViewById(R.id.btnSignOut).setOnClickListener(v -> performSignOut());

        swIncognito.setOnCheckedChangeListener((buttonView, isChecked) -> savePrivacyIfInteractive());
        swHideDistance.setOnCheckedChangeListener((buttonView, isChecked) -> savePrivacyIfInteractive());
        swShowOnline.setOnCheckedChangeListener((buttonView, isChecked) -> savePrivacyIfInteractive());

        updateAdminVisibility();
        bindFromCurrentUser();
    }

    public void updateAdminVisibility() {
        if (!isAdded() || btnOpenAdmin == null) return;
        boolean isAdmin = AdminConfig.isCurrentUserAdmin(requireContext(), FirestoreProvider.getAuth().getCurrentUser());
        btnOpenAdmin.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
    }

    public void onCurrentUserUpdated() {
        if (isAdded()) {
            bindFromCurrentUser();
            updateAdminVisibility();
        }
    }

    @Nullable
    private VelvetUser getCurrentUser() {
        if (getActivity() instanceof MainActivity) {
            return ((MainActivity) getActivity()).getCurrentUser();
        }
        return null;
    }

    private void bindFromCurrentUser() {
        VelvetUser user = getCurrentUser();
        if (user == null) return;

        isBindingUser = true;
        String activePhoto = pendingPhotoBase64 != null ? pendingPhotoBase64 : user.photoBase64;
        ImageBase64Util.loadProfileImage(ivAvatar, activePhoto, user.displayName, true);
        int frameRes = VanityCatalog.getFrameDrawable(user.getEquippedFrame());
        if (frameRes != 0) {
            frameProfileAvatarRing.setBackgroundResource(frameRes);
        } else {
            frameProfileAvatarRing.setBackground(null);
        }

        StringBuilder nameBuilder = new StringBuilder();
        nameBuilder.append(user.displayName).append(", ").append(user.age);
        if (user.verified) nameBuilder.append(" ✓");
        if (user.vip) nameBuilder.append(" · VIP");
        tvHeaderName.setText(nameBuilder.toString());

        String frameLabel = VanityCatalog.getFrameLabel(user.getEquippedFrame());
        String subLine = user.pronouns + " · " + user.lookingFor
                + (TextUtils.isEmpty(user.city) ? "" : " · " + user.city)
                + (TextUtils.isEmpty(frameLabel) ? "" : " · " + frameLabel);
        tvHeaderSub.setText(subLine);
        tvCoins.setText(user.coinsBalance + " Coins");

        int blockedCount = user.blockedUsers != null ? user.blockedUsers.size() : 0;
        btnManageBlocked.setText("Blocked Accounts (" + blockedCount + ")");

        swIncognito.setChecked(user.incognito);
        swHideDistance.setChecked(user.hideDistance);
        swShowOnline.setChecked(user.showOnline);

        if (!initializedForm) {
            initializedForm = true;
            etName.setText(user.displayName);
            etAge.setText(String.valueOf(user.age));
            etOrientation.setText(user.orientation);
            etCity.setText(user.city);
            etBio.setText(user.bio);
            for (int i = 0; i < PRONOUN_OPTIONS.length; i++) {
                if (PRONOUN_OPTIONS[i].equals(user.pronouns)) {
                    spPronouns.setSelection(i);
                    break;
                }
            }
            if ("Long-term".equals(user.lookingFor)) {
                rgLooking.check(R.id.rbProfLongTerm);
            } else if ("Friends".equals(user.lookingFor)) {
                rgLooking.check(R.id.rbProfFriends);
            } else {
                rgLooking.check(R.id.rbProfDating);
            }
        }
        isBindingUser = false;
    }

    private void handlePickedPhoto(Uri uri) {
        if (uri == null) return;
        Toast.makeText(requireContext(), "Compressing photo...", Toast.LENGTH_SHORT).show();
        Executors.newSingleThreadExecutor().execute(() -> {
            String base64 = ImageBase64Util.uriToCompressedBase64(requireContext(), uri);
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> {
                if (!TextUtils.isEmpty(base64)) {
                    pendingPhotoBase64 = base64;
                    VelvetUser u = getCurrentUser();
                    ImageBase64Util.loadProfileImage(ivAvatar, base64, u != null ? u.displayName : "V", true);
                    Toast.makeText(requireContext(), "Photo ready — tap Save Changes to sync", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(requireContext(), "Could not compress image.", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void saveProfileChanges() {
        String name = etName.getText().toString().trim();
        if (name.length() < 2) {
            Toast.makeText(requireContext(), "Display name must be at least 2 characters.", Toast.LENGTH_SHORT).show();
            return;
        }
        int age;
        try {
            age = Integer.parseInt(etAge.getText().toString().trim());
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Enter a valid age (18+).", Toast.LENGTH_SHORT).show();
            return;
        }
        if (age < 18 || age > 99) {
            Toast.makeText(requireContext(), "Age must be between 18 and 99.", Toast.LENGTH_SHORT).show();
            return;
        }
        String pronouns = PRONOUN_OPTIONS[Math.max(0, spPronouns.getSelectedItemPosition())];
        String orientation = etOrientation.getText().toString().trim();
        String city = etCity.getText().toString().trim();
        String bio = etBio.getText().toString().trim();

        String lookingFor = "Dating";
        int checked = rgLooking.getCheckedRadioButtonId();
        if (checked == R.id.rbProfLongTerm) lookingFor = "Long-term";
        else if (checked == R.id.rbProfFriends) lookingFor = "Friends";

        repository.updateProfile(name, age, pronouns, orientation, lookingFor, city, bio, pendingPhotoBase64,
                new VelvetRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        if (!isAdded()) return;
                        pendingPhotoBase64 = null;
                        Toast.makeText(requireContext(), "Profile saved to Cloud Firestore!", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void savePrivacyIfInteractive() {
        if (isBindingUser) return;
        repository.updatePrivacy(
                swIncognito.isChecked(),
                swHideDistance.isChecked(),
                swShowOnline.isChecked(),
                new VelvetRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        if (isAdded()) Toast.makeText(requireContext(), "Privacy settings synced", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void showBlockedAccountsDialog() {
        VelvetUser user = getCurrentUser();
        List<String> blocked = (user != null && user.blockedUsers != null)
                ? new ArrayList<>(user.blockedUsers) : new ArrayList<>();
        if (blocked.isEmpty()) {
            new MaterialAlertDialogBuilder(requireContext(), R.style.VelvetDialog)
                    .setTitle("Blocked Accounts")
                    .setMessage("You haven't blocked anyone yet.")
                    .setPositiveButton(R.string.action_close, null)
                    .show();
            return;
        }
        String[] labels = new String[blocked.size()];
        for (int i = 0; i < blocked.size(); i++) {
            String uid = blocked.get(i);
            labels[i] = "Unblock user (" + (uid.length() > 10 ? uid.substring(0, 10) + "..." : uid) + ")";
        }
        new MaterialAlertDialogBuilder(requireContext(), R.style.VelvetDialog)
                .setTitle("Tap a user to Unblock")
                .setItems(labels, (d, which) -> {
                    String uidToUnblock = blocked.get(which);
                    repository.unblockUser(uidToUnblock, new VelvetRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            if (isAdded()) Toast.makeText(requireContext(), "User unblocked", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(@NonNull String message) {
                            if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(R.string.action_close, null)
                .show();
    }

    private void requestHomeScreenShortcut() {
        if (!isAdded()) return;
        if (ShortcutManagerCompat.isRequestPinShortcutSupported(requireContext())) {
            Intent launchIntent = new Intent(requireContext(), MainActivity.class);
            launchIntent.setAction(Intent.ACTION_MAIN);
            ShortcutInfoCompat shortcut = new ShortcutInfoCompat.Builder(requireContext(), "velvet_home_shortcut")
                    .setShortLabel("VELVET")
                    .setLongLabel("VELVET — LGBTQ+ Social & Voice")
                    .setIcon(IconCompat.createWithResource(requireContext(), R.mipmap.ic_launcher))
                    .setIntent(launchIntent)
                    .build();
            ShortcutManagerCompat.requestPinShortcut(requireContext(), shortcut, null);
            Toast.makeText(requireContext(), "Home screen shortcut prompt opened!", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(requireContext(), "VELVET is already running as a standalone Android app.", Toast.LENGTH_SHORT).show();
        }
    }

    private void performSignOut() {
        VelvetUser current = getCurrentUser();
        String lastName = current != null && !TextUtils.isEmpty(current.displayName)
                ? current.displayName
                : "";
        repository.setOnlineStatus(false);
        googleAuthHelper.signOut(requireContext(), () -> {
            if (!isAdded()) return;
            Intent intent = new Intent(requireContext(), AuthActivity.class);
            intent.putExtra(AuthActivity.EXTRA_LOGGED_OUT, true);
            intent.putExtra(AuthActivity.EXTRA_LAST_USER_NAME, lastName);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            requireActivity().finish();
        });
    }
}
