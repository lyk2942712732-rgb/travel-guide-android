package com.travelguide.app;

import com.travelguide.app.data.SeedDataProvider;
import com.travelguide.app.model.ExtractedPlace;
import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.PoiItem;
import com.travelguide.app.model.RoutePlan;
import com.travelguide.app.service.LlmRouteService;
import com.travelguide.app.service.LocalRouteGenerator;
import com.travelguide.app.util.PasswordUtil;
import com.travelguide.app.util.PlaceExtractor;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class CoreLogicTest {

    @Test
    public void testPasswordHashingAndVerify() {
        String salt = PasswordUtil.generateSalt();
        assertNotNull(salt);
        assertEquals(32, salt.length());
        String hash = PasswordUtil.hashPassword("mySecret123", salt);
        assertEquals(64, hash.length());
        assertTrue(PasswordUtil.verify("mySecret123", salt, hash));
        assertFalse(PasswordUtil.verify("wrongPass", salt, hash));
    }

    @Test
    public void testNationwidePlaceExtractionAndCityDetection() {
        List<PoiItem> pois = SeedDataProvider.getInitialPois();
        String title = "北京与西安周末游记";
        String content = "上午去故宫博物院，中午吃四季民福烤鸭店(故宫店)，下午爬景山公园，还想去拉萨布达拉宫和洛阳龙门石窟。";
        assertEquals("北京", PlaceExtractor.detectCityHint(title, content));
        assertEquals("拉萨", PlaceExtractor.detectCityHint("西藏游", "去拉萨看布达拉宫"));
        assertEquals("", PlaceExtractor.detectCityHint("周末出游", "想去长白山天池"));

        List<ExtractedPlace> places = PlaceExtractor.extractPlaces(title, content, "颐和园", pois);
        assertTrue("Should extract at least 4 places", places.size() >= 4);

        boolean foundGugong = false, foundJingshan = false, foundYiheyuan = false;
        for (ExtractedPlace ep : places) {
            if (ep.name.contains("故宫博物院")) {
                foundGugong = true;
                assertTrue(ep.hasExactCoord);
            }
            if (ep.name.contains("景山公园")) foundJingshan = true;
            if (ep.name.contains("颐和园")) {
                foundYiheyuan = true;
                assertTrue(ep.hasExactCoord);
            }
        }
        assertTrue(foundGugong);
        assertTrue(foundJingshan);
        assertTrue(foundYiheyuan);
    }

    @Test
    public void testCrossCityRouteGenerationAndJsonRoundTrip() {
        MapMarker m1 = new MapMarker(1, "故宫博物院", PoiItem.CAT_ATTRACTION, 39.917839, 116.397029, "上午参观", MapMarker.SOURCE_POI, 1, true, 0);
        MapMarker m2 = new MapMarker(1, "秦始皇帝陵博物院", PoiItem.CAT_ATTRACTION, 34.386299, 109.282057, "兵马俑", MapMarker.SOURCE_NOTE, 12, true, 1);

        LocalRouteGenerator.RoutePreference pref = new LocalRouteGenerator.RoutePreference();
        pref.days = 2;
        pref.startTime = "09:00";

        RoutePlan plan = LocalRouteGenerator.generate(Arrays.asList(m1, m2), pref, "", "", false);
        assertEquals(2, plan.stops.size());
        assertEquals("故宫博物院", plan.stops.get(0).name);
        assertEquals("秦始皇帝陵博物院", plan.stops.get(1).name);

        String json = plan.toJson().toString();
        RoutePlan restored = RoutePlan.fromJson(json);
        assertEquals(plan.title, restored.title);
        assertEquals(2, restored.stops.size());
        assertEquals(plan.stops.get(1).name, restored.stops.get(1).name);
    }

    @Test
    public void testLlmFallbackWhenApiKeyEmpty() {
        MapMarker m1 = new MapMarker(1, "外滩", PoiItem.CAT_ATTRACTION, 31.233516, 121.492127, "", MapMarker.SOURCE_POI, 5, true, 0);
        MapMarker m2 = new MapMarker(1, "上海豫园", PoiItem.CAT_ATTRACTION, 31.227714, 121.492497, "", MapMarker.SOURCE_POI, 6, true, 1);

        LocalRouteGenerator.RoutePreference pref = new LocalRouteGenerator.RoutePreference();
        LlmRouteService.LlmConfig cfg = new LlmRouteService.LlmConfig();
        cfg.apiKey = "";
        RoutePlan plan = LlmRouteService.generateRouteWithFallback(Arrays.asList(m1, m2), pref, cfg, "");
        assertEquals(RoutePlan.ENGINE_LOCAL, plan.engineType);
        assertEquals(2, plan.stops.size());
    }
}
