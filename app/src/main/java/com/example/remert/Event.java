package com.example.remert;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "event_table")
public class Event {
    @PrimaryKey(autoGenerate = true)
    private int id;
    private String title;
    private String description;
    private long eventDateTime;
    private String priority;
    private String snoozeInterval;
    private String soundUri;
    private String eventType;
    private String notificationBackground;
    private boolean isCompleted = false;

    // 1. DEFAULT CONSTRUCTOR (Required by Room)
    public Event() {
    }

    // 2. PARAMETERIZED CONSTRUCTOR (Matches the 8 arguments you are using)
    @Ignore
    public Event(String title, String description, long eventDateTime, String priority, String snoozeInterval, String notificationBackground, String soundUri, String eventType) {
        this.title = title;
        this.description = description;
        this.eventDateTime = eventDateTime;
        this.priority = priority;
        this.snoozeInterval = snoozeInterval;
        this.notificationBackground = notificationBackground; // Saved here
        this.soundUri = soundUri;
        this.eventType = eventType;
        this.isCompleted = false;
    }

    // --- GETTERS AND SETTERS ---
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public long getEventDateTime() { return eventDateTime; }
    public void setEventDateTime(long eventDateTime) { this.eventDateTime = eventDateTime; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public String getSnoozeInterval() { return snoozeInterval; }
    public void setSnoozeInterval(String snoozeInterval) { this.snoozeInterval = snoozeInterval; }

    public String getSoundUri() { return soundUri; }
    public void setSoundUri(String soundUri) { this.soundUri = soundUri; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public String getNotificationBackground() { return notificationBackground; }
    public void setNotificationBackground(String notificationBackground) { this.notificationBackground = notificationBackground; }

    public boolean isCompleted() { return isCompleted; }
    public void setCompleted(boolean completed) { isCompleted = completed; }
}