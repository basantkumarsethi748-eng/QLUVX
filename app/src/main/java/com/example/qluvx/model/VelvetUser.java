package com.example.qluvx.model;

import androidx.annotation.NonNull;
import com.google.firebase.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class VelvetUser {
    public String uid = "";
    public String email = "";
    public String displayName = "";
    public int age = 21;
    public String pronouns = "They/Them";
    public String orientation = "Queer";
    public String lookingFor = "Dating";
    public String city = "";
    public String bio = "";
    public String photoBase64 = "";
    public boolean vip = false;
    public boolean verified = false;
    public boolean banned = false;
    public long coinsBalance = 500;
    public boolean online = true;
    public boolean incognito = false;
    public boolean hideDistance = false;
    public boolean showOnline = true;
    public List<String> blockedUsers = new ArrayList<>();
    public List<String> inventory = new ArrayList<>();
    public Map<String, String> equipped = new HashMap<>();
    public Timestamp createdAt;
    public Timestamp updatedAt;

    public VelvetUser() {
    }

    public boolean ownsItem(@NonNull String itemId) {
        return inventory != null && inventory.contains(itemId);
    }

    @NonNull
    public String getEquippedFrame() {
        if (equipped == null) return "";
        String val = equipped.get("frame");
        return val != null ? val : "";
    }

    @NonNull
    public String getEquippedVehicle() {
        if (equipped == null) return "";
        String val = equipped.get("vehicle");
        return val != null ? val : "";
    }

    @NonNull
    public String getEquippedBubble() {
        if (equipped == null) return "";
        String val = equipped.get("bubble");
        return val != null ? val : "";
    }
}
