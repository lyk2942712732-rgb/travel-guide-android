package com.travelguide.app.model;

import org.json.JSONArray;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class TravelNote implements Serializable {
    public long id;
    public long userId; // 0 for built-in community notes, >0 for registered users
    public String authorName;
    public String title;
    public String content;
    public String locationNames; // comma-separated explicit locations
    public String imagePathsJson; // JSON array of local paths or drawable keys (e.g. "res:img_scenic_lake")
    public long createdAt;
    public long updatedAt;

    public List<String> getImagePaths() {
        List<String> list = new ArrayList<>();
        if (imagePathsJson == null || imagePathsJson.trim().isEmpty()) {
            return list;
        }
        try {
            JSONArray arr = new JSONArray(imagePathsJson);
            for (int i = 0; i < arr.length(); i++) {
                String path = arr.optString(i, "");
                if (!path.isEmpty()) {
                    list.add(path);
                }
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public void setImagePaths(List<String> paths) {
        JSONArray arr = new JSONArray();
        if (paths != null) {
            for (String p : paths) {
                if (p != null && !p.trim().isEmpty()) {
                    arr.put(p);
                }
            }
        }
        this.imagePathsJson = arr.toString();
    }

    public String getCoverImage() {
        List<String> paths = getImagePaths();
        return paths.isEmpty() ? "" : paths.get(0);
    }
}
