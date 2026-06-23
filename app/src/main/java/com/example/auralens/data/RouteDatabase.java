package com.example.auralens.data;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

/**
 * Room Database — bumped to version 2 for the new cloudAnchorId column.
 * fallbackToDestructiveMigration() drops and recreates the table on upgrade.
 * This is fine for a dev/FYP build — your existing test routes will be cleared
 * once, then you re-record them with cloud anchors.
 */
@Database(entities = {Route.class}, version = 2, exportSchema = false)
@TypeConverters({RouteConverters.class})
public abstract class RouteDatabase extends RoomDatabase {

    private static RouteDatabase instance;

    public abstract RouteDao routeDao();

    public static synchronized RouteDatabase getInstance(Context context) {
        if (instance == null) {
            instance = Room.databaseBuilder(
                            context.getApplicationContext(),
                            RouteDatabase.class,
                            "auralens_routes_db"
                    )
                    .fallbackToDestructiveMigration()
                    .allowMainThreadQueries()
                    .build();
        }
        return instance;
    }

    public static void destroyInstance() {
        instance = null;
    }
}