package com.example.qluvx.ui.admin;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.qluvx.R;
import com.example.qluvx.data.FirestoreProvider;
import com.example.qluvx.data.VelvetRepository;
import com.example.qluvx.model.UserReport;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.util.AdminConfig;
import com.example.qluvx.util.ImageBase64Util;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Owner / Admin Control Panel:
 * - View & search all registered users
 * - Grant/deduct Coins, toggle VIP & Verified badges, and Ban/Unban accounts
 * - Review submitted user safety reports and resolve or ban directly
 */
public class AdminDashboardActivity extends AppCompatActivity {

    private VelvetRepository repository;
    private ListenerRegistration usersListener;
    private ListenerRegistration reportsListener;

    private final List<VelvetUser> allUsers = new ArrayList<>();
    private final List<VelvetUser> filteredUsers = new ArrayList<>();
    private final List<UserReport> allReports = new ArrayList<>();

    private boolean showingReports = false;
    private String searchQuery = "";

    private TextView tvAdminStats;
    private TextView tabUsers;
    private TextView tabReports;
    private EditText etSearch;
    private RecyclerView rvList;
    private TextView tvEmpty;

    private AdminUserAdapter userAdapter;
    private AdminReportAdapter reportAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!AdminConfig.isCurrentUserAdmin(this, FirestoreProvider.getAuth().getCurrentUser())) {
            Toast.makeText(this, "Admin access restricted to configured ADMIN_EMAIL.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        setContentView(R.layout.activity_admin_dashboard);
        repository = new VelvetRepository(this);

        tvAdminStats = findViewById(R.id.tvAdminStats);
        tabUsers = findViewById(R.id.tabAdminUsers);
        tabReports = findViewById(R.id.tabAdminReports);
        etSearch = findViewById(R.id.etAdminSearch);
        rvList = findViewById(R.id.rvAdminList);
        tvEmpty = findViewById(R.id.tvAdminEmpty);

        findViewById(R.id.btnBackAdmin).setOnClickListener(v -> finish());

        userAdapter = new AdminUserAdapter();
        reportAdapter = new AdminReportAdapter();
        rvList.setLayoutManager(new LinearLayoutManager(this));
        rvList.setAdapter(userAdapter);

        tabUsers.setOnClickListener(v -> switchTab(false));
        tabReports.setOnClickListener(v -> switchTab(true));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.US) : "";
                filterUsers();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        startListeners();
    }

    private void startListeners() {
        usersListener = repository.adminListenAllUsers(new VelvetRepository.Callback<List<VelvetUser>>() {
            @Override
            public void onSuccess(List<VelvetUser> result) {
                allUsers.clear();
                allUsers.addAll(result);
                tabUsers.setText("Users (" + allUsers.size() + ")");
                updateStatsBanner();
                filterUsers();
            }

            @Override
            public void onError(@NonNull String message) {
                Toast.makeText(AdminDashboardActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });

        reportsListener = repository.adminListenReports(new VelvetRepository.Callback<List<UserReport>>() {
            @Override
            public void onSuccess(List<UserReport> result) {
                allReports.clear();
                allReports.addAll(result);
                tabReports.setText("Reports (" + allReports.size() + ")");
                updateStatsBanner();
                if (showingReports) {
                    reportAdapter.notifyDataSetChanged();
                    tvEmpty.setVisibility(allReports.isEmpty() ? View.VISIBLE : View.GONE);
                }
            }

            @Override
            public void onError(@NonNull String message) {
                Toast.makeText(AdminDashboardActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void updateStatsBanner() {
        int bannedCount = 0;
        int vipCount = 0;
        for (VelvetUser u : allUsers) {
            if (u.banned) bannedCount++;
            if (u.vip) vipCount++;
        }
        int openReports = 0;
        for (UserReport r : allReports) {
            if ("open".equalsIgnoreCase(r.status)) openReports++;
        }
        tvAdminStats.setText(allUsers.size() + " users · " + vipCount + " VIP · " + bannedCount + " banned · " + openReports + " open reports");
    }

    private void switchTab(boolean reports) {
        showingReports = reports;
        tabUsers.setBackgroundResource(reports ? R.drawable.bg_velvet_glass_pill : R.drawable.bg_velvet_rose_btn);
        tabUsers.setTextColor(getResources().getColor(reports ? R.color.velvet_text_secondary : R.color.white, null));
        tabReports.setBackgroundResource(reports ? R.drawable.bg_velvet_rose_btn : R.drawable.bg_velvet_glass_pill);
        tabReports.setTextColor(getResources().getColor(reports ? R.color.white : R.color.velvet_text_secondary, null));
        etSearch.setVisibility(reports ? View.GONE : View.VISIBLE);

        if (reports) {
            rvList.setAdapter(reportAdapter);
            reportAdapter.notifyDataSetChanged();
            tvEmpty.setVisibility(allReports.isEmpty() ? View.VISIBLE : View.GONE);
        } else {
            rvList.setAdapter(userAdapter);
            filterUsers();
        }
    }

    private void filterUsers() {
        filteredUsers.clear();
        for (VelvetUser u : allUsers) {
            if (searchQuery.isEmpty()
                    || (u.displayName != null && u.displayName.toLowerCase(Locale.US).contains(searchQuery))
                    || (u.email != null && u.email.toLowerCase(Locale.US).contains(searchQuery))
                    || (u.uid != null && u.uid.toLowerCase(Locale.US).contains(searchQuery))) {
                filteredUsers.add(u);
            }
        }
        userAdapter.notifyDataSetChanged();
        if (!showingReports) {
            tvEmpty.setVisibility(filteredUsers.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private void showManageUserDialog(@NonNull VelvetUser target) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        TextView tvCoinsLabel = new TextView(this);
        tvCoinsLabel.setText("Coin Balance (Grant or Deduct):");
        tvCoinsLabel.setTextColor(getResources().getColor(R.color.velvet_text_secondary, null));
        layout.addView(tvCoinsLabel);

        EditText etCoins = new EditText(this);
        etCoins.setInputType(InputType.TYPE_CLASS_NUMBER);
        etCoins.setText(String.valueOf(target.coinsBalance));
        etCoins.setTextColor(getResources().getColor(R.color.velvet_text_primary, null));
        layout.addView(etCoins);

        // Quick +500 / -100 coin buttons
        LinearLayout quickRow = new LinearLayout(this);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView btnPlus500 = new TextView(this);
        btnPlus500.setText("  +500 Coins  ");
        btnPlus500.setPadding(16, 12, 16, 12);
        btnPlus500.setTextColor(getResources().getColor(R.color.velvet_gold, null));
        btnPlus500.setBackgroundResource(R.drawable.bg_velvet_gold_pill);
        btnPlus500.setOnClickListener(v -> {
            long cur = parseCoins(etCoins.getText().toString(), target.coinsBalance);
            etCoins.setText(String.valueOf(cur + 500));
        });

        TextView btnMinus100 = new TextView(this);
        btnMinus100.setText("  -100 Coins  ");
        btnMinus100.setPadding(16, 12, 16, 12);
        btnMinus100.setTextColor(getResources().getColor(R.color.velvet_rose_light, null));
        btnMinus100.setBackgroundResource(R.drawable.bg_velvet_glass_pill);
        btnMinus100.setOnClickListener(v -> {
            long cur = parseCoins(etCoins.getText().toString(), target.coinsBalance);
            etCoins.setText(String.valueOf(Math.max(0, cur - 100)));
        });

        quickRow.addView(btnPlus500);
        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(16, 1));
        quickRow.addView(spacer);
        quickRow.addView(btnMinus100);
        layout.addView(quickRow);

        CheckBox cbVip = new CheckBox(this);
        cbVip.setText("VIP Gold Badge");
        cbVip.setTextColor(getResources().getColor(R.color.velvet_gold, null));
        cbVip.setChecked(target.vip);
        layout.addView(cbVip);

        CheckBox cbVerified = new CheckBox(this);
        cbVerified.setText("Verified Checkmark Badge");
        cbVerified.setTextColor(getResources().getColor(R.color.velvet_cyan, null));
        cbVerified.setChecked(target.verified);
        layout.addView(cbVerified);

        CheckBox cbBanned = new CheckBox(this);
        cbBanned.setText("Ban User (blocks login immediately)");
        cbBanned.setTextColor(getResources().getColor(R.color.velvet_danger, null));
        cbBanned.setChecked(target.banned);
        layout.addView(cbBanned);

        new MaterialAlertDialogBuilder(this, R.style.VelvetDialog)
                .setTitle("Manage " + target.displayName)
                .setView(layout)
                .setPositiveButton("Save Changes", (d, w) -> {
                    long nextCoins = parseCoins(etCoins.getText().toString(), target.coinsBalance);
                    repository.adminUpdateUser(
                            target.uid,
                            nextCoins,
                            cbVip.isChecked(),
                            cbVerified.isChecked(),
                            cbBanned.isChecked(),
                            new VelvetRepository.Callback<Void>() {
                                @Override
                                public void onSuccess(Void result) {
                                    Toast.makeText(AdminDashboardActivity.this,
                                            "Updated " + target.displayName, Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onError(@NonNull String message) {
                                    Toast.makeText(AdminDashboardActivity.this, message, Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private long parseCoins(String raw, long fallback) {
        try {
            return Math.max(0L, Long.parseLong(raw.trim()));
        } catch (Exception e) {
            return fallback;
        }
    }

    private void banUserByUid(@NonNull String targetUid, @NonNull String targetName) {
        VelvetUser found = null;
        for (VelvetUser u : allUsers) {
            if (targetUid.equals(u.uid)) {
                found = u;
                break;
            }
        }
        if (found == null) {
            Toast.makeText(this, "User document not loaded yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        repository.adminUpdateUser(found.uid, found.coinsBalance, found.vip, found.verified, true,
                new VelvetRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        Toast.makeText(AdminDashboardActivity.this, "Banned " + targetName, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        Toast.makeText(AdminDashboardActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (usersListener != null) usersListener.remove();
        if (reportsListener != null) reportsListener.remove();
    }

    private class AdminUserAdapter extends RecyclerView.Adapter<AdminUserAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_admin_user, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            VelvetUser u = filteredUsers.get(position);
            ImageBase64Util.loadProfileImage(h.ivAvatar, u.photoBase64, u.displayName, true);
            h.tvName.setText(u.displayName + ", " + u.age);
            String emailOrUid = !TextUtils.isEmpty(u.email) ? u.email : u.uid;
            h.tvMeta.setText(emailOrUid);

            StringBuilder badges = new StringBuilder();
            badges.append(u.coinsBalance).append(" Coins");
            if (u.vip) badges.append(" · VIP");
            if (u.verified) badges.append(" · ✓ Verified");
            if (u.banned) badges.append(" · BANNED");
            h.tvBadges.setText(badges.toString());
            h.tvBadges.setTextColor(getResources().getColor(
                    u.banned ? R.color.velvet_danger : R.color.velvet_gold, null));

            h.btnManage.setOnClickListener(v -> showManageUserDialog(u));
            h.itemView.setOnClickListener(v -> showManageUserDialog(u));
        }

        @Override
        public int getItemCount() {
            return filteredUsers.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final ImageView ivAvatar;
            final TextView tvName;
            final TextView tvMeta;
            final TextView tvBadges;
            final TextView btnManage;

            Holder(@NonNull View itemView) {
                super(itemView);
                ivAvatar = itemView.findViewById(R.id.ivAdminUserAvatar);
                tvName = itemView.findViewById(R.id.tvAdminUserName);
                tvMeta = itemView.findViewById(R.id.tvAdminUserMeta);
                tvBadges = itemView.findViewById(R.id.tvAdminUserBadges);
                btnManage = itemView.findViewById(R.id.btnAdminManageUser);
            }
        }
    }

    private class AdminReportAdapter extends RecyclerView.Adapter<AdminReportAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_admin_report, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            UserReport r = allReports.get(position);
            h.tvTarget.setText("Reported: " + r.targetName);
            h.tvStatus.setText(r.status != null ? r.status.toUpperCase(Locale.US) : "OPEN");
            h.tvReason.setText("Reason: " + r.reason);
            h.tvDetails.setText(!TextUtils.isEmpty(r.details) ? r.details : "No additional details provided.");

            h.btnResolve.setOnClickListener(v -> repository.adminUpdateReportStatus(
                    r.reportId, "resolved", new VelvetRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            Toast.makeText(AdminDashboardActivity.this, "Report marked resolved", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(@NonNull String message) {
                            Toast.makeText(AdminDashboardActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    }));

            h.btnBanTarget.setOnClickListener(v -> banUserByUid(r.targetUid, r.targetName));
        }

        @Override
        public int getItemCount() {
            return allReports.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final TextView tvTarget;
            final TextView tvStatus;
            final TextView tvReason;
            final TextView tvDetails;
            final TextView btnResolve;
            final TextView btnBanTarget;

            Holder(@NonNull View itemView) {
                super(itemView);
                tvTarget = itemView.findViewById(R.id.tvReportTarget);
                tvStatus = itemView.findViewById(R.id.tvReportStatus);
                tvReason = itemView.findViewById(R.id.tvReportReason);
                tvDetails = itemView.findViewById(R.id.tvReportDetails);
                btnResolve = itemView.findViewById(R.id.btnReportResolve);
                btnBanTarget = itemView.findViewById(R.id.btnReportBanTarget);
            }
        }
    }
}
