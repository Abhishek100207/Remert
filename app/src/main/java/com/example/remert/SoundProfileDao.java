package com.example.remert;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import java.util.List;

@Dao
public interface SoundProfileDao {
    @Insert
    void insert(SoundProfile soundProfile);

    @Delete
    void delete(SoundProfile soundProfile);

    @Query("SELECT * FROM sound_profile_table ORDER BY id DESC")
    LiveData<List<SoundProfile>> getAllSoundProfiles();
}