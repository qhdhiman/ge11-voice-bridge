package com.ge11.bridge;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * GE11 讯飞语音总入口 —— 三播放器路由（酷狗 / 酷我 / 路路音乐）。
 *
 * <h3>路由规则</h3>
 * <pre>
 * 显式前缀（任意位置）：
 *   含"酷我"           → 酷我（Intent 契约）
 *   含"路路"/"路路音乐" → 路路音乐（v1.1 AIDL Service）
 * 其余指令 → 默认播放器（PlayerPrefs，"默认设置"页可切换，初始为酷狗）
 * 例：默认酷狗时说"播放晴天"走酷狗；把默认切到路路后说"播放晴天"走路路
 *     无论默认是谁，说"酷我下一首"仍走酷我、说"路路下一首"仍走路路
 * </pre>
 */
public class BridgeReceiver extends BroadcastReceiver {

    private static final String TAG = "BridgeReceiver";

    /** 命中即走酷我的关键词（去空格后 contains 匹配）。 */
    private static final String[] KUWO_KEYS = {"酷我"};
    /** 命中即走路路音乐的关键词；长串优先替换避免残留"音乐"。 */
    private static final String[] LULU_KEYS = {"路路音乐", "路路"};

    // ---- 收藏页 / 推荐类：整句精确匹配 ----
    private static final String[] FAV_PHRASES = {
            "播放我的收藏", "我的收藏", "打开我的收藏", "播放收藏歌曲",
            "播放红心歌曲", "红心歌曲", "播放红心歌单", "红心歌单",
            "我的红心歌单", "我的红心歌曲", "打开红心歌单", "打开红心歌曲",
            "播放我的红心", "红心列表", "红心歌单列表",
            "播放我喜欢的歌", "我喜欢的歌", "我喜欢听的歌", "我喜欢听的",
            "播放我喜欢听", "爱听的歌", "播放爱听的", "我爱的歌",
            "播放我常听的", "我常听的歌", "经常听的歌", "常听的歌曲", "常听歌单",
            "我珍藏的歌", "珍藏歌曲", "播放珍藏的歌",
    };
    private static final String[] DAILY_PHRASES = {
            "播放每日推荐", "每日推荐", "今日推荐", "打开每日推荐", "播放每日歌单",
            "播放猜你喜欢", "猜你喜欢", "推荐点歌", "随便放点",
    };
    private static final String[] RECENT_PHRASES = {
            "播放最近播放", "最近播放", "最近听的", "播放历史", "播放我听过的",
    };
    private static final String[] NEWSONG_PHRASES = {"播放新歌", "新歌推荐", "播放新歌榜", "听新歌"};
    private static final String[] RADIO_PHRASES   = {"播放电台", "电台", "听电台", "打开电台"};

    @Override
    public void onReceive(Context ctx, Intent it) {
        if (it == null || !Ge11Protocol.ACT_VR_NETMUSIC.equals(it.getAction())) return;

        final PendingResult pr = goAsync();
        final Context app = ctx.getApplicationContext();
        final VoiceJson.Voice v;
        try {
            v = VoiceJson.parse(it.getStringExtra(Ge11Protocol.EX_VR_VALUE));
        } catch (Throwable t) {
            Log.e(TAG, "parse failed", t);
            pr.finish();
            return;
        }
        new Thread(() -> {
            try { dispatch(app, v); }
            catch (Throwable t) { Log.e(TAG, "dispatch failed", t); }
            finally { pr.finish(); }
        }, "ge11-voice").start();
    }

    private void dispatch(Context ctx, VoiceJson.Voice v) {
        if (v == null) return;
        String text = (v.rawText == null ? "" : v.rawText).replace(" ", "");

        // 自定义口令优先（用户显式配置，跨播放器，一律用酷狗）
        String cmdId = VoicePrefs.matchCustom(ctx, text);
        if (cmdId != null && KugouBridge.playSongList(ctx, cmdId)) {
            Log.i(TAG, "custom command hit: " + cmdId);
            return;
        }

        KgAidl.setPhrase(text);

        // ---- 播放器选择：显式前缀优先，否则用默认播放器 ----
        String def = PlayerPrefs.getDefault(ctx);
        String target;
        if (wantsKuwo(text)) target = PlayerPrefs.KUWO;
        else if (wantsLulu(text)) target = PlayerPrefs.LULU;
        else target = def;

        Log.i(TAG, "route=" + target.toUpperCase() + " default=" + def + " text=" + text + " v=" + v);

        if (PlayerPrefs.KUWO.equals(target)) {
            handleKuwo(ctx, stripKuwo(text), v);
        } else if (PlayerPrefs.LULU.equals(target)) {
            handleLulu(ctx, stripLulu(text), v);
        } else {
            handleKugou(ctx, text, v);
        }
    }

