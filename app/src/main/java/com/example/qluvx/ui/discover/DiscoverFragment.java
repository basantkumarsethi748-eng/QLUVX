package com.example.qluvx.ui.discover;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.example.qluvx.MainActivity;
import com.example.qluvx.R;
import com.example.qluvx.data.VelvetRepository;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.ui.chat.ChatRoomActivity;
import com.example.qluvx.util.ImageBase64Util;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Velvet Discover tab:
 * - Real-time Firestore listener on non-incognito users
 * - 3-Column Nearby Grid & Full-Screen Card Swipe toggle
 * - Working Filters (Age Range, Looking For, Online Only, VIP Only)
 * - Reciprocal Like -> "It's a Match!" dialog with direct message shortcut
 * - Safety Block & Report modals
 */
public class DiscoverFragment extends Fragment {

    private VelvetRepository repository;
    private ListenerRegistration usersListener;
    private ListenerRegistration likesListener;

    private final List<VelvetUser> allUsers = new ArrayList<>();
    private final List<VelvetUser> filteredUsers = new ArrayList<>();
    private final Set<String> likedUids = new HashSet<>();
    private final Set<String> passedUids = new HashSet<>();

    private boolean isSwipeMode = false;
    private int swipeIndex = 0;

    // Filter state
    private int minAge = 18;
    private int maxAge = 99;
    private String filterLookingFor = "All";
    private boolean filterOnlineOnly = false;
    private boolean filterVipOnly = false;

    private TextView btnModeGrid;
    private TextView btnModeSwipe;
    private TextView btnFilters;
    private TextView tvMemberCount;
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvDiscoverGrid;
    private LinearLayout layoutSwipeMode;
    private LinearLayout layoutEmpty;
    private ProgressBar progressDiscover;

    // Swipe card views
    private ImageView ivSwipePhoto;
    private TextView tvSwipeOnlinePill;
    private TextView tvSwipeVipPill;
    private TextView tvSwipeNameAge;
    private TextView tvSwipeMeta;
    private TextView tvSwipeBio;

    private DiscoverGridAdapter gridAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_discover, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repository = new VelvetRepository(requireContext());

        btnModeGrid = view.findViewById(R.id.btnModeGrid);
        btnModeSwipe = view.findViewById(R.id.btnModeSwipe);
        btnFilters = view.findViewById(R.id.btnFilters);
        tvMemberCount = view.findViewById(R.id.tvMemberCount);
        swipeRefresh = view.findViewById(R.id.swipeRefreshDiscover);
        rvDiscoverGrid = view.findViewById(R.id.rvDiscoverGrid);
        layoutSwipeMode = view.findViewById(R.id.layoutSwipeMode);
        layoutEmpty = view.findViewById(R.id.layoutDiscoverEmpty);
        progressDiscover = view.findViewById(R.id.progressDiscover);

        ivSwipePhoto = view.findViewById(R.id.ivSwipePhoto);
        tvSwipeOnlinePill = view.findViewById(R.id.tvSwipeOnlinePill);
        tvSwipeVipPill = view.findViewById(R.id.tvSwipeVipPill);
        tvSwipeNameAge = view.findViewById(R.id.tvSwipeNameAge);
        tvSwipeMeta = view.findViewById(R.id.tvSwipeMeta);
        tvSwipeBio = view.findViewById(R.id.tvSwipeBio);

        gridAdapter = new DiscoverGridAdapter();
        rvDiscoverGrid.setLayoutManager(new GridLayoutManager(requireContext(), 3));
        rvDiscoverGrid.setAdapter(gridAdapter);

        btnModeGrid.setOnClickListener(v -> setSwipeMode(false));
        btnModeSwipe.setOnClickListener(v -> setSwipeMode(true));
        btnFilters.setOnClickListener(v -> showFilterDialog());
        view.findViewById(R.id.btnResetFilters).setOnClickListener(v -> resetFilters());

        view.findViewById(R.id.btnSwipePass).setOnClickListener(v -> handleSwipePass());
        view.findViewById(R.id.btnSwipeLike).setOnClickListener(v -> handleSwipeLike(false));
        view.findViewById(R.id.btnSwipeSuperLike).setOnClickListener(v -> handleSwipeLike(true));
        view.findViewById(R.id.btnSwipeMore).setOnClickListener(v -> {
            VelvetUser active = getCurrentSwipeCandidate();
            if (active != null) showProfileModal(active);
        });

