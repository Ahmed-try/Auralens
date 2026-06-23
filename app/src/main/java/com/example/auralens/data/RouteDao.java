package com.example.auralens.data;

import androidx.room.*;
import java.util.List;

/**
 * Data Access Object for Route operations
 */
@Dao
public interface RouteDao {

    @Insert
    long insertRoute(Route route);

    @Update
    void updateRoute(Route route);

    @Delete
    void deleteRoute(Route route);

    @Query("SELECT * FROM routes ORDER BY createdTimestamp DESC")
    List<Route> getAllRoutes();

    @Query("SELECT * FROM routes WHERE routeId = :routeId LIMIT 1")
    Route getRouteById(String routeId);

    @Query("DELETE FROM routes WHERE routeId = :routeId")
    void deleteRouteById(String routeId);

    @Query("SELECT COUNT(*) FROM routes")
    int getRouteCount();
}