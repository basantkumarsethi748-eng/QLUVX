package com.example.qluvx.model;

import com.google.firebase.Timestamp;

public class PartySeat {
    public int seatIndex = 1;
    public String userId = "";
    public String displayName = "";
    public String pronouns = "";
    public String photoBase64 = "";
    public String frameId = "";
    public boolean muted = false;
    public boolean speaking = false;
    public Timestamp updatedAt;

    public PartySeat() {
    }

    public boolean isOccupied() {
        return userId != null && !userId.trim().isEmpty();
    }
}