        swipeRefresh.setColorSchemeResources(R.color.velvet_rose);
        swipeRefresh.setOnRefreshListener(() -> {
            applyFiltersAndRender();
            swipeRefresh.setRefreshing(false);
        });

        startListeners();
    }

    private void startListeners() {
        usersListener = repository.listenToDiscoverUsers(new VelvetRepository.Callback<List<VelvetUser>>() {
            @Override
            public void onSuccess(List<VelvetUser> result) {
                if (!isAdded()) return;
                progressDiscover.setVisibility(View.GONE);
                allUsers.clear();
                allUsers.addAll(result);
                applyFiltersAndRender();
            }

            @Override
            public void onError(@NonNull String message) {
                if (!isAdded()) return;
                progressDiscover.setVisibility(View.GONE);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });

        likesListener = repository.listenToMyLikedUids(new VelvetRepository.Callback<Set<String>>() {
            @Override
            public void onSuccess(Set<String> result) {
                if (!isAdded()) return;
                likedUids.clear();
                likedUids.addAll(result);
                gridAdapter.notifyDataSetChanged();
            }

            @Override
            public void onError(@NonNull String message) {
                // Non-fatal
            }
        });
    }

    public void onCurrentUserUpdated() {
        if (isAdded()) {
            applyFiltersAndRender();
        }
    }

    @Nullable
    private VelvetUser getCurrentUser() {
        if (getActivity() instanceof MainActivity) {
            return ((MainActivity) getActivity()).getCurrentUser();
        }
        return null;
    }

    private void setSwipeMode(boolean swipe) {
        isSwipeMode = swipe;
        btnModeGrid.setBackgroundResource(swipe ? 0 : R.drawable.bg_velvet_rose_btn);
        btnModeGrid.setTextColor(getResources().getColor(swipe ? R.color.velvet_text_secondary : R.color.white, null));
        btnModeSwipe.setBackgroundResource(swipe ? R.drawable.bg_velvet_rose_btn : 0);
        btnModeSwipe.setTextColor(getResources().getColor(swipe ? R.color.white : R.color.velvet_text_secondary, null));
        renderModeVisibility();
    }

    private void resetFilters() {
        minAge = 18;
        maxAge = 99;
        filterLookingFor = "All";
        filterOnlineOnly = false;
        filterVipOnly = false;
        passedUids.clear();
        swipeIndex = 0;
        applyFiltersAndRender();
    }

    private void applyFiltersAndRender() {
        String myUid = repository.getCurrentUid();
        VelvetUser me = getCurrentUser();
        Set<String> blocked = new HashSet<>();
        if (me != null && me.blockedUsers != null) {
            blocked.addAll(me.blockedUsers);
        }

        filteredUsers.clear();
        for (VelvetUser u : allUsers) {
            if (u.uid == null || u.uid.equals(myUid)) continue;
            if (u.incognito) continue;
            if (blocked.contains(u.uid)) continue;
            if (u.age < minAge || u.age > maxAge) continue;
            if (!"All".equals(filterLookingFor) && !filterLookingFor.equals(u.lookingFor)) continue;
            if (filterOnlineOnly && !(u.online && u.showOnline)) continue;
            if (filterVipOnly && !u.vip) continue;
            filteredUsers.add(u);
        }

        int activeFilters = 0;
        if (minAge > 18 || maxAge < 99) activeFilters++;
        if (!"All".equals(filterLookingFor)) activeFilters++;
        if (filterOnlineOnly) activeFilters++;
        if (filterVipOnly) activeFilters++;
        btnFilters.setText(activeFilters > 0 ? "Filters (" + activeFilters + ")" : getString(R.string.discover_filters));
        tvMemberCount.setText(filteredUsers.size() + " live");

        gridAdapter.notifyDataSetChanged();
        renderModeVisibility();
    }

    private void renderModeVisibility() {
        if (filteredUsers.isEmpty()) {
            swipeRefresh.setVisibility(View.GONE);
            layoutSwipeMode.setVisibility(View.GONE);
            layoutEmpty.setVisibility(View.VISIBLE);
            return;
        }
        layoutEmpty.setVisibility(View.GONE);
        if (isSwipeMode) {
            swipeRefresh.setVisibility(View.GONE);
            layoutSwipeMode.setVisibility(View.VISIBLE);
            bindSwipeCandidate();
        } else {
            layoutSwipeMode.setVisibility(View.GONE);
            swipeRefresh.setVisibility(View.VISIBLE);
        }
    }

    @Nullable
    private VelvetUser getCurrentSwipeCandidate() {
        if (filteredUsers.isEmpty()) return null;
        for (int offset = 0; offset < filteredUsers.size(); offset++) {
            int idx = (swipeIndex + offset) % filteredUsers.size();
            VelvetUser candidate = filteredUsers.get(idx);
            if (!passedUids.contains(candidate.uid)) {
                swipeIndex = idx;
                return candidate;
            }
        }
        // All passed -> loop back smoothly
        passedUids.clear();
        swipeIndex = 0;
        return filteredUsers.get(0);
    }

    private void bindSwipeCandidate() {
        VelvetUser user = getCurrentSwipeCandidate();
        if (user == null) {
            layoutSwipeMode.setVisibility(View.GONE);
            layoutEmpty.setVisibility(View.VISIBLE);
            return;
        }
        ImageBase64Util.loadProfileImage(ivSwipePhoto, user.photoBase64, user.displayName, false);
        tvSwipeNameAge.setText(user.displayName + ", " + user.age);
        String cityPart = (user.hideDistance || TextUtils.isEmpty(user.city)) ? "Nearby" : user.city;
        tvSwipeMeta.setText(user.pronouns + " · " + user.lookingFor + " · " + cityPart);
        tvSwipeBio.setText(!TextUtils.isEmpty(user.bio) ? user.bio : "Exploring Velvet tonight.");
        tvSwipeOnlinePill.setVisibility(user.online && user.showOnline ? View.VISIBLE : View.GONE);
        tvSwipeVipPill.setVisibility(user.vip ? View.VISIBLE : View.GONE);
    }

    private void handleSwipePass() {
        VelvetUser candidate = getCurrentSwipeCandidate();
        if (candidate == null) return;
        passedUids.add(candidate.uid);
        swipeIndex++;
        bindSwipeCandidate();
    }

    private void handleSwipeLike(boolean superLike) {
        VelvetUser candidate = getCurrentSwipeCandidate();
        if (candidate == null) return;
        performLike(candidate, superLike, () -> {
            passedUids.add(candidate.uid);
            swipeIndex++;
            bindSwipeCandidate();
        });
    }

    private void performLike(@NonNull VelvetUser target, boolean superLike, @Nullable Runnable onDone) {
        VelvetUser me = getCurrentUser();
        if (me == null) {
            Toast.makeText(requireContext(), "Loading your profile...", Toast.LENGTH_SHORT).show();
            return;
        }
        repository.likeUser(me, target, superLike, new VelvetRepository.LikeResultCallback() {
            @Override
            public void onSuccess(boolean isMutualMatch, @Nullable String matchId) {
                if (!isAdded()) return;
                likedUids.add(target.uid);
                gridAdapter.notifyDataSetChanged();
                if (isMutualMatch && matchId != null) {
                    showMatchDialog(target, matchId);
                } else {
                    Toast.makeText(requireContext(),
                            superLike ? "Super Liked " + target.displayName + "!" : "Liked " + target.displayName,
                            Toast.LENGTH_SHORT).show();
                }
                if (onDone != null) onDone.run();
            }

            @Override
            public void onError(@NonNull String message) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showMatchDialog(@NonNull VelvetUser target, @NonNull String matchId) {
        new MaterialAlertDialogBuilder(requireContext(), R.style.VelvetDialog)
                .setTitle(R.string.match_title)
                .setMessage("You and " + target.displayName + " liked each other! Open your private chat to send messages or 5-second disappearing photos.")
                .setPositiveButton(R.string.match_send_message, (d, w) -> {
                    Intent intent = new Intent(requireContext(), ChatRoomActivity.class);
                    intent.putExtra(ChatRoomActivity.EXTRA_MATCH_ID, matchId);
                    intent.putExtra(ChatRoomActivity.EXTRA_PEER_UID, target.uid);
                    intent.putExtra(ChatRoomActivity.EXTRA_PEER_NAME, target.displayName);
                    startActivity(intent);
                })
                .setNegativeButton(R.string.match_keep_exploring, null)
                .show();
    }

    private void showProfileModal(@NonNull VelvetUser user) {
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, pad / 2);

        ImageView photo = new ImageView(requireContext());
        photo.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (220 * getResources().getDisplayMetrics().density)));
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ImageBase64Util.loadProfileImage(photo, user.photoBase64, user.displayName, false);
        container.addView(photo);

        TextView details = new TextView(requireContext());
        details.setPadding(0, pad / 2, 0, 0);
        details.setTextColor(getResources().getColor(R.color.velvet_text_secondary, null));
        String cityStr = (user.hideDistance || TextUtils.isEmpty(user.city)) ? "Location hidden" : user.city;
        StringBuilder sb = new StringBuilder();
        sb.append(user.pronouns).append(" · ").append(TextUtils.isEmpty(user.orientation) ? "LGBTQ+" : user.orientation);
        sb.append("\nLooking for: ").append(user.lookingFor);
        sb.append("\nCity: ").append(cityStr);
        if (!TextUtils.isEmpty(user.bio)) {
            sb.append("\n\n").append(user.bio);
        }
        details.setText(sb.toString());
        container.addView(details);

        new MaterialAlertDialogBuilder(requireContext(), R.style.VelvetDialog)
                .setTitle(user.displayName + ", " + user.age + (user.vip ? " · VIP" : ""))
                .setView(container)
                .setPositiveButton("♥ Like", (d, w) -> performLike(user, false, null))
                .setNeutralButton("Block / Report", (d, w) -> showSafetyDialog(user))
                .setNegativeButton(R.string.action_close, null)
                .show();
    }

    private void showSafetyDialog(@NonNull VelvetUser target) {
        String[] actions = new String[]{
                "Block " + target.displayName + " (hide immediately)",
                "Report " + target.displayName + " for safety review"
        };
        new MaterialAlertDialogBuilder(requireContext(), R.style.VelvetDialog)
                .setTitle("Safety & Privacy")
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        repository.blockUser(target.uid, new VelvetRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void result) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), "Blocked " + target.displayName, Toast.LENGTH_SHORT).show();
                                applyFiltersAndRender();
                            }

                            @Override
                            public void onError(@NonNull String message) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                            }
                        });
                    } else {
                        showReportDialog(target);
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void showReportDialog(@NonNull VelvetUser target) {
        String[] reasons = new String[]{"Harassment or hate speech", "Fake profile / spam", "Inappropriate content", "Safety concern"};
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        Spinner spReason = new Spinner(requireContext());
        spReason.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, reasons));
        layout.addView(spReason);

        EditText etDetails = new EditText(requireContext());
        etDetails.setHint("Optional details...");
        etDetails.setTextColor(getResources().getColor(R.color.velvet_text_primary, null));
        etDetails.setHintTextColor(getResources().getColor(R.color.velvet_text_muted, null));
        layout.addView(etDetails);

        new MaterialAlertDialogBuilder(requireContext(), R.style.VelvetDialog)
                .setTitle("Report " + target.displayName)
                .setView(layout)
                .setPositiveButton("Submit Report", (d, w) -> {
                    String reason = reasons[Math.max(0, spReason.getSelectedItemPosition())];
                    String details = etDetails.getText().toString().trim();
                    repository.reportUser(target.uid, target.displayName, reason, details, new VelvetRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(), "Report submitted. Thank you for keeping Velvet safe.", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(@NonNull String message) {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void showFilterDialog() {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etMinAge = new EditText(requireContext());
        etMinAge.setHint("Min Age (18+)");
        etMinAge.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etMinAge.setText(String.valueOf(minAge));
        etMinAge.setTextColor(getResources().getColor(R.color.velvet_text_primary, null));
        layout.addView(etMinAge);

        EditText etMaxAge = new EditText(requireContext());
        etMaxAge.setHint("Max Age (up to 99)");
        etMaxAge.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etMaxAge.setText(String.valueOf(maxAge));
        etMaxAge.setTextColor(getResources().getColor(R.color.velvet_text_primary, null));
        layout.addView(etMaxAge);

        String[] lookingOpts = new String[]{"All", "Dating", "Long-term", "Friends"};
        Spinner spLooking = new Spinner(requireContext());
        spLooking.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, lookingOpts));
        for (int i = 0; i < lookingOpts.length; i++) {
            if (lookingOpts[i].equals(filterLookingFor)) spLooking.setSelection(i);
        }
        layout.addView(spLooking);

        CheckBox cbOnline = new CheckBox(requireContext());
        cbOnline.setText("Online Now Only");
        cbOnline.setTextColor(getResources().getColor(R.color.velvet_text_primary, null));
        cbOnline.setChecked(filterOnlineOnly);
        layout.addView(cbOnline);

        CheckBox cbVip = new CheckBox(requireContext());
        cbVip.setText("VIP Members Only");
        cbVip.setTextColor(getResources().getColor(R.color.velvet_text_primary, null));
        cbVip.setChecked(filterVipOnly);
        layout.addView(cbVip);

        new MaterialAlertDialogBuilder(requireContext(), R.style.VelvetDialog)
                .setTitle("Discovery Filters")
                .setView(layout)
                .setPositiveButton("Apply", (d, w) -> {
                    try {
                        minAge = Math.max(18, Integer.parseInt(etMinAge.getText().toString().trim()));
                    } catch (Exception ignored) {
                        minAge = 18;
                    }
                    try {
                        maxAge = Math.min(99, Math.max(minAge, Integer.parseInt(etMaxAge.getText().toString().trim())));
                    } catch (Exception ignored) {
                        maxAge = 99;
                    }
                    filterLookingFor = lookingOpts[Math.max(0, spLooking.getSelectedItemPosition())];
                    filterOnlineOnly = cbOnline.isChecked();
                    filterVipOnly = cbVip.isChecked();
                    swipeIndex = 0;
                    applyFiltersAndRender();
                })
                .setNeutralButton("Reset", (d, w) -> resetFilters())
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (usersListener != null) usersListener.remove();
        if (likesListener != null) likesListener.remove();
    }

    private class DiscoverGridAdapter extends RecyclerView.Adapter<DiscoverGridAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_discover_grid, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            VelvetUser user = filteredUsers.get(position);
            ImageBase64Util.loadProfileImage(h.ivPhoto, user.photoBase64, user.displayName, false);
            h.tvNameAge.setText(user.displayName + ", " + user.age);
            String sub = (!user.hideDistance && !TextUtils.isEmpty(user.city)) ? user.city : user.pronouns;
            h.tvSub.setText(sub);
            h.viewOnlineDot.setVisibility(user.online && user.showOnline ? View.VISIBLE : View.INVISIBLE);
            h.tvVip.setVisibility(user.vip ? View.VISIBLE : View.GONE);
            h.tvVerified.setVisibility(user.verified ? View.VISIBLE : View.GONE);
            h.tvLiked.setVisibility(likedUids.contains(user.uid) ? View.VISIBLE : View.GONE);

            com.example.qluvx.util.VanityCatalog.MallItem frameItem =
                    com.example.qluvx.util.VanityCatalog.findById(user.getEquippedFrame());
            if (frameItem != null) {
                h.tvFrameBadge.setText(frameItem.badge);
                h.tvFrameBadge.setVisibility(View.VISIBLE);
                h.viewFrameRim.setVisibility(View.VISIBLE);
                int rimBg = com.example.qluvx.util.VanityCatalog.FRAME_GOLD_CROWN.equals(frameItem.id)
                        ? R.drawable.bg_velvet_gold_pill
                        : (com.example.qluvx.util.VanityCatalog.FRAME_ROSE_NEON.equals(frameItem.id)
                        ? R.drawable.bg_velvet_rose_outline_btn
                        : R.drawable.bg_velvet_glass);
                h.viewFrameRim.setBackgroundResource(rimBg);
                h.viewFrameRim.setAlpha(0.35f);
            } else {
                h.tvFrameBadge.setVisibility(View.GONE);
                h.viewFrameRim.setVisibility(View.GONE);
            }

            h.itemView.setOnClickListener(v -> showProfileModal(user));
        }

        @Override
        public int getItemCount() {
            return filteredUsers.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final ImageView ivPhoto;
            final View viewFrameRim;
            final TextView tvFrameBadge;
            final TextView tvNameAge;
            final TextView tvSub;
            final View viewOnlineDot;
            final TextView tvVerified;
            final TextView tvVip;
            final TextView tvLiked;

            Holder(@NonNull View itemView) {
                super(itemView);
                ivPhoto = itemView.findViewById(R.id.ivGridPhoto);
                viewFrameRim = itemView.findViewById(R.id.viewGridFrameRim);
                tvFrameBadge = itemView.findViewById(R.id.tvGridFrameBadge);
                tvNameAge = itemView.findViewById(R.id.tvGridNameAge);
                tvSub = itemView.findViewById(R.id.tvGridSub);
                viewOnlineDot = itemView.findViewById(R.id.viewOnlineDot);
                tvVerified = itemView.findViewById(R.id.tvGridVerified);
                tvVip = itemView.findViewById(R.id.tvGridVip);
                tvLiked = itemView.findViewById(R.id.tvGridLiked);
            }
        }
    }
}
