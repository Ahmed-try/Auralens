package com.example.auralens.data;

import androidx.room.TypeConverter;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.List;

/**
 * Type converters for Room database
 * Converts complex types to/from JSON
 */
public class RouteConverters {

    private static final Gson gson = new Gson();

    @TypeConverter
    public static String fromAnchorList(List<RouteAnchor> anchors) {
        if (anchors == null) {
            return null;
        }
        return gson.toJson(anchors);
    }

    @TypeConverter
    public static List<RouteAnchor> toAnchorList(String json) {
        if (json == null) {
            return null;
        }
        Type type = new TypeToken<List<RouteAnchor>>(){}.getType();
        return gson.fromJson(json, type);
    }

    @TypeConverter
    public static String fromAnchorType(RouteAnchor.AnchorType type) {
        return type == null ? null : type.name();
    }

    @TypeConverter
    public static RouteAnchor.AnchorType toAnchorType(String value) {
        return value == null ? null : RouteAnchor.AnchorType.valueOf(value);
    }
}