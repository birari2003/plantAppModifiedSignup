package com.example.plantapp;

public class HistoryItem {
    private int id;
    private int userId;
    private String leafName;
    private String diseaseName;
    private String remedies;
    private String checkedAt;

    public HistoryItem(int id, int userId, String leafName, String diseaseName, String remedies, String checkedAt) {
        this.id = id;
        this.userId = userId;
        this.leafName = leafName;
        this.diseaseName = diseaseName;
        this.remedies = remedies;
        this.checkedAt = checkedAt;
    }

    // Getters and setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    
    public String getLeafName() { return leafName; }
    public void setLeafName(String leafName) { this.leafName = leafName; }
    
    public String getDiseaseName() { return diseaseName; }
    public void setDiseaseName(String diseaseName) { this.diseaseName = diseaseName; }
    
    public String getRemedies() { return remedies; }
    public void setRemedies(String remedies) { this.remedies = remedies; }
    
    public String getCheckedAt() { return checkedAt; }
    public void setCheckedAt(String checkedAt) { this.checkedAt = checkedAt; }
}
