package com.travelguide.app.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.travelguide.app.model.FavoritePlace;
import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.PoiItem;
import com.travelguide.app.model.SavedRoute;
import com.travelguide.app.model.TravelNote;
import com.travelguide.app.model.User;
import com.travelguide.app.util.PasswordUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Central SQLite persistence layer for Users, POIs, Travel Notes, Map Markers, Favorites, Saved Routes, and App Settings.
 */
public class TravelDbHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "travel_guide.db";
    private static final int DB_VERSION = 3;

    private static volatile TravelDbHelper instance;

    public static TravelDbHelper getInstance(Context context) {
        if (instance == null) {
            synchronized (TravelDbHelper.class) {
                if (instance == null) {
                    instance = new TravelDbHelper(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private TravelDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE users ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "username TEXT UNIQUE NOT NULL,"
                + "password_hash TEXT NOT NULL,"
                + "salt TEXT NOT NULL,"
                + "nickname TEXT NOT NULL,"
                + "avatar_path TEXT,"
                + "bio TEXT,"
                + "created_at INTEGER)");

        db.execSQL("CREATE TABLE pois ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "city TEXT DEFAULT '',"
                + "name TEXT NOT NULL,"
                + "category TEXT NOT NULL,"
                + "brief TEXT,"
                + "description TEXT,"
                + "address TEXT,"
                + "price TEXT,"
                + "open_hours TEXT,"
                + "ticket_info TEXT,"
                + "play_duration TEXT,"
                + "latitude REAL NOT NULL,"
                + "longitude REAL NOT NULL,"
                + "image_res_name TEXT,"
                + "rating REAL)");

        db.execSQL("CREATE TABLE travel_notes ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "author_name TEXT NOT NULL,"
                + "title TEXT NOT NULL,"
                + "content TEXT NOT NULL,"
                + "location_names TEXT,"
                + "image_paths TEXT,"
                + "created_at INTEGER,"
                + "updated_at INTEGER)");

        db.execSQL("CREATE TABLE map_markers ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "name TEXT NOT NULL,"
                + "category TEXT NOT NULL,"
                + "latitude REAL NOT NULL,"
                + "longitude REAL NOT NULL,"
                + "remark TEXT,"
                + "source TEXT NOT NULL,"
                + "poi_id INTEGER DEFAULT -1,"
                + "is_selected INTEGER DEFAULT 1,"
                + "sort_order INTEGER DEFAULT 0,"
                + "created_at INTEGER)");

        db.execSQL("CREATE TABLE saved_routes ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "title TEXT NOT NULL,"
                + "preferences_summary TEXT,"
                + "stops_summary TEXT,"
                + "plan_json TEXT NOT NULL,"
                + "engine_type TEXT,"
                + "created_at INTEGER)");

        db.execSQL("CREATE TABLE app_settings ("
                + "setting_key TEXT PRIMARY KEY,"
                + "setting_value TEXT)");

        db.execSQL("CREATE TABLE IF NOT EXISTS user_favorites ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "poi_id INTEGER DEFAULT -1,"
                + "name TEXT NOT NULL,"
                + "category TEXT NOT NULL,"
                + "city TEXT DEFAULT '',"
                + "address TEXT DEFAULT '',"
                + "price TEXT DEFAULT '',"
                + "image_res_name TEXT DEFAULT '',"
                + "latitude REAL NOT NULL,"
                + "longitude REAL NOT NULL,"
                + "created_at INTEGER)");

        seedInitialData(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("DROP TABLE IF EXISTS pois");
            db.execSQL("CREATE TABLE pois ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "city TEXT DEFAULT '',"
                    + "name TEXT NOT NULL,"
                    + "category TEXT NOT NULL,"
                    + "brief TEXT,"
                    + "description TEXT,"
                    + "address TEXT,"
                    + "price TEXT,"
                    + "open_hours TEXT,"
                    + "ticket_info TEXT,"
                    + "play_duration TEXT,"
                    + "latitude REAL NOT NULL,"
                    + "longitude REAL NOT NULL,"
                    + "image_res_name TEXT,"
                    + "rating REAL)");
            for (PoiItem p : SeedDataProvider.getInitialPois()) {
                insertPoiRow(db, p);
            }
        }
        if (oldVersion < 3) {
            db.execSQL("CREATE TABLE IF NOT EXISTS user_favorites ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "user_id INTEGER NOT NULL,"
                    + "poi_id INTEGER DEFAULT -1,"
                    + "name TEXT NOT NULL,"
                    + "category TEXT NOT NULL,"
                    + "city TEXT DEFAULT '',"
                    + "address TEXT DEFAULT '',"
                    + "price TEXT DEFAULT '',"
                    + "image_res_name TEXT DEFAULT '',"
                    + "latitude REAL NOT NULL,"
                    + "longitude REAL NOT NULL,"
                    + "created_at INTEGER)");
            // Upgrade built-in community notes to full 12-note nationwide catalog while preserving user notes
            db.delete("travel_notes", "user_id=0", null);
            for (TravelNote note : SeedDataProvider.getInitialCommunityNotes()) {
                insertNoteRow(db, note);
            }
        }
    }

    private void seedInitialData(SQLiteDatabase db) {
        // 1. Pre-seed demo user (demo / 123456)
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hashPassword("123456", salt);
        ContentValues demoUser = new ContentValues();
        demoUser.put("username", "demo");
        demoUser.put("password_hash", hash);
        demoUser.put("salt", salt);
        demoUser.put("nickname", "旅行记录者");
        demoUser.put("avatar_path", "");
        demoUser.put("bio", "走走看看，顺手记点攻略");
        demoUser.put("created_at", System.currentTimeMillis());
        long demoUserId = db.insert("users", null, demoUser);

        // 2. Pre-seed nationwide starter POIs
        List<PoiItem> pois = SeedDataProvider.getInitialPois();
        long poi1 = -1, poi2 = -1, poi3 = -1;
        for (int i = 0; i < pois.size(); i++) {
            long id = insertPoiRow(db, pois.get(i));
            if (i == 0) poi1 = id; // 故宫博物院
            if (i == 2) poi2 = id; // 四季民福烤鸭店
            if (i == 1) poi3 = id; // 颐和园
        }

        // 3. Pre-seed nationwide community travel notes
        for (TravelNote note : SeedDataProvider.getInitialCommunityNotes()) {
            insertNoteRow(db, note);
        }

        // 4. Pre-seed 3 starter markers for demo account showcasing all 3 import sources
        if (demoUserId > 0) {
            insertSeedMarker(db, demoUserId, "故宫博物院", PoiItem.CAT_ATTRACTION,
                    39.917839, 116.397029, "上午午门入园，参观中轴线与珍宝馆", MapMarker.SOURCE_POI, poi1, 0);
            insertSeedMarker(db, demoUserId, "四季民福烤鸭店(故宫店)", PoiItem.CAT_FOOD,
                    39.914525, 116.402873, "出东华门步行用餐，提前取号", MapMarker.SOURCE_NOTE, poi2, 1);
            insertSeedMarker(db, demoUserId, "颐和园", PoiItem.CAT_ATTRACTION,
                    39.999617, 116.275179, "下午漫步昆明湖长廊看日落", MapMarker.SOURCE_MANUAL, poi3, 2);
        }

        // 5. Default settings (keys read from gitignored local.properties via BuildConfig; editable in-app)
        putSettingInternal(db, "amap_web_key", com.travelguide.app.BuildConfig.DEFAULT_AMAP_KEY);
        putSettingInternal(db, "ai_base_url", "https://api.deepseek.com/v1/chat/completions");
        putSettingInternal(db, "ai_model", "deepseek-flash");
        putSettingInternal(db, "ai_api_key", com.travelguide.app.BuildConfig.DEFAULT_AI_API_KEY);
        putSettingInternal(db, "map_tile_source", "AMAP");
    }

    private long insertPoiRow(SQLiteDatabase db, PoiItem p) {
        ContentValues cv = new ContentValues();
        cv.put("city", p.city == null ? "" : p.city);
        cv.put("name", p.name);
        cv.put("category", p.category);
        cv.put("brief", p.brief);
        cv.put("description", p.description);
        cv.put("address", p.address);
        cv.put("price", p.price);
        cv.put("open_hours", p.openHours);
        cv.put("ticket_info", p.ticketInfo);
        cv.put("play_duration", p.playDuration);
        cv.put("latitude", p.latitude);
        cv.put("longitude", p.longitude);
        cv.put("image_res_name", p.imageResName);
        cv.put("rating", p.rating);
        return db.insert("pois", null, cv);
    }

    private void insertNoteRow(SQLiteDatabase db, TravelNote note) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", note.userId);
        cv.put("author_name", note.authorName);
        cv.put("title", note.title);
        cv.put("content", note.content);
        cv.put("location_names", note.locationNames);
        cv.put("image_paths", note.imagePathsJson);
        cv.put("created_at", note.createdAt);
        cv.put("updated_at", note.updatedAt);
        db.insert("travel_notes", null, cv);
    }

    private void insertSeedMarker(SQLiteDatabase db, long userId, String name, String category,
                                  double lat, double lng, String remark, String source, long poiId, int order) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("name", name);
        cv.put("category", category);
        cv.put("latitude", lat);
        cv.put("longitude", lng);
        cv.put("remark", remark);
        cv.put("source", source);
        cv.put("poi_id", poiId);
        cv.put("is_selected", 1);
        cv.put("sort_order", order);
        cv.put("created_at", System.currentTimeMillis());
        db.insert("map_markers", null, cv);
    }

    private void putSettingInternal(SQLiteDatabase db, String key, String value) {
        ContentValues cv = new ContentValues();
        cv.put("setting_key", key);
        cv.put("setting_value", value == null ? "" : value);
        db.insertWithOnConflict("app_settings", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    // ==================== Settings ====================

    public void putSetting(String key, String value) {
        putSettingInternal(getWritableDatabase(), key, value);
    }

    public String getSetting(String key, String defaultVal) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT setting_value FROM app_settings WHERE setting_key=?", new String[]{key})) {
            if (c.moveToFirst()) return c.getString(0);
        }
        return defaultVal;
    }

    // ==================== Users ====================

    public boolean isUsernameExists(String username) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id FROM users WHERE username=?", new String[]{username})) {
            return c.moveToFirst();
        }
    }

    public long registerUser(String username, String rawPassword, String nickname) {
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hashPassword(rawPassword, salt);
        ContentValues cv = new ContentValues();
        cv.put("username", username.trim());
        cv.put("password_hash", hash);
        cv.put("salt", salt);
        cv.put("nickname", nickname.trim());
        cv.put("avatar_path", "");
        cv.put("bio", "走走看看，顺手记点攻略");
        cv.put("created_at", System.currentTimeMillis());
        return getWritableDatabase().insert("users", null, cv);
    }

    public User authenticate(String username, String rawPassword) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, username, password_hash, salt, nickname, avatar_path, bio, created_at FROM users WHERE username=?",
                new String[]{username.trim()})) {
            if (c.moveToFirst()) {
                String hash = c.getString(2);
                String salt = c.getString(3);
                if (PasswordUtil.verify(rawPassword, salt, hash)) {
                    User u = new User();
                    u.id = c.getLong(0);
                    u.username = c.getString(1);
                    u.passwordHash = hash;
                    u.salt = salt;
                    u.nickname = c.getString(4);
                    u.avatarPath = c.getString(5);
                    u.bio = c.getString(6);
                    u.createdAt = c.getLong(7);
                    return u;
                }
            }
        }
        return null;
    }

    public User getUserById(long userId) {
        if (userId <= 0) return null;
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, username, nickname, avatar_path, bio, created_at FROM users WHERE id=?",
                new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) {
                return new User(c.getLong(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getString(4), c.getLong(5));
            }
        }
        return null;
    }

    public boolean updateUserProfile(long userId, String nickname, String bio) {
        ContentValues cv = new ContentValues();
        cv.put("nickname", nickname.trim());
        cv.put("bio", bio == null ? "" : bio.trim());
        int rows = getWritableDatabase().update("users", cv, "id=?", new String[]{String.valueOf(userId)});
        ContentValues noteCv = new ContentValues();
        noteCv.put("author_name", nickname.trim());
        getWritableDatabase().update("travel_notes", noteCv, "user_id=?", new String[]{String.valueOf(userId)});
        return rows > 0;
    }

    public boolean updateUserAvatar(long userId, String avatarPath) {
        ContentValues cv = new ContentValues();
        cv.put("avatar_path", avatarPath == null ? "" : avatarPath);
        return getWritableDatabase().update("users", cv, "id=?", new String[]{String.valueOf(userId)}) > 0;
    }

    // ==================== POIs ====================

    public List<PoiItem> getPois(String categoryFilter, String keyword) {
        return getPois("全国", categoryFilter, keyword);
    }

    public List<PoiItem> getPois(String cityFilter, String categoryFilter, String keyword) {
        List<PoiItem> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM pois WHERE 1=1");
        List<String> args = new ArrayList<>();
        if (cityFilter != null && !cityFilter.trim().isEmpty() && !"全国".equals(cityFilter.trim())) {
            sql.append(" AND (city LIKE ? OR address LIKE ?)");
            String cLike = "%" + cityFilter.trim().replace("市", "") + "%";
            args.add(cLike);
            args.add(cLike);
        }
        if (categoryFilter != null && !categoryFilter.isEmpty() && !"全部".equals(categoryFilter)) {
            sql.append(" AND category=?");
            args.add(categoryFilter);
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append(" AND (name LIKE ? OR brief LIKE ? OR address LIKE ? OR city LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY id ASC");

        try (Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                list.add(readPoi(c));
            }
        }
        return list;
    }

    public PoiItem getPoiById(long poiId) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM pois WHERE id=?", new String[]{String.valueOf(poiId)})) {
            if (c.moveToFirst()) return readPoi(c);
        }
        return null;
    }

    public long insertPoiIfNotExists(PoiItem poi) {
        SQLiteDatabase db = getWritableDatabase();
        try (Cursor c = db.rawQuery("SELECT id FROM pois WHERE name=?", new String[]{poi.name})) {
            if (c.moveToFirst()) {
                long existingId = c.getLong(0);
                poi.id = existingId;
                return existingId;
            }
        }
        long id = insertPoiRow(db, poi);
        poi.id = id;
        return id;
    }

    private PoiItem readPoi(Cursor c) {
        return new PoiItem(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("city")),
                c.getString(c.getColumnIndexOrThrow("name")),
                c.getString(c.getColumnIndexOrThrow("category")),
                c.getString(c.getColumnIndexOrThrow("brief")),
                c.getString(c.getColumnIndexOrThrow("description")),
                c.getString(c.getColumnIndexOrThrow("address")),
                c.getString(c.getColumnIndexOrThrow("price")),
                c.getString(c.getColumnIndexOrThrow("open_hours")),
                c.getString(c.getColumnIndexOrThrow("ticket_info")),
                c.getString(c.getColumnIndexOrThrow("play_duration")),
                c.getDouble(c.getColumnIndexOrThrow("latitude")),
                c.getDouble(c.getColumnIndexOrThrow("longitude")),
                c.getString(c.getColumnIndexOrThrow("image_res_name")),
                c.getDouble(c.getColumnIndexOrThrow("rating"))
        );
    }

    // ==================== Travel Notes ====================

    public List<TravelNote> getNotes(long currentUserId, int filterMode) {
        List<TravelNote> list = new ArrayList<>();
        String sql;
        String[] args;
        if (filterMode == 1) {
            sql = "SELECT * FROM travel_notes WHERE user_id != ? ORDER BY updated_at DESC";
            args = new String[]{String.valueOf(currentUserId)};
        } else if (filterMode == 2) {
            sql = "SELECT * FROM travel_notes WHERE user_id = ? ORDER BY updated_at DESC";
            args = new String[]{String.valueOf(currentUserId)};
        } else {
            sql = "SELECT * FROM travel_notes ORDER BY updated_at DESC";
            args = new String[0];
        }
        try (Cursor c = getReadableDatabase().rawQuery(sql, args)) {
            while (c.moveToNext()) list.add(readNote(c));
        }
        return list;
    }

    public TravelNote getNoteById(long noteId) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM travel_notes WHERE id=?",
                new String[]{String.valueOf(noteId)})) {
            if (c.moveToFirst()) return readNote(c);
        }
        return null;
    }

    public long insertNote(TravelNote note) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", note.userId);
        cv.put("author_name", note.authorName);
        cv.put("title", note.title);
        cv.put("content", note.content);
        cv.put("location_names", note.locationNames == null ? "" : note.locationNames);
        cv.put("image_paths", note.imagePathsJson == null ? "[]" : note.imagePathsJson);
        long now = System.currentTimeMillis();
        cv.put("created_at", now);
        cv.put("updated_at", now);
        return getWritableDatabase().insert("travel_notes", null, cv);
    }

    public boolean updateNote(TravelNote note) {
        ContentValues cv = new ContentValues();
        cv.put("title", note.title);
        cv.put("content", note.content);
        cv.put("location_names", note.locationNames == null ? "" : note.locationNames);
        cv.put("image_paths", note.imagePathsJson == null ? "[]" : note.imagePathsJson);
        cv.put("updated_at", System.currentTimeMillis());
        return getWritableDatabase().update("travel_notes", cv, "id=?",
                new String[]{String.valueOf(note.id)}) > 0;
    }

    public boolean deleteNote(long noteId) {
        return getWritableDatabase().delete("travel_notes", "id=?",
                new String[]{String.valueOf(noteId)}) > 0;
    }

    public int countMyNotes(long userId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM travel_notes WHERE user_id=?", new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    private TravelNote readNote(Cursor c) {
        TravelNote n = new TravelNote();
        n.id = c.getLong(c.getColumnIndexOrThrow("id"));
        n.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        n.authorName = c.getString(c.getColumnIndexOrThrow("author_name"));
        n.title = c.getString(c.getColumnIndexOrThrow("title"));
        n.content = c.getString(c.getColumnIndexOrThrow("content"));
        n.locationNames = c.getString(c.getColumnIndexOrThrow("location_names"));
        n.imagePathsJson = c.getString(c.getColumnIndexOrThrow("image_paths"));
        n.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        n.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        return n;
    }

    // ==================== Map Markers ====================

    public List<MapMarker> getMarkersForUser(long userId) {
        List<MapMarker> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM map_markers WHERE user_id=? ORDER BY sort_order ASC, id ASC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) list.add(readMarker(c));
        }
        return list;
    }

    public List<MapMarker> getSelectedMarkersForUser(long userId) {
        List<MapMarker> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM map_markers WHERE user_id=? AND is_selected=1 ORDER BY sort_order ASC, id ASC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) list.add(readMarker(c));
        }
        return list;
    }

    public boolean hasMarkerWithName(long userId, String name) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id FROM map_markers WHERE user_id=? AND name=?",
                new String[]{String.valueOf(userId), name.trim()})) {
            return c.moveToFirst();
        }
    }

    public int getNextMarkerSortOrder(long userId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(MAX(sort_order), -1) + 1 FROM map_markers WHERE user_id=?",
                new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    public long addMarker(MapMarker marker) {
        marker.sortOrder = getNextMarkerSortOrder(marker.userId);
        ContentValues cv = new ContentValues();
        cv.put("user_id", marker.userId);
        cv.put("name", marker.name.trim());
        cv.put("category", marker.category == null ? MapMarker.CAT_CUSTOM : marker.category);
        cv.put("latitude", marker.latitude);
        cv.put("longitude", marker.longitude);
        cv.put("remark", marker.remark == null ? "" : marker.remark.trim());
        cv.put("source", marker.source == null ? MapMarker.SOURCE_MANUAL : marker.source);
        cv.put("poi_id", marker.poiId);
        cv.put("is_selected", marker.isSelected ? 1 : 0);
        cv.put("sort_order", marker.sortOrder);
        cv.put("created_at", System.currentTimeMillis());
        long id = getWritableDatabase().insert("map_markers", null, cv);
        marker.id = id;
        return id;
    }

    public boolean updateMarkerInfo(long markerId, String name, String category, String remark) {
        ContentValues cv = new ContentValues();
        cv.put("name", name.trim());
        cv.put("category", category);
        cv.put("remark", remark == null ? "" : remark.trim());
        return getWritableDatabase().update("map_markers", cv, "id=?",
                new String[]{String.valueOf(markerId)}) > 0;
    }

    public boolean updateMarkerSelected(long markerId, boolean selected) {
        ContentValues cv = new ContentValues();
        cv.put("is_selected", selected ? 1 : 0);
        return getWritableDatabase().update("map_markers", cv, "id=?",
                new String[]{String.valueOf(markerId)}) > 0;
    }

    public void updateMarkersOrder(List<MapMarker> orderedMarkers) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < orderedMarkers.size(); i++) {
                MapMarker m = orderedMarkers.get(i);
                m.sortOrder = i;
                ContentValues cv = new ContentValues();
                cv.put("sort_order", i);
                db.update("map_markers", cv, "id=?", new String[]{String.valueOf(m.id)});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public boolean deleteMarker(long markerId) {
        return getWritableDatabase().delete("map_markers", "id=?",
                new String[]{String.valueOf(markerId)}) > 0;
    }

    public MapMarker getMarkerByName(long userId, String name) {
        if (name == null) return null;
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM map_markers WHERE user_id=? AND name=? LIMIT 1",
                new String[]{String.valueOf(userId), name.trim()})) {
            if (c.moveToFirst()) return readMarker(c);
        }
        return null;
    }

    public MapMarker deleteMarkerByName(long userId, String name) {
        MapMarker existing = getMarkerByName(userId, name);
        if (existing != null) {
            deleteMarker(existing.id);
        }
        return existing;
    }

    public List<MapMarker> deleteSelectedMarkers(long userId) {
        List<MapMarker> selected = getSelectedMarkersForUser(userId);
        if (!selected.isEmpty()) {
            getWritableDatabase().delete("map_markers", "user_id=? AND is_selected=1",
                    new String[]{String.valueOf(userId)});
        }
        return selected;
    }

    public void restoreMarkers(List<MapMarker> markers) {
        if (markers == null || markers.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (MapMarker m : markers) {
                ContentValues cv = new ContentValues();
                cv.put("user_id", m.userId);
                cv.put("name", m.name == null ? "" : m.name.trim());
                cv.put("category", m.category == null ? MapMarker.CAT_CUSTOM : m.category);
                cv.put("latitude", m.latitude);
                cv.put("longitude", m.longitude);
                cv.put("remark", m.remark == null ? "" : m.remark.trim());
                cv.put("source", m.source == null ? MapMarker.SOURCE_MANUAL : m.source);
                cv.put("poi_id", m.poiId);
                cv.put("is_selected", m.isSelected ? 1 : 0);
                cv.put("sort_order", m.sortOrder);
                cv.put("created_at", m.createdAt > 0 ? m.createdAt : System.currentTimeMillis());
                m.id = db.insert("map_markers", null, cv);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public int countMarkers(long userId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM map_markers WHERE user_id=?", new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    private MapMarker readMarker(Cursor c) {
        MapMarker m = new MapMarker();
        m.id = c.getLong(c.getColumnIndexOrThrow("id"));
        m.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        m.name = c.getString(c.getColumnIndexOrThrow("name"));
        m.category = c.getString(c.getColumnIndexOrThrow("category"));
        m.latitude = c.getDouble(c.getColumnIndexOrThrow("latitude"));
        m.longitude = c.getDouble(c.getColumnIndexOrThrow("longitude"));
        m.remark = c.getString(c.getColumnIndexOrThrow("remark"));
        m.source = c.getString(c.getColumnIndexOrThrow("source"));
        m.poiId = c.getLong(c.getColumnIndexOrThrow("poi_id"));
        m.isSelected = c.getInt(c.getColumnIndexOrThrow("is_selected")) == 1;
        m.sortOrder = c.getInt(c.getColumnIndexOrThrow("sort_order"));
        m.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return m;
    }

    // ==================== Saved Routes ====================

    public long saveRoute(SavedRoute route) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", route.userId);
        cv.put("title", route.title);
        cv.put("preferences_summary", route.preferencesSummary == null ? "" : route.preferencesSummary);
        cv.put("stops_summary", route.stopsSummary == null ? "" : route.stopsSummary);
        cv.put("plan_json", route.planJson);
        cv.put("engine_type", route.engineType);
        cv.put("created_at", System.currentTimeMillis());
        long id = getWritableDatabase().insert("saved_routes", null, cv);
        route.id = id;
        return id;
    }

    public List<SavedRoute> getSavedRoutesForUser(long userId) {
        List<SavedRoute> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM saved_routes WHERE user_id=? ORDER BY created_at DESC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) list.add(readSavedRoute(c));
        }
        return list;
    }

    public SavedRoute getSavedRouteById(long routeId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM saved_routes WHERE id=?", new String[]{String.valueOf(routeId)})) {
            if (c.moveToFirst()) return readSavedRoute(c);
        }
        return null;
    }

    public boolean deleteSavedRoute(long routeId) {
        return getWritableDatabase().delete("saved_routes", "id=?",
                new String[]{String.valueOf(routeId)}) > 0;
    }

    public int countSavedRoutes(long userId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM saved_routes WHERE user_id=?", new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    private SavedRoute readSavedRoute(Cursor c) {
        SavedRoute r = new SavedRoute();
        r.id = c.getLong(c.getColumnIndexOrThrow("id"));
        r.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        r.title = c.getString(c.getColumnIndexOrThrow("title"));
        r.preferencesSummary = c.getString(c.getColumnIndexOrThrow("preferences_summary"));
        r.stopsSummary = c.getString(c.getColumnIndexOrThrow("stops_summary"));
        r.planJson = c.getString(c.getColumnIndexOrThrow("plan_json"));
        r.engineType = c.getString(c.getColumnIndexOrThrow("engine_type"));
        r.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return r;
    }

    // ==================== User Favorite Places ====================

    public boolean isFavorited(long userId, String name) {
        if (name == null) return false;
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id FROM user_favorites WHERE user_id=? AND name=? LIMIT 1",
                new String[]{String.valueOf(userId), name.trim()})) {
            return c.moveToFirst();
        }
    }

    public FavoritePlace getFavoriteByName(long userId, String name) {
        if (name == null) return null;
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM user_favorites WHERE user_id=? AND name=? LIMIT 1",
                new String[]{String.valueOf(userId), name.trim()})) {
            if (c.moveToFirst()) return readFavorite(c);
        }
        return null;
    }

    public long addFavorite(FavoritePlace fp) {
        if (fp == null || fp.name == null) return -1;
        FavoritePlace existing = getFavoriteByName(fp.userId, fp.name);
        if (existing != null) {
            fp.id = existing.id;
            return existing.id;
        }
        ContentValues cv = new ContentValues();
        cv.put("user_id", fp.userId);
        cv.put("poi_id", fp.poiId);
        cv.put("name", fp.name.trim());
        cv.put("category", fp.category == null ? PoiItem.CAT_ATTRACTION : fp.category);
        cv.put("city", fp.city == null ? "" : fp.city);
        cv.put("address", fp.address == null ? "" : fp.address);
        cv.put("price", fp.price == null ? "" : fp.price);
        cv.put("image_res_name", fp.imageResName == null ? "" : fp.imageResName);
        cv.put("latitude", fp.latitude);
        cv.put("longitude", fp.longitude);
        cv.put("created_at", fp.createdAt > 0 ? fp.createdAt : System.currentTimeMillis());
        fp.id = getWritableDatabase().insert("user_favorites", null, cv);
        return fp.id;
    }

    public FavoritePlace removeFavoriteByName(long userId, String name) {
        FavoritePlace existing = getFavoriteByName(userId, name);
        if (existing != null) {
            getWritableDatabase().delete("user_favorites", "id=?", new String[]{String.valueOf(existing.id)});
        }
        return existing;
    }

    public boolean removeFavoriteById(long favId) {
        return getWritableDatabase().delete("user_favorites", "id=?",
                new String[]{String.valueOf(favId)}) > 0;
    }

    public List<FavoritePlace> getFavoritesForUser(long userId) {
        List<FavoritePlace> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM user_favorites WHERE user_id=? ORDER BY created_at DESC, id DESC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) list.add(readFavorite(c));
        }
        return list;
    }

    public int countFavorites(long userId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM user_favorites WHERE user_id=?",
                new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    private FavoritePlace readFavorite(Cursor c) {
        FavoritePlace f = new FavoritePlace();
        f.id = c.getLong(c.getColumnIndexOrThrow("id"));
        f.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        f.poiId = c.getLong(c.getColumnIndexOrThrow("poi_id"));
        f.name = c.getString(c.getColumnIndexOrThrow("name"));
        f.category = c.getString(c.getColumnIndexOrThrow("category"));
        f.city = c.getString(c.getColumnIndexOrThrow("city"));
        f.address = c.getString(c.getColumnIndexOrThrow("address"));
        f.price = c.getString(c.getColumnIndexOrThrow("price"));
        f.imageResName = c.getString(c.getColumnIndexOrThrow("image_res_name"));
        f.latitude = c.getDouble(c.getColumnIndexOrThrow("latitude"));
        f.longitude = c.getDouble(c.getColumnIndexOrThrow("longitude"));
        f.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return f;
    }
}
