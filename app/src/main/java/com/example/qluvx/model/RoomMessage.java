package com.example.qluvx.model;

import com.google.firebase.Timestamp;

public class RoomMessage {
    public String messageId = "";
    public String senderId = "";
    public String senderName = "";
    public String text = "";
    public String type = "chat"; // chat, gift, system, entrance
    public String giftName = "";
    public long giftCoins = 0;
    public String vehicleId = "";
    public Timestamp createdAt;

    public RoomMessage() {
    }
}
