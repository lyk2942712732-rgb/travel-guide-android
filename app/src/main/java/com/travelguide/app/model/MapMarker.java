package com.travelguide.app.model;

import java.io.Serializable;

public class MapMarker implements Serializable {
    public static final String SOURCE_MANUAL = "手动打点";
    public static final String SOURCE_POI = "景点食宿";
    public static final String SOURCE_NOTE = "攻略提取";

    public static final String CAT_CUSTOM = "自定义";

    public long id;
    public long userId;
    public String name;
    public String category;
    public double latitude;
    public double longitude;
    public String remark;
    public String source;
    public long poiId = -1;
    public boolean isSelected = true;
    public int sortOrder;
    public long createdAt;

    public MapMarker() {
    }

    public MapMarker(long userId, String name, String category, double latitude, double longitude,
                     String remark, String source, long poiId, boolean isSelected, int sortOrder) {
        this.userId = userId;
        this.name = name;
        this.category = category;
        this.latitude = latitude;
        this.longitude = longitude;
        this.remark = remark == null ? "" : remark;
        this.source = source;
        this.poiId = poiId;
        this.isSelected = isSelected;
        this.sortOrder = sortOrder;
        this.createdAt = System.currentTimeMillis();
    }
}