    // ==================================================================
    // 酷狗（默认）
    // ==================================================================

    private void handleKugou(Context ctx, String text, VoiceJson.Voice v) {
        if (!KugouBridge.installed(ctx)) { Log.w(TAG, "kugou not installed"); return; }

        if (exact(text, FAV_PHRASES))    { KugouBridge.playMyFavorite(ctx); return; }
        if (exact(text, DAILY_PHRASES))  { KugouBridge.playDailyRec(ctx);   return; }
        if (exact(text, RECENT_PHRASES)) { KugouBridge.playRecent(ctx);     return; }
        if (exact(text, NEWSONG_PHRASES)){ KugouBridge.playNewSong(ctx);    return; }
        if (exact(text, RADIO_PHRASES))  { KugouBridge.playRadio(ctx);      return; }

        if (contains(text, "取消收藏", "取消红心", "去掉红心", "移除红心",
                             "不喜欢这首歌", "不感兴趣", "删除收藏")) {
            KugouBridge.removeFavorite(ctx); return;
        }
        if (contains(text, "收藏", "喜欢这首歌", "喜欢这首", "点喜欢",
                             "红心这首歌", "给这首加红心", "加红心", "点红心",
                             "标红心", "红心当前")) {
            KugouBridge.addFavorite(ctx); return;
        }
        if (contains(text, "下一首", "切歌", "下一个")) { KugouBridge.next(ctx); return; }
        if (contains(text, "上一首", "前一首", "上一个")) { KugouBridge.prev(ctx); return; }
        if (contains(text, "暂停", "停止播放", "别放了")) { KugouBridge.pause(ctx); return; }
        if (contains(text, "播放列表", "当前列表")) { KugouBridge.showPlayingList(ctx); return; }
        if (contains(text, "退出音乐", "关闭音乐", "退出酷狗", "不听了")) {
            KugouBridge.exitApp(ctx); return;
        }

        if (!v.isEmpty()) {
            KugouBridge.search(ctx, v.song, v.artist, v.album, v.autoPlay());
            return;
        }
        if ("close_play".equals(v.command)) { KugouBridge.pause(ctx); return; }
        KugouBridge.play(ctx);
    }

    // ==================================================================
    // 酷我（显式指定时）
    // ==================================================================

    /**
     * @param text 已剥离"酷我"关键词的文本，仅用于控制类关键词匹配
     * @param v    原始报文，点歌仍用 v.song/artist/album（讯飞已正确解析，不受关键词影响）
     */
    private void handleKuwo(Context ctx, String text, VoiceJson.Voice v) {
        if (!KuwoBridge.installed(ctx)) {
            Log.w(TAG, "kuwo not installed, fallback to kugou");
            handleKugou(ctx, text, v);
            return;
        }

        if (exact(text, FAV_PHRASES) || contains(text, "我的收藏", "红心歌曲")) {
            report("KUWO:FAVORITE", KuwoBridge.favorite(ctx)); return;
        }
        if (contains(text, "取消收藏")) {
            report("KUWO:COLLECT_OFF", KuwoBridge.collectCurrent(ctx, false)); return;
        }
        if (contains(text, "收藏", "红心", "喜欢这首")) {
            report("KUWO:COLLECT_ON", KuwoBridge.collectCurrent(ctx, true)); return;
        }
        if (contains(text, "下一首", "切歌", "下一个")) {
            report("KUWO:NEXT", KuwoBridge.sendMediaKey(ctx, android.view.KeyEvent.KEYCODE_MEDIA_NEXT)); return;
        }
        if (contains(text, "上一首", "前一首")) {
            report("KUWO:PREVIOUS", KuwoBridge.sendMediaKey(ctx, android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS)); return;
        }
        if (contains(text, "暂停", "停止播放", "别放了")) { report("KUWO:PAUSE", KuwoBridge.pause(ctx)); return; }
        if (contains(text, "桌面歌词")) { report("KUWO:DESK_LYRIC", KuwoBridge.deskLyric(ctx, true)); return; }
        if (contains(text, "歌词")) { report("KUWO:LYRIC", KuwoBridge.openLyrics(ctx)); return; }
        if (contains(text, "播放列表")) { report("KUWO:PLAYLIST", KuwoBridge.openPlayingList(ctx)); return; }
        if (contains(text, "退出")) { report("KUWO:EXIT", KuwoBridge.exitApp(ctx)); return; }
        if (contains(text, "无损", "高品质")) {
            report("KUWO:QUALITY", KuwoBridge.setPlayQuality(ctx, KuwoBridge.QUALITY_HQ)); return;
        }
        if (contains(text, "随机播放")) { report("KUWO:RANDOM", KuwoBridge.random(ctx)); return; }

        // 点歌
        if (!v.isEmpty()) {
            report("KUWO:SEARCH", KuwoBridge.searchAndPlay(ctx, v.song, v.artist, v.album, v.autoPlay()));
            return;
        }
        if ("close_play".equals(v.command)) { report("KUWO:PAUSE", KuwoBridge.pause(ctx)); return; }
        report("KUWO:PLAY", KuwoBridge.play(ctx, true));
    }

