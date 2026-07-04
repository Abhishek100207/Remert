package com.example.remert; // Check your package name

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import java.util.List;
import androidx.room.Update;

@Dao
public interface EventDao {

    @Insert
    void insert(Event event); // Inserts one event

    @Query("SELECT * FROM events_table ORDER BY eventDateTime ASC")
    LiveData<List<Event>> getAllEvents(); // Gets all events, ordered by date

    @Update
    void update(Event event);

    @Delete
    void delete(Event event);

    @Query("SELECT * FROM events_table WHERE id = :eventId")
    LiveData<Event> getEventById(int eventId);

    @Query("SELECT * FROM events_table")
    List<Event> getAllEventsList();

    @Query("SELECT * FROM events_table WHERE eventDateTime >= :startOfDay AND eventDateTime < :endOfDay ORDER BY eventDateTime ASC")
    LiveData<List<Event>> getEventsForDay(long startOfDay, long endOfDay);
    // We can add Update and Delete methods later
}