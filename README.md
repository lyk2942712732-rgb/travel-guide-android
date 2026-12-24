# 行迹（TravelGuideApp）— 全国旅游攻略与 AI 行程规划原生 Android 应用

基于原生 Android（Java 8 + AndroidX + SQLite + OSMDroid 地图 SDK + 高德 Web 服务 API + OpenAI / Anthropic 双协议大模型）打造的全国通用旅游攻略助手，打通 **「目的地发现 → 攻略摘录 → 地图打点编排 → 多模式交通实测 → AI 智能规划 → 随行打卡」** 全链路闭环。

## 一、核心功能一览

| 模块 | 核心能力与技术亮点 |
|---|---|
| **1. 安全认证与个人中心** | SQLite 本地注册登录（`SecureRandom` 16 字节随机盐 + `SHA-256` 哈希加密），内置演示账号 `demo / 123456`；2×3 方格工作台；独立 `user_favorites` 双轨收藏体系（与地图行程点解耦，支持双向一键流转）；本地头像异步缓存持久化。 |
| **2. 全国目的地发现与实时天气** | 支持 **全国 + 16 热门城市 + 全国 34 省市**动态下钻（高德 `/v3/config/district`）；搜纯城市名自动识别行政区划展示真实热门景点/美食/酒店；高德核心景区实时路网热度「热门城市」轮播直达地图；全域实况天气与未来 4 日预报随搜索/选城实时联动。 |
| **3. 图文攻略笔记与地名抽取** | 个人图文笔记新建/编辑（支持多选本地图拷贝至私有目录、草稿防丢拦截、一键从地图标记与我的收藏填入地点）；内置 12 篇全国实景图文攻略；`PlaceExtractor` 三阶段中文地名自动抽取 + 高德地理编码补全坐标，支持单点跳图预览与批量导入。 |
| **4. 交互式地图与点位编排** | OSMDroid + 高德中文瓦片/OSM 双底图切换；地图平移/缩放 **550ms 防抖自动刷新**周边实名 POI 气泡与区级天气；离屏 Canvas 绘制实名气泡 + 屏幕像素级防重叠抽稀；长按逆地理自动填址；三渠道标记合流、拖拽调序、**TSP 2-opt 一键顺路**与高海拔 `Undo Snackbar` 撤销防误删。 |
| **5. 多模式交通与双协议 AI 规划** | 并发调用高德公交地铁/驾车/骑行/步行 4 类真实路网测算 2–3 套全程方案；支持 **OpenAI / Anthropic 双协议**切换与多探针动态拉取模型列表；实时天气与分段交通注入 Prompt + `reconcileStopsWithMarkers` 防漏强校验 + 加载中随时中断改偏好 + 离线无缝降级 `LocalRouteGenerator`；已存行程支持随行打卡与一键导回地图。 |
| **6. SQLite 七表持久化** | 单例 `TravelDbHelper`（`DB_VERSION = 3`）管理 `users`、`pois`、`travel_notes`、`map_markers`、`user_favorites`、`saved_routes`、`app_settings` 七张关系表，退出重进零丢失。 |

## 二、开发与构建环境

- **Android SDK**：`compileSdk 29` / `targetSdk 29` / `minSdk 21`（兼容 Android 5.0+）
- **JDK**：Java 17（`sourceCompatibility / targetCompatibility = VERSION_1_8`）
- **Gradle**：`7.6.4` + Android Gradle Plugin `7.4.2`

### 密钥配置与命令行构建

出于安全考虑，仓库不包含明文 API Key。你可以通过以下任一方式配置：
1. **应用内配置（推荐）**：安装后进入 **我的 → AI 与地图接口**，直接填写高德 Web 服务 Key 与大模型端点 / 协议 / Key，支持一键拉取在线模型列表与连通性测试（未填 AI Key 时自动启用本地规则降级引擎）。
2. **构建期预置（可选）**：在本地 `local.properties`（已加入 `.gitignore`）中追加：
   ```properties
   AMAP_WEB_KEY=你的高德Web服务Key
   AI_API_KEY=你的大模型APIKey
   ```

构建 Debug APK：
```bash
./gradlew assembleDebug
```
Windows PowerShell：
```powershell
.\gradlew.bat assembleDebug
```

## 三、项目目录结构

```text
app/src/main/java/com/travelguide/app/
├── data/        # TravelDbHelper (SQLite v3 七表)、SessionManager、SeedDataProvider
├── model/       # User、PoiItem、TravelNote、MapMarker、FavoritePlace、RoutePlan、WeatherInfo 等
├── service/     # AMapApiService (高德10+接口与QPS退避)、LlmRouteService (双协议)、LocalRouteGenerator
├── ui/
│   ├── auth/    # LoginActivity、RegisterActivity
│   ├── explore/ # ExploreFragment、HotCityAdapter、PoiAdapter
│   ├── poi/     # PoiDetailActivity
│   ├── notes/   # NotesFragment、NoteDetailActivity、NoteEditorActivity
│   ├── map/     # MapFragment、MarkerPanelAdapter、PoiMapInfoWindow
│   ├── route/   # RoutePlannerActivity、RouteTimelineRenderer、SavedRoutesActivity、RouteDetailActivity
│   ├── profile/ # ProfileFragment、FavoritesActivity、AiConfigActivity
│   └── main/    # MainActivity
└── util/        # PlaceExtractor、MapPinFactory、PasswordUtil、ImageStorageUtil、UiFeedbackUtil
```
