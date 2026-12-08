package com.example.qluvx.model;

import com.google.firebase.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class DirectMessage {
    public String messageId = "";
    public String senderId = "";
    public String senderName = "";
    public List<String> memberUids = new ArrayList<>();
    public String type = "text"; // "text" or "disappearing"
    public String text = "";
    public String photoBase64 = "";
    public String bubbleId = "";
    public boolean expired = false;
    public Timestamp createdAt;

    public DirectMessage() {
    }
}
