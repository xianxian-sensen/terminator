package com.xianxian.screentime;

import java.util.HashMap;

/** 应用分类：只看包名和名字，猜一个大致类别，猜错不影响统计。 */
public class Cats {

    public static final String SOCIAL = "社交";
    public static final String VIDEO = "视频";
    public static final String GAME = "游戏";
    public static final String STUDY = "学习";
    public static final String TOOL = "工具";
    public static final String SHOP = "购物";
    public static final String MUSIC = "音乐";
    public static final String PHOTO = "影像";
    public static final String OTHER = "其他";

    /** 内置分类，顺序就是设置页里的顺序 */
    public static final String[] BUILTIN = {SOCIAL, VIDEO, GAME, STUDY, TOOL, SHOP, MUSIC, PHOTO, OTHER};

    /** 自定义分类用这套颜色，按名字散列挑一个 */
    static final int[] PALETTE = {
            0xFF5E6AD2, 0xFFD9736A, 0xFFB58BE8, 0xFF4FB286,
            0xFFE0A458, 0xFF58A6A0, 0xFF7A8DD4, 0xFFC15F8E,
            0xFF8FA35A, 0xFF6E7681,
    };

    /** 精确包名 → 类别 */
    private static final HashMap<String, String> BY_PKG = new HashMap<>();

    /** 名字里出现这些词也归到对应类别 */
    private static final String[][] BY_WORD = {
            // 社交
            {SOCIAL, "微信", "QQ", "微博", "小红书", "知乎", "豆瓣", "贴吧", "闲鱼", "谈谈", "钉钉", "探探", "Soul", "telegram", "instagram", "twitter", "discord", "whatsapp"},
            // 视频
            {VIDEO, "哔哩哔哩", "抖音", "快手", "西瓜", "爱奇艺", "腾讯视频", "优酷", "芒果", "YouTube", "youtube", "netflix", "twitch", "直播"},
            // 游戏
            {GAME, "游戏", "王者", "和平精英", "原神", "崩坏", "我的世界", "植物大战", "宫斗", "阴阳师", "steam", "game"},
            // 学习
            {STUDY, "词典", "单词", "背单词", "有道", "百词斩", "ANKI", "Anki", "墨墨", "作业", "学习", "题库", "课程", "慕课", "网课", "翻译"},
            // 音乐
            {MUSIC, "网易云", "QQ音乐", "酷狗", "酷我", "Spotify", "spotify", "音乐", "汽水"},
            // 购物
            {SHOP, "淘宝", "京东", "拼多多", "唯品会", "什么值得买", "京东", "闲鱼", "支付宝", "美团", "饿了么"},
            // 影像
            {PHOTO, "相册", "相机", "图库", "Photos", "相片", "美图", "剪映", "醒图"},
    };

    static {
        p(SOCIAL, "com.tencent.mm", "com.tencent.mobileqq", "com.sina.weibo", "com.xingin.xhs",
                "com.zhihu.android", "com.douban.frodo", "com.baidu.tieba", "com.taobao.idlefish",
                "com.alibaba.android.rimet", "com.immomo.momo", "cn.soulapp.android",
                "org.telegram.messenger", "com.instagram.android", "com.twitter.android",
                "com.discord", "com.whatsapp", "com.facebook.katana");
        p(VIDEO, "tv.danmaku.bili", "com.ss.android.ugc.aweme", "com.smile.gifmaker",
                "com.ss.android.article.video", "com.qiyi.video", "com.tencent.qqlive",
                "com.youku.phone", "com.hunantv.imgo.activity", "com.google.android.youtube",
                "com.netflix.mediaclient", "tv.twitch.android.app", "com.miui.video");
        p(GAME, "com.tencent.tmgp.sgame", "com.tencent.tmgp.pubgmhd", "com.miHoYo.Yuanshen",
                "com.miHoYo.bh3", "com.mojang.minecraftpe", "com.popcap.pvz2cthdx",
                "com.netease.onmyoji", "com.valvesoftware.android.steam.community");
        p(STUDY, "com.youdao.dict", "com.youdao.note", "com.tencent.edu", "cn.kingsoft.wpsoffice",
                "com.ichi2.anki", "com.mmzx.words", "com.baicizhan", "com.zhan.mohe", "com.xueersi.parents");
        p(TOOL, "com.android.settings", "com.android.chrome", "com.android.browser",
                "com.miui.home", "com.miui.securitycenter", "com.android.vending",
                "com.android.fileexplorer", "com.android.calculator2", "com.miui.notes",
                "com.android.soundrecorder", "com.android.deskclock", "com.miui.gallery",
                "org.mozilla.firefox", "com.android.systemui", "com.google.android.gms",
                "com.google.android.apps.messaging", "com.android.contacts", "com.android.dialer");
        p(SHOP, "com.taobao.taobao", "com.jingdong.app.mall", "com.xunmeng.pinduoduo",
                "com.achievo.vipshop", "com.smzdm.client.android", "com.eg.android.AlipayGphone",
                "com.sankuai.meituan", "me.ele");
        p(MUSIC, "com.netease.cloudmusic", "com.tencent.qqmusic", "com.kugou.android",
                "com.kuwo.player", "com.spotify.music", "com.ximalaya.ting.android");
        p(PHOTO, "com.android.camera", "com.miui.gallery", "com.huawei.photos",
                "com.google.android.apps.photos", "com.lemon.lv", "com.meitu.meiyancamera");
    }

    private static void p(String cat, String... pkgs) {
        for (String k : pkgs) BY_PKG.put(k, cat);
    }

    public static boolean isBuiltin(String name) {
        for (String b : BUILTIN) if (b.equals(name)) return true;
        return false;
    }

    public static String of(String pkg, String label) {
        if (pkg != null) {
            String c = BY_PKG.get(pkg);
            if (c != null) return c;
        }
        if (label != null) {
            String low = label.toLowerCase(java.util.Locale.ROOT);
            for (String[] rule : BY_WORD) {
                String cat = rule[0];
                for (int i = 1; i < rule.length; i++) {
                    if (low.contains(rule[i].toLowerCase(java.util.Locale.ROOT))) return cat;
                }
            }
        }
        return OTHER;
    }

    public static int color(String cat) {
        if (SOCIAL.equals(cat)) return 0xFF5E6AD2;
        if (VIDEO.equals(cat)) return 0xFFD9736A;
        if (GAME.equals(cat)) return 0xFFB58BE8;
        if (STUDY.equals(cat)) return 0xFF4FB286;
        if (TOOL.equals(cat)) return 0xFF6E7681;
        if (SHOP.equals(cat)) return 0xFFE0A458;
        if (MUSIC.equals(cat)) return 0xFF58A6A0;
        if (PHOTO.equals(cat)) return 0xFF7A8DD4;
        if (OTHER.equals(cat)) return 0xFF4A4D55;
        // 自定义分类
        int h = Math.abs(cat == null ? 0 : cat.hashCode());
        return PALETTE[h % PALETTE.length];
    }
}
