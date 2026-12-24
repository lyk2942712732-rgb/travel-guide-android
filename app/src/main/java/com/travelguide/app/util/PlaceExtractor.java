package com.travelguide.app.util;

import com.travelguide.app.model.ExtractedPlace;
import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.PoiItem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts place names from travel note text nationwide across China.
 */
public class PlaceExtractor {

    private static final Pattern PLACE_PATTERN = Pattern.compile(
            "([\\u4e00-\\u9fa5&&[^与和及的在去到逛看拍吃住从至向沿游爬赏进出坐乘]]{2,7}?(?:风景名胜区|风景区|国家湿地公园|湿地公园|博物院|博物馆|美术馆|步行街|景区|公园|古镇|古城|古街|老街|寺|塔|湖|山|村|桥|堤|亭|馆|楼|阁|院|坊|街|广场|城墙|海滩|滩|岛|湾|洞|岭|峡|餐厅|饭店|烤鸭店|火锅|面馆|茶楼|茶馆|酒楼|酒家|酒店|宾馆|民宿|山庄|客栈|山舍|轻轨站))"
    );

    private static final String[] KNOWN_CITIES = {
            "北京", "上海", "天津", "重庆", "广州", "深圳", "杭州", "南京", "苏州", "成都",
            "西安", "武汉", "长沙", "厦门", "青岛", "大连", "哈尔滨", "沈阳", "长春", "济南",
            "郑州", "洛阳", "合肥", "福州", "泉州", "南昌", "景德镇", "昆明", "大理", "丽江",
            "贵阳", "南宁", "桂林", "海口", "三亚", "拉萨", "乌鲁木齐", "喀什", "兰州", "敦煌",
            "西宁", "银川", "呼和浩特", "太原", "平遥", "石家庄", "秦皇岛", "宁波", "无锡", "扬州",
            "珠海", "佛山", "汕头", "潮州", "延吉", "威海", "烟台", "张家界", "黄山", "九寨沟"
    };

    private static final String[] STOP_PREFIXES = {
            "前往", "来到", "打卡", "住在", "推荐", "去往", "步行", "抵达", "经过", "附近",
            "上午", "下午", "晚上", "早上", "中午", "傍晚", "可以", "非常", "特别", "顺便",
            "沿着", "穿过", "到达", "出发", "返回", "体验", "品尝", "欣赏", "游览", "参观",
            "位于", "距离", "就在", "还有", "以及", "或者", "然后", "接着", "最后", "第一", "第二",
            "俯瞰", "远拍", "眺望", "漫步", "直奔", "转战", "爬上", "走进", "直接", "顺路",
            "登上", "回到", "门口", "旁边", "对面"
    };

    public static String detectCityHint(String title, String content) {
        String text = (title == null ? "" : title) + "\n" + (content == null ? "" : content);
        for (String city : KNOWN_CITIES) {
            if (text.contains(city)) {
                return city;
            }
        }
        return ""; // nationwide search
    }

    public static List<ExtractedPlace> extractPlaces(String title, String content, String explicitLocations, List<PoiItem> knownPois) {
        Map<String, ExtractedPlace> resultMap = new LinkedHashMap<>();
        String fullText = (title == null ? "" : title) + "\n" + (content == null ? "" : content);

        // 1. Explicit locations entered by the note author
        if (explicitLocations != null && !explicitLocations.trim().isEmpty()) {
            String[] parts = explicitLocations.split("[,，、;；\\n]+");
            for (String raw : parts) {
                String name = raw.trim();
                if (name.length() >= 2) {
                    addOrMatch(resultMap, name, knownPois);
                }
            }
        }

        // 2. Match known POIs directly in note title/content
        if (knownPois != null) {
            for (PoiItem poi : knownPois) {
                if (poi.name == null) continue;
                String shortName = simplifyName(poi.name);
                if (fullText.contains(poi.name) || (shortName.length() >= 2 && fullText.contains(shortName))) {
                    if (!resultMap.containsKey(poi.name)) {
                        resultMap.put(poi.name, new ExtractedPlace(
                                poi.name, poi.category, poi.latitude, poi.longitude, poi.id, true
                        ));
                    }
                }
            }
        }

        // 3. Heuristic extraction for Chinese place names anywhere in China
        Matcher matcher = PLACE_PATTERN.matcher(fullText);
        while (matcher.find()) {
            String candidate = cleanPrefix(matcher.group(1));
            if (candidate.length() < 2 || candidate.length() > 12) continue;
            if (isGenericWord(candidate)) continue;
            if (!containsSimilar(resultMap, candidate)) {
                addOrMatch(resultMap, candidate, knownPois);
            }
        }

        return new ArrayList<>(resultMap.values());
    }

