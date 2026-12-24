package com.travelguide.app.model;

import java.io.Serializable;

public class SavedRoute implements Serializable {
    public long id;
    public long userId;
    public String title;
    public String preferencesSummary;
    public String stopsSummary;
    public String planJson;
    public String engineType;
    public long createdAt;

    public RoutePlan getRoutePlan() {
        return RoutePlan.fromJson(planJson);
    }
}
