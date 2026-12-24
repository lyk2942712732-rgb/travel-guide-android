package com.travelguide.app.data;

import com.travelguide.app.model.PoiItem;
import com.travelguide.app.model.TravelNote;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Nationwide starter POI cache & sample community notes across China (verified Gaode GCJ-02 coordinates & real photos).
 * Beyond these starter records, Explore and Map dynamically query live Gaode APIs for ANY coordinate or city in China.
 */
public class SeedDataProvider {

    public static List<PoiItem> getInitialPois() {
        List<PoiItem> list = new ArrayList<>();

        // 北京
        list.add(new PoiItem(0, "北京", "故宫博物院", PoiItem.CAT_ATTRACTION,
                "明清两代皇家宫殿建筑群，中轴线宏伟庄严，珍宝馆与钟表馆必看。",
                "故宫博物院位于北京中轴线中心，是世界上现存规模最大、保存最完整的木质结构古建筑群。建议由午门入园，沿太和殿、乾清宫、御花园游览，并预留时间参观珍宝馆与景山公园俯瞰全景。",
                "北京 · 东城区景山前街4号", "旺季 ¥60 / 淡季 ¥40",
                "08:30 - 17:00（周一闭馆）", "需提前7天实名预约，旺季60元、淡季40元",
                "约 3.5 - 4.5 小时", 39.917839, 116.397029,
                "https://store.is.autonavi.com/showpic/2f968490d105bb2741e17f90b85c6b79", 4.9));

        list.add(new PoiItem(0, "北京", "颐和园", PoiItem.CAT_ATTRACTION,
                "皇家园林典范，昆明湖泛舟与佛香阁长廊一步一景。",
                "颐和园以昆明湖、万寿山为基址，汲取江南园林设计手法建成的大型山水园林。十七孔桥、长廊彩画、苏州街与谐趣园均极具观赏价值，下午光线柔和尤为出片。",
                "北京 · 海淀区新建宫门路19号", "门票 ¥30 / 联票 ¥60",
                "06:00 - 20:00", "大门票30元，联票含佛香阁、德和园60元",
                "约 3 - 4 小时", 39.999617, 116.275179,
                "https://store.is.autonavi.com/showpic/a4b326f43a84d36b581d7f6e856fe858", 4.8));

        list.add(new PoiItem(0, "北京", "四季民福烤鸭店(故宫店)", PoiItem.CAT_FOOD,
                "酥香果木烤鸭配京味小炒，景观位可远眺东华门与护城河。",
                "北京人气颇高的京菜烤鸭馆，故宫店毗邻东华门。酥香嫩烤鸭鸭皮酥脆入口即化，搭配巧拌豆苗、贝勒烤肉与炸酱面，逛完故宫步行即可到达。",
                "北京 · 东城区南池子大街11号故宫东门旁", "人均 ¥180",
                "10:30 - 21:30", "高峰期排队较久，建议提前线上取号",
                "约 1.5 小时", 39.914525, 116.402873,
                "https://store.is.autonavi.com/showpic/4b7d9bedcbdb8eff378f08fef54cfed2", 4.7));

        list.add(new PoiItem(0, "北京", "北京王府井希尔顿酒店", PoiItem.CAT_HOTEL,
                "王府井核心商圈，步行可达故宫东门与地铁金鱼胡同站。",
                "地理位置优越，出行游览故宫、天安门、景山与王府井步行街都十分便利，客房宽敞安静，适合家庭出游或首次来京旅客。",
                "北京 · 东城区王府井东街8号", "¥1180起/晚",
                "入住 15:00 后 / 退房 12:00 前", "近金鱼胡同地铁站，交通便捷",
                "建议入住 2 - 3 晚", 39.914845, 116.413312,
                "https://store.is.autonavi.com/showpic/3105882b1feb795cf25ecc20f54b0007", 4.6));

        // 上海
        list.add(new PoiItem(0, "上海", "外滩", PoiItem.CAT_ATTRACTION,
                "万国建筑博览群与陆家嘴摩天楼隔江相望，夜景极具都市张力。",
                "外滩全长1.5公里，西侧矗立着数十栋风格迥异的百年历史建筑，东侧隔黄浦江与东方明珠、上海中心大厦对望。傍晚亮灯时分沿江步道漫步体验极佳。",
                "上海 · 黄浦区中山东一路/中山东二路", "免费开放",
                "全天开放（夜景亮灯约 19:00 - 22:00）", "免费游览，轮渡东金线2元体验过江",
                "约 1.5 - 2 小时", 31.233516, 121.492127,
                "https://store.is.autonavi.com/showpic/b9c402b7d34ea98654cc915e567761dd", 4.9));

        list.add(new PoiItem(0, "上海", "上海豫园", PoiItem.CAT_ATTRACTION,
                "始建于明代的江南古典园林，九曲桥与古戏台藏于老城厢。",
                "豫园以清幽秀丽、玲珑剔透著称，园内大假山、玉玲珑、古戏台保存完好。出园即是城隍庙老街与九曲桥，可一站式品尝本帮点心。",
                "上海 · 黄浦区福佑路168号", "门票 ¥40",
                "09:00 - 16:30（周一闭馆）", "成人票40元（淡季30元）",
                "约 1.5 - 2 小时", 31.227714, 121.492497,
                "https://store.is.autonavi.com/showpic/faeb0264854cd82fbb315cb2ccacea0f", 4.8));

        list.add(new PoiItem(0, "上海", "南翔馒头店(城隍庙店)", PoiItem.CAT_FOOD,
                "百年非遗小笼包老字号，鲜肉与蟹粉小笼汤汁饱满。",
                "位于豫园九曲桥畔的中华老字号，主打皮薄馅丰、卤汁鲜美的传统南翔小笼与蟹粉灌汤包，配一碗蛋丝汤十分地道。",
                "上海 · 黄浦区豫园路87号", "人均 ¥85",
                "07:30 - 20:30", "一楼外带窗口与楼上堂食分区",
                "约 45 - 60 分钟", 31.226577, 121.491510,
                "https://store.is.autonavi.com/showpic/eac31f892136406e5c062cd07a13e3d6", 4.6));

        list.add(new PoiItem(0, "上海", "和平饭店", PoiItem.CAT_HOTEL,
                "南京东路外滩地标建筑，装饰艺术风格大堂与老年爵士酒吧。",
                "坐落于外滩与南京东路交汇处的传奇历史酒店，步出大门即是江景步道与地铁枢纽，兼具历史厚重感与现代入住体验。",
                "上海 · 黄浦区南京东路20号", "¥2400起/晚",
                "入住 15:00 后 / 退房 12:00 前", "历史地标酒店，建议提前预订",
                "建议入住 1 - 2 晚", 31.239098, 121.489233,
                "https://store.is.autonavi.com/showpic/5dea41ff8b1a88fc168d922c11e217dd", 4.8));

        // 成都
        list.add(new PoiItem(0, "成都", "成都大熊猫繁育研究基地", PoiItem.CAT_ATTRACTION,
                "近距离观察大熊猫吃竹玩耍，上午开园时段最为活跃。",
                "全球知名的大熊猫迁地保护与科研繁育基地，竹林幽静、栈道宽敞。建议早上7:30入园，优先前往月亮产房与无限山丘区域观看大熊猫进食活动。",
                "成都 · 成华区熊猫大道1375号", "门票 ¥55",
                "07:30 - 17:00（分上下午场）", "成人票55元，观光车30元",
                "约 3 - 4 小时", 30.740573, 104.138176,
                "https://aos-comment.amap.com/B001C7WE5S/comment/content_media_external_file_40545_1767501720604_43994986.jpg", 4.8));

        list.add(new PoiItem(0, "成都", "宽窄巷子景区", PoiItem.CAT_ATTRACTION,
                "清代青砖四合院老街区，体验盖碗茶、采耳与川剧变脸。",
                "由宽巷子、窄巷子与井巷子平行组成，保留了老成都少城院落肌理。适合午后喝茶慢逛，顺路步行可达人民公园与奎星楼美食街。",
                "成都 · 青羊区金河路口宽窄巷子", "免费开放",
                "全天开放", "街区免费，饮茶餐饮按需消费",
                "约 1.5 - 2 小时", 30.663869, 104.053307,
                "https://store.is.autonavi.com/showpic/11217be74110c88d0000009527798033?type=pic", 4.7));

        list.add(new PoiItem(0, "成都", "陈麻婆豆腐(总店)", PoiItem.CAT_FOOD,
                "创于清同治年间的川菜老字号，麻辣鲜香嫩烫极具代表性。",
                "成都最具代表性的传统川菜馆之一，招牌麻婆豆腐红亮油润、豆瓣醇香，搭配回锅肉、夫妻肺片与钟水饺，性价比很高。",
                "成都 · 青羊区东华门街51号", "人均 ¥65",
                "11:00 - 21:00", "近骡马市地铁站，饭点建议错峰",
                "约 1 小时", 30.664435, 104.069202,
                "https://store.is.autonavi.com/query_pic?id=st03483815-781c-459c-ae0a-195a66e638d6&user=search&operate=original", 4.6));

        // 西安
        list.add(new PoiItem(0, "西安", "秦始皇帝陵博物院", PoiItem.CAT_ATTRACTION,
                "世界第八大奇迹兵马俑坑，千人千面尽显大秦气象。",
                "包含一、二、三号兵马俑坑及铜车马陈列馆，建议请官方讲解员或租借语音导览深入了解考古发掘细节，参观完可乘接驳车前往丽山园。",
                "西安 · 临潼区秦陵北路", "门票 ¥120",
                "08:30 - 17:00", "实名预约120元（含丽山园往返摆渡车）",
                "约 3.5 - 4.5 小时", 34.386299, 109.282057,
                "https://aos-cdn-image.amap.com/sns/ugccomment/12131216-8157-4a60-bfd2-b1e57dd8cb1e.jpg", 4.8));

        list.add(new PoiItem(0, "西安", "大唐不夜城", PoiItem.CAT_ATTRACTION,
                "大雁塔南广场绵延盛唐灯火街区，夜间实景演艺氛围浓厚。",
                "以大雁塔为依托打造的盛唐文化步行街，入夜后雕梁画栋流光溢彩，沿街分布着多场免费古风互动演出与文创市集，毗邻大雁塔与陕西历史博物馆。",
                "西安 · 雁塔区雁塔南路428号", "免费开放",
                "全天开放（灯光与演出多在 19:00 - 22:30）", "街区免费开放，无需门票",
                "约 2 - 3 小时", 34.213866, 108.964046,
                "https://store.is.autonavi.com/showpic/f90b753858943d71771aec94e12fa93c", 4.8));

        list.add(new PoiItem(0, "西安", "同盛祥(钟楼店)", PoiItem.CAT_FOOD,
                "百年牛羊肉泡馍老字号，手掰馍块配糖蒜油泼辣子香气四溢。",
                "紧邻西安钟楼与回民街入口，主打传统牛羊肉泡馍、小炒泡馍与烤肉串，可体验手掰馍乐趣，汤鲜肉烂。",
                "西安 · 莲湖区西大街5号", "人均 ¥55",
                "10:30 - 21:00", "近钟楼地铁站C口",
                "约 1 小时", 34.260282, 108.945254,
                "https://store.is.autonavi.com/showpic/27edb3c3c215e748a939b2cf76ac8746", 4.5));

        list.add(new PoiItem(0, "西安", "西安威斯汀大酒店(大雁塔店)", PoiItem.CAT_HOTEL,
                "正对大雁塔南广场与大唐不夜城，步行即达景区与地铁。",
                "下楼即是大唐不夜城核心区，部分客房窗外直面大雁塔，馆内还设有地下博物馆，兼顾出行便利与舒适度。",
                "西安 · 曲江新区慈恩路66号", "¥960起/晚",
                "入住 15:00 后 / 退房 12:00 前", "步行3分钟可达大雁塔南广场",
                "建议入住 2 晚", 34.214757, 108.962350,
                "https://store.is.autonavi.com/showpic/dc1a1fa261f8e74969aadeab4e5461da", 4.7));

        // 杭州
        list.add(new PoiItem(0, "杭州", "杭州西湖·断桥残雪", PoiItem.CAT_ATTRACTION,
                "西湖十景之一，沿白堤西行可连游平湖秋月与孤山。",
                "断桥位于西湖白堤东端，视野开阔，清晨与黄昏湖面光影极美，向西步行可串联孤山、苏堤与曲院风荷。",
                "杭州 · 西湖区北山街白堤东端", "免费开放",
                "全天开放", "景区免费开放",
                "约 1.5 - 2 小时", 30.258151, 120.151347,
                "https://store.is.autonavi.com/showpic/478ddbbf592df9e88466a3e10c5d6b70", 4.9));

        list.add(new PoiItem(0, "杭州", "灵隐寺", PoiItem.CAT_ATTRACTION,
                "千年江南古刹，飞来峰石窟造像与古木清泉相映成趣。",
                "始建于东晋的江南名刹，需先购飞来峰景区门票进入，再购香花券入寺。清晨入园环境最为清幽。",
                "杭州 · 西湖区法云弄1号", "¥75（飞来峰45+香花券30）",
                "07:30 - 18:00", "飞来峰45元 + 灵隐寺30元",
                "约 2.5 - 3 小时", 30.240826, 120.101406,
                "https://store.is.autonavi.com/showpic/4aa0a6a1b6ee72c9833441f363cbb43a", 4.8));

        list.add(new PoiItem(0, "杭州", "楼外楼(孤山店)", PoiItem.CAT_FOOD,
                "西湖孤山脚下百年杭帮老字号，窗外即西湖水景。",
                "主营东坡肉、龙井虾仁、叫化鸡等经典杭帮菜，临湖窗位视野佳，逛完白堤孤山顺路用餐很方便。",
                "杭州 · 西湖区孤山路30号", "人均 ¥155",
                "10:30 - 14:00, 16:30 - 20:30", "建议错峰取号",
                "约 1.5 小时", 30.250209, 120.140723,
                "https://store.is.autonavi.com/showpic/bc86fc8915e75f905f26404ed15e6eb4", 4.6));

        list.add(new PoiItem(0, "杭州", "杭州君悦酒店", PoiItem.CAT_HOTEL,
                "西湖东岸湖滨核心位置，步行可达音乐喷泉与龙翔桥地铁站。",
                "位置便利，出门即湖滨步行街与银泰商圈，观湖与乘地铁换乘都很省心。",
                "杭州 · 上城区湖滨路28号", "¥1350起/晚",
                "入住 15:00 后 / 退房 12:00 前", "近龙翔桥地铁站",
                "建议入住 1 - 2 晚", 30.254794, 120.161532,
                "https://aos-comment.amap.com/B023B02FMY/comment/52639F86_077A_4C4B_BA7A_7AAFC2284B85_L0_001_2000_150_1766196845912_76861924.jpg", 4.7));

        // 重庆
        list.add(new PoiItem(0, "重庆", "洪崖洞民俗风貌区", PoiItem.CAT_ATTRACTION,
                "依山临江的巴渝吊脚楼建筑群，千厮门大桥夜景机位绝佳。",
                "共有11层立体建筑，1层与11层均通马路，充分体现山城8D地形。建议夜晚在对岸大剧院或千厮门大桥远观亮灯全景。",
                "重庆 · 渝中区嘉陵江滨江路88号", "免费预约入场",
                "全天开放（亮灯约 19:30 - 23:00）", "免费游览，节假日需小程序预约",
                "约 1.5 小时", 29.562204, 106.579027,
                "https://store.is.autonavi.com/showpic/d69a8d621edd4c1fc967029ac5011785", 4.8));

        list.add(new PoiItem(0, "重庆", "珮姐老火锅(较场口店)", PoiItem.CAT_FOOD,
                "地道牛油九宫格老火锅，毛肚、鸭肠与贡菜丸子口碑稳定。",
                "渝中区较场口老牌人气火锅，牛油锅底厚重香辣，逛完解放碑、十八梯步行即可到达，营业至凌晨。",
                "重庆 · 渝中区民生路5号", "人均 ¥85",
                "10:00 - 次日 02:00", "建议微辣起尝，配冰汤圆解辣",
                "约 1.5 小时", 29.554612, 106.573507,
                "https://store.is.autonavi.com/showpic/cdc5cccc40f5497a4c291e3572a60e42", 4.6));

        list.add(new PoiItem(0, "重庆", "重庆来福士洲际酒店", PoiItem.CAT_HOTEL,
                "坐落朝天门两江交汇处，高空大堂俯瞰嘉陵江与长江汇流。",
                "地处朝天门地标建筑，高空视野震撼，步行或打车前往解放碑、洪崖洞、长江索道均很方便。",
                "重庆 · 渝中区长江滨江路2号", "¥1480起/晚",
                "入住 15:00 后 / 退房 12:00 前", "朝天门核心地标",
                "建议入住 1 - 2 晚", 29.565907, 106.587626,
                "https://store.is.autonavi.com/showpic/067f9441c7fcc7b60000003974274350?type=pic", 4.7));

        // 厦门
        list.add(new PoiItem(0, "厦门", "鼓浪屿风景名胜区", PoiItem.CAT_ATTRACTION,
                "红砖洋楼、琴声巷弄与日光岩海景，全岛无机动车适合慢走。",
                "需从邮轮中心厦鼓码头乘船登岛，岛上日光岩、菽庄花园、最美转角与港仔后海滨浴场串联成经典环岛步行线。",
                "厦门 · 思明区鼓浪屿", "船票 ¥35起（往返）",
                "全天登岛（景点多为 08:00 - 17:30）", "往返轮渡35元，五大核心景点联票90元",
                "约 4 - 6 小时", 24.444695, 118.067020,
                "https://store.is.autonavi.com/showpic/05b0e6e576cf50058e6e2fad7e7dacdc", 4.8));

        list.add(new PoiItem(0, "厦门", "莲欢海蛎煎(局口横巷)", PoiItem.CAT_FOOD,
                "中山路老巷口碑小吃店，现煎海蛎外酥里嫩配甜辣酱。",
                "藏身中山路步行街旁老巷内的多年老店，海蛎新鲜饱满，搭配沙茶面或猪脚面极具闽南古早味。",
                "厦门 · 思明区局口街局口横巷6号", "人均 ¥35",
                "10:00 - 23:30", "中山路周边步行可达",
                "约 45 分钟", 24.454822, 118.080581,
                "https://store.is.autonavi.com/showpic/f9b84f95ff0c987e0000000959098855?type=pic", 4.5));

        list.add(new PoiItem(0, "厦门", "厦门海悦山庄酒店", PoiItem.CAT_HOTEL,
                "环岛南路依山面海园林度假酒店，静谧私密且近黄厝海滩。",
                "占据环岛路开阔山海园林，步行过马路即达海滩，适合休闲度假与亲子入住。",
                "厦门 · 思明区环岛南路3999号", "¥980起/晚",
                "入住 15:00 后 / 退房 12:00 前", "近黄厝海滩与环岛路",
                "建议入住 2 晚", 24.435175, 118.147716,
                "https://store.is.autonavi.com/showpic/f6c39c63418f7bbe27109d93f029bc54", 4.8));

        // 广州
        list.add(new PoiItem(0, "广州", "广州塔", PoiItem.CAT_ATTRACTION,
                "珠江畔城市地标“小蛮腰”，摩天轮与高空观景台纵览全城。",
                "高600米的城市观光塔，傍晚登塔可同时欣赏日落与珠江两岸夜景，塔下还可乘坐有轨电车沿珠江慢行。",
                "广州 · 海珠区阅江西路222号", "观光票 ¥150起",
                "09:30 - 22:30", "分时段预约购票",
                "约 2 小时", 23.106428, 113.324521,
                "https://store.is.autonavi.com/showpic/d5b56df50d024cbd33e4e1a16f77d419", 4.8));

        list.add(new PoiItem(0, "广州", "陶陶居酒家(第十甫路总店)", PoiItem.CAT_FOOD,
                "始于清光绪年间的西关茶楼，虾饺、红米肠与叉烧酥一绝。",
                "坐落上下九步行街的百年广式早茶名店，一盅两件体验老广州饮茶文化，顺路可游览永庆坊与沙面岛。",
                "广州 · 荔湾区第十甫路20号", "人均 ¥110",
                "08:00 - 16:30, 17:00 - 21:30", "早茶时段建议早到取号",
                "约 1.5 小时", 23.113365, 113.242484,
                "https://store.is.autonavi.com/query_pic?id=st937b1da8-c197-4577-8dbf-b6aa2fa036cd&user=search&operate=original", 4.7));

        return list;
    }

