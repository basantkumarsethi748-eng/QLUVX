package com.example.qluvx.model;

import com.google.firebase.Timestamp;

public class PkBattle {
    public String leftHostName = "Nova";
    public String leftHostTag = "Obsidian DJ";
    public String rightHostName = "Kai";
    public String rightHostTag = "Velvet Host";
    public long leftScore = 0;
    public long rightScore = 0;
    public long roundEndsAtMs = 0;
    public String lastBoosterName = "";
    public String lastBoostSide = "";
    public Timestamp updatedAt;

    public PkBattle() {
    }
}
