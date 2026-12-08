package com.example.qluvx;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import com.example.qluvx.auth.AuthActivity;
import com.example.qluvx.auth.GoogleAuthHelper;
import com.example.qluvx.data.FirestoreProvider;
import com.example.qluvx.data.VelvetRepository;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.ui.chat.ChatsFragment;
import com.example.qluvx.ui.common.FirebaseStatusDialog;
import com.example.qluvx.ui.discover.DiscoverFragment;
import com.example.qluvx.ui.live.LivePkFragment;
import com.example.qluvx.ui.party.VoicePartyFragment;
import com.example.qluvx.ui.profile.ProfileFragment;
import com.example.qluvx.util.NetworkMonitor;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;

/**
 * Auth-gated 5-tab Velvet hub:
 * Discover · Voice · Live PK · Chat · Profile
 */
public class MainActivity extends AppCompatActivity {

    private VelvetRepository velvetRepository;
    private GoogleAuthHelper googleAuthHelper;
    private NetworkMonitor networkMonitor;
    private ListenerRegistration currentUserListener;
    @Nullable
    private VelvetUser currentUser;

    private TextView tvHeaderCoins;
    private View layoutOfflineBanner;
    private Fragment activeFragment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseUser firebaseUser = FirestoreProvider.getAuth().getCurrentUser();
        if (firebaseUser == null) {
            redirectToAuth();
            return;
        }

        setContentView(R.layout.activity_main);
        velvetRepository = new VelvetRepository(this);
        googleAuthHelper = new GoogleAuthHelper(this);
        networkMonitor = new NetworkMonitor(this);
        tvHeaderCoins = findViewById(R.id.tvHeaderCoins);
        layoutOfflineBanner = findViewById(R.id.layoutOfflineBanner);
        View topHeader = findViewById(R.id.layoutTopHeader);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        final int minTopPadPx = Math.round(24 * getResources().getDisplayMetrics().density);
        final int headerBottomPadPx = Math.round(12 * getResources().getDisplayMetrics().density);
        final int headerHorizPadPx = Math.round(16 * getResources().getDisplayMetrics().density);
        ViewCompat.setOnApplyWindowInsetsListener(topHeader, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            int topPad = Math.max(bars.top + Math.round(8 * getResources().getDisplayMetrics().density), minTopPadPx);
            v.setPadding(headerHorizPadPx, topPad, headerHorizPadPx, headerBottomPadPx);
            return windowInsets;
        });
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), bars.bottom);
            return windowInsets;
        });

        findViewById(R.id.btnOfflineReconnect).setOnClickListener(v -> attemptReconnect());
        findViewById(R.id.btnHeaderFirebase).setOnClickListener(v -> FirebaseStatusDialog.show(this, () -> {
            if (activeFragment instanceof ProfileFragment) {
                ((ProfileFragment) activeFragment).updateAdminVisibility();
            }
        }));

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_discover) {
                switchTab(new DiscoverFragment());
                return true;
            } else if (id == R.id.nav_voice) {
                switchTab(new VoicePartyFragment());
                return true;
            } else if (id == R.id.nav_live_pk) {
                switchTab(new LivePkFragment());
                return true;
            } else if (id == R.id.nav_chat) {
                switchTab(new ChatsFragment());
                return true;
            } else if (id == R.id.nav_profile) {
                switchTab(new ProfileFragment());
                return true;
            }
            return false;
        });

        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.nav_discover);
        }

        listenToCurrentUser();
    }

    private void listenToCurrentUser() {
        currentUserListener = velvetRepository.listenToCurrentUser(new VelvetRepository.Callback<VelvetUser>() {
            @Override
            public void onSuccess(VelvetUser user) {
                if (user == null || TextUtils.isEmpty(user.displayName)) {
                    redirectToAuth(false);
                    return;
                }
                if (user.banned) {
                    if (currentUserListener != null) {
                        currentUserListener.remove();
                        currentUserListener = null;
                    }
                    googleAuthHelper.signOut(MainActivity.this, () -> redirectToAuth(true));
                    return;
                }
                currentUser = user;
                tvHeaderCoins.setText(user.coinsBalance + " Coins");
                if (activeFragment instanceof DiscoverFragment) {
                    ((DiscoverFragment) activeFragment).onCurrentUserUpdated();
                } else if (activeFragment instanceof ProfileFragment) {
                    ((ProfileFragment) activeFragment).onCurrentUserUpdated();
                }
            }

            @Override
            public void onError(@NonNull String message) {
                // Keep current cached state
            }
        });
    }

    private void switchTab(@NonNull Fragment fragment) {
        activeFragment = fragment;
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    @Nullable
    public VelvetUser getCurrentUser() {
        return currentUser;
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (networkMonitor != null) {
            networkMonitor.start(this::updateOfflineBanner);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (velvetRepository != null && currentUser != null && currentUser.showOnline) {
            velvetRepository.setOnlineStatus(true);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (networkMonitor != null) {
            networkMonitor.stop();
        }
        if (velvetRepository != null && FirestoreProvider.getAuth().getCurrentUser() != null) {
            velvetRepository.setOnlineStatus(false);
        }
    }

    private void updateOfflineBanner(boolean isOnline) {
        if (layoutOfflineBanner != null) {
            layoutOfflineBanner.setVisibility(isOnline ? View.GONE : View.VISIBLE);
        }
    }

    private void attemptReconnect() {
        if (networkMonitor != null && networkMonitor.isOnline()) {
            FirestoreProvider.getDb(this).enableNetwork();
            updateOfflineBanner(true);
            Toast.makeText(this, "Reconnected to Velvet Cloud", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Still offline — check Wi-Fi or mobile data", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (currentUserListener != null) {
            currentUserListener.remove();
        }
    }

    private void redirectToAuth() {
        redirectToAuth(false);
    }

    private void redirectToAuth(boolean bannedNotice) {
        Intent intent = new Intent(this, AuthActivity.class);
        if (bannedNotice) {
            intent.putExtra(AuthActivity.EXTRA_BANNED_NOTICE, true);
        }
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
