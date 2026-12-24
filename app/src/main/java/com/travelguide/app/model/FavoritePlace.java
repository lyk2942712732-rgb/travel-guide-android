package com.travelguide.app.model;

/**
 * Represents a user's bookmarked/favorited place (independent from active map itinerary markers).
 */
public class FavoritePlace {
    public long id;
    public long userId;
    public long poiId;
    public String name;
    public String category;
    public String city;
    public String address;
    public String price;
    public String imageResName;
    public double latitude;
    public double longitude;
    public long createdAt;

    public FavoritePlace() {}

    public static FavoritePlace fromPoi(long userId, PoiItem poi) {
        FavoritePlace f = new FavoritePlace();
        f.userId = userId;
        f.poiId = poi.id;
        f.name = poi.name;
        f.category = poi.category;
        f.city = poi.city == null ? "" : poi.city;
        f.address = poi.address == null ? "" : poi.address;
        f.price = poi.price == null ? "" : poi.price;
        f.imageResName = poi.imageResName == null ? "" : poi.imageResName;
        f.latitude = poi.latitude;
        f.longitude = poi.longitude;
        f.createdAt = System.currentTimeMillis();
        return f;
    }
}
