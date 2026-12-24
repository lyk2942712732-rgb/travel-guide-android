package com.travelguide.app.model;

import java.io.Serializable;

public class PoiItem implements Serializable {
    public static final String CAT_ATTRACTION = "景点";
    public static final String CAT_FOOD = "餐饮";
    public static final String CAT_HOTEL = "住宿";

    public long id;
    public String city;
    public String name;
    public String category;
    public String brief;
    public String description;
    public String address;
    public String price;
    public String openHours;
    public String ticketInfo;
    public String playDuration;
    public double latitude;
    public double longitude;
    public String imageResName; // Can be https:// URL, local file path, or drawable key
    public double rating;

    public PoiItem() {
    }

    public PoiItem(long id, String city, String name, String category, String brief, String description,
                   String address, String price, String openHours, String ticketInfo,
                   String playDuration, double latitude, double longitude,
                   String imageResName, double rating) {
        this.id = id;
        this.city = city == null ? "" : city;
        this.name = name;
        this.category = category;
        this.brief = brief;
        this.description = description;
        this.address = address;
        this.price = price;
        this.openHours = openHours;
        this.ticketInfo = ticketInfo;
        this.playDuration = playDuration;
        this.latitude = latitude;
        this.longitude = longitude;
        this.imageResName = imageResName;
        this.rating = rating;
    }
}
