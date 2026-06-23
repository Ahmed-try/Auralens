package com.example.auralens.data;

/**
 * RouteAnchor - Individual waypoint in a route
 */
public class RouteAnchor {

    private String anchorId;          // Unique ID for this anchor
    private String cloudAnchorId;     // ARCore cloud anchor ID (for persistence)
    private int sequenceNumber;       // Order in route (0, 1, 2...)

    // Position in 3D space
    private float posX;
    private float posY;
    private float posZ;

    // Rotation (quaternion)
    private float rotX;
    private float rotY;
    private float rotZ;
    private float rotW;

    // Navigation data
    private String instruction;       // "Turn left", "Continue straight"
    private String detailText;        // "Approaching lounge"
    private float distanceToNext;     // Meters to next anchor
    private long timestamp;

    // Type of anchor
    private AnchorType type;

    public enum AnchorType {
        START,
        TURN,
        STRAIGHT,
        STOP,
        DESTINATION
    }

    // Constructor
    public RouteAnchor() {
        this.timestamp = System.currentTimeMillis();
    }

    public RouteAnchor(String anchorId, float posX, float posY, float posZ) {
        this();
        this.anchorId = anchorId;
        this.posX = posX;
        this.posY = posY;
        this.posZ = posZ;
    }

    // Getters and Setters
    public String getAnchorId() {
        return anchorId;
    }

    public void setAnchorId(String anchorId) {
        this.anchorId = anchorId;
    }

    public String getCloudAnchorId() {
        return cloudAnchorId;
    }

    public void setCloudAnchorId(String cloudAnchorId) {
        this.cloudAnchorId = cloudAnchorId;
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    public void setSequenceNumber(int sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }

    public float getPosX() {
        return posX;
    }

    public void setPosX(float posX) {
        this.posX = posX;
    }

    public float getPosY() {
        return posY;
    }

    public void setPosY(float posY) {
        this.posY = posY;
    }

    public float getPosZ() {
        return posZ;
    }

    public void setPosZ(float posZ) {
        this.posZ = posZ;
    }

    public float getRotX() {
        return rotX;
    }

    public void setRotX(float rotX) {
        this.rotX = rotX;
    }

    public float getRotY() {
        return rotY;
    }

    public void setRotY(float rotY) {
        this.rotY = rotY;
    }

    public float getRotZ() {
        return rotZ;
    }

    public void setRotZ(float rotZ) {
        this.rotZ = rotZ;
    }

    public float getRotW() {
        return rotW;
    }

    public void setRotW(float rotW) {
        this.rotW = rotW;
    }

    public String getInstruction() {
        return instruction;
    }

    public void setInstruction(String instruction) {
        this.instruction = instruction;
    }

    public String getDetailText() {
        return detailText;
    }

    public void setDetailText(String detailText) {
        this.detailText = detailText;
    }

    public float getDistanceToNext() {
        return distanceToNext;
    }

    public void setDistanceToNext(float distanceToNext) {
        this.distanceToNext = distanceToNext;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public AnchorType getType() {
        return type;
    }

    public void setType(AnchorType type) {
        this.type = type;
    }
}