package com.example.auralens.data;

import androidx.room.Entity;
import androidx.room.PrimaryKey;
import androidx.room.TypeConverters;

import java.util.ArrayList;
import java.util.List;

/**
 * Route — one saved navigation path.
 *
 * cloudAnchorId: the ARCore Cloud Anchor ID for the START position.
 * During navigation the app resolves this ID to re-align the coordinate
 * frame, then uses the relative waypoint positions to guide the user.
 */
@Entity(tableName = "routes")
public class Route {

    @PrimaryKey(autoGenerate = true)
    private int id;

    private String routeId;
    private String name;
    private String startLocation;
    private String endLocation;
    private long   createdTimestamp;
    private float  totalDistance;
    private int    estimatedDuration;
    private int    anchorCount;

    /** Cloud Anchor ID for the start point — used for relocalization */
    private String cloudAnchorId;

    @TypeConverters(RouteConverters.class)
    private List<RouteAnchor> anchors;

    public Route() {
        this.anchors          = new ArrayList<>();
        this.createdTimestamp = System.currentTimeMillis();
        this.cloudAnchorId    = "";
    }

    // ── Getters / Setters ─────────────────────────────────────────────

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getRouteId() { return routeId; }
    public void setRouteId(String routeId) { this.routeId = routeId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getStartLocation() { return startLocation; }
    public void setStartLocation(String s) { this.startLocation = s; }

    public String getEndLocation() { return endLocation; }
    public void setEndLocation(String e) { this.endLocation = e; }

    public long getCreatedTimestamp() { return createdTimestamp; }
    public void setCreatedTimestamp(long t) { this.createdTimestamp = t; }

    public float getTotalDistance() { return totalDistance; }
    public void setTotalDistance(float d) { this.totalDistance = d; }

    public int getEstimatedDuration() { return estimatedDuration; }
    public void setEstimatedDuration(int d) { this.estimatedDuration = d; }

    public int getAnchorCount() { return anchorCount; }
    public void setAnchorCount(int c) { this.anchorCount = c; }

    public String getCloudAnchorId() { return cloudAnchorId; }
    public void setCloudAnchorId(String id) { this.cloudAnchorId = id; }

    public List<RouteAnchor> getAnchors() { return anchors; }
    public void setAnchors(List<RouteAnchor> anchors) {
        this.anchors     = anchors;
        this.anchorCount = anchors != null ? anchors.size() : 0;
    }

    public void addAnchor(RouteAnchor anchor) {
        if (this.anchors == null) this.anchors = new ArrayList<>();
        this.anchors.add(anchor);
        this.anchorCount = this.anchors.size();
    }

    public boolean hasCloudAnchor() {
        return cloudAnchorId != null && !cloudAnchorId.isEmpty();
    }
}