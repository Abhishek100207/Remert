package com.example.remert; // Check your package name

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "events_table") // This will be the table name
public class Event {

    @PrimaryKey(autoGenerate = true)
    private int id; // Unique ID for each event

    private String title;
    private String description;
    private long eventDateTime; // We'll store date/time as a 'long' (timestamp)
    private String priority;
    private String snoozeInterval;
    private String notificationSound;
    private String notificationBackground;
    @NonNull
    private String eventType;
    // --- Constructor ---
    // We need an empty constructor for Room
    public Event() {}

    // --- Getters and Setters ---
    // Room uses these to read/write data
    // You can generate these: Right Click > Generate... > Getters and Setters > Select all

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

    public String getNotificationSound() { return notificationSound; }
    public void setNotificationSound(String notificationSound) { this.notificationSound = notificationSound; }

    public String getNotificationBackground() { return notificationBackground; }
    public void setNotificationBackground(String notificationBackground) { this.notificationBackground = notificationBackground; }


    @NonNull
    public String getEventType() {return eventType;}

    public void setEventType(String eventType) {this.eventType = eventType;}
}