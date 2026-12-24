package com.travelguide.app;

import android.app.Application;

import org.osmdroid.config.Configuration;

import java.io.File;

public class TravelGuideApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // Configure OSMDroid tile cache inside app private storage (no external storage permission needed)
        Configuration.getInstance().setUserAgentValue("TravelGuideApp/1.0 (Android)");
        File osmdroidBase = new File(getFilesDir(), "osmdroid");
        File osmdroidTiles = new File(osmdroidBase, "tiles");
        if (!osmdroidTiles.exists()) {
            osmdroidTiles.mkdirs();
        }
        Configuration.getInstance().setOsmdroidBasePath(osmdroidBase);
        Configuration.getInstance().setOsmdroidTileCache(osmdroidTiles);
    }
}
