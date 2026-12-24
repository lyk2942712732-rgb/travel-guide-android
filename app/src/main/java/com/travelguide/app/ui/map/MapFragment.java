package com.travelguide.app.ui.map;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.GestureDetector;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.button.MaterialButton;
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
import com.travelguide.app.service.LocalRouteGenerator;
import com.travelguide.app.ui.main.MainActivity;
import com.travelguide.app.ui.poi.PoiDetailActivity;
import com.travelguide.app.ui.route.RoutePlannerActivity;
import com.travelguide.app.util.MapPinFactory;
import com.travelguide.app.util.UiFeedbackUtil;

import org.osmdroid.api.IGeoPoint;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.Projection;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.infowindow.InfoWindow;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class MapFragment extends Fragment {

    private static final GeoPoint CHINA_DEFAULT = new GeoPoint(35.8617, 104.1954);
    private static final String[] MARKER_CATEGORIES = {
            PoiItem.CAT_ATTRACTION, PoiItem.CAT_FOOD, PoiItem.CAT_HOTEL, MapMarker.CAT_CUSTOM
    };

    private MapView mapView;
    private View markerPanel;
    private BottomSheetBehavior<View> sheetBehavior;
    private EditText etMapSearch;
    private ImageButton btnClearMapSearch;
    private TextView tvPanelTitle, tvMarkerCountPill, tvMarkerSpanChip, tvMarkerSpanInfo, tvEmptyMarkers, btnTogglePanelSize, btnSelectAllMarkers;
    private TextView tvTileSwitchLabel, tvSearchAreaLabel, tvMapWeatherText, tvMapAutoRefreshPill;
    private ImageView ivMapWeatherIcon;
    private View btnTileSwitch, btnSearchThisArea, pillMapWeather;
    private WeatherInfo mapWeather;
    private MaterialButton btnPlanRoute;
    private ChipGroup chipGroupMapFilter;

    private MarkerPanelAdapter markerAdapter;
    private ItemTouchHelper itemTouchHelper;

    private String currentPoiCategory = "全部";
    private boolean mineOnly = false;
    private boolean useAmapTiles = true;
    private boolean initialCameraCentered = false;

    private List<MapMarker> userMarkers = new ArrayList<>();
    private List<PoiItem> catalogPois = new ArrayList<>();
    private List<PoiItem> dynamicNearbyPois = new ArrayList<>();
    private GeoPoint spotlightPoint = null;
    private String spotlightLabel = null;

    private OnlineTileSourceBase amapTileSource;

    private final Handler mapMoveHandler = new Handler(Looper.getMainLooper());
    private final AtomicInteger nearbyFetchSeq = new AtomicInteger(0);
    private final AtomicInteger weatherFetchSeq = new AtomicInteger(0);
    private double lastAutoFetchLat = Double.NaN;
    private double lastAutoFetchLng = Double.NaN;
    private double lastAutoFetchZoom = Double.NaN;
    private String lastAutoFetchCategory = "";
    private double lastWeatherFetchLat = Double.NaN;
    private double lastWeatherFetchLng = Double.NaN;
    private final Runnable autoRefreshRunnable = this::onMapViewportSettled;
    private final Runnable hideAutoPillRunnable = () -> {
        if (tvMapAutoRefreshPill != null) {
            tvMapAutoRefreshPill.animate().alpha(0f).setDuration(250)
                    .withEndAction(() -> {
                        if (tvMapAutoRefreshPill != null) {
                            tvMapAutoRefreshPill.setVisibility(View.GONE);
                            tvMapAutoRefreshPill.setAlpha(1f);
                        }
                    }).start();
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_map, container, false);

        mapView = view.findViewById(R.id.mapView);
        markerPanel = view.findViewById(R.id.markerPanel);
        sheetBehavior = BottomSheetBehavior.from(markerPanel);
        sheetBehavior.setState(BottomSheetBehavior.STATE_HALF_EXPANDED);

        etMapSearch = view.findViewById(R.id.etMapSearch);
        btnClearMapSearch = view.findViewById(R.id.btnClearMapSearch);
        tvPanelTitle = view.findViewById(R.id.tvMarkerPanelTitle);
        tvMarkerCountPill = view.findViewById(R.id.tvMarkerCountPill);
        tvMarkerSpanChip = view.findViewById(R.id.tvMarkerSpanChip);
        tvMarkerSpanInfo = view.findViewById(R.id.tvMarkerSpanInfo);
        tvEmptyMarkers = view.findViewById(R.id.tvEmptyMarkers);
        btnTogglePanelSize = view.findViewById(R.id.btnTogglePanelSize);
        btnSelectAllMarkers = view.findViewById(R.id.btnSelectAllMarkers);
        btnTileSwitch = view.findViewById(R.id.btnTileSwitch);
        tvTileSwitchLabel = view.findViewById(R.id.tvTileSwitchLabel);
        btnSearchThisArea = view.findViewById(R.id.btnSearchThisArea);
        tvSearchAreaLabel = view.findViewById(R.id.tvSearchAreaLabel);
        pillMapWeather = view.findViewById(R.id.pillMapWeather);
        ivMapWeatherIcon = view.findViewById(R.id.ivMapWeatherIcon);
        tvMapWeatherText = view.findViewById(R.id.tvMapWeatherText);
        tvMapAutoRefreshPill = view.findViewById(R.id.tvMapAutoRefreshPill);
        btnPlanRoute = view.findViewById(R.id.btnPlanRoute);
        chipGroupMapFilter = view.findViewById(R.id.chipGroupMapFilter);

        sheetBehavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override
            public void onStateChanged(@NonNull View bottomSheet, int newState) {
                if (newState == BottomSheetBehavior.STATE_EXPANDED) {
                    btnTogglePanelSize.setText("收起");
                } else {
                    btnTogglePanelSize.setText("展开");
                }
            }

            @Override
            public void onSlide(@NonNull View bottomSheet, float slideOffset) {}
        });

        initMap();
        initMarkerPanel(view);
        initControls(view);

        reloadAllData();
        return view;
    }

    @SuppressLint("ClickableViewAccessibility")
    private void initMap() {
        amapTileSource = new OnlineTileSourceBase(
                "AMapChinese", 3, 18, 256, ".png",
                new String[]{
                        "https://webrd01.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=1&style=8&",
                        "https://webrd02.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=1&style=8&",
                        "https://webrd03.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=1&style=8&",
                        "https://webrd04.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=1&style=8&"
                }) {
            @Override
            public String getTileURLString(long pMapTileIndex) {
                return getBaseUrl()
                        + "x=" + MapTileIndex.getX(pMapTileIndex)
                        + "&y=" + MapTileIndex.getY(pMapTileIndex)
                        + "&z=" + MapTileIndex.getZoom(pMapTileIndex);
            }
        };

        String savedTile = TravelDbHelper.getInstance(requireContext()).getSetting("map_tile_source", "AMAP");
        useAmapTiles = !"OSM".equals(savedTile);
        applyTileSource();

        mapView.setMultiTouchControls(true);
        mapView.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT);
        mapView.getController().setZoom(5.0);
        mapView.getController().setCenter(CHINA_DEFAULT);

        GestureDetector longPressDetector = new GestureDetector(requireContext(),
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public void onLongPress(MotionEvent e) {
                        if (mapView == null || !isAdded()) return;
                        IGeoPoint pt = mapView.getProjection().fromPixels((int) e.getX(), (int) e.getY());
                        if (pt != null) {
                            showAddManualMarkerDialog(new GeoPoint(pt.getLatitude(), pt.getLongitude()));
                        }
                    }
                });
        mapView.setOnTouchListener((v, event) -> {
            longPressDetector.onTouchEvent(event);
            return false;
        });

        mapView.addMapListener(new MapListener() {
            @Override
            public boolean onScroll(ScrollEvent event) {
                scheduleViewportAutoRefresh();
                return false;
            }

            @Override
            public boolean onZoom(ZoomEvent event) {
                scheduleViewportAutoRefresh();
                return false;
            }
        });
    }

    private void scheduleViewportAutoRefresh() {
        if (!isAdded() || mapView == null) return;
        mapMoveHandler.removeCallbacks(autoRefreshRunnable);
        mapMoveHandler.postDelayed(autoRefreshRunnable, 550);
    }

    private GeoPoint getVisibleViewportCenter() {
        IGeoPoint c = mapView.getMapCenter();
        double z = mapView.getZoomLevelDouble();
        double visLat = Math.max(-85.0, Math.min(85.0, c.getLatitude() + getSheetCenterLatOffset(z)));
        return new GeoPoint(visLat, c.getLongitude());
    }

    private int getAdaptiveRadiusForZoom(double zoom) {
        if (zoom >= 15.0) return 3500;
        if (zoom >= 13.0) return 8000;
        if (zoom >= 11.0) return 18000;
        if (zoom >= 9.0) return 35000;
        return 50000;
    }

    private void onMapViewportSettled() {
        if (!isAdded() || mapView == null || getContext() == null) return;
        GeoPoint vis = getVisibleViewportCenter();
        double lat = vis.getLatitude();
        double lng = vis.getLongitude();
        double zoom = mapView.getZoomLevelDouble();

        double moveThresholdKm;
        double weatherThresholdKm;
        if (zoom >= 15.0) {
            moveThresholdKm = 0.5;
            weatherThresholdKm = 8.0;
        } else if (zoom >= 13.0) {
            moveThresholdKm = 1.5;
            weatherThresholdKm = 10.0;
        } else if (zoom >= 11.0) {
            moveThresholdKm = 3.5;
            weatherThresholdKm = 15.0;
        } else if (zoom >= 9.0) {
            moveThresholdKm = 9.0;
            weatherThresholdKm = 25.0;
        } else {
            moveThresholdKm = 28.0;
            weatherThresholdKm = 50.0;
        }

        if (!mineOnly) {
            boolean needPoiRefresh = Double.isNaN(lastAutoFetchLat)
                    || !currentPoiCategory.equals(lastAutoFetchCategory)
                    || Math.abs(zoom - lastAutoFetchZoom) >= 1.4
                    || LocalRouteGenerator.haversineKm(lastAutoFetchLat, lastAutoFetchLng, lat, lng) >= moveThresholdKm;
            if (needPoiRefresh) {
                fetchNearbyPoisForCoordinate(lat, lng, false, getAdaptiveRadiusForZoom(zoom));
            } else if (InfoWindow.getOpenedInfoWindowsOn(mapView).isEmpty()) {
                // Re-apply screen-space decluttering after gentle pan/zoom so newly visible POIs appear
                renderMapOverlays();
            }
        }

        boolean needWeatherRefresh = Double.isNaN(lastWeatherFetchLat)
                || LocalRouteGenerator.haversineKm(lastWeatherFetchLat, lastWeatherFetchLng, lat, lng) >= weatherThresholdKm;
        if (needWeatherRefresh) {
            loadMapWeatherForCoordinate(lat, lng);
        }
    }

    private void applyTileSource() {
        if (useAmapTiles) {
            mapView.setTileSource(amapTileSource);
            if (tvTileSwitchLabel != null) tvTileSwitchLabel.setText("高德");
        } else {
            mapView.setTileSource(TileSourceFactory.MAPNIK);
            if (tvTileSwitchLabel != null) tvTileSwitchLabel.setText("OSM");
        }
    }

    private void initMarkerPanel(View view) {
        RecyclerView rvMarkers = view.findViewById(R.id.rvMarkers);
        rvMarkers.setLayoutManager(new LinearLayoutManager(requireContext()));

        markerAdapter = new MarkerPanelAdapter(new MarkerPanelAdapter.OnMarkerActionListener() {
            @Override
            public void onMarkerClick(MapMarker marker) {
                if (mapView != null) {
                    double targetZoom = 14.2;
                    mapView.getController().setZoom(targetZoom);
                    double latOffset = getSheetCenterLatOffset(targetZoom);
                    mapView.getController().animateTo(new GeoPoint(marker.latitude - latOffset, marker.longitude));
                }
            }

            @Override
            public void onToggleSelect(MapMarker marker, boolean selected) {
                TravelDbHelper.getInstance(requireContext()).updateMarkerSelected(marker.id, selected);
                updatePanelHeader();
                renderMapOverlays();
            }

            @Override
            public void onEditMarker(MapMarker marker) {
                showEditMarkerDialog(marker);
            }

            @Override
            public void onDeleteMarker(MapMarker marker) {
                TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
                db.deleteMarker(marker.id);
                reloadAllData();
                showTopSnackbar("已移除「" + marker.name + "」", "撤销", v -> {
                    List<MapMarker> restore = new ArrayList<>();
                    restore.add(marker);
                    db.restoreMarkers(restore);
                    reloadAllData();
                });
            }

            @Override
            public void onStartDrag(RecyclerView.ViewHolder viewHolder) {
                if (itemTouchHelper != null) itemTouchHelper.startDrag(viewHolder);
            }

            @Override
            public void onOrderChanged(List<MapMarker> orderedList) {
                userMarkers = orderedList;
                TravelDbHelper.getInstance(requireContext()).updateMarkersOrder(orderedList);
                updatePanelHeader();
                renderMapOverlays();
                Toast.makeText(requireContext(), "点位顺序与跨度已更新", Toast.LENGTH_SHORT).show();
            }
        });
        rvMarkers.setAdapter(markerAdapter);

        ItemTouchHelper.SimpleCallback dragCallback = new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                markerAdapter.onItemMove(viewHolder.getAdapterPosition(), target.getAdapterPosition());
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {}

            @Override
            public void clearView(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
                super.clearView(recyclerView, viewHolder);
                markerAdapter.onDragFinished();
            }
        };
        itemTouchHelper = new ItemTouchHelper(dragCallback);
        itemTouchHelper.attachToRecyclerView(rvMarkers);
    }

    private void initControls(View view) {
        chipGroupMapFilter.setOnCheckedChangeListener((group, checkedId) -> {
            mineOnly = false;
            if (checkedId == R.id.chipMapAttraction) currentPoiCategory = PoiItem.CAT_ATTRACTION;
            else if (checkedId == R.id.chipMapFood) currentPoiCategory = PoiItem.CAT_FOOD;
            else if (checkedId == R.id.chipMapHotel) currentPoiCategory = PoiItem.CAT_HOTEL;
            else if (checkedId == R.id.chipMapMineOnly) {
                mineOnly = true;
                currentPoiCategory = "全部";
            } else {
                currentPoiCategory = "全部";
            }
            reloadAllData();
            if (!mineOnly && mapView != null) {
                GeoPoint vis = getVisibleViewportCenter();
                fetchNearbyPoisForCoordinate(vis.getLatitude(), vis.getLongitude(), false,
                        getAdaptiveRadiusForZoom(mapView.getZoomLevelDouble()));
            }
        });

        etMapSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                btnClearMapSearch.setVisibility(TextUtils.isEmpty(s) ? View.GONE : View.VISIBLE);
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });
        btnClearMapSearch.setOnClickListener(v -> {
            etMapSearch.setText("");
            hideMapKeyboard();
        });
        etMapSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideMapKeyboard();
                searchAndFlyToPlace();
                return true;
            }
            return false;
        });
        view.findViewById(R.id.btnMapSearchGo).setOnClickListener(v -> {
            hideMapKeyboard();
            searchAndFlyToPlace();
        });

        btnSearchThisArea.setOnClickListener(v -> {
            GeoPoint vis = getVisibleViewportCenter();
            fetchNearbyPoisForCoordinate(vis.getLatitude(), vis.getLongitude(), true,
                    getAdaptiveRadiusForZoom(mapView.getZoomLevelDouble()));
            loadMapWeatherForCoordinate(vis.getLatitude(), vis.getLongitude());
        });

        pillMapWeather.setOnClickListener(v -> {
            if (mapWeather != null && mapWeather.success) {
                UiFeedbackUtil.showWeatherForecastDialog(requireContext(), mapWeather, () -> {
                    GeoPoint vis = getVisibleViewportCenter();
                    loadMapWeatherForCoordinate(vis.getLatitude(), vis.getLongitude());
                    Toast.makeText(requireContext(), "已刷新当前视野区域天气", Toast.LENGTH_SHORT).show();
                });
            }
        });

        btnTileSwitch.setOnClickListener(v -> {
            useAmapTiles = !useAmapTiles;
            TravelDbHelper.getInstance(requireContext()).putSetting("map_tile_source", useAmapTiles ? "AMAP" : "OSM");
            applyTileSource();
            Toast.makeText(requireContext(), useAmapTiles ? "已切换高德底图" : "已切换 OSM 底图", Toast.LENGTH_SHORT).show();
        });

        view.findViewById(R.id.btnRecenterMap).setOnClickListener(v -> recenterOnMarkers());

        view.findViewById(R.id.btnSmartOrderMarkers).setOnClickListener(v -> smartOptimizeSelectedOrder());

        view.findViewById(R.id.btnQueryPublicTransit).setOnClickListener(v -> queryLiveTransitForSelected());

        view.findViewById(R.id.btnClearSelectedMarkers).setOnClickListener(v -> clearSelectedMarkersWithUndo());

        btnSelectAllMarkers.setOnClickListener(v -> {
            boolean anyUnselected = false;
            for (MapMarker m : userMarkers) {
                if (!m.isSelected) {
                    anyUnselected = true;
                    break;
                }
            }
            TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
            for (MapMarker m : userMarkers) {
                m.isSelected = anyUnselected;
                db.updateMarkerSelected(m.id, anyUnselected);
            }
            markerAdapter.setItems(userMarkers);
            updatePanelHeader();
            renderMapOverlays();
        });

        btnTogglePanelSize.setOnClickListener(v -> {
            if (sheetBehavior.getState() == BottomSheetBehavior.STATE_EXPANDED) {
                sheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
            } else {
                sheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        });

        btnPlanRoute.setOnClickListener(v -> {
            long uid = SessionManager.getCurrentUserId(requireContext());
            List<MapMarker> selected = TravelDbHelper.getInstance(requireContext()).getSelectedMarkersForUser(uid);
            if (selected.isEmpty()) {
                Toast.makeText(requireContext(), "请先勾选至少 1 个标记点", Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(new Intent(requireContext(), RoutePlannerActivity.class));
        });
    }

    private void hideMapKeyboard() {
        if (getActivity() == null || etMapSearch == null) return;
        InputMethodManager imm = (InputMethodManager) getActivity().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(etMapSearch.getWindowToken(), 0);
        etMapSearch.clearFocus();
    }

    private void searchAndFlyToPlace() {
        String query = etMapSearch.getText() == null ? "" : etMapSearch.getText().toString().trim();
        if (TextUtils.isEmpty(query)) {
            Toast.makeText(requireContext(), "请输入城市、景点或地址", Toast.LENGTH_SHORT).show();
            return;
        }
        String amapKey = TravelDbHelper.getInstance(requireContext())
                .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        Toast.makeText(requireContext(), "正在定位「" + query + "」...", Toast.LENGTH_SHORT).show();

        Executors.newSingleThreadExecutor().execute(() -> {
            AMapApiService.GeoResult geo = AMapApiService.searchPlaceCoordinate(amapKey, query, "");
            if (!geo.success) {
                geo = AMapApiService.geocodeCity(amapKey, query);
            }
            final AMapApiService.GeoResult result = geo;
            if (!isAdded() || getActivity() == null) return;
            getActivity().runOnUiThread(() -> {
                if (result.success) {
                    if (sheetBehavior != null) {
                        sheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
                    }
                    spotlightPoint = new GeoPoint(result.latitude, result.longitude);
                    spotlightLabel = query;
                    double z = 13.2;
                    mapView.getController().setZoom(z);
                    mapView.getController().animateTo(new GeoPoint(result.latitude - getSheetCenterLatOffset(z), result.longitude));
                    renderMapOverlays();
                    fetchNearbyPoisForCoordinate(result.latitude, result.longitude, true);
                    loadMapWeatherForCoordinate(result.latitude, result.longitude);
                } else {
                    Toast.makeText(requireContext(), "未找到「" + query + "」，请尝试更完整的地名", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    public void recenterOnMarkers() {
        if (sheetBehavior != null) {
            sheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
        }
        if (mapView != null) {
            mapView.post(this::fitCameraToMarkers);
        }
    }

    private void smartOptimizeSelectedOrder() {
        List<MapMarker> selected = new ArrayList<>();
        List<MapMarker> unselected = new ArrayList<>();
        for (MapMarker m : userMarkers) {
            if (m.isSelected) selected.add(m);
            else unselected.add(m);
        }
        if (selected.size() < 3) {
            Toast.makeText(requireContext(), "勾选至少 3 个点位即可智能顺路优化", Toast.LENGTH_SHORT).show();
            return;
        }
        double beforeKm = UiFeedbackUtil.computeTotalSpanKm(selected);
        List<MapMarker> previousOrder = new ArrayList<>(userMarkers);
        List<MapMarker> optimized = UiFeedbackUtil.optimizeMarkerRouteOrder(selected);
        double afterKm = UiFeedbackUtil.computeTotalSpanKm(optimized);

        List<MapMarker> merged = new ArrayList<>(optimized);
        merged.addAll(unselected);
        userMarkers = merged;
        TravelDbHelper.getInstance(requireContext()).updateMarkersOrder(merged);
        markerAdapter.setItems(userMarkers);
        updatePanelHeader();
        renderMapOverlays();

        double saved = Math.max(0, beforeKm - afterKm);
        String msg = saved >= 0.1
                ? String.format(Locale.CHINA, "已智能顺路：跨度 %.1f → %.1f km（少走 %.1f km）", beforeKm, afterKm, saved)
                : String.format(Locale.CHINA, "当前顺序已是最优顺路方案（约 %.1f km）", afterKm);
        if (saved >= 0.1) {
            showTopSnackbar(msg, "撤销", v -> {
                userMarkers = previousOrder;
                TravelDbHelper.getInstance(requireContext()).updateMarkersOrder(previousOrder);
                markerAdapter.setItems(userMarkers);
                updatePanelHeader();
                renderMapOverlays();
            });
        } else {
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
        }
    }

    private void clearSelectedMarkersWithUndo() {
        long uid = SessionManager.getCurrentUserId(requireContext());
        TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
        List<MapMarker> removed = db.deleteSelectedMarkers(uid);
        if (removed.isEmpty()) {
            Toast.makeText(requireContext(), "当前没有已勾选的地点可清除", Toast.LENGTH_SHORT).show();
            return;
        }
        reloadAllData();
        showTopSnackbar("已清除 " + removed.size() + " 个已选地点", "撤销", v -> {
            db.restoreMarkers(removed);
            reloadAllData();
        });
    }

    private void queryLiveTransitForSelected() {
        List<MapMarker> selected = new ArrayList<>();
        for (MapMarker m : userMarkers) {
            if (m.isSelected) selected.add(m);
        }
        if (selected.size() < 2) {
            Toast.makeText(requireContext(), "请至少勾选 2 个点位以测算全程多交通方案", Toast.LENGTH_SHORT).show();
            return;
        }
        String amapKey = TravelDbHelper.getInstance(requireContext())
                .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        Toast.makeText(requireContext(), "正在测算全程公交、打车、骑行/步行方案...", Toast.LENGTH_SHORT).show();

        final List<MapMarker> snap = new ArrayList<>(selected);
        Executors.newSingleThreadExecutor().execute(() -> {
            AMapApiService.RouteTransportSummary summary = AMapApiService.queryMultiModeRouteTransport(amapKey, snap);
            if (!isAdded() || getActivity() == null) return;
            getActivity().runOnUiThread(() ->
                    UiFeedbackUtil.showMultiModeTransportDialog(requireContext(), summary));
        });
    }

    private void showTopSnackbar(String msg, String actionText, View.OnClickListener action) {
        View anchor = getView();
        if (anchor == null || getContext() == null) {
            if (getContext() != null) Toast.makeText(getContext(), msg, Toast.LENGTH_SHORT).show();
            return;
        }
        Snackbar sb = Snackbar.make(anchor, msg, Snackbar.LENGTH_LONG);
        if (actionText != null && action != null) {
            sb.setAction(actionText, action);
            sb.setActionTextColor(Color.parseColor("#F3CFA0"));
        }
        float d = getResources().getDisplayMetrics().density;
        View sbView = sb.getView();
        sbView.setElevation(32f * d);
        sbView.setTranslationZ(32f * d);
        sb.show();
    }

    public void focusCoordinateAndSearchNearby(double lat, double lng) {
        focusCoordinateAndSearchNearby(lat, lng, null);
    }

    public void focusCoordinateAndSearchNearby(double lat, double lng, String label) {
        if (mapView == null) return;
        initialCameraCentered = true;
        spotlightPoint = new GeoPoint(lat, lng);
        spotlightLabel = label;
        mapView.post(() -> {
            if (sheetBehavior != null) {
                sheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
            }
            double z = 14.5;
            mapView.getController().setZoom(z);
            mapView.getController().animateTo(new GeoPoint(lat - getSheetCenterLatOffset(z), lng));
            renderMapOverlays();
            if (!TextUtils.isEmpty(label) && isAdded()) {
                Toast.makeText(requireContext(), "已定位到「" + label + "」", Toast.LENGTH_SHORT).show();
            }
            fetchNearbyPoisForCoordinate(lat, lng, false);
            loadMapWeatherForCoordinate(lat, lng);
        });
    }

    private void loadMapWeatherForCoordinate(double lat, double lng) {
        if (!isAdded() || getContext() == null) return;
        lastWeatherFetchLat = lat;
        lastWeatherFetchLng = lng;
        final int seq = weatherFetchSeq.incrementAndGet();
        String amapKey = TravelDbHelper.getInstance(requireContext())
                .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        Executors.newSingleThreadExecutor().execute(() -> {
            WeatherInfo info = AMapApiService.fetchWeatherByCoordinate(amapKey, lat, lng);
            if (!isAdded() || getActivity() == null) return;
            getActivity().runOnUiThread(() -> {
                if (seq != weatherFetchSeq.get()) return;
                if (info != null && info.success && pillMapWeather != null) {
                    mapWeather = info;
                    pillMapWeather.setVisibility(View.VISIBLE);
                    ivMapWeatherIcon.setImageResource(UiFeedbackUtil.getWeatherIconRes(info.weather));
                    tvMapWeatherText.setText(info.getCompactPillText());
                }
            });
        });
    }

    public void setExternalCityAndCategory(String city, String category) {
        if (chipGroupMapFilter != null) {
            if (PoiItem.CAT_ATTRACTION.equals(category)) chipGroupMapFilter.check(R.id.chipMapAttraction);
            else if (PoiItem.CAT_FOOD.equals(category)) chipGroupMapFilter.check(R.id.chipMapFood);
            else if (PoiItem.CAT_HOTEL.equals(category)) chipGroupMapFilter.check(R.id.chipMapHotel);
            else chipGroupMapFilter.check(R.id.chipMapAll);
        }
        if (city != null && !"全国".equals(city) && !city.trim().isEmpty()) {
            String amapKey = TravelDbHelper.getInstance(requireContext())
                    .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
            Executors.newSingleThreadExecutor().execute(() -> {
                AMapApiService.GeoResult geo = AMapApiService.searchPlaceCoordinate(amapKey, city, "");
                if (!geo.success) {
                    geo = AMapApiService.geocodeCity(amapKey, city);
                }
                final AMapApiService.GeoResult res = geo;
                if (res.success && isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        initialCameraCentered = true;
                        if (sheetBehavior != null) {
                            sheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
                        }
                        spotlightPoint = new GeoPoint(res.latitude, res.longitude);
                        spotlightLabel = city;
                        double z = 12.2;
                        mapView.getController().setZoom(z);
                        mapView.getController().animateTo(new GeoPoint(res.latitude - getSheetCenterLatOffset(z), res.longitude));
                        renderMapOverlays();
                        fetchNearbyPoisForCoordinate(res.latitude, res.longitude, true);
                        loadMapWeatherForCoordinate(res.latitude, res.longitude);
                    });
                }
            });
        } else {
            fitCameraToMarkers();
        }
    }

    private void fetchNearbyPoisForCoordinate(double lat, double lng, boolean showToast) {
        double zoom = mapView != null ? mapView.getZoomLevelDouble() : 12.0;
        fetchNearbyPoisForCoordinate(lat, lng, showToast, getAdaptiveRadiusForZoom(zoom));
    }

    private void fetchNearbyPoisForCoordinate(double lat, double lng, boolean showToast, int radiusMeters) {
        if (!isAdded() || getContext() == null) return;
        lastAutoFetchLat = lat;
        lastAutoFetchLng = lng;
        lastAutoFetchZoom = mapView != null ? mapView.getZoomLevelDouble() : 12.0;
        lastAutoFetchCategory = currentPoiCategory;

        final int seq = nearbyFetchSeq.incrementAndGet();
        String amapKey = TravelDbHelper.getInstance(requireContext())
                .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        if (tvSearchAreaLabel != null) tvSearchAreaLabel.setText("加载中");
        final String catSnap = currentPoiCategory;

        Executors.newSingleThreadExecutor().execute(() -> {
            List<PoiItem> nearby = AMapApiService.searchNearbyPois(amapKey, lat, lng, catSnap, radiusMeters);
            if (!isAdded() || getActivity() == null) return;
            getActivity().runOnUiThread(() -> {
                if (seq != nearbyFetchSeq.get()) return;
                if (tvSearchAreaLabel != null) tvSearchAreaLabel.setText("搜此区");
                if (!nearby.isEmpty()) {
                    dynamicNearbyPois = nearby;
                    boolean infoOpen = mapView != null && !InfoWindow.getOpenedInfoWindowsOn(mapView).isEmpty();
                    if (!infoOpen || showToast) {
                        renderMapOverlays();
                    }
                    if (showToast) {
                        Toast.makeText(requireContext(), "已加载当前区域周边 " + nearby.size() + " 个地点", Toast.LENGTH_SHORT).show();
                    } else {
                        String catText = "全部".equals(catSnap) ? "地点" : catSnap;
                        showAutoRefreshPill("已更新周边 " + nearby.size() + " 个" + catText);
                    }
                } else {
                    if (!dynamicNearbyPois.isEmpty()) {
                        PoiItem sample = dynamicNearbyPois.get(0);
                        if (LocalRouteGenerator.haversineKm(sample.latitude, sample.longitude, lat, lng) > 25.0) {
                            dynamicNearbyPois = new ArrayList<>();
                            renderMapOverlays();
                        }
                    }
                    if (showToast) {
                        Toast.makeText(requireContext(), "当前视野周边暂无新地点，可放大或移动地图重试", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });
    }

    private double getSheetCenterLatOffset(double zoom) {
        if (sheetBehavior == null) return 0;
        int state = sheetBehavior.getState();
        // Screen spans ~900 / 2^zoom degrees vertically at mid-latitudes; shift center south so pins sit in the open upper viewport
        double fullScreenDegLat = 900.0 / Math.pow(2.0, zoom);
        if (state == BottomSheetBehavior.STATE_HALF_EXPANDED) {
            return fullScreenDegLat * 0.22;
        } else if (state == BottomSheetBehavior.STATE_COLLAPSED) {
            return fullScreenDegLat * 0.08;
        }
        return 0;
    }

    private void fitCameraToMarkers() {
        if (mapView == null) return;
        if (userMarkers.isEmpty()) {
            mapView.getController().setZoom(5.0);
            mapView.getController().setCenter(CHINA_DEFAULT);
            loadMapWeatherForCoordinate(39.9042, 116.4074);
            return;
        }
        if (userMarkers.size() == 1) {
            MapMarker m = userMarkers.get(0);
            double z = 13.5;
            mapView.getController().setZoom(z);
            mapView.getController().setCenter(new GeoPoint(m.latitude - getSheetCenterLatOffset(z), m.longitude));
            loadMapWeatherForCoordinate(m.latitude, m.longitude);
            return;
        }
        double minLat = 90, maxLat = -90, minLng = 180, maxLng = -180;
        for (MapMarker m : userMarkers) {
            minLat = Math.min(minLat, m.latitude);
            maxLat = Math.max(maxLat, m.latitude);
            minLng = Math.min(minLng, m.longitude);
            maxLng = Math.max(maxLng, m.longitude);
        }
        double centerLat = (minLat + maxLat) / 2.0;
        double centerLng = (minLng + maxLng) / 2.0;
        double spanLat = maxLat - minLat;
        double spanLng = maxLng - minLng;
        double span = Math.max(spanLat * 1.45, spanLng);

        double zoom;
        if (span < 0.02) zoom = 13.8;
        else if (span < 0.06) zoom = 12.6;
        else if (span < 0.14) zoom = 11.6;
        else if (span < 0.25) zoom = 10.9;
        else if (span < 0.6) zoom = 9.8;
        else if (span < 2.0) zoom = 8.0;
        else if (span < 6.0) zoom = 6.2;
        else if (span < 15.0) zoom = 5.0;
        else zoom = 4.3;

        mapView.getController().setZoom(zoom);
        mapView.getController().setCenter(new GeoPoint(centerLat - getSheetCenterLatOffset(zoom), centerLng));
        loadMapWeatherForCoordinate(centerLat, centerLng);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
        reloadAllData();
    }

    private void showAutoRefreshPill(String text) {
        if (tvMapAutoRefreshPill == null || !isAdded()) return;
        mapMoveHandler.removeCallbacks(hideAutoPillRunnable);
        tvMapAutoRefreshPill.animate().cancel();
        tvMapAutoRefreshPill.setAlpha(1f);
        tvMapAutoRefreshPill.setText(text);
        tvMapAutoRefreshPill.setVisibility(View.VISIBLE);
        mapMoveHandler.postDelayed(hideAutoPillRunnable, 1900);
    }

    @Override
    public void onPause() {
        super.onPause();
        mapMoveHandler.removeCallbacks(autoRefreshRunnable);
        mapMoveHandler.removeCallbacks(hideAutoPillRunnable);
        if (mapView != null) mapView.onPause();
    }

    @Override
    public void onDestroyView() {
        mapMoveHandler.removeCallbacks(autoRefreshRunnable);
        mapMoveHandler.removeCallbacks(hideAutoPillRunnable);
        super.onDestroyView();
    }

    public void reloadAllData() {
        if (!isAdded() || getContext() == null) return;
        TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
        long uid = SessionManager.getCurrentUserId(requireContext());
        userMarkers = db.getMarkersForUser(uid);
        catalogPois = mineOnly ? new ArrayList<>() : db.getPois("全国", currentPoiCategory, "");

        markerAdapter.setItems(userMarkers);
        tvEmptyMarkers.setVisibility(userMarkers.isEmpty() ? View.VISIBLE : View.GONE);
        updatePanelHeader();
        renderMapOverlays();

        if (!initialCameraCentered) {
            initialCameraCentered = true;
            fitCameraToMarkers();
        }
    }

    private void updatePanelHeader() {
        List<MapMarker> selected = new ArrayList<>();
        for (MapMarker m : userMarkers) {
            if (m.isSelected) selected.add(m);
        }
        tvPanelTitle.setText("行程点位");
        if (tvMarkerCountPill != null) {
            tvMarkerCountPill.setText(String.format(Locale.CHINA, "%d/%d 已选", selected.size(), userMarkers.size()));
        }
        btnPlanRoute.setText(selected.isEmpty() ? "AI 规划" : ("AI 规划 (" + selected.size() + ")"));
        btnSelectAllMarkers.setText(selected.size() == userMarkers.size() && !userMarkers.isEmpty() ? "取消全选" : "全选");

        if (selected.size() >= 2) {
            double totalKm = 0;
            for (int i = 1; i < selected.size(); i++) {
                MapMarker prev = selected.get(i - 1);
                MapMarker cur = selected.get(i);
                totalKm += LocalRouteGenerator.haversineKm(prev.latitude, prev.longitude, cur.latitude, cur.longitude);
            }
            if (tvMarkerSpanChip != null) {
                tvMarkerSpanChip.setVisibility(View.VISIBLE);
                tvMarkerSpanChip.setText(String.format(Locale.CHINA, "约 %.1f km", totalKm));
            }
        } else if (tvMarkerSpanChip != null) {
            tvMarkerSpanChip.setVisibility(View.GONE);
        }
        tvMarkerSpanInfo.setText("点序号勾选 · 长按地图打点 · 右侧拖拽调序");

        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).refreshMapMarkerBadge();
        }
    }

    private void renderMapOverlays() {
        if (mapView == null || getContext() == null) return;
        InfoWindow.closeAllInfoWindowsOn(mapView);
        mapView.getOverlays().clear();

        MapEventsOverlay eventsOverlay = new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                InfoWindow.closeAllInfoWindowsOn(mapView);
                if (sheetBehavior != null && sheetBehavior.getState() == BottomSheetBehavior.STATE_EXPANDED) {
                    sheetBehavior.setState(BottomSheetBehavior.STATE_HALF_EXPANDED);
                }
                return false;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return false;
            }
        });
        mapView.getOverlays().add(eventsOverlay);

        // Stylized dual-layer terracotta cartographic route path connecting selected markers
        List<GeoPoint> routePoints = new ArrayList<>();
        for (MapMarker m : userMarkers) {
            if (m.isSelected) routePoints.add(new GeoPoint(m.latitude, m.longitude));
        }
        if (routePoints.size() >= 2) {
            Polyline haloLine = new Polyline(mapView);
            haloLine.setPoints(routePoints);
            haloLine.getOutlinePaint().setColor(Color.parseColor("#44C85A32"));
            haloLine.getOutlinePaint().setStrokeWidth(16f);
            haloLine.getOutlinePaint().setStrokeCap(Paint.Cap.ROUND);
            haloLine.getOutlinePaint().setStrokeJoin(Paint.Join.ROUND);
            mapView.getOverlays().add(haloLine);

            Polyline coreLine = new Polyline(mapView);
            coreLine.setPoints(routePoints);
            coreLine.getOutlinePaint().setColor(Color.parseColor("#C85A32"));
            coreLine.getOutlinePaint().setStrokeWidth(6.5f);
            coreLine.getOutlinePaint().setStrokeCap(Paint.Cap.ROUND);
            coreLine.getOutlinePaint().setStrokeJoin(Paint.Join.ROUND);
            mapView.getOverlays().add(coreLine);
        }

        // Render categorized POIs with lightweight screen-space decluttering so named bubbles never pile up into an unreadable blob
        if (!mineOnly) {
            List<PoiItem> combined = new ArrayList<>(dynamicNearbyPois);
            for (PoiItem local : catalogPois) {
                boolean dup = false;
                for (PoiItem d : combined) {
                    if (d.name.equals(local.name)) {
                        dup = true;
                        break;
                    }
                }
                if (!dup) combined.add(local);
            }
            boolean categoryHighlighted = !"全部".equals(currentPoiCategory);
            Projection proj = mapView.getWidth() > 0 && mapView.getHeight() > 0 ? mapView.getProjection() : null;
            int mapW = mapView.getWidth();
            int mapH = mapView.getHeight();
            float density = getResources().getDisplayMetrics().density;
            int minDxPx = (int) (74 * density);
            int minDyPx = (int) (26 * density);
            List<Point> occupiedScreenPts = new ArrayList<>();
            if (proj != null) {
                for (MapMarker m : userMarkers) {
                    Point mp = new Point();
                    proj.toPixels(new GeoPoint(m.latitude, m.longitude), mp);
                    occupiedScreenPts.add(mp);
                }
                if (spotlightPoint != null) {
                    Point sp = new Point();
                    proj.toPixels(spotlightPoint, sp);
                    occupiedScreenPts.add(sp);
                }
            }

            int renderedOnScreen = 0;
            for (PoiItem poi : combined) {
                if (categoryHighlighted && !currentPoiCategory.equals(poi.category)) continue;
                GeoPoint gp = new GeoPoint(poi.latitude, poi.longitude);
                boolean inViewport = true;
                if (proj != null) {
                    Point p = new Point();
                    proj.toPixels(gp, p);
                    inViewport = (p.x >= -60 && p.x <= mapW + 60 && p.y >= 0 && p.y <= mapH);
                    if (!inViewport) continue;
                    boolean collides = false;
                    for (Point occ : occupiedScreenPts) {
                        if (Math.abs(p.x - occ.x) < minDxPx && Math.abs(p.y - occ.y) < minDyPx) {
                            collides = true;
                            break;
                        }
                    }
                    if (collides) continue;
                    occupiedScreenPts.add(p);
                }
                if (renderedOnScreen >= 12) break;
                renderedOnScreen++;

                Marker pin = new Marker(mapView);
                pin.setPosition(gp);
                pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                pin.setIcon(MapPinFactory.createNamedPoiPin(requireContext(), poi.category, poi.name, categoryHighlighted));
                pin.setTitle(poi.name);
                pin.setInfoWindow(new PoiMapInfoWindow(requireContext(), mapView, poi, new PoiMapInfoWindow.OnPoiInfoAction() {
                    @Override
                    public void onOpenDetail(PoiItem item) {
                        TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
                        long poiId = item.id > 0 ? item.id : db.insertPoiIfNotExists(item);
                        Intent intent = new Intent(requireContext(), PoiDetailActivity.class);
                        intent.putExtra(PoiDetailActivity.EXTRA_POI_ID, poiId);
                        startActivity(intent);
                    }

                    @Override
                    public void onAddToMarkers(PoiItem item) {
                        addPoiToMarkers(item);
                    }

                    @Override
                    public void onToggleFavorite(PoiItem item) {
                        togglePoiFavoriteFromMap(item);
                    }
                }));
                mapView.getOverlays().add(pin);
            }
        }

        // Spotlight pin when jumping directly from a travel note or POI detail
        if (spotlightPoint != null && !TextUtils.isEmpty(spotlightLabel)) {
            boolean alreadyMarked = false;
            for (MapMarker m : userMarkers) {
                if (m.name.equals(spotlightLabel)) {
                    alreadyMarked = true;
                    break;
                }
            }
            if (!alreadyMarked) {
                Marker spotPin = new Marker(mapView);
                spotPin.setPosition(spotlightPoint);
                spotPin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                spotPin.setIcon(MapPinFactory.createLabeledUserPin(requireContext(), 0, spotlightLabel, true));
                spotPin.setTitle(spotlightLabel + "（攻略直达定位）");
                spotPin.setSnippet("长按此处可将其保存为我的行程标记点");
                mapView.getOverlays().add(spotPin);
            }
        }

        // User's flagship labeled cartographic markers on top
        for (int i = 0; i < userMarkers.size(); i++) {
            MapMarker m = userMarkers.get(i);
            Marker pin = new Marker(mapView);
            pin.setPosition(new GeoPoint(m.latitude, m.longitude));
            pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            pin.setIcon(MapPinFactory.createLabeledUserPin(requireContext(), i + 1, m.name, m.isSelected));
            pin.setTitle((i + 1) + ". " + m.name + " [" + m.source + "]");
            pin.setSnippet((m.remark == null || m.remark.isEmpty()) ? m.category : m.category + " · " + m.remark);
            mapView.getOverlays().add(pin);
        }

        mapView.invalidate();
    }

    private void togglePoiFavoriteFromMap(PoiItem poi) {
        if (!isAdded() || getContext() == null) return;
        long uid = SessionManager.getCurrentUserId(requireContext());
        TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
        if (db.isFavorited(uid, poi.name)) {
            FavoritePlace removed = db.removeFavoriteByName(uid, poi.name);
            showTopSnackbar("已取消收藏「" + poi.name + "」", "撤销", v -> {
                if (removed != null) db.addFavorite(removed);
            });
        } else {
            long poiId = poi.id > 0 ? poi.id : db.insertPoiIfNotExists(poi);
            poi.id = poiId;
            db.addFavorite(FavoritePlace.fromPoi(uid, poi));
            showTopSnackbar("已收藏「" + poi.name + "」到我的收藏", null, null);
        }
    }

    private void addPoiToMarkers(PoiItem poi) {
        long uid = SessionManager.getCurrentUserId(requireContext());
        TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
        if (db.hasMarkerWithName(uid, poi.name)) {
            Toast.makeText(requireContext(), "「" + poi.name + "」已在标记点中", Toast.LENGTH_SHORT).show();
            return;
        }
        long poiId = poi.id > 0 ? poi.id : db.insertPoiIfNotExists(poi);
        MapMarker marker = new MapMarker(
                uid, poi.name, poi.category, poi.latitude, poi.longitude,
                poi.price + " · " + poi.playDuration,
                MapMarker.SOURCE_POI, poiId, true, 0
        );
        db.addMarker(marker);
        reloadAllData();
        Toast.makeText(requireContext(), "已将「" + poi.name + "」加入标记", Toast.LENGTH_SHORT).show();
    }

    private void showAddManualMarkerDialog(GeoPoint p) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        TextView tvCoord = new TextView(requireContext());
        tvCoord.setText(String.format(Locale.CHINA, "坐标：%.5f, %.5f（正在解析地址...）",
                p.getLatitude(), p.getLongitude()));
        tvCoord.setTextSize(12f);
        tvCoord.setTextColor(getResources().getColor(R.color.text_hint));

        EditText etName = new EditText(requireContext());
        etName.setHint("标记名称（必填）");
        etName.setSingleLine(true);

        Spinner spCategory = new Spinner(requireContext());
        spCategory.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, MARKER_CATEGORIES));
        spCategory.setSelection(3);

        EditText etRemark = new EditText(requireContext());
        etRemark.setHint("备注（选填）");

        layout.addView(tvCoord);
        layout.addView(etName);
        layout.addView(spCategory);
        layout.addView(etRemark);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("添加地图标记")
                .setView(layout)
                .setPositiveButton("添加", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (TextUtils.isEmpty(name)) {
                        Toast.makeText(requireContext(), "请输入标记名称", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String cat = MARKER_CATEGORIES[spCategory.getSelectedItemPosition()];
                    String remark = etRemark.getText().toString().trim();
                    long uid = SessionManager.getCurrentUserId(requireContext());
                    MapMarker marker = new MapMarker(
                            uid, name, cat, p.getLatitude(), p.getLongitude(),
                            remark, MapMarker.SOURCE_MANUAL, -1, true, 0
                    );
                    TravelDbHelper.getInstance(requireContext()).addMarker(marker);
                    reloadAllData();
                    Toast.makeText(requireContext(), "已保存标记「" + name + "」", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .create();
        dialog.show();

        String amapKey = TravelDbHelper.getInstance(requireContext())
                .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        Executors.newSingleThreadExecutor().execute(() -> {
            AMapApiService.GeoResult geo = AMapApiService.reverseGeocode(amapKey, p.getLatitude(), p.getLongitude());
            if (isAdded() && getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    if (geo.success) {
                        tvCoord.setText("地址：" + geo.address);
                        if (TextUtils.isEmpty(etName.getText())) {
                            etName.setText(geo.name);
                            etName.setSelection(etName.getText().length());
                        }
                    } else {
                        tvCoord.setText(String.format(Locale.CHINA, "坐标：%.5f, %.5f",
                                p.getLatitude(), p.getLongitude()));
                    }
                });
            }
        });
    }

    private void showEditMarkerDialog(MapMarker marker) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etName = new EditText(requireContext());
        etName.setHint("标记名称");
        etName.setText(marker.name);
        etName.setSingleLine(true);

        Spinner spCategory = new Spinner(requireContext());
        spCategory.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, MARKER_CATEGORIES));
        for (int i = 0; i < MARKER_CATEGORIES.length; i++) {
            if (MARKER_CATEGORIES[i].equals(marker.category)) {
                spCategory.setSelection(i);
                break;
            }
        }

        EditText etRemark = new EditText(requireContext());
        etRemark.setHint("备注");
        etRemark.setText(marker.remark);

        layout.addView(etName);
        layout.addView(spCategory);
        layout.addView(etRemark);

        new AlertDialog.Builder(requireContext())
                .setTitle("编辑标记点")
                .setView(layout)
                .setPositiveButton("保存", (d, w) -> {
                    String newName = etName.getText().toString().trim();
                    if (TextUtils.isEmpty(newName)) {
                        Toast.makeText(requireContext(), "名称不能为空", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String newCat = MARKER_CATEGORIES[spCategory.getSelectedItemPosition()];
                    String newRemark = etRemark.getText().toString().trim();
                    TravelDbHelper.getInstance(requireContext())
                            .updateMarkerInfo(marker.id, newName, newCat, newRemark);
                    reloadAllData();
                    Toast.makeText(requireContext(), "已更新", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
