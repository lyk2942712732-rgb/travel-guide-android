package com.travelguide.app.data;

import android.content.Context;

import com.travelguide.app.model.User;

public class SessionManager {
    private static final String KEY_CURRENT_USER_ID = "current_user_id";

    public static void setCurrentUserId(Context context, long userId) {
        TravelDbHelper.getInstance(context).putSetting(KEY_CURRENT_USER_ID, String.valueOf(userId));
    }

    public static long getCurrentUserId(Context context) {
        String val = TravelDbHelper.getInstance(context).getSetting(KEY_CURRENT_USER_ID, "-1");
        try {
            return Long.parseLong(val);
        } catch (Exception e) {
            return -1;
        }
    }

    public static User getCurrentUser(Context context) {
        long uid = getCurrentUserId(context);
        if (uid <= 0) return null;
        return TravelDbHelper.getInstance(context).getUserById(uid);
    }

    public static boolean isLoggedIn(Context context) {
        return getCurrentUser(context) != null;
    }

    public static void logout(Context context) {
        TravelDbHelper.getInstance(context).putSetting(KEY_CURRENT_USER_ID, "-1");
    }
}
