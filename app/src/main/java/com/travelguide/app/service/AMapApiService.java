package com.travelguide.app.service;

import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.PoiItem;
import com.travelguide.app.model.WeatherInfo;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Integrates Gaode (AMap) Web Service APIs nationwide across China:
 * - Live POI Search (attractions, dining, hotels in any Chinese city)
 * - City & Place Geocoding / Reverse Geocoding
 * - Real Road Distance & Duration Calculation
 */
public class AMapApiService {

    // Loaded from gitignored local.properties via BuildConfig (empty by default in public source; editable in-app)
    public static final String DEFAULT_AMAP_KEY = com.travelguide.app.BuildConfig.DEFAULT_AMAP_KEY;

    public static class GeoResult {
        public String name;
        public String address;
        public String city;
        public double latitude;
        public double longitude;
        public boolean success;
    }

    public static class LegMetrics {
        public double distanceMeters;
        public int durationMinutes;
        public boolean fromAmap;
    }

    public static class TransitPlan {
        public boolean success;
        public String fromName = "";
        public String toName = "";
        public int durationMinutes;
        public double distanceKm;
        public int walkingMeters;
        public String fareYuan = "";
        public String taxiCostYuan = "";
        public String summaryLine = "";
        public List<String> steps = new ArrayList<>();
    }

    public static class ModeOption {
        public String modeName;      // e.g. 驾车 / 打车, 公交地铁, 骑行慢游, 步行直达
        public String tag;           // e.g. 最省时, 高性价比, 轻松环保
        public int totalMinutes;
        public double totalKm;
        public String costText;      // e.g. 约¥68, 票价¥5, 免费
        public String detailSummary; // concise highlight
    }

    public static class HotCityInfo {
        public String city;
        public String landmarkName;
        public String coverUrl;
        public double latitude;
        public double longitude;
        public double busyPercent;      // congested% + blocked% from live Gaode traffic status
        public String trafficStatus;    // e.g. 畅通 / 缓行 / 轻度拥堵 / 热门活跃
        public String heatBadge;        // e.g. 实时热度 · 轻度拥堵
        public boolean liveFetched;

        public HotCityInfo(String city, String landmarkName, String coverUrl, double lat, double lng) {
            this.city = city;
            this.landmarkName = landmarkName;
            this.coverUrl = coverUrl;
            this.latitude = lat;
            this.longitude = lng;
            this.trafficStatus = "实时测算中";
            this.heatBadge = "热门目的地";
        }
    }

    public static class LegMultiMode {
        public String fromName = "";
        public String toName = "";
        public double driveKm;
        public int driveMinutes;
        public int taxiYuan;
        public TransitPlan transit;
        public double bikeKm;
        public int bikeMinutes;
        public double walkKm;
        public int walkMinutes;

        public String getBestLegSummary() {
            if (walkMinutes > 0 && walkKm <= 1.5) {
                return String.format(Locale.CHINA, "步行约 %d 分钟（%.1fkm）", walkMinutes, walkKm);
            }
            if (transit != null && transit.success) {
                return transit.summaryLine;
            }
            if (driveMinutes > 0) {
                return String.format(Locale.CHINA, "打车/驾车约 %d 分钟（%.1fkm%s）",
                        driveMinutes, driveKm, taxiYuan > 0 ? ("，打车约¥" + taxiYuan) : "");
            }
            if (bikeMinutes > 0) {
                return String.format(Locale.CHINA, "骑行约 %d 分钟（%.1fkm）", bikeMinutes, bikeKm);
            }
            return "建议按实时导航前往";
        }
    }

    public static class RouteTransportSummary {
        public List<ModeOption> recommendedOptions = new ArrayList<>();
        public List<LegMultiMode> legs = new ArrayList<>();

        public String toAiPromptContext() {
            StringBuilder sb = new StringBuilder();
            if (!recommendedOptions.isEmpty()) {
                sb.append("全程多交通方式实测对比：");
                for (int i = 0; i < recommendedOptions.size(); i++) {
                    ModeOption o = recommendedOptions.get(i);
                    if (i > 0) sb.append(" | ");
                    sb.append(o.modeName).append(" 约").append(formatMinutes(o.totalMinutes))
                            .append("（").append(o.costText).append("）");
                }
                sb.append("\n");
            }
            for (int i = 0; i < legs.size(); i++) {
                LegMultiMode leg = legs.get(i);
                sb.append("  第").append(i + 1).append("段（")
                        .append(leg.fromName).append(" → ").append(leg.toName).append("）：");
                List<String> parts = new ArrayList<>();
                if (leg.transit != null && leg.transit.success) {
                    parts.add("公交地铁: " + leg.transit.summaryLine);
                }
                if (leg.driveMinutes > 0) {
                    parts.add(String.format(Locale.CHINA, "打车/驾车: 约%d分钟/%.1fkm%s",
                            leg.driveMinutes, leg.driveKm,
                            leg.taxiYuan > 0 ? ("/约¥" + leg.taxiYuan) : ""));
                }
                if (leg.bikeMinutes > 0 && leg.bikeKm <= 25.0) {
                    parts.add(String.format(Locale.CHINA, "骑行: 约%d分钟/%.1fkm", leg.bikeMinutes, leg.bikeKm));
                }
                if (leg.walkMinutes > 0 && leg.walkKm <= 3.0) {
                    parts.add(String.format(Locale.CHINA, "步行: 约%d分钟/%.1fkm", leg.walkMinutes, leg.walkKm));
                }
                for (int k = 0; k < parts.size(); k++) {
                    if (k > 0) sb.append("；");
                    sb.append(parts.get(k));
                }
                sb.append("\n");
            }
            return sb.toString().trim();
        }
    }

    public static String formatMinutes(int mins) {
        if (mins < 60) return mins + "分钟";
        int h = mins / 60;
        int m = mins % 60;
        return m == 0 ? (h + "小时") : (h + "小时" + m + "分钟");
    }