    private static void addOrMatch(Map<String, ExtractedPlace> resultMap, String name, List<PoiItem> knownPois) {
        if (knownPois != null) {
            for (PoiItem poi : knownPois) {
                String shortName = simplifyName(poi.name);
                if (poi.name.equals(name) || shortName.equals(name)
                        || poi.name.contains(name) || (shortName.length() >= 3 && name.contains(shortName))) {
                    if (!resultMap.containsKey(poi.name)) {
                        resultMap.put(poi.name, new ExtractedPlace(
                                poi.name, poi.category, poi.latitude, poi.longitude, poi.id, true
                        ));
                    }
                    return;
                }
            }
        }
        if (!resultMap.containsKey(name)) {
            String cat = guessCategory(name);
            // Placeholder coordinate (China center) until resolved by Gaode nationwide geocoding on import
            resultMap.put(name, new ExtractedPlace(name, cat, 34.2632, 108.9480, -1, false));
        }
    }

    public static String guessCategory(String name) {
        if (name == null) return MapMarker.CAT_CUSTOM;
        if (name.endsWith("餐厅") || name.endsWith("饭店") || name.endsWith("面馆")
                || name.endsWith("酒楼") || name.endsWith("酒家") || name.endsWith("茶楼")
                || name.endsWith("茶馆") || name.contains("烤鸭") || name.contains("火锅")
                || name.contains("海蛎煎") || name.contains("豆腐") || name.contains("馒头店")
                || name.contains("小吃") || name.contains("饭庄") || name.contains("美食")) {
            return PoiItem.CAT_FOOD;
        }
        if (name.endsWith("酒店") || name.endsWith("宾馆") || name.endsWith("民宿")
                || name.endsWith("客栈") || name.endsWith("山庄") || name.endsWith("山舍")
                || name.contains("亚朵") || name.contains("希尔顿") || name.contains("威斯汀")
                || name.contains("洲际") || name.contains("和平饭店") || name.contains("君悦")) {
            return PoiItem.CAT_HOTEL;
        }
        return PoiItem.CAT_ATTRACTION;
    }

    private static String simplifyName(String name) {
        if (name == null) return "";
        int idx = name.indexOf('(');
        if (idx > 0) name = name.substring(0, idx);
        idx = name.indexOf('（');
        if (idx > 0) name = name.substring(0, idx);
        idx = name.indexOf('·');
        if (idx > 0) name = name.substring(0, idx);
        return name.trim();
    }

    private static String cleanPrefix(String raw) {
        String s = raw == null ? "" : raw.trim();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String p : STOP_PREFIXES) {
                if (s.startsWith(p) && s.length() > p.length() + 1) {
                    s = s.substring(p.length());
                    changed = true;
                }
            }
        }
        return s;
    }

    private static boolean isGenericWord(String s) {
        return s.equals("景区") || s.equals("公园") || s.equals("酒店") || s.equals("民宿")
                || s.equals("餐厅") || s.equals("面馆") || s.equals("古街") || s.equals("老街")
                || s.equals("博物馆") || s.equals("风景区") || s.equals("茶馆") || s.equals("湖边")
                || s.equals("山上") || s.equals("山下") || s.equals("街区") || s.equals("茶山")
                || s.equals("古桥") || s.equals("群山") || s.equals("老建筑") || s.equals("海滩")
                || s.equals("火锅") || s.equals("烤鸭") || s.equals("步行街") || s.equals("小院")
                || s.equals("城墙") || s.equals("全景") || s.equals("老火锅") || s.equals("牛油火锅")
                || s.equals("下岛") || s.equals("上岛") || s.endsWith("环岛");
    }

    private static boolean containsSimilar(Map<String, ExtractedPlace> map, String candidate) {
        for (String existing : map.keySet()) {
            String simpExist = simplifyName(existing);
            if (existing.equals(candidate) || existing.contains(candidate)
                    || candidate.contains(existing) || (simpExist.length() >= 2 && candidate.contains(simpExist))) {
                return true;
            }
        }
        return false;
    }
}
