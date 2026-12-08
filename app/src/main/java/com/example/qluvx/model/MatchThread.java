package com.example.qluvx.model;

import com.google.firebase.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MatchThread {
    public String matchId = "";
    public List<String> memberUids = new ArrayList<>();
    public Map<String, String> memberNames = new HashMap<>();
    public String lastMessage = "";
    public String lastSenderName = "";
    public Timestamp createdAt;
    public Timestamp updatedAt;

    public MatchThread() {
    }

    public String getPeerUid(String myUid) {
        if (memberUids != null) {
            for (String uid : memberUids) {
                if (uid != null && !uid.equals(myUid)) {
                    return uid;
                }
            }
        }
        return "";
    }

    public String getPeerName(String myUid) {
        String peerUid = getPeerUid(myUid);
        if (memberNames != null && memberNames.containsKey(peerUid)) {
            String name = memberNames.get(peerUid);
            if (name != null && !name.trim().isEmpty()) {
                return name;
            }
        }
        return "Velvet Match";
    }
}