    public static List<TravelNote> getInitialCommunityNotes() {
        List<TravelNote> list = new ArrayList<>();
        long now = System.currentTimeMillis();
        long day = 24L * 3600L * 1000L;

        TravelNote n1 = new TravelNote();
        n1.userId = 0;
        n1.authorName = "北平走街";
        n1.title = "北京中轴线两日经典路线：故宫、景山日落与颐和园";
        n1.content = "第一次去北京按这条线走基本不绕路：\n\n"
                + "Day 1：上午从午门进故宫博物院，走中轴线加珍宝馆大概需要4小时。中午出东华门步行到四季民福烤鸭店(故宫店)吃烤鸭。下午四点左右爬景山公园万春亭俯瞰故宫金顶日落，晚上回北京王府井希尔顿酒店休息。\n\n"
                + "Day 2：上午乘地铁4号线直达颐和园，从北宫门进、新建宫门出，昆明湖边散步非常舒服，傍晚可以顺路去什刹海或南锣鼓巷逛胡同。";
        n1.locationNames = "故宫博物院,四季民福烤鸭店(故宫店),景山公园,颐和园,北京王府井希尔顿酒店";
        n1.setImagePaths(Arrays.asList(
                "https://store.is.autonavi.com/showpic/2f968490d105bb2741e17f90b85c6b79",
                "https://store.is.autonavi.com/showpic/a4b326f43a84d36b581d7f6e856fe858"));
        n1.createdAt = now - 6 * day;
        n1.updatedAt = n1.createdAt;
        list.add(n1);

        TravelNote n2 = new TravelNote();
        n2.userId = 0;
        n2.authorName = "川西茶客";
        n2.title = "成都慢节奏两日游：大熊猫基地、宽窄巷子与地道川菜";
        n2.content = "成都很适合不赶时间的慢游：\n\n"
                + "早上7点半准时进成都大熊猫繁育研究基地，大熊猫上午最活跃，看花花建议走南门路线。中午回市区去陈麻婆豆腐(总店)点麻婆豆腐和回锅肉，价格实惠味道正。\n\n"
                + "下午去宽窄巷子景区和人民公园喝盖碗茶，晚上可以顺路逛春熙路、太古里或者锦里古街，感受成都夜生活。";
        n2.locationNames = "成都大熊猫繁育研究基地,陈麻婆豆腐(总店),宽窄巷子景区,人民公园,春熙路";
        n2.setImagePaths(Arrays.asList(
                "https://aos-comment.amap.com/B001C7WE5S/comment/content_media_external_file_40545_1767501720604_43994986.jpg",
                "https://store.is.autonavi.com/showpic/11217be74110c88d0000009527798033?type=pic"));
        n2.createdAt = now - 5 * day;
        n2.updatedAt = n2.createdAt;
        list.add(n2);

        TravelNote n3 = new TravelNote();
        n3.userId = 0;
        n3.authorName = "长安笔记";
        n3.title = "西安盛唐穿越行程：兵马俑、钟楼泡馍与大唐不夜城";
        n3.content = "去西安把临潼线和市区线分开排最省体力：\n\n"
                + "上午出发前往秦始皇帝陵博物院，一号坑非常震撼，建议请讲解不然只看陶俑容易走马观花。下午返回钟楼附近，在同盛祥(钟楼店)掰一碗羊肉泡馍，顺路登上西安城墙骑行看日落。\n\n"
                + "晚上步行逛大唐不夜城，大雁塔灯光秀和沿街演艺很热闹，直接住西安威斯汀大酒店(大雁塔店)走两步就能回房。";
        n3.locationNames = "秦始皇帝陵博物院,同盛祥(钟楼店),西安城墙,大唐不夜城,西安威斯汀大酒店(大雁塔店)";
        n3.setImagePaths(Arrays.asList(
                "https://store.is.autonavi.com/showpic/f90b753858943d71771aec94e12fa93c",
                "https://aos-cdn-image.amap.com/sns/ugccomment/12131216-8157-4a60-bfd2-b1e57dd8cb1e.jpg"));
        n3.createdAt = now - 4 * day;
        n3.updatedAt = n3.createdAt;
        list.add(n3);

        TravelNote n4 = new TravelNote();
        n4.userId = 0;
        n4.authorName = "山城夜行";
        n4.title = "重庆渝中半岛一日暴走：解放碑、老火锅与洪崖洞夜景";
        n4.content = "重庆核心景点都集中在渝中区，穿双好走的鞋很重要：\n\n"
                + "上午先逛解放碑步行街和十八梯传统风貌区，顺便体验长江索道横跨长江。中午去珮姐老火锅(较场口店)吃地道牛油火锅。\n\n"
                + "下午坐轻轨2号线去李子坝轻轨站看穿楼，傍晚回到洪崖洞民俗风貌区等19:30亮灯，走到千厮门大桥上拍全景，晚上入住重庆来福士洲际酒店俯瞰两江汇流。";
        n4.locationNames = "解放碑步行街,珮姐老火锅(较场口店),李子坝轻轨站,洪崖洞民俗风貌区,重庆来福士洲际酒店";
        n4.setImagePaths(Arrays.asList(
                "https://store.is.autonavi.com/showpic/d69a8d621edd4c1fc967029ac5011785",
                "https://store.is.autonavi.com/showpic/cdc5cccc40f5497a4c291e3572a60e42"));
        n4.createdAt = now - 3 * day;
        n4.updatedAt = n4.createdAt;
        list.add(n4);

        TravelNote n5 = new TravelNote();
        n5.userId = 0;
        n5.authorName = "沪上漫步";
        n5.title = "上海经典 Citywalk：豫园小笼、外滩万国建筑与陆家嘴";
        n5.content = "一天串联老城厢和现代天际线的走法：\n\n"
                + "上午先逛上海豫园，九曲桥和古戏台很有江南韵味，中午就在南翔馒头店(城隍庙店)吃蟹粉小笼包。\n\n"
                + "下午沿着中山东一路步行至外滩，在和平饭店门口打卡老建筑，乘2元轮渡去陆家嘴逛滨江大道，晚上看外滩亮灯。";
        n5.locationNames = "上海豫园,南翔馒头店(城隍庙店),外滩,和平饭店";
        n5.setImagePaths(Arrays.asList(
                "https://store.is.autonavi.com/showpic/b9c402b7d34ea98654cc915e567761dd",
                "https://store.is.autonavi.com/showpic/faeb0264854cd82fbb315cb2ccacea0f"));
        n5.createdAt = now - 2 * day;
        n5.updatedAt = n5.createdAt;
        list.add(n5);

        TravelNote n6 = new TravelNote();
        n6.userId = 0;
        n6.authorName = "鹭岛海风";
        n6.title = "厦门看海指南：鼓浪屿环岛、中山路小吃与环岛路骑行";
        n6.content = "去厦门一定要留足半天给鼓浪屿：\n\n"
                + "上午乘轮渡登鼓浪屿风景名胜区，爬日光岩俯瞰红瓦洋房和海岸线。下午下岛后去中山路吃莲欢海蛎煎(局口横巷)和沙茶面。\n\n"
                + "傍晚骑车沿环岛路看橘子海日落，入住厦门海悦山庄酒店，第二天早上步行去黄厝海滩看日出。";
        n6.locationNames = "鼓浪屿风景名胜区,莲欢海蛎煎(局口横巷),厦门海悦山庄酒店,黄厝海滩";
        n6.setImagePaths(Arrays.asList(
                "https://store.is.autonavi.com/showpic/05b0e6e576cf50058e6e2fad7e7dacdc",
                "https://store.is.autonavi.com/showpic/f6c39c63418f7bbe27109d93f029bc54"));
        n6.createdAt = now - 7 * day;
        n6.updatedAt = n6.createdAt;
        list.add(n6);

        TravelNote n7 = new TravelNote();
        n7.userId = 0;
        n7.authorName = "西子行者";
        n7.title = "杭州西湖经典一日漫游：断桥白堤、孤山楼外楼与灵隐清幽";
        n7.content = "去杭州别急着赶场，顺着湖岸慢慢走最惬意：\n\n"
                + "清晨 7:30 先去杭州西湖·断桥残雪避开人流，沿白堤走到平湖秋月和孤山，上午顺路去楼外楼(孤山店)早点取号吃东坡肉和龙井虾仁。\n\n"
                + "下午乘公交或打车进山游览灵隐寺与飞来峰石窟，林荫泉声非常治愈；傍晚回到杭州君悦酒店旁的湖滨步道看西湖晚霞。";
        n7.locationNames = "杭州西湖·断桥残雪,楼外楼(孤山店),灵隐寺,杭州君悦酒店";
        n7.setImagePaths(Arrays.asList(
                "https://store.is.autonavi.com/showpic/78e3e7b400e9290d0000003670488183",
                "https://store.is.autonavi.com/showpic/4aa0a6a1b6ee72c9833441f363cbb43a"));
        n7.createdAt = now - 6 * day;
        n7.updatedAt = n7.createdAt;
        list.add(n7);

        TravelNote n8 = new TravelNote();
        n8.userId = 0;
        n8.authorName = "姑苏细雨";
        n8.title = "苏州园林水乡慢走：拙政园借景、平江路听评弹与山塘夜景";
        n8.content = "苏州姑苏区古迹集中，一条步行线就能串起江南精髓：\n\n"
                + "一早趁开园进拙政园，亭台水榭与远方北寺塔借景非常耐看，出门步行 5 分钟就能顺道打卡苏州博物馆。\n\n"
                + "中午拐进平江路历史街区吃一碗苏式焖肉面，找家临河茶馆听一段评弹；傍晚去七里山塘看红灯笼倒映运河，水乡氛围拉满。";
        n8.locationNames = "拙政园,苏州博物馆,平江路,七里山塘";
        n8.setImagePaths(Arrays.asList(
                "https://store.is.autonavi.com/showpic/72263ebfa1dfbeefe0269400e6ba822f",
                "https://store.is.autonavi.com/showpic/5b8d0cdca4174cc7a052a5e06035975f"));
        n8.createdAt = now - 5 * day;
        n8.updatedAt = n8.createdAt;
        list.add(n8);

        TravelNote n9 = new TravelNote();
        n9.userId = 0;
        n9.authorName = "金陵梧桐";
        n9.title = "南京六朝古都一日线：中山陵梧桐大道、明孝陵与秦淮夜泊";
        n9.content = "南京的城市厚重感藏在紫金山与秦淮河之间：\n\n"
                + "上午先乘地铁 2 号线到苜蓿园站，穿过梧桐大道游览明孝陵与中山陵景区，登顶 392 级台阶俯瞰金陵城。\n\n"
                + "下午转去老门东尝鸭血粉丝汤与梅花糕，天黑后步行到南京夫子庙乘秦淮河画舫，桨声灯影特别有味道。";
        n9.locationNames = "中山陵景区,明孝陵,老门东,南京夫子庙";
        n9.setImagePaths(Arrays.asList(
                "https://store.is.autonavi.com/showpic/46bf800a21c42453ff756fc2b77c710f",
                "https://store.is.autonavi.com/showpic/8fd02cf1c04a8a5a91e32a5354d7a023"));
        n9.createdAt = now - 4 * day;
        n9.updatedAt = n9.createdAt;
        list.add(n9);

        TravelNote n10 = new TravelNote();
        n10.userId = 0;
        n10.authorName = "漓江竹筏";
        n10.title = "桂林阳朔山水画卷：象鼻山打卡、漓江游船与十里画廊骑行";
        n10.content = "桂林山水真的像水墨画一样铺在眼前：\n\n"
                + "第一天上午先逛市区象鼻山景区和东西巷，顺便嗦一碗地道桂林米粉。下午乘船顺漓江景区南下阳朔，沿途打卡 20 元人民币背景取景地兴坪古镇。\n\n"
                + "第二天在阳朔租辆电动车沿十里画廊与遇龙河慢骑，稻田、喀斯特峰林与竹筏同框怎么拍都出片。";
        n10.locationNames = "象鼻山景区,漓江景区,兴坪古镇,十里画廊";
        n10.setImagePaths(Arrays.asList(
                "https://store.is.autonavi.com/showpic/85083b528216d28f25499ea8872ef850",
                "https://store.is.autonavi.com/showpic/6f7c4694ee69fd6d5c2c3cd8f374c1a1"));
        n10.createdAt = now - 3 * day;
        n10.updatedAt = n10.createdAt;
        list.add(n10);

        TravelNote n11 = new TravelNote();
        n11.userId = 0;
        n11.authorName = "苍山有风";
        n11.title = "大理环洱海治愈之旅：大理古城慢逛、生态廊道骑行与喜洲麦田";
        n11.content = "大理最迷人的不是景点打卡，而是吹着海风发呆的松弛感：\n\n"
                + "上午在大理古城逛人民路手作小店、喝一杯云南手冲咖啡，午后租单车沿洱海生态廊道一路向北，经过龙龛码头和磻溪 S 弯看苍山倒影。\n\n"
                + "傍晚去喜洲古镇看金色麦田与白族扎染，吃一个刚出炉的喜洲破酥粑粑，晚上回到洱海公园附近看满天繁星。";
        n11.locationNames = "大理古城,洱海公园,喜洲古镇,双廊古镇";
        n11.setImagePaths(Arrays.asList(
                "https://store.is.autonavi.com/showpic/6f944dc9ef8733b518b5cbf4c7705f18",
                "https://store.is.autonavi.com/showpic/6f58f6d8603c8ef98b2b0754c8d3c01a"));
        n11.createdAt = now - 2 * day;
        n11.updatedAt = n11.createdAt;
        list.add(n11);

        TravelNote n12 = new TravelNote();
        n12.userId = 0;
        n12.authorName = "琴岛海鸥";
        n12.title = "青岛红瓦绿树海岸线：栈桥喂海鸥、八大关漫步与小麦岛日落";
        n12.content = "青岛老城区的山海坡道非常适合一步一景的 Citywalk：\n\n"
                + "上午先去栈桥景区吹海风看海鸥，步行上信号山公园俯瞰红瓦绿树碧海蓝天的老城全景，中午在劈柴院周边喝袋装鲜啤配辣炒蛤蜊。\n\n"
                + "下午逛八大关风景区和第二海水浴场，四点半前赶到小麦岛公园草坪坐等橘子海日落，海风与民谣吉他声太浪漫了。";
        n12.locationNames = "栈桥景区,信号山公园,八大关风景区,小麦岛公园";
        n12.setImagePaths(Arrays.asList(
                "https://store.is.autonavi.com/showpic/43c52933c1769faa59b8ace73c85844d",
                "https://store.is.autonavi.com/showpic/056214c266e0ba5a6a873c873f5b0de2"));
        n12.createdAt = now - day;
        n12.updatedAt = n12.createdAt;
        list.add(n12);

        return list;
    }
}
