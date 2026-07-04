package com.example.remert; // Check your package name

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


@Database(entities = {Event.class, User.class, SoundProfile.class}, version = 5, exportSchema = false)
public abstract class EventDatabase extends RoomDatabase {

    public abstract EventDao eventDao(); // Lets us access the DAO
    public abstract UserDao userDao();
    public abstract SoundProfileDao soundProfileDao();
    private static volatile EventDatabase INSTANCE;
    private static final int NUMBER_OF_THREADS = 4;

    // This is for running database operations on a background thread
    static final ExecutorService databaseWriteExecutor =
            Executors.newFixedThreadPool(NUMBER_OF_THREADS);

    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            // This SQL command adds our new column to the existing table
            // It specifies a 'defaultValue' of "Reminder" for all old events.
            database.execSQL("ALTER TABLE events_table ADD COLUMN eventType TEXT DEFAULT 'Event' NOT NULL");
        }
    };

    // This is the "Singleton" part - it creates the database if it doesn't exist
    static EventDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            synchronized (EventDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(context.getApplicationContext(),
                                    EventDatabase.class, "event_database_v2")
                            .fallbackToDestructiveMigration()
                            .fallbackToDestructiveMigrationOnDowngrade()
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}