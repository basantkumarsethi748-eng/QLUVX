package com.example.qluvx.model;

import com.google.firebase.Timestamp;

public class UserReport {
    public String reportId = "";
    public String reporterUid = "";
    public String targetUid = "";
    public String targetName = "";
    public String reason = "";
    public String details = "";
    public String status = "open";
    public Timestamp createdAt;

    public UserReport() {
    }
}