    /**
     * Searches real nearby POIs (attractions, food, hotels) around ANY coordinate anywhere in China.
     */
    public static List<PoiItem> searchNearbyPois(String apiKey, double lat, double lng,
                                                 String category, int radiusMeters) {
        List<PoiItem> list = new ArrayList<>();
        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        try {
            String types;
            if (PoiItem.CAT_ATTRACTION.equals(category)) {
                types = "110000";
            } else if (PoiItem.CAT_FOOD.equals(category)) {
                types = "050000";
            } else if (PoiItem.CAT_HOTEL.equals(category)) {
                types = "100000";
            } else {
                types = "110000|050000|100000";
            }
            int radius = Math.max(1000, Math.min(50000, radiusMeters));
            String urlStr = "https://restapi.amap.com/v3/place/around?location="
                    + String.format(Locale.US, "%.6f,%.6f", lng, lat)
                    + "&types=" + URLEncoder.encode(types, "UTF-8")
                    + "&radius=" + radius
                    + "&sortrule=weight&offset=18&page=1&extensions=all&key=" + key;

            String body = httpGet(urlStr, 6500);
            if (body == null) return list;

            JSONObject root = new JSONObject(body);
            if (!"1".equals(root.optString("status"))) return list;
            JSONArray pois = root.optJSONArray("pois");
            if (pois == null) return list;

            for (int i = 0; i < pois.length(); i++) {
                PoiItem item = parsePoiJson(pois.optJSONObject(i), "", category);
                if (item != null) list.add(item);
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    private static final Map<String, String> DISTRICT_NAME_CACHE = new ConcurrentHashMap<>();

    /**
     * Checks whether a short search term (e.g. "临沂", "景德镇", "淄博") is a real Chinese province/city/county
     * using Gaode /v3/config/district, so searching a city name returns its real top attractions/food/hotels
     * instead of businesses literally named "XX饭店/XX宾馆".
     */
    private static String resolveAdminRegionName(String apiKey, String keyword) {
        if (keyword == null) return "";
        String kw = keyword.trim();
        if (kw.length() < 2 || kw.length() > 7 || kw.contains(" ")) return "";
        // Skip obvious specific POI terms
        if (kw.endsWith("酒店") || kw.endsWith("宾馆") || kw.endsWith("饭店") || kw.endsWith("餐厅")
                || kw.endsWith("火锅") || kw.endsWith("公园") || kw.endsWith("博物馆") || kw.endsWith("博物院")
                || kw.endsWith("寺") || kw.endsWith("山") || kw.endsWith("湖") || kw.endsWith("古镇")
                || kw.endsWith("古城") || kw.endsWith("景区") || kw.endsWith("广场") || kw.endsWith("街")) {
            return "";
        }
        String cached = DISTRICT_NAME_CACHE.get(kw);
        if (cached != null) return cached;

        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        try {
            String url = "https://restapi.amap.com/v3/config/district?keywords="
                    + URLEncoder.encode(kw, "UTF-8") + "&subdistrict=0&key=" + key;
            String body = httpGet(url, 3500);
            if (body != null) {
                JSONObject obj = new JSONObject(body);
                if ("1".equals(obj.optString("status"))) {
                    JSONArray districts = obj.optJSONArray("districts");
                    if (districts != null && districts.length() > 0) {
                        JSONObject d = districts.optJSONObject(0);
                        String level = d.optString("level", "");
                        String name = d.optString("name", "").trim();
                        if (("province".equals(level) || "city".equals(level) || "district".equals(level))
                                && !name.isEmpty()) {
                            DISTRICT_NAME_CACHE.put(kw, name);
                            return name;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        DISTRICT_NAME_CACHE.put(kw, "");
        return "";
    }

    /**
     * Live nationwide POI search for any Chinese city and keyword.
     */
    public static List<PoiItem> searchNationwidePois(String apiKey, String city, String category, String keyword) {
        List<PoiItem> list = new ArrayList<>();
        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        try {
            String types;
            String defaultKw;
            if (PoiItem.CAT_ATTRACTION.equals(category)) {
                types = "110000";
                defaultKw = "风景名胜";
            } else if (PoiItem.CAT_FOOD.equals(category)) {
                types = "050000";
                defaultKw = "特色美食";
            } else if (PoiItem.CAT_HOTEL.equals(category)) {
                types = "100000";
                defaultKw = "酒店";
            } else {
                types = "110000|050000|100000";
                defaultKw = "旅游景点";
            }

            String effectiveCity = city == null ? "" : city.trim();
            String effectiveKw = (keyword == null || keyword.trim().isEmpty()) ? defaultKw : keyword.trim();

            // If user searched a pure city/county name under "全国" (e.g. "临沂"), pivot to city-scoped real POIs!
            if ((effectiveCity.isEmpty() || "全国".equals(effectiveCity))
                    && keyword != null && !keyword.trim().isEmpty()) {
                String detectedRegion = resolveAdminRegionName(key, keyword.trim());
                if (!detectedRegion.isEmpty()) {
                    effectiveCity = detectedRegion;
                    effectiveKw = defaultKw;
                }
            }

            StringBuilder urlSb = new StringBuilder("https://restapi.amap.com/v3/place/text?keywords=")
                    .append(URLEncoder.encode(effectiveKw, "UTF-8"))
                    .append("&types=").append(URLEncoder.encode(types, "UTF-8"))
                    .append("&offset=18&page=1&extensions=all&key=").append(key);

            if (!effectiveCity.isEmpty() && !"全国".equals(effectiveCity)) {
                urlSb.append("&city=").append(URLEncoder.encode(effectiveCity, "UTF-8"))
                        .append("&citylimit=true");
            }

            String body = httpGet(urlSb.toString(), 6500);
            if (body == null) return list;

            JSONObject root = new JSONObject(body);
            if (!"1".equals(root.optString("status"))) return list;
            JSONArray pois = root.optJSONArray("pois");
            if (pois == null) return list;

            for (int i = 0; i < pois.length(); i++) {
                PoiItem item = parsePoiJson(pois.optJSONObject(i), effectiveCity, category);
                if (item != null) list.add(item);
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    private static PoiItem parsePoiJson(JSONObject p, String cityFallback, String requestedCategory) {
        if (p == null) return null;
        try {
            String name = p.optString("name", "").trim();
            String loc = p.optString("location", "");
            if (name.isEmpty() || !loc.contains(",")) return null;
            String[] xy = loc.split(",");
            double lng = Double.parseDouble(xy[0]);
            double lat = Double.parseDouble(xy[1]);

            String cityName = p.optString("cityname", "").replace("市", "");
            if (cityName.isEmpty() && cityFallback != null && !"全国".equals(cityFallback)) {
                cityName = cityFallback;
            }
            String typeStr = p.optString("type", "");
            String mappedCat = mapCategory(typeStr, requestedCategory);

            String addr = p.optString("address", "");
            if (addr.isEmpty() || "[]".equals(addr)) {
                addr = p.optString("adname", cityName);
            }

            JSONObject biz = p.optJSONObject("biz_ext");
            double rating = 4.6;
            String cost = "";
            String openTime = "";
            if (biz != null) {
                String rStr = biz.optString("rating", "");
                try {
                    if (!rStr.isEmpty() && !rStr.equals("[]")) rating = Double.parseDouble(rStr);
                } catch (Exception ignored) {
                }
                cost = biz.optString("cost", "");
                if (cost.equals("[]")) cost = "";
                openTime = biz.optString("open_time", "");
                if (openTime.equals("[]")) openTime = "";
            }

            String priceText;
            if (!cost.isEmpty()) {
                try {
                    int cVal = (int) Math.round(Double.parseDouble(cost));
                    priceText = PoiItem.CAT_HOTEL.equals(mappedCat) ? ("¥" + cVal + "起/晚")
                            : (PoiItem.CAT_FOOD.equals(mappedCat) ? ("人均 ¥" + cVal) : ("参考 ¥" + cVal));
                } catch (Exception e) {
                    priceText = "参考 ¥" + cost;
                }
            } else {
                priceText = PoiItem.CAT_ATTRACTION.equals(mappedCat) ? "详询景区"
                        : (PoiItem.CAT_HOTEL.equals(mappedCat) ? "详询酒店" : "丰俭由人");
            }

            String photoUrl = "";
            JSONArray photos = p.optJSONArray("photos");
            if (photos != null && photos.length() > 0) {
                JSONObject firstPhoto = photos.optJSONObject(0);
                if (firstPhoto != null) {
                    photoUrl = firstPhoto.optString("url", "");
                    if (photoUrl.startsWith("http://")) {
                        photoUrl = "https://" + photoUrl.substring(7);
                    }
                }
            }

            String tagLine = typeStr.replace(";", " / ");
            String brief = (cityName.isEmpty() ? "" : cityName + " · ")
                    + (tagLine.isEmpty() ? mappedCat : tagLine);
            String desc = name + "位于" + p.optString("pname", "") + p.optString("cityname", "")
                    + p.optString("adname", "") + " " + addr + "。"
                    + (openTime.isEmpty() ? "" : "开放/营业时间：" + openTime + "。");

            String duration = PoiItem.CAT_ATTRACTION.equals(mappedCat) ? "建议 1.5 - 3 小时"
                    : (PoiItem.CAT_FOOD.equals(mappedCat) ? "建议 1 - 1.5 小时" : "建议入住 1 - 2 晚");

            return new PoiItem(
                    0, cityName, name, mappedCat, brief, desc,
                    (cityName.isEmpty() ? "" : cityName + " · ") + addr,
                    priceText,
                    openTime.isEmpty() ? "以现场公示为准" : openTime,
                    priceText,
                    duration,
                    lat, lng, photoUrl, rating
            );
        } catch (Exception e) {
            return null;
        }
    }

    private static String mapCategory(String amapType, String requestedCategory) {
        if (amapType != null) {
            if (amapType.contains("餐饮")) return PoiItem.CAT_FOOD;
            if (amapType.contains("住宿") || amapType.contains("宾馆") || amapType.contains("酒店")) {
                return PoiItem.CAT_HOTEL;
            }
            if (amapType.contains("风景") || amapType.contains("公园") || amapType.contains("景点")) {
                return PoiItem.CAT_ATTRACTION;
            }
        }
        if (PoiItem.CAT_FOOD.equals(requestedCategory)) return PoiItem.CAT_FOOD;
        if (PoiItem.CAT_HOTEL.equals(requestedCategory)) return PoiItem.CAT_HOTEL;
        return PoiItem.CAT_ATTRACTION;
    }

    /**
     * Geocodes any Chinese city name into its center coordinate.
     */
    public static GeoResult geocodeCity(String apiKey, String cityName) {
        GeoResult res = new GeoResult();
        res.name = cityName;
        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        try {
            String urlStr = "https://restapi.amap.com/v3/geocode/geo?address="
                    + URLEncoder.encode(cityName, "UTF-8") + "&key=" + key;
            String body = httpGet(urlStr, 5000);
            if (body == null) return res;
            JSONObject obj = new JSONObject(body);
            if (!"1".equals(obj.optString("status"))) return res;
            JSONArray geocodes = obj.optJSONArray("geocodes");
            if (geocodes != null && geocodes.length() > 0) {
                JSONObject g = geocodes.getJSONObject(0);
                String loc = g.optString("location", "");
                if (loc.contains(",")) {
                    String[] parts = loc.split(",");
                    res.longitude = Double.parseDouble(parts[0]);
                    res.latitude = Double.parseDouble(parts[1]);
                    res.address = g.optString("formatted_address", cityName);
                    res.city = g.optString("city", cityName);
                    res.success = true;
                }
            }
        } catch (Exception ignored) {
        }
        return res;
    }

    /**
     * Reverse geocodes a tapped/long-pressed GCJ-02 coordinate anywhere in China.
     */
    public static GeoResult reverseGeocode(String apiKey, double lat, double lng) {
        GeoResult res = new GeoResult();
        res.latitude = lat;
        res.longitude = lng;
        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        try {
            String urlStr = "https://restapi.amap.com/v3/geocode/regeo?location="
                    + lng + "," + lat + "&extensions=all&radius=500&key=" + key;
            String body = httpGet(urlStr, 5000);
            if (body == null) return res;
            JSONObject obj = new JSONObject(body);
            if (!"1".equals(obj.optString("status"))) return res;

            JSONObject regeo = obj.optJSONObject("regeocode");
            if (regeo == null) return res;
            String formatted = regeo.optString("formatted_address", "");
            res.address = formatted;

            JSONArray pois = regeo.optJSONArray("pois");
            if (pois != null && pois.length() > 0) {
                JSONObject first = pois.optJSONObject(0);
                if (first != null && !first.optString("name", "").isEmpty()) {
                    res.name = first.optString("name");
                }
            }
            if (res.name == null || res.name.isEmpty()) {
                res.name = formatted.isEmpty() ? "自定义标记点" : formatted;
            }
            res.success = true;
        } catch (Exception ignored) {
        }
        return res;
    }

    /**
     * Resolves an arbitrary Chinese place name anywhere in China (optionally biased to cityHint).
     */
    public static GeoResult searchPlaceCoordinate(String apiKey, String placeName, String cityHint) {
        GeoResult res = new GeoResult();
        res.name = placeName;
        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        try {
            String q = URLEncoder.encode(placeName, "UTF-8");
            StringBuilder urlSb = new StringBuilder("https://restapi.amap.com/v3/place/text?keywords=")
                    .append(q).append("&offset=1&page=1&key=").append(key);
            if (cityHint != null && !cityHint.trim().isEmpty() && !"全国".equals(cityHint.trim())) {
                urlSb.append("&city=").append(URLEncoder.encode(cityHint.trim(), "UTF-8"));
            }
            String body = httpGet(urlSb.toString(), 5000);
            if (body != null) {
                JSONObject obj = new JSONObject(body);
                if ("1".equals(obj.optString("status"))) {
                    JSONArray pois = obj.optJSONArray("pois");
                    if (pois != null && pois.length() > 0) {
                        JSONObject p = pois.optJSONObject(0);
                        String loc = p.optString("location", "");
                        if (loc.contains(",")) {
                            String[] parts = loc.split(",");
                            res.longitude = Double.parseDouble(parts[0]);
                            res.latitude = Double.parseDouble(parts[1]);
                            res.address = p.optString("address", "");
                            res.city = p.optString("cityname", "");
                            res.success = true;
                            return res;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return res;
    }

    /**
     * Queries real road distance & travel duration between two GCJ-02 coordinates.
     */
    public static LegMetrics queryLegMetrics(String apiKey, double lat1, double lng1,
                                             double lat2, double lng2, String transportMode) {
        LegMetrics m = new LegMetrics();
        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        try {
            String origin = lng1 + "," + lat1;
            String dest = lng2 + "," + lat2;
            String urlStr;
            if (transportMode != null && transportMode.contains("步行")) {
                urlStr = "https://restapi.amap.com/v3/direction/walking?origin=" + origin
                        + "&destination=" + dest + "&key=" + key;
            } else {
                urlStr = "https://restapi.amap.com/v3/direction/driving?origin=" + origin
                        + "&destination=" + dest + "&strategy=0&extensions=base&key=" + key;
            }
            String body = httpGet(urlStr, 4500);
            if (body != null) {
                JSONObject obj = new JSONObject(body);
                if ("1".equals(obj.optString("status"))) {
                    JSONObject route = obj.optJSONObject("route");
                    if (route != null) {
                        JSONArray paths = route.optJSONArray("paths");
                        if (paths != null && paths.length() > 0) {
                            JSONObject path = paths.optJSONObject(0);
                            double dist = Double.parseDouble(path.optString("distance", "0"));
                            double durSec = Double.parseDouble(path.optString("duration", "0"));
                            if (dist > 0) {
                                m.distanceMeters = dist;
                                m.durationMinutes = Math.max(3, (int) Math.round(durSec / 60.0));
                                m.fromAmap = true;
                                return m;
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return m;
    }

    private static class CachedWeather {
        final WeatherInfo info;
        final long fetchedAtMs;

        CachedWeather(WeatherInfo info) {
            this.info = info;
            this.fetchedAtMs = System.currentTimeMillis();
        }
    }

    private static final long WEATHER_CACHE_TTL_MS = 10 * 60 * 1000L; // 10 minutes
    private static final Map<String, CachedWeather> WEATHER_CACHE = new ConcurrentHashMap<>();

    /**
     * Fetches real-time weather + 4-day forecast for any Chinese city/district name.
     */
    public static WeatherInfo fetchWeatherByCity(String apiKey, String cityName) {
        String target = (cityName == null || cityName.trim().isEmpty() || "全国".equals(cityName.trim()))
                ? "北京" : cityName.trim();
        String cacheKey = "city:" + target;
        CachedWeather cached = WEATHER_CACHE.get(cacheKey);
        if (cached != null && System.currentTimeMillis() - cached.fetchedAtMs < WEATHER_CACHE_TTL_MS) {
            return cached.info;
        }

        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        String adcode = resolveCityAdcode(key, target);
        if (adcode == null || adcode.isEmpty()) {
            return new WeatherInfo();
        }
        WeatherInfo info = fetchWeatherByAdcode(key, adcode, target);
        if (info.success) {
            WEATHER_CACHE.put(cacheKey, new CachedWeather(info));
        }
        return info;
    }

    /**
     * Fetches precise district-level real-time weather + 4-day forecast for any GCJ-02 coordinate in China.
     */
    public static WeatherInfo fetchWeatherByCoordinate(String apiKey, double lat, double lng) {
        String coordKey = String.format(Locale.US, "coord:%.2f,%.2f", lat, lng);
        CachedWeather cached = WEATHER_CACHE.get(coordKey);
        if (cached != null && System.currentTimeMillis() - cached.fetchedAtMs < WEATHER_CACHE_TTL_MS) {
            return cached.info;
        }

        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        try {
            String url = String.format(Locale.US,
                    "https://restapi.amap.com/v3/geocode/regeo?location=%.6f,%.6f&extensions=base&key=%s",
                    lng, lat, key);
            String body = httpGet(url, 5000);
            if (body != null) {
                JSONObject obj = new JSONObject(body);
                if ("1".equals(obj.optString("status"))) {
                    JSONObject regeo = obj.optJSONObject("regeocode");
                    JSONObject comp = regeo == null ? null : regeo.optJSONObject("addressComponent");
                    if (comp != null) {
                        String adcode = comp.optString("adcode", "").trim();
                        String district = optNonArrayString(comp, "district");
                        String city = optNonArrayString(comp, "city");
                        String province = optNonArrayString(comp, "province");
                        String displayArea = !district.isEmpty() ? district : (!city.isEmpty() ? city : province);
                        if (!adcode.isEmpty()) {
                            WeatherInfo info = fetchWeatherByAdcode(key, adcode, displayArea);
                            if (info.success) {
                                WEATHER_CACHE.put(coordKey, new CachedWeather(info));
                                return info;
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return new WeatherInfo();
    }

    private static String resolveCityAdcode(String key, String cityName) {
        try {
            String q = URLEncoder.encode(cityName, "UTF-8");
            String url = "https://restapi.amap.com/v3/geocode/geo?address=" + q + "&key=" + key;
            String body = httpGet(url, 5000);
            if (body != null) {
                JSONObject obj = new JSONObject(body);
                if ("1".equals(obj.optString("status"))) {
                    JSONArray geocodes = obj.optJSONArray("geocodes");
                    if (geocodes != null && geocodes.length() > 0) {
                        String adcode = geocodes.getJSONObject(0).optString("adcode", "").trim();
                        if (!adcode.isEmpty()) return adcode;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private static WeatherInfo fetchWeatherByAdcode(String key, String adcode, String displayAreaHint) {
        String adKey = "ad:" + adcode;
        CachedWeather cached = WEATHER_CACHE.get(adKey);
        if (cached != null && System.currentTimeMillis() - cached.fetchedAtMs < WEATHER_CACHE_TTL_MS) {
            return cached.info;
        }

        WeatherInfo info = new WeatherInfo();
        info.adcode = adcode;
        try {
            // 1. Real-time live weather (extensions=base)
            String baseUrl = "https://restapi.amap.com/v3/weather/weatherInfo?key=" + key
                    + "&city=" + URLEncoder.encode(adcode, "UTF-8") + "&extensions=base";
            String baseBody = httpGet(baseUrl, 5000);
            if (baseBody != null) {
                JSONObject obj = new JSONObject(baseBody);
                if ("1".equals(obj.optString("status"))) {
                    JSONArray lives = obj.optJSONArray("lives");
                    if (lives != null && lives.length() > 0) {
                        JSONObject live = lives.getJSONObject(0);
                        info.province = live.optString("province", "");
                        info.city = live.optString("city", "");
                        info.displayArea = (displayAreaHint != null && !displayAreaHint.isEmpty())
                                ? displayAreaHint : info.city;
                        info.weather = live.optString("weather", "");
                        info.temperature = live.optString("temperature", "");
                        info.windDirection = live.optString("winddirection", "");
                        info.windPower = live.optString("windpower", "");
                        info.humidity = live.optString("humidity", "");
                        info.reportTime = live.optString("reporttime", "");
                        info.success = !info.weather.isEmpty() || !info.temperature.isEmpty();
                    }
                }
            }

            // 2. 4-day forecast (extensions=all)
            String allUrl = "https://restapi.amap.com/v3/weather/weatherInfo?key=" + key
                    + "&city=" + URLEncoder.encode(adcode, "UTF-8") + "&extensions=all";
            String allBody = httpGet(allUrl, 5000);
            if (allBody != null) {
                JSONObject obj = new JSONObject(allBody);
                if ("1".equals(obj.optString("status"))) {
                    JSONArray forecasts = obj.optJSONArray("forecasts");
                    if (forecasts != null && forecasts.length() > 0) {
                        JSONArray casts = forecasts.getJSONObject(0).optJSONArray("casts");
                        if (casts != null) {
                            for (int i = 0; i < casts.length(); i++) {
                                JSONObject c = casts.optJSONObject(i);
                                if (c == null) continue;
                                WeatherInfo.DayForecast df = new WeatherInfo.DayForecast();
                                df.date = c.optString("date", "");
                                df.week = c.optString("week", "");
                                df.dayWeather = c.optString("dayweather", "");
                                df.nightWeather = c.optString("nightweather", "");
                                df.dayTemp = c.optString("daytemp", "");
                                df.nightTemp = c.optString("nighttemp", "");
                                df.dayWind = c.optString("daywind", "");
                                df.dayPower = c.optString("daypower", "");
                                info.forecasts.add(df);
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        if (info.success) {
            WEATHER_CACHE.put(adKey, new CachedWeather(info));
        }
        return info;
    }

    private static final Map<String, String> CITYCODE_CACHE = new ConcurrentHashMap<>();

    /**
     * Queries real integrated public transit (subway + bus + walking + ticket fare + taxi comparison)
     * between two GCJ-02 coordinates anywhere in China via Gaode /v3/direction/transit/integrated.
     */
    public static TransitPlan queryPublicTransit(String apiKey,
                                                 String fromName, double lat1, double lng1,
                                                 String toName, double lat2, double lng2) {
        TransitPlan plan = new TransitPlan();
        plan.fromName = fromName == null ? "" : fromName;
        plan.toName = toName == null ? "" : toName;
        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();

        try {
            String city1 = resolveCityCode(key, lat1, lng1);
            String city2 = resolveCityCode(key, lat2, lng2);
            if (city1.isEmpty()) return plan;

            String origin = String.format(Locale.US, "%.6f,%.6f", lng1, lat1);
            String dest = String.format(Locale.US, "%.6f,%.6f", lng2, lat2);
            StringBuilder urlSb = new StringBuilder("https://restapi.amap.com/v3/direction/transit/integrated?origin=")
                    .append(origin).append("&destination=").append(dest)
                    .append("&city=").append(URLEncoder.encode(city1, "UTF-8"))
                    .append("&strategy=0&key=").append(key);
            if (!city2.isEmpty() && !city2.equals(city1)) {
                urlSb.append("&cityd=").append(URLEncoder.encode(city2, "UTF-8"));
            }

            String body = httpGet(urlSb.toString(), 6000);
            if (body == null) return plan;
            JSONObject obj = new JSONObject(body);
            if (!"1".equals(obj.optString("status"))) return plan;

            JSONObject route = obj.optJSONObject("route");
            if (route == null) return plan;
            String taxiRaw = route.optString("taxi_cost", "").trim();
            if (!taxiRaw.isEmpty() && !"0".equals(taxiRaw)) {
                try {
                    plan.taxiCostYuan = "¥" + Math.round(Double.parseDouble(taxiRaw));
                } catch (Exception ignored) {
                }
            }

            JSONArray transits = route.optJSONArray("transits");
            if (transits == null || transits.length() == 0) return plan;
            JSONObject best = transits.getJSONObject(0);

            double distM = Double.parseDouble(best.optString("distance", "0"));
            double durSec = Double.parseDouble(best.optString("duration", "0"));
            double walkM = Double.parseDouble(best.optString("walking_distance", "0"));
            String costRaw = best.optString("cost", "").trim();

            plan.distanceKm = distM / 1000.0;
            plan.durationMinutes = Math.max(5, (int) Math.round(durSec / 60.0));
            plan.walkingMeters = (int) Math.round(walkM);
            if (!costRaw.isEmpty()) {
                try {
                    double f = Double.parseDouble(costRaw);
                    plan.fareYuan = (f == Math.floor(f)) ? ("¥" + (int) f) : String.format(Locale.US, "¥%.1f", f);
                } catch (Exception ignored) {
                }
            }

            List<String> lineParts = new ArrayList<>();
            JSONArray segments = best.optJSONArray("segments");
            if (segments != null) {
                for (int i = 0; i < segments.length(); i++) {
                    JSONObject seg = segments.optJSONObject(i);
                    if (seg == null) continue;

                    JSONObject walking = seg.optJSONObject("walking");
                    if (walking != null) {
                        int wd = 0;
                        try { wd = (int) Math.round(Double.parseDouble(walking.optString("distance", "0"))); }
                        catch (Exception ignored) {}
                        if (wd >= 100) {
                            plan.steps.add("步行约 " + wd + " 米");
                        }
                    }

                    JSONObject bus = seg.optJSONObject("bus");
                    if (bus != null) {
                        JSONArray buslines = bus.optJSONArray("buslines");
                        if (buslines != null && buslines.length() > 0) {
                            JSONObject bl = buslines.getJSONObject(0);
                            String rawName = bl.optString("name", "").trim();
                            int paren = rawName.indexOf('(');
                            String shortLine = paren > 1 ? rawName.substring(0, paren).trim() : rawName;
                            JSONObject dep = bl.optJSONObject("departure_stop");
                            JSONObject arr = bl.optJSONObject("arrival_stop");
                            String depName = dep == null ? "" : dep.optString("name", "");
                            String arrName = arr == null ? "" : arr.optString("name", "");
                            String viaNum = bl.optString("via_num", "");
                            int stopsCount = 1;
                            try { stopsCount = Integer.parseInt(viaNum) + 1; } catch (Exception ignored) {}

                            String stepDesc = shortLine + "（" + depName + " → " + arrName + "，" + stopsCount + "站）";
                            plan.steps.add(stepDesc);
                            lineParts.add(shortLine + "(" + depName + "→" + arrName + ")");
                        }
                    }

                    JSONObject railway = seg.optJSONObject("railway");
                    if (railway != null && !railway.optString("name", "").isEmpty()) {
                        String rName = railway.optString("name", "");
                        JSONObject rDep = railway.optJSONObject("departure_stop");
                        JSONObject rArr = railway.optJSONObject("arrival_stop");
                        String stepDesc = "城际列车 " + rName
                                + (rDep != null && rArr != null
                                ? ("（" + rDep.optString("name", "") + " → " + rArr.optString("name", "") + "）") : "");
                        plan.steps.add(stepDesc);
                        lineParts.add("高铁/列车 " + rName);
                    }
                }
            }

            StringBuilder summary = new StringBuilder();
            if (!lineParts.isEmpty()) {
                for (int i = 0; i < lineParts.size(); i++) {
                    if (i > 0) summary.append(" → 换乘 ");
                    summary.append(lineParts.get(i));
                }
            } else {
                summary.append("步行直达");
            }
            summary.append(" · 约").append(plan.durationMinutes).append("分钟");
            if (!plan.fareYuan.isEmpty()) summary.append(" · 票价").append(plan.fareYuan);
            if (plan.walkingMeters > 0) {
                summary.append(plan.walkingMeters >= 1000
                        ? String.format(Locale.CHINA, " · 步行%.1fkm", plan.walkingMeters / 1000.0)
                        : (" · 步行" + plan.walkingMeters + "m"));
            }
            if (!plan.taxiCostYuan.isEmpty()) summary.append("（打车约").append(plan.taxiCostYuan).append("）");
            plan.summaryLine = summary.toString();
            plan.success = true;
        } catch (Exception ignored) {
        }
        return plan;
    }

    private static String resolveCityCode(String key, double lat, double lng) {
        String ck = String.format(Locale.US, "%.2f,%.2f", lat, lng);
        String cached = CITYCODE_CACHE.get(ck);
        if (cached != null) return cached;
        try {
            String url = String.format(Locale.US,
                    "https://restapi.amap.com/v3/geocode/regeo?location=%.6f,%.6f&extensions=base&key=%s",
                    lng, lat, key);
            String body = httpGet(url, 4500);
            if (body != null) {
                JSONObject obj = new JSONObject(body);
                if ("1".equals(obj.optString("status"))) {
                    JSONObject regeo = obj.optJSONObject("regeocode");
                    JSONObject comp = regeo == null ? null : regeo.optJSONObject("addressComponent");
                    if (comp != null) {
                        String code = optNonArrayString(comp, "citycode");
                        if (!code.isEmpty()) {
                            CITYCODE_CACHE.put(ck, code);
                            return code;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    public static LegMetrics queryBicyclingMetrics(String apiKey, double lat1, double lng1,
                                                   double lat2, double lng2) {
        LegMetrics m = new LegMetrics();
        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        try {
            String urlStr = String.format(Locale.US,
                    "https://restapi.amap.com/v4/direction/bicycling?origin=%.6f,%.6f&destination=%.6f,%.6f&key=%s",
                    lng1, lat1, lng2, lat2, key);
            String body = httpGet(urlStr, 4500);
            if (body != null) {
                JSONObject obj = new JSONObject(body);
                if (obj.optInt("errcode", -1) == 0) {
                    JSONObject data = obj.optJSONObject("data");
                    JSONArray paths = data == null ? null : data.optJSONArray("paths");
                    if (paths != null && paths.length() > 0) {
                        JSONObject path = paths.getJSONObject(0);
                        double dist = path.optDouble("distance", 0);
                        double durSec = path.optDouble("duration", 0);
                        if (dist > 0) {
                            m.distanceMeters = dist;
                            m.durationMinutes = Math.max(2, (int) Math.round(durSec / 60.0));
                            m.fromAmap = true;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return m;
    }

    /**
     * Queries all relevant Gaode transport modes (Driving/Taxi, Public Transit, Bicycling, Walking)
     * across every sequential leg of a multi-stop route in parallel, returning 2-3 recommended
     * full-route transport options with real total durations & costs plus per-leg breakdowns.
     */
    public static RouteTransportSummary queryMultiModeRouteTransport(String apiKey, List<MapMarker> stops) {
        RouteTransportSummary summary = new RouteTransportSummary();
        if (stops == null || stops.size() < 2) return summary;

        int legCount = Math.min(stops.size() - 1, 5);
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Future<LegMultiMode>> futures = new ArrayList<>();

        for (int i = 0; i < legCount; i++) {
            final MapMarker a = stops.get(i);
            final MapMarker b = stops.get(i + 1);
            futures.add(pool.submit(() -> {
                LegMultiMode leg = new LegMultiMode();
                leg.fromName = a.name;
                leg.toName = b.name;
                double straightKm = LocalRouteGenerator.haversineKm(a.latitude, a.longitude, b.latitude, b.longitude);

                // 1. Driving / Taxi
                LegMetrics drv = queryLegMetrics(apiKey, a.latitude, a.longitude, b.latitude, b.longitude, "驾车");
                if (drv.fromAmap) {
                    leg.driveKm = drv.distanceMeters / 1000.0;
                    leg.driveMinutes = drv.durationMinutes;
                } else {
                    leg.driveKm = Math.max(0.5, straightKm * 1.3);
                    leg.driveMinutes = Math.max(5, (int) Math.round(leg.driveKm * 2.5));
                }

                // 2. Integrated Public Transit (subway + bus + taxi cost)
                TransitPlan tp = queryPublicTransit(apiKey, a.name, a.latitude, a.longitude, b.name, b.latitude, b.longitude);
                leg.transit = tp;
                if (tp != null && tp.taxiCostYuan != null && tp.taxiCostYuan.startsWith("¥")) {
                    try {
                        leg.taxiYuan = Integer.parseInt(tp.taxiCostYuan.substring(1).trim());
                    } catch (Exception ignored) {
                    }
                }
                if (leg.taxiYuan <= 0) {
                    leg.taxiYuan = Math.max(13, (int) Math.round(13 + Math.max(0, leg.driveKm - 3.0) * 2.6));
                }

                // 3. Bicycling (when straight distance <= 25km)
                if (straightKm <= 25.0) {
                    LegMetrics bike = queryBicyclingMetrics(apiKey, a.latitude, a.longitude, b.latitude, b.longitude);
                    if (bike.fromAmap) {
                        leg.bikeKm = bike.distanceMeters / 1000.0;
                        leg.bikeMinutes = bike.durationMinutes;
                    }
                }

                // 4. Walking (when straight distance <= 4km)
                if (straightKm <= 4.0) {
                    LegMetrics walk = queryLegMetrics(apiKey, a.latitude, a.longitude, b.latitude, b.longitude, "步行");
                    if (walk.fromAmap) {
                        leg.walkKm = walk.distanceMeters / 1000.0;
                        leg.walkMinutes = walk.durationMinutes;
                    }
                }
                return leg;
            }));
        }

        for (Future<LegMultiMode> f : futures) {
            try {
                summary.legs.add(f.get());
            } catch (Exception ignored) {
            }
        }
        pool.shutdown();

        if (summary.legs.isEmpty()) return summary;

        // Aggregate full-route totals across all legs
        int totalDriveMin = 0, totalTaxi = 0;
        double totalDriveKm = 0;

        int totalTransitMin = 0, transitValidLegs = 0;
        double totalTransitKm = 0, totalTransitFare = 0;
        int totalTransitWalkM = 0;

        int totalBikeMin = 0, bikeValidLegs = 0;
        double totalBikeKm = 0;

        int totalWalkMin = 0, walkValidLegs = 0;
        double totalWalkKm = 0;

        for (LegMultiMode l : summary.legs) {
            totalDriveMin += l.driveMinutes;
            totalDriveKm += l.driveKm;
            totalTaxi += l.taxiYuan;

            if (l.transit != null && l.transit.success) {
                transitValidLegs++;
                totalTransitMin += l.transit.durationMinutes;
                totalTransitKm += l.transit.distanceKm;
                totalTransitWalkM += l.transit.walkingMeters;
                if (l.transit.fareYuan != null && l.transit.fareYuan.startsWith("¥")) {
                    try {
                        totalTransitFare += Double.parseDouble(l.transit.fareYuan.substring(1));
                    } catch (Exception ignored) {
                    }
                }
            } else if (l.walkMinutes > 0) {
                transitValidLegs++;
                totalTransitMin += l.walkMinutes;
                totalTransitKm += l.walkKm;
                totalTransitWalkM += (int) Math.round(l.walkKm * 1000);
            }

            if (l.bikeMinutes > 0) {
                bikeValidLegs++;
                totalBikeMin += l.bikeMinutes;
                totalBikeKm += l.bikeKm;
            }
            if (l.walkMinutes > 0) {
                walkValidLegs++;
                totalWalkMin += l.walkMinutes;
                totalWalkKm += l.walkKm;
            }
        }

        // Build 2-3 smart full-route recommended plans ordered by practical utility
        if (walkValidLegs == summary.legs.size() && totalWalkKm <= 5.5) {
            ModeOption walkOpt = new ModeOption();
            walkOpt.modeName = "步行漫游";
            walkOpt.tag = "零成本·最自在";
            walkOpt.totalMinutes = totalWalkMin;
            walkOpt.totalKm = totalWalkKm;
            walkOpt.costText = "免费";
            walkOpt.detailSummary = String.format(Locale.CHINA, "全程步行 %.1fkm，沿途随停随拍", totalWalkKm);
            summary.recommendedOptions.add(walkOpt);
        }

        if (transitValidLegs == summary.legs.size()) {
            ModeOption transitOpt = new ModeOption();
            transitOpt.modeName = "公交地铁";
            transitOpt.tag = "高性价比";
            transitOpt.totalMinutes = totalTransitMin;
            transitOpt.totalKm = totalTransitKm;
            transitOpt.costText = totalTransitFare > 0
                    ? ("约¥" + Math.round(totalTransitFare)) : "约¥2-5";
            transitOpt.detailSummary = String.format(Locale.CHINA, "含换乘步行 %.1fkm，不堵车", totalTransitWalkM / 1000.0);
            summary.recommendedOptions.add(transitOpt);
        }

        ModeOption driveOpt = new ModeOption();
        driveOpt.modeName = "打车 / 自驾";
        driveOpt.tag = "最省时";
        driveOpt.totalMinutes = totalDriveMin;
        driveOpt.totalKm = totalDriveKm;
        driveOpt.costText = "打车约¥" + totalTaxi;
        driveOpt.detailSummary = String.format(Locale.CHINA, "全程路网 %.1fkm，门到门直达", totalDriveKm);
        summary.recommendedOptions.add(driveOpt);

        if (bikeValidLegs == summary.legs.size() && totalBikeKm <= 28.0 && summary.recommendedOptions.size() < 3) {
            ModeOption bikeOpt = new ModeOption();
            bikeOpt.modeName = "骑行慢游";
            bikeOpt.tag = "灵活省力";
            bikeOpt.totalMinutes = totalBikeMin;
            bikeOpt.totalKm = totalBikeKm;
            bikeOpt.costText = "共享单车约¥3-6";
            bikeOpt.detailSummary = String.format(Locale.CHINA, "全程骑行 %.1fkm，避开换乘步行", totalBikeKm);
            summary.recommendedOptions.add(bikeOpt);
        }

        return summary;
    }

    private static final Map<String, List<String>> PROVINCE_CITIES_CACHE = new ConcurrentHashMap<>();
    private static volatile List<HotCityInfo> HOT_CITIES_CACHE = null;
    private static volatile long HOT_CITIES_CACHED_AT = 0L;

    /**
     * Fetches all subordinate cities/prefectures of a Chinese province via Gaode /v3/config/district.
     */
    public static List<String> fetchCitiesOfProvince(String apiKey, String provinceName) {
        if (provinceName == null || provinceName.trim().isEmpty()) return new ArrayList<>();
        String p = provinceName.trim();
        List<String> cached = PROVINCE_CITIES_CACHE.get(p);
        if (cached != null && !cached.isEmpty()) return new ArrayList<>(cached);

        List<String> out = new ArrayList<>();
        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        try {
            String url = "https://restapi.amap.com/v3/config/district?keywords="
                    + URLEncoder.encode(p, "UTF-8") + "&subdistrict=1&key=" + key;
            String body = httpGet(url, 5000);
            if (body != null) {
                JSONObject obj = new JSONObject(body);
                if ("1".equals(obj.optString("status"))) {
                    JSONArray districts = obj.optJSONArray("districts");
                    if (districts != null && districts.length() > 0) {
                        JSONArray subs = districts.getJSONObject(0).optJSONArray("districts");
                        if (subs != null) {
                            for (int i = 0; i < subs.length(); i++) {
                                String name = subs.getJSONObject(i).optString("name", "").trim();
                                if (!name.isEmpty()) out.add(name);
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        if (!out.isEmpty()) {
            PROVINCE_CITIES_CACHE.put(p, out);
        }
        return out;
    }

    /**
     * Queries live core-scenic traffic/activity status via Gaode /v3/traffic/status/circle
     * across major tourist cities in parallel, and sorts them by real-time urban activity heat.
     */
    public static List<HotCityInfo> fetchHotCitiesWithLiveHeat(String apiKey) {
        if (HOT_CITIES_CACHE != null && System.currentTimeMillis() - HOT_CITIES_CACHED_AT < WEATHER_CACHE_TTL_MS) {
            return new ArrayList<>(HOT_CITIES_CACHE);
        }

        List<HotCityInfo> cities = getDefaultHotCities();
        String key = (apiKey == null || apiKey.trim().isEmpty()) ? DEFAULT_AMAP_KEY : apiKey.trim();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<?>> futures = new ArrayList<>();

        for (int idx = 0; idx < cities.size(); idx++) {
            final HotCityInfo hc = cities.get(idx);
            final int delayMs = (idx / 2) * 180;
            futures.add(pool.submit(() -> {
                try {
                    if (delayMs > 0) Thread.sleep(delayMs);
                    String url = String.format(Locale.US,
                            "https://restapi.amap.com/v3/traffic/status/circle?location=%.6f,%.6f&radius=3500&key=%s",
                            hc.longitude, hc.latitude, key);
                    String body = httpGet(url, 4500);
                    if (body != null) {
                        JSONObject obj = new JSONObject(body);
                        if ("1".equals(obj.optString("status"))) {
                            JSONObject info = obj.optJSONObject("trafficinfo");
                            JSONObject eval = info == null ? null : info.optJSONObject("evaluation");
                            if (eval != null) {
                                double cong = parsePercent(eval.optString("congested", "0"));
                                double blk = parsePercent(eval.optString("blocked", "0"));
                                double busy = cong + blk;
                                String desc = eval.optString("description", "").trim();
                                hc.busyPercent = busy;
                                hc.trafficStatus = desc.isEmpty() ? "畅通" : desc;
                                hc.liveFetched = true;
                                int heatScore = Math.min(99, Math.max(68, (int) Math.round(70 + busy * 1.4)));
                                if (busy >= 15.0) {
                                    hc.heatBadge = "实时热度 " + heatScore + " · " + hc.trafficStatus;
                                } else if (busy >= 6.0) {
                                    hc.heatBadge = "实时热度 " + heatScore + " · 活跃宜游";
                                } else {
                                    hc.heatBadge = "实时热度 " + heatScore + " · 畅通舒适";
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }));
        }

        for (Future<?> f : futures) {
            try {
                f.get();
            } catch (Exception ignored) {
            }
        }
        pool.shutdown();

        java.util.Collections.sort(cities, (a, b) -> Double.compare(b.busyPercent, a.busyPercent));
        HOT_CITIES_CACHE = new ArrayList<>(cities);
        HOT_CITIES_CACHED_AT = System.currentTimeMillis();
        return cities;
    }

    public static List<HotCityInfo> getDefaultHotCities() {
        List<HotCityInfo> list = new ArrayList<>();
        list.add(new HotCityInfo("北京", "故宫博物院",
                "https://store.is.autonavi.com/showpic/2f968490d105bb2741e17f90b85c6b79", 39.917840, 116.397030));
        list.add(new HotCityInfo("上海", "外滩",
                "https://store.is.autonavi.com/showpic/b9c402b7d34ea98654cc915e567761dd", 31.239660, 121.490590));
        list.add(new HotCityInfo("成都", "宽窄巷子",
                "https://store.is.autonavi.com/showpic/11217be74110c88d0000009527798033?type=pic", 30.663890, 104.053150));
        list.add(new HotCityInfo("西安", "大唐不夜城",
                "https://aos-cdn-image.amap.com/sns/ugccomment/12131216-8157-4a60-bfd2-b1e57dd8cb1e.jpg", 34.212100, 108.964200));
        list.add(new HotCityInfo("杭州", "西湖风景区",
                "https://store.is.autonavi.com/showpic/78e3e7b400e9290d0000003670488183", 30.258151, 120.151347));
        list.add(new HotCityInfo("重庆", "洪崖洞",
                "https://store.is.autonavi.com/showpic/d69a8d621edd4c1fc967029ac5011785", 29.562204, 106.579027));
        list.add(new HotCityInfo("厦门", "鼓浪屿",
                "https://store.is.autonavi.com/showpic/05b0e6e576cf50058e6e2fad7e7dacdc", 24.444695, 118.067020));
        list.add(new HotCityInfo("广州", "广州塔",
                "https://store.is.autonavi.com/showpic/d5b56df50d024cbd33e4e1a16f77d419", 23.106428, 113.324521));
        return list;
    }

    private static double parsePercent(String raw) {
        if (raw == null) return 0;
        try {
            return Double.parseDouble(raw.replace("%", "").trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static String optNonArrayString(JSONObject obj, String field) {
        Object val = obj.opt(field);
        if (val instanceof String) return ((String) val).trim();
        return "";
    }

    private static String httpGet(String urlStr, int timeoutMs) {
        for (int attempt = 0; attempt < 3; attempt++) {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(urlStr);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(timeoutMs);
                conn.setReadTimeout(timeoutMs);
                conn.setRequestProperty("User-Agent", "TravelGuideApp/1.0");
                if (conn.getResponseCode() != 200) return null;
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line);
                    }
                }
                String body = sb.toString();
                // Automatically back off & retry when Gaode free personal key hits 3 QPS burst limit
                if ((body.contains("CUQPS_HAS_EXCEEDED_THE_LIMIT") || body.contains("\"infocode\":\"10021\""))
                        && attempt < 2) {
                    Thread.sleep(480L * (attempt + 1));
                    continue;
                }
                return body;
            } catch (Exception e) {
                return null;
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return null;
    }
}
