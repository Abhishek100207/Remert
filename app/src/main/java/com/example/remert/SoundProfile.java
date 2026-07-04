package com.example.remert;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "sound_profile_table")
public class SoundProfile {
    @PrimaryKey(autoGenerate = true)
    public int id;

    public String soundName; // The name user gives (e.g. "Morning Alarm")
    public String soundUri;  // The system path to the sound

    public SoundProfile(String soundName, String soundUri) {
        this.soundName = soundName;
        this.soundUri = soundUri;
    }
}