package com.example.remert;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;
import androidx.lifecycle.LiveData;
import java.util.List;

@Dao
public interface EventDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(Event event);

    @Update
    void update(Event event);

    @Delete
    void delete(Event event);

    @Query("DELETE FROM event_table WHERE id = :eventId")
    void deleteEventById(int eventId);

    @Query("SELECT * FROM event_table WHERE id = :id")
    LiveData<Event> getEventById(int id);

    @Query("SELECT * FROM event_table WHERE id = :id LIMIT 1")
    Event getEventByIdSync(int id);

    // --- FIX: This method was missing! ---
    @Query("SELECT * FROM event_table")
    List<Event> getAllEventsSync();

    @Query("SELECT * FROM event_table WHERE isCompleted = 0 ORDER BY eventDateTime ASC")
    LiveData<List<Event>> getUpcomingEvents();

    @Query("SELECT * FROM event_table WHERE eventDateTime BETWEEN :start AND :end")
    LiveData<List<Event>> getEventsForDay(long start, long end);

    @Query("SELECT * FROM event_table WHERE eventDateTime BETWEEN :startOfDayMillis AND :endOfDayMillis ORDER BY eventDateTime ASC")
    LiveData<List<Event>> getEventsForDate(long startOfDayMillis, long endOfDayMillis);

    // Note: You can also define a synchronous version if you prefer using the Executor:
    @Query("SELECT * FROM event_table WHERE eventDateTime BETWEEN :startOfDayMillis AND :endOfDayMillis ORDER BY eventDateTime ASC")
    List<Event> getEventsForDateSync(long startOfDayMillis, long endOfDayMillis);

    @Query("SELECT * FROM event_table WHERE isCompleted = 0 AND eventDateTime >= :startTimeMillis AND eventDateTime <= :endTimeMillis ORDER BY eventDateTime ASC")
    LiveData<List<Event>> getEventsForNext30Days(long startTimeMillis, long endTimeMillis);
}