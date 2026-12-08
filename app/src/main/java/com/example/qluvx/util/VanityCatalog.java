package com.example.qluvx.util;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.qluvx.R;
import java.util.Arrays;
import java.util.List;

/**
 * Velvet Vanity Mall catalog for Avatar Frames, Entrance Vehicles, and Chat Bubbles.
 */
public final class VanityCatalog {

    public static final String CAT_FRAME = "frame";
    public static final String CAT_VEHICLE = "vehicle";
    public static final String CAT_BUBBLE = "bubble";

    public static final String FRAME_GOLD_CROWN = "frame_gold_crown";
    public static final String FRAME_ROSE_NEON = "frame_rose_neon";
    public static final String FRAME_OBSIDIAN_PULSE = "frame_obsidian_pulse";

    public static final String VEHICLE_SUPERCAR = "vehicle_supercar";
    public static final String VEHICLE_NEON_JET = "vehicle_neon_jet";
    public static final String VEHICLE_GOLD_CHARIOT = "vehicle_gold_chariot";

    public static final String BUBBLE_OBSIDIAN = "bubble_obsidian";
    public static final String BUBBLE_ROSE = "bubble_rose";
    public static final String BUBBLE_GOLD = "bubble_gold";

    public static class MallItem {
        public final String id;
        public final String category;
        public final String name;
        public final String badge;
        public final String description;
        public final long price;

        public MallItem(String id, String category, String name, String badge, String description, long price) {
            this.id = id;
            this.category = category;
            this.name = name;
            this.badge = badge;
            this.description = description;
            this.price = price;
        }
    }

    private static final List<MallItem> ALL_ITEMS = Arrays.asList(
            // Avatar Frames
            new MallItem(FRAME_GOLD_CROWN, CAT_FRAME, "Gold Crown Ring", "👑",
                    "Champagne gold halo around your avatar in Discover, Voice Seats, and Chat.", 120),
            new MallItem(FRAME_ROSE_NEON, CAT_FRAME, "Rose Neon Halo", "✦",
                    "Electric rose neon aura framing your profile everywhere.", 100),
            new MallItem(FRAME_OBSIDIAN_PULSE, CAT_FRAME, "Obsidian Pulse", "◈",
                    "Deep obsidian cyan-violet pulse frame for midnight vibes.", 80),

            // Entrance Vehicles
            new MallItem(VEHICLE_SUPERCAR, CAT_VEHICLE, "Midnight Supercar", "🏎",
                    "Slide into the Voice Party Room with a Midnight Supercar entrance banner.", 180),
            new MallItem(VEHICLE_NEON_JET, CAT_VEHICLE, "Neon Jet", "✈",
                    "Supersonic Neon Jet arrival announcement in the Voice Lounge.", 260),
            new MallItem(VEHICLE_GOLD_CHARIOT, CAT_VEHICLE, "Gold Chariot", "♛",
                    "Royal Gold Chariot luxury marquee entrance whenever you join.", 350),

            // Chat Bubbles
            new MallItem(BUBBLE_OBSIDIAN, CAT_BUBBLE, "Obsidian Glass", "◆",
                    "Frosted obsidian glass chat bubble with violet rim.", 60),
            new MallItem(BUBBLE_ROSE, CAT_BUBBLE, "Rose Gradient", "♥",
                    "Signature Velvet electric rose gradient chat bubble.", 90),
            new MallItem(BUBBLE_GOLD, CAT_BUBBLE, "Gold VIP", "★",
                    "Champagne gold luxury VIP message bubble in 1-on-1 chat.", 160)
    );

    private VanityCatalog() {
    }

    @NonNull
    public static List<MallItem> getAllItems() {
        return ALL_ITEMS;
    }

    @Nullable
    public static MallItem findById(@Nullable String id) {
        if (id == null || id.isEmpty()) return null;
        for (MallItem item : ALL_ITEMS) {
            if (item.id.equals(id)) return item;
        }
        return null;
    }

    @DrawableRes
    public static int getFrameDrawable(@Nullable String frameId) {
        if (FRAME_GOLD_CROWN.equals(frameId)) return R.drawable.bg_frame_gold_crown;
        if (FRAME_ROSE_NEON.equals(frameId)) return R.drawable.bg_frame_rose_neon;
        if (FRAME_OBSIDIAN_PULSE.equals(frameId)) return R.drawable.bg_frame_obsidian_pulse;
        return 0;
    }

    @DrawableRes
    public static int getBubbleDrawable(@Nullable String bubbleId, boolean isMe) {
        if (BUBBLE_GOLD.equals(bubbleId)) return R.drawable.bg_bubble_mall_gold;
        if (BUBBLE_OBSIDIAN.equals(bubbleId)) return R.drawable.bg_bubble_mall_obsidian;
        if (BUBBLE_ROSE.equals(bubbleId)) return R.drawable.bg_velvet_bubble_me;
        return isMe ? R.drawable.bg_velvet_bubble_me : R.drawable.bg_velvet_bubble_other;
    }

    @NonNull
    public static String getFrameLabel(@Nullable String frameId) {
        MallItem item = findById(frameId);
        return item != null ? item.badge + " " + item.name : "";
    }

    @NonNull
    public static String getVehicleBannerText(@NonNull String userName, @Nullable String vehicleId) {
        MallItem item = findById(vehicleId);
        if (item == null) return "";
        return item.badge + "  " + userName + " arrived in " + item.name + "!";
    }
}
