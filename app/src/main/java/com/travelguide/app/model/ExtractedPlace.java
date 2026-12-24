package com.travelguide.app.model;

public class ExtractedPlace {
    public String name;
    public String category;
    public double latitude;
    public double longitude;
    public long matchedPoiId = -1;
    public boolean hasExactCoord;
    public boolean selected = true;

    public ExtractedPlace(String name, String category, double latitude, double longitude, long matchedPoiId, boolean hasExactCoord) {
        this.name = name;
        this.category = category;
        this.latitude = latitude;
        this.longitude = longitude;
        this.matchedPoiId = matchedPoiId;
        this.hasExactCoord = hasExactCoord;
    }
}