    private void report(String action, boolean ok) {
        KgAidl.notifyUi(action, ok, ok ? null : "酷我音乐发送失败");
    }

    // ==================================================================
    // 路路音乐（显式"路路"前缀，或默认播放器设为路路）
    // ==================================================================

    /**
     * @param text 已剥离"路路/路路音乐"前缀的文本，仅用于控制类关键词匹配
     * @param v    原始报文，点歌用 v.song/artist/album（讯飞已解析）
     */
    private void handleLulu(Context ctx, String text, VoiceJson.Voice v) {
        if (!LuluBridge.installed(ctx)) {
            Log.w(TAG, "lulu not installed, fallback to kugou");
            handleKugou(ctx, text, v);
            return;
        }

        if (exact(text, FAV_PHRASES) || contains(text, "我的收藏", "红心歌曲")) {
            LuluBridge.playMyFavorite(ctx); return;
        }
        if (exact(text, DAILY_PHRASES) || contains(text, "猜你喜欢")) {
            LuluBridge.playDailyRec(ctx); return;
        }
        if (exact(text, RECENT_PHRASES)) { LuluBridge.playRecent(ctx); return; }
        if (exact(text, NEWSONG_PHRASES)) { LuluBridge.playNewSong(ctx); return; }
        if (exact(text, RADIO_PHRASES)) { LuluBridge.playRadio(ctx); return; }

        if (contains(text, "取消收藏", "取消红心", "去掉红心", "移除红心",
                             "不喜欢这首歌", "不感兴趣", "删除收藏")) {
            LuluBridge.removeFavorite(ctx); return;
        }
        if (contains(text, "收藏", "喜欢这首歌", "喜欢这首", "点喜欢",
                             "红心这首歌", "给这首加红心", "加红心", "点红心",
                             "标红心", "红心当前")) {
            LuluBridge.addFavorite(ctx); return;
        }
        if (contains(text, "下一首", "切歌", "下一个")) { LuluBridge.next(ctx); return; }
        if (contains(text, "上一首", "前一首", "上一个")) { LuluBridge.prev(ctx); return; }
        if (contains(text, "暂停", "停止播放", "别放了")) { LuluBridge.pause(ctx); return; }
        if (contains(text, "播放列表", "当前列表")) { LuluBridge.showPlayingList(ctx); return; }
        if (contains(text, "退出音乐", "关闭音乐", "退出路路", "关闭路路", "不听了")) {
            LuluBridge.exitApp(ctx); return;
        }

        if (!v.isEmpty()) {
            LuluBridge.search(ctx, v.song, v.artist, v.album, v.autoPlay());
            return;
        }
        if ("close_play".equals(v.command)) { LuluBridge.pause(ctx); return; }
        LuluBridge.play(ctx);
    }

    // ==================================================================

    /** 是否要求走酷我。 */
    private static boolean wantsKuwo(String text) {
        for (String k : KUWO_KEYS) if (text.contains(k)) return true;
        return false;
    }

    /** 是否要求走路路音乐。 */
    private static boolean wantsLulu(String text) {
        for (String k : LULU_KEYS) if (text.contains(k)) return true;
        return false;
    }

    /** 去掉「路路音乐 / 路路」前缀，保留其余文本用于关键词匹配。 */
    private static String stripLulu(String text) {
        String t = text;
        for (String k : LULU_KEYS) t = t.replace(k, "");
        return t.trim();
    }

    /**
     * 去掉"酷我"关键词后再交给酷我分支做关键词匹配。
     *
     * <p>只删除关键词本身，保留其余文本，这样"酷我下一首"→"下一首"仍能命中。
     * 注意不要整体清空——纯"酷我"两个字的指令视为打开酷我并播放。
     */
    private static String stripKuwo(String text) {
        String t = text;
        for (String k : KUWO_KEYS) t = t.replace(k, "");
        return t.trim();
    }

    private static boolean exact(String text, String[] arr) {
        for (String s : arr) if (text.equals(s)) return true;
        return false;
    }

    private static boolean contains(String text, String... keys) {
        for (String k : keys) if (text.contains(k)) return true;
        return false;
    }
}
