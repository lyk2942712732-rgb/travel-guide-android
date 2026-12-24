package com.travelguide.app.ui.explore;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.FavoritePlace;
import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.PoiItem;
import com.travelguide.app.model.WeatherInfo;
import com.travelguide.app.service.AMapApiService;
import com.travelguide.app.ui.main.MainActivity;
import com.travelguide.app.ui.poi.PoiDetailActivity;
import com.travelguide.app.ui.profile.FavoritesActivity;
import com.travelguide.app.util.UiFeedbackUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class ExploreFragment extends Fragment {

    private static final String[] HOT_CITIES = {
            "北京", "上海", "成都", "西安", "杭州", "重庆", "厦门", "广州",
            "南京", "苏州", "三亚", "大理", "青岛", "长沙", "武汉", "哈尔滨"
    };

    private static final String[] ALL_PROVINCES = {
            "北京市", "上海市", "天津市", "重庆市",
            "浙江省", "江苏省", "广东省", "四川省", "云南省", "福建省", "山东省", "陕西省",
            "湖南省", "湖北省", "河南省", "河北省", "安徽省", "江西省", "山西省", "辽宁省",
            "吉林省", "黑龙江省", "海南省", "贵州省", "甘肃省", "青海省", "台湾省",
            "广西壮族自治区", "内蒙古自治区", "西藏自治区", "宁夏回族自治区", "新疆维吾尔自治区",
            "香港特别行政区", "澳门特别行政区"
    };

    private static final Set<String> DIRECT_CITIES = new HashSet<>(Arrays.asList(
            "北京市", "上海市", "天津市", "重庆市", "香港特别行政区", "澳门特别行政区"
    ));

    private PoiAdapter adapter;
    private HotCityAdapter hotCityAdapter;
    private NestedScrollView scrollExplore;
    private View layoutHeroSection, layoutExploreWeather;
    private ImageView ivExploreWeatherIcon;
    private TextView btnSelectCity, tvSearchStatus, tvExploreWeather;
    private EditText etSearch;
    private ImageButton btnClearSearch;
    private WeatherInfo currentWeather;

    private String currentCity = "全国";
    private String currentCategory = "全部";
    private String currentKeyword = "";
    private final AtomicInteger weatherSeq = new AtomicInteger(0);
    private String activeWeatherCity = "北京";
    private double activeWeatherLat = Double.NaN;
    private double activeWeatherLng = Double.NaN;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_explore, container, false);

        scrollExplore = view.findViewById(R.id.scrollExplore);
        btnSelectCity = view.findViewById(R.id.btnSelectCity);
        tvSearchStatus = view.findViewById(R.id.tvSearchStatus);
        etSearch = view.findViewById(R.id.etSearchPoi);
        btnClearSearch = view.findViewById(R.id.btnClearExploreSearch);
        layoutHeroSection = view.findViewById(R.id.layoutHeroSection);
        layoutExploreWeather = view.findViewById(R.id.layoutExploreWeather);
        ivExploreWeatherIcon = view.findViewById(R.id.ivExploreWeatherIcon);
        tvExploreWeather = view.findViewById(R.id.tvExploreWeather);
        layoutExploreWeather.setOnClickListener(v -> {
            if (currentWeather != null && currentWeather.success) {
                UiFeedbackUtil.showWeatherForecastDialog(requireContext(), currentWeather, () -> {
                    if (!Double.isNaN(activeWeatherLat) && !Double.isNaN(activeWeatherLng)) {
                        loadWeatherForCoordinate(activeWeatherLat, activeWeatherLng, activeWeatherCity);
                    } else {
                        loadCityWeather(activeWeatherCity);
                    }
                });
            }
        });

        // Live Hot Cities Horizontal Carousel -> Click Jumps Directly to That City on the Map!
        RecyclerView rvHero = view.findViewById(R.id.rvFeaturedHero);
        rvHero.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        hotCityAdapter = new HotCityAdapter(requireContext(), hc -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchToMapTabAtCoordinate(
                        hc.latitude, hc.longitude, hc.city + " · " + hc.landmarkName);
            }
        });
        rvHero.setAdapter(hotCityAdapter);

        // 2-Column Visual Discovery Grid
        RecyclerView rvPois = view.findViewById(R.id.rvPois);
        rvPois.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        adapter = new PoiAdapter(requireContext(), new PoiAdapter.OnPoiListener() {
            @Override
            public void onPoiClick(PoiItem poi) {
                openPoiDetail(poi);
            }

            @Override
            public void onQuickAddMarker(PoiItem poi) {
                addPoiToUserMarkers(poi);
            }

            @Override
            public void onToggleFavorite(PoiItem poi) {
                togglePoiFavorite(poi);
            }
        });
        rvPois.setAdapter(adapter);

        btnSelectCity.setOnClickListener(v -> showNationalDestinationPicker());

        ChipGroup chipGroup = view.findViewById(R.id.chipGroupCategory);
        chipGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chipAttraction) currentCategory = PoiItem.CAT_ATTRACTION;
            else if (checkedId == R.id.chipFood) currentCategory = PoiItem.CAT_FOOD;
            else if (checkedId == R.id.chipHotel) currentCategory = PoiItem.CAT_HOTEL;
            else currentCategory = "全部";

            if (!"全国".equals(currentCity) || !TextUtils.isEmpty(currentKeyword)) {
                searchOnlinePois();
            } else {
                loadLocalPois();
            }
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentKeyword = s == null ? "" : s.toString().trim();
                btnClearSearch.setVisibility(currentKeyword.isEmpty() ? View.GONE : View.VISIBLE);
                updateHeroVisibility();
                if (currentKeyword.isEmpty() && "全国".equals(currentCity)) {
                    tvSearchStatus.setVisibility(View.GONE);
                    loadCityWeather(currentCity);
                }
                loadLocalPois();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnClearSearch.setOnClickListener(v -> {
            etSearch.setText("");
            hideKeyboard();
        });

        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                searchOnlinePois();
                return true;
            }
            return false;
        });

        view.findViewById(R.id.btnSearchOnline).setOnClickListener(v -> {
            hideKeyboard();
            searchOnlinePois();
        });

        view.findViewById(R.id.btnViewOnMap).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                String mapTarget = ("全国".equals(currentCity) && !TextUtils.isEmpty(currentKeyword))
                        ? currentKeyword : currentCity;
                ((MainActivity) getActivity()).switchToMapTabWithCity(mapTarget, currentCategory);
            }
        });

        loadHotCitiesCarousel();
        loadLocalPois();
        refreshMarkedStates();
        loadCityWeather(currentCity);
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshMarkedStates();
    }

    private void openPoiDetail(PoiItem poi) {
        TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
        long poiId = poi.id > 0 ? poi.id : db.insertPoiIfNotExists(poi);
        Intent intent = new Intent(requireContext(), PoiDetailActivity.class);
        intent.putExtra(PoiDetailActivity.EXTRA_POI_ID, poiId);
        startActivity(intent);
    }

    private void loadHotCitiesCarousel() {
        // Show default hot cities immediately, then refresh with live Gaode scenic traffic heat ranking
        hotCityAdapter.setItems(AMapApiService.getDefaultHotCities());
        if (!isAdded() || getContext() == null) return;
        String amapKey = TravelDbHelper.getInstance(requireContext())
                .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        Executors.newSingleThreadExecutor().execute(() -> {
            List<AMapApiService.HotCityInfo> live = AMapApiService.fetchHotCitiesWithLiveHeat(amapKey);
            if (!isAdded() || getActivity() == null) return;
            getActivity().runOnUiThread(() -> {
                if (!live.isEmpty()) {
                    hotCityAdapter.setItems(live);
                }
            });
        });
    }

    private void updateHeroVisibility() {
        if (layoutHeroSection == null) return;
        boolean showHero = "全国".equals(currentCity) && TextUtils.isEmpty(currentKeyword);
        layoutHeroSection.setVisibility(showHero ? View.VISIBLE : View.GONE);
    }

    public void refreshMarkedStates() {
        if (!isAdded() || getContext() == null) return;
        long uid = SessionManager.getCurrentUserId(requireContext());
        TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
        List<MapMarker> markers = db.getMarkersForUser(uid);
        Set<String> names = new HashSet<>();
        for (MapMarker m : markers) names.add(m.name);
        adapter.setMarkedNames(names);

        List<FavoritePlace> favs = db.getFavoritesForUser(uid);
        Set<String> favNames = new HashSet<>();
        for (FavoritePlace f : favs) favNames.add(f.name);
        adapter.setFavoritedNames(favNames);

        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).refreshMapMarkerBadge();
        }
    }

    private void togglePoiFavorite(PoiItem poi) {
        long uid = SessionManager.getCurrentUserId(requireContext());
        TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
        View anchor = getView();
        if (db.isFavorited(uid, poi.name)) {
            FavoritePlace removed = db.removeFavoriteByName(uid, poi.name);
            refreshMarkedStates();
            if (anchor != null && removed != null) {
                Snackbar.make(anchor, "已取消收藏「" + poi.name + "」", Snackbar.LENGTH_LONG)
                        .setAction("撤销", v -> {
                            db.addFavorite(removed);
                            refreshMarkedStates();
                        })
                        .show();
            } else {
                Toast.makeText(requireContext(), "已取消收藏", Toast.LENGTH_SHORT).show();
            }
        } else {
            long poiId = poi.id > 0 ? poi.id : db.insertPoiIfNotExists(poi);
            poi.id = poiId;
            db.addFavorite(FavoritePlace.fromPoi(uid, poi));
            refreshMarkedStates();
            if (anchor != null) {
                Snackbar.make(anchor, "已收藏「" + poi.name + "」到我的收藏", Snackbar.LENGTH_LONG)
                        .setAction("查看收藏", v -> startActivity(new Intent(requireContext(), FavoritesActivity.class)))
                        .show();
            } else {
                Toast.makeText(requireContext(), "已收藏「" + poi.name + "」", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void hideKeyboard() {
        if (getActivity() == null || etSearch == null) return;
        InputMethodManager imm = (InputMethodManager) getActivity().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
        etSearch.clearFocus();
    }

    /**
     * Structured destination selector: National + Hot Cities + All 34 Chinese Provinces/Regions
     * (clicking any province dynamically expands its subordinate cities via Gaode /v3/config/district).
     */
    private void showNationalDestinationPicker() {
        Context ctx = requireContext();
        float d = getResources().getDisplayMetrics().density;

        ScrollView scroll = new ScrollView(ctx);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) (18 * d), (int) (14 * d), (int) (18 * d), (int) (12 * d));

        EditText etCustom = new EditText(ctx);
        etCustom.setHint("直输全国任意市/县（如：景德镇、喀什、延吉）");
        etCustom.setSingleLine(true);
        etCustom.setBackgroundResource(R.drawable.bg_input_rounded);
        etCustom.setPadding((int) (12 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
        etCustom.setTextSize(13f);
        if (!"全国".equals(currentCity)) etCustom.setText(currentCity);
        root.addView(etCustom);

        AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle("选择目的地（全国 · 热门 · 各省）")
                .setView(scroll)
                .setPositiveButton("确定", (dlg, w) -> {
                    String typed = etCustom.getText().toString().trim();
                    applySelectedCity(TextUtils.isEmpty(typed) ? "全国" : typed);
                })
                .setNegativeButton("取消", null)
                .create();

        // 1. National reset pill
        TextView tvNational = new TextView(ctx);
        tvNational.setText("全国（探索全国精选目的地）");
        tvNational.setTextColor("全国".equals(currentCity) ? Color.WHITE : getResources().getColor(R.color.text_primary));
        tvNational.setTextSize(13f);
        tvNational.setTypeface(null, android.graphics.Typeface.BOLD);
        tvNational.setBackgroundResource("全国".equals(currentCity) ? R.drawable.bg_pill_dark_glass : R.drawable.bg_input_rounded);
        tvNational.setPadding((int) (14 * d), (int) (10 * d), (int) (14 * d), (int) (10 * d));
        LinearLayout.LayoutParams natLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        natLp.topMargin = (int) (12 * d);
        tvNational.setLayoutParams(natLp);
        tvNational.setOnClickListener(v -> {
            dialog.dismiss();
            applySelectedCity("全国");
        });
        root.addView(tvNational);

        // 2. Hot Cities section
        addSectionTitle(root, "热门城市", d);
        ChipGroup cgHot = new ChipGroup(ctx);
        cgHot.setChipSpacingHorizontal((int) (6 * d));
        cgHot.setChipSpacingVertical((int) (4 * d));
        for (String city : HOT_CITIES) {
            Chip chip = makePickerChip(ctx, city, city.equals(currentCity));
            chip.setOnClickListener(v -> {
                dialog.dismiss();
                applySelectedCity(city);
            });
            cgHot.addView(chip);
        }
        root.addView(cgHot);

        // 3. All 34 Provinces / Municipalities / Regions (tap province -> drill down to its cities!)
        addSectionTitle(root, "按省份选择（点击展开地级市）", d);
        ChipGroup cgProv = new ChipGroup(ctx);
        cgProv.setChipSpacingHorizontal((int) (6 * d));
        cgProv.setChipSpacingVertical((int) (4 * d));
        for (String prov : ALL_PROVINCES) {
            String shortProv = shortenProvinceLabel(prov);
            Chip chip = makePickerChip(ctx, shortProv, prov.equals(currentCity) || shortProv.equals(currentCity));
            chip.setOnClickListener(v -> {
                dialog.dismiss();
                if (DIRECT_CITIES.contains(prov)) {
                    applySelectedCity(shortProv);
                } else {
                    openProvinceCitiesDialog(prov);
                }
            });
            cgProv.addView(chip);
        }
        root.addView(cgProv);

        scroll.addView(root);
        dialog.show();
    }

    private void openProvinceCitiesDialog(String provinceName) {
        if (!isAdded() || getContext() == null) return;
        String amapKey = TravelDbHelper.getInstance(requireContext())
                .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        Toast.makeText(requireContext(), "正在加载" + provinceName + "下辖城市...", Toast.LENGTH_SHORT).show();

        Executors.newSingleThreadExecutor().execute(() -> {
            List<String> cities = AMapApiService.fetchCitiesOfProvince(amapKey, provinceName);
            if (!isAdded() || getActivity() == null) return;
            getActivity().runOnUiThread(() -> {
                List<String> options = new ArrayList<>();
                options.add("全" + shortenProvinceLabel(provinceName));
                options.addAll(cities);
                String[] arr = options.toArray(new String[0]);
                new AlertDialog.Builder(requireContext())
                        .setTitle(provinceName + " · 选择城市")
                        .setItems(arr, (d, which) -> {
                            if (which == 0) {
                                applySelectedCity(shortenProvinceLabel(provinceName));
                            } else {
                                applySelectedCity(shortenCityLabel(arr[which]));
                            }
                        })
                        .setNegativeButton("返回", (d, w) -> showNationalDestinationPicker())
                        .show();
            });
        });
    }

    private void addSectionTitle(LinearLayout parent, String text, float d) {
        TextView tv = new TextView(requireContext());
        tv.setText(text);
        tv.setTextColor(getResources().getColor(R.color.text_secondary));
        tv.setTextSize(12f);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (14 * d);
        lp.bottomMargin = (int) (6 * d);
        tv.setLayoutParams(lp);
        parent.addView(tv);
    }

    private Chip makePickerChip(Context ctx, String label, boolean selected) {
        Chip chip = new Chip(ctx);
        chip.setText(label);
        chip.setTextSize(12f);
        chip.setEnsureMinTouchTargetSize(false);
        if (selected) {
            chip.setChipBackgroundColorResource(R.color.primary);
            chip.setTextColor(getResources().getColor(R.color.white));
            chip.setChipStrokeWidth(0f);
        } else {
            chip.setChipBackgroundColorResource(R.color.bg_input);
            chip.setTextColor(getResources().getColor(R.color.text_primary));
            chip.setChipStrokeColorResource(R.color.divider);
            chip.setChipStrokeWidth(1.2f);
        }
        return chip;
    }

    private String shortenProvinceLabel(String prov) {
        return prov.replace("特别行政区", "")
                .replace("壮族自治区", "")
                .replace("回族自治区", "")
                .replace("维吾尔自治区", "")
                .replace("自治区", "")
                .replace("省", "")
                .replace("市", "");
    }

    private String shortenCityLabel(String city) {
        if (city.endsWith("市") && city.length() > 2) return city.substring(0, city.length() - 1);
        if (city.contains("白族自治州")) return city.replace("白族自治州", "");
        if (city.contains("藏族自治州")) return city.replace("藏族自治州", "");
        if (city.contains("自治州") && city.length() > 4) return city.substring(0, 2);
        return city;
    }

    private void applySelectedCity(String city) {
        currentCity = TextUtils.isEmpty(city) ? "全国" : city.trim();
        btnSelectCity.setText(currentCity + " ▾");
        updateHeroVisibility();
        loadCityWeather(currentCity);
        if ("全国".equals(currentCity) && TextUtils.isEmpty(currentKeyword)) {
            tvSearchStatus.setVisibility(View.GONE);
            loadLocalPois();
        } else {
            loadLocalPois();
            searchOnlinePois();
        }
    }

    private void loadCityWeather(String city) {
        if (!isAdded() || getContext() == null) return;
        String amapKey = TravelDbHelper.getInstance(requireContext())
                .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        final String queryCity = (city == null || "全国".equals(city) || city.trim().isEmpty()) ? "北京" : city.trim();
        activeWeatherCity = queryCity;
        activeWeatherLat = Double.NaN;
        activeWeatherLng = Double.NaN;
        final int seq = weatherSeq.incrementAndGet();
        Executors.newSingleThreadExecutor().execute(() -> {
            WeatherInfo info = AMapApiService.fetchWeatherByCity(amapKey, queryCity);
            if (!isAdded() || getActivity() == null) return;
            getActivity().runOnUiThread(() -> {
                if (seq != weatherSeq.get()) return;
                if (info != null && info.success) {
                    currentWeather = info;
                    layoutExploreWeather.setVisibility(View.VISIBLE);
                    ivExploreWeatherIcon.setImageResource(UiFeedbackUtil.getWeatherIconRes(info.weather));
                    tvExploreWeather.setText(info.getCompactPillText());
                }
            });
        });
    }

    private void loadWeatherForCoordinate(double lat, double lng, String fallbackCity) {
        if (!isAdded() || getContext() == null) return;
        String amapKey = TravelDbHelper.getInstance(requireContext())
                .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        activeWeatherLat = lat;
        activeWeatherLng = lng;
        activeWeatherCity = !TextUtils.isEmpty(fallbackCity) ? fallbackCity.trim() : currentCity;
        final int seq = weatherSeq.incrementAndGet();
        Executors.newSingleThreadExecutor().execute(() -> {
            WeatherInfo info = AMapApiService.fetchWeatherByCoordinate(amapKey, lat, lng);
            if ((info == null || !info.success) && !TextUtils.isEmpty(fallbackCity)) {
                info = AMapApiService.fetchWeatherByCity(amapKey, fallbackCity.trim());
            }
            final WeatherInfo res = info;
            if (!isAdded() || getActivity() == null) return;
            getActivity().runOnUiThread(() -> {
                if (seq != weatherSeq.get()) return;
                if (res != null && res.success) {
                    currentWeather = res;
                    layoutExploreWeather.setVisibility(View.VISIBLE);
                    ivExploreWeatherIcon.setImageResource(UiFeedbackUtil.getWeatherIconRes(res.weather));
                    tvExploreWeather.setText(res.getCompactPillText());
                }
            });
        });
    }

    private void loadLocalPois() {
        if (!isAdded() || getContext() == null) return;
        List<PoiItem> list = TravelDbHelper.getInstance(requireContext())
                .getPois(currentCity, currentCategory, currentKeyword);
        adapter.setItems(list);
    }

    private void searchOnlinePois() {
        if (!isAdded() || getContext() == null) return;
        String amapKey = TravelDbHelper.getInstance(requireContext())
                .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);

        tvSearchStatus.setVisibility(View.VISIBLE);
        tvSearchStatus.setText("正在联网探索「" + currentCity
                + (TextUtils.isEmpty(currentKeyword) ? "" : " · " + currentKeyword) + "」...");

        final String citySnap = currentCity;
        final String catSnap = currentCategory;
        final String kwSnap = currentKeyword;

        Executors.newSingleThreadExecutor().execute(() -> {
            List<PoiItem> remote = AMapApiService.searchNationwidePois(amapKey, citySnap, catSnap, kwSnap);
            if (!isAdded() || getActivity() == null) return;
            getActivity().runOnUiThread(() -> {
                if (!remote.isEmpty()) {
                    adapter.setItems(remote);
                    tvSearchStatus.setText("全国实时检索 · 共找到 " + remote.size() + " 个地点");
                    PoiItem first = remote.get(0);
                    if (!TextUtils.isEmpty(first.city)) {
                        loadCityWeather(first.city);
                    } else if (first.latitude != 0 && first.longitude != 0) {
                        loadWeatherForCoordinate(first.latitude, first.longitude, kwSnap);
                    } else if (!TextUtils.isEmpty(kwSnap)) {
                        loadCityWeather(kwSnap);
                    }
                } else {
                    loadLocalPois();
                    tvSearchStatus.setText("未获取到在线结果，已展示本地缓存");
                    if (!TextUtils.isEmpty(kwSnap)) {
                        loadCityWeather(kwSnap);
                    }
                }
            });
        });
    }

    public void scrollToTop() {
        if (scrollExplore != null) {
            scrollExplore.smoothScrollTo(0, 0);
        }
    }

    private void addPoiToUserMarkers(PoiItem poi) {
        long uid = SessionManager.getCurrentUserId(requireContext());
        TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
        View anchor = getView();
        if (db.hasMarkerWithName(uid, poi.name)) {
            MapMarker removed = db.deleteMarkerByName(uid, poi.name);
            refreshMarkedStates();
            if (anchor != null && removed != null) {
                Snackbar.make(anchor, "已取消标记「" + poi.name + "」", Snackbar.LENGTH_LONG)
                        .setAction("撤销", v -> {
                            List<MapMarker> restore = new ArrayList<>();
                            restore.add(removed);
                            db.restoreMarkers(restore);
                            refreshMarkedStates();
                        })
                        .show();
            } else {
                Toast.makeText(requireContext(), "已取消标记「" + poi.name + "」", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        long poiId = poi.id > 0 ? poi.id : db.insertPoiIfNotExists(poi);
        MapMarker marker = new MapMarker(
                uid, poi.name, poi.category, poi.latitude, poi.longitude,
                poi.price + " · " + poi.playDuration,
                MapMarker.SOURCE_POI, poiId, true, 0
        );
        db.addMarker(marker);
        refreshMarkedStates();
        if (anchor != null) {
            Snackbar.make(anchor, "已将「" + poi.name + "」加入地图行程", Snackbar.LENGTH_LONG)
                    .setAction("去地图", v -> {
                        if (getActivity() instanceof MainActivity) {
                            ((MainActivity) getActivity()).switchToMapTab();
                        }
                    })
                    .show();
        } else {
            Toast.makeText(requireContext(), "已将「" + poi.name + "」加入地图标记", Toast.LENGTH_SHORT).show();
        }
    }
}
