package com.example.qluvx.ui.mall;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.qluvx.R;
import com.example.qluvx.data.VelvetRepository;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.util.SoundboardSynth;
import com.example.qluvx.util.VanityCatalog;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.List;

/**
 * Velvet Vanity Mall:
 * Spend real Firestore coins to purchase and equip Avatar Frames, Entrance Vehicles, and Chat Bubbles.
 * Persists owned items to users/{uid}.inventory and active items to users/{uid}.equipped.
 */
public class VanityMallActivity extends AppCompatActivity {

    private VelvetRepository repository;
    private ListenerRegistration userListener;
    @Nullable
    private VelvetUser currentUser;

    private String selectedCategory = VanityCatalog.CAT_FRAME;
    private final List<VanityCatalog.MallItem> visibleItems = new ArrayList<>();

    private TextView tvMallCoins;
    private TextView tabFrames;
    private TextView tabVehicles;
    private TextView tabBubbles;
    private MallAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vanity_mall);

        repository = new VelvetRepository(this);
        tvMallCoins = findViewById(R.id.tvMallCoins);
        tabFrames = findViewById(R.id.tabMallFrames);
        tabVehicles = findViewById(R.id.tabMallVehicles);
        tabBubbles = findViewById(R.id.tabMallBubbles);

        findViewById(R.id.btnBackMall).setOnClickListener(v -> finish());

        RecyclerView rv = findViewById(R.id.rvMallItems);
        adapter = new MallAdapter();
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        tabFrames.setOnClickListener(v -> selectCategory(VanityCatalog.CAT_FRAME));
        tabVehicles.setOnClickListener(v -> selectCategory(VanityCatalog.CAT_VEHICLE));
        tabBubbles.setOnClickListener(v -> selectCategory(VanityCatalog.CAT_BUBBLE));

        selectCategory(VanityCatalog.CAT_FRAME);

        userListener = repository.listenToCurrentUser(new VelvetRepository.Callback<VelvetUser>() {
            @Override
            public void onSuccess(VelvetUser result) {
                currentUser = result;
                if (result != null) {
                    tvMallCoins.setText(result.coinsBalance + " Coins");
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onError(@NonNull String message) {
                Toast.makeText(VanityMallActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void selectCategory(@NonNull String category) {
        selectedCategory = category;
        styleTab(tabFrames, VanityCatalog.CAT_FRAME.equals(category));
        styleTab(tabVehicles, VanityCatalog.CAT_VEHICLE.equals(category));
        styleTab(tabBubbles, VanityCatalog.CAT_BUBBLE.equals(category));

        visibleItems.clear();
        for (VanityCatalog.MallItem item : VanityCatalog.getAllItems()) {
            if (item.category.equals(category)) {
                visibleItems.add(item);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void styleTab(@NonNull TextView tab, boolean active) {
        tab.setBackgroundResource(active ? R.drawable.bg_velvet_rose_btn : R.drawable.bg_velvet_glass_pill);
        tab.setTextColor(getResources().getColor(active ? R.color.white : R.color.velvet_text_secondary, null));
    }

    private boolean isEquipped(@NonNull VanityCatalog.MallItem item) {
        if (currentUser == null) return false;
        if (VanityCatalog.CAT_FRAME.equals(item.category)) return item.id.equals(currentUser.getEquippedFrame());
        if (VanityCatalog.CAT_VEHICLE.equals(item.category)) return item.id.equals(currentUser.getEquippedVehicle());
        if (VanityCatalog.CAT_BUBBLE.equals(item.category)) return item.id.equals(currentUser.getEquippedBubble());
        return false;
    }

    private void handleItemAction(@NonNull VanityCatalog.MallItem item) {
        if (currentUser == null) return;
        boolean owned = currentUser.ownsItem(item.id);
        boolean equipped = isEquipped(item);

        if (owned) {
            String nextEquipId = equipped ? "" : item.id;
            repository.equipMallItem(item.category, nextEquipId, new VelvetRepository.Callback<Void>() {
                @Override
                public void onSuccess(Void result) {
                    SoundboardSynth.playVibe();
                    Toast.makeText(VanityMallActivity.this,
                            equipped ? "Unequipped " + item.name : "Equipped " + item.name + "!",
                            Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(@NonNull String message) {
                    Toast.makeText(VanityMallActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            repository.purchaseMallItem(item, new VelvetRepository.Callback<Long>() {
                @Override
                public void onSuccess(Long remainingCoins) {
                    SoundboardSynth.playCheer();
                    Toast.makeText(VanityMallActivity.this,
                            "Unlocked & equipped " + item.name + "! (" + remainingCoins + " coins left)",
                            Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(@NonNull String message) {
                    Toast.makeText(VanityMallActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (userListener != null) userListener.remove();
    }

    private class MallAdapter extends RecyclerView.Adapter<MallAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_mall_cosmetic, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            VanityCatalog.MallItem item = visibleItems.get(position);
            h.tvBadge.setText(item.badge);
            h.tvName.setText(item.name);
            h.tvDesc.setText(item.description);

            // Live visual preview of the item style
            if (VanityCatalog.CAT_FRAME.equals(item.category)) {
                int frameRes = VanityCatalog.getFrameDrawable(item.id);
                h.framePreview.setBackgroundResource(frameRes != 0 ? frameRes : R.drawable.bg_velvet_glass_pill);
            } else if (VanityCatalog.CAT_BUBBLE.equals(item.category)) {
                h.framePreview.setBackgroundResource(VanityCatalog.getBubbleDrawable(item.id, true));
            } else {
                h.framePreview.setBackgroundResource(R.drawable.bg_velvet_entrance_banner);
            }

            boolean owned = currentUser != null && currentUser.ownsItem(item.id);
            boolean equipped = isEquipped(item);

            if (equipped) {
                h.tvPrice.setText("OWNED · EQUIPPED");
                h.tvPrice.setTextColor(getResources().getColor(R.color.velvet_online, null));
                h.btnAction.setText("Equipped");
                h.btnAction.setBackgroundResource(R.drawable.bg_velvet_glass_pill);
                h.btnAction.setTextColor(getResources().getColor(R.color.velvet_online, null));
            } else if (owned) {
                h.tvPrice.setText("OWNED");
                h.tvPrice.setTextColor(getResources().getColor(R.color.velvet_text_secondary, null));
                h.btnAction.setText("Equip");
                h.btnAction.setBackgroundResource(R.drawable.bg_velvet_gold_pill);
                h.btnAction.setTextColor(getResources().getColor(R.color.velvet_gold, null));
            } else {
                h.tvPrice.setText(item.price + " Coins");
                h.tvPrice.setTextColor(getResources().getColor(R.color.velvet_gold, null));
                h.btnAction.setText("Buy · " + item.price);
                h.btnAction.setBackgroundResource(R.drawable.bg_velvet_rose_btn);
                h.btnAction.setTextColor(getResources().getColor(R.color.white, null));
            }

            h.btnAction.setOnClickListener(v -> handleItemAction(item));
        }

        @Override
        public int getItemCount() {
            return visibleItems.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final FrameLayout framePreview;
            final TextView tvBadge;
            final TextView tvName;
            final TextView tvDesc;
            final TextView tvPrice;
            final TextView btnAction;

            Holder(@NonNull View itemView) {
                super(itemView);
                framePreview = itemView.findViewById(R.id.frameMallPreview);
                tvBadge = itemView.findViewById(R.id.tvMallBadge);
                tvName = itemView.findViewById(R.id.tvMallItemName);
                tvDesc = itemView.findViewById(R.id.tvMallItemDesc);
                tvPrice = itemView.findViewById(R.id.tvMallItemPrice);
                btnAction = itemView.findViewById(R.id.btnMallAction);
            }
        }
    }
}
