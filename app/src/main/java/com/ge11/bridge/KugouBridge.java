package com.ge11.bridge;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;

/**
 * 酷狗车机版业务封装 —— 把语音意图翻译成酷狗 AIDL action。
 *
 * <p>action 全集来自 AutoSdkAIDLLocalService$1 的五个 handler（逆向确认）：
 * <pre>
 * APP_    APP_CHECK / APP_HIDE / APP_EXIT / APP_CHECK_FORE / APP_CHECK_RUNNING
 *         APP_RETURN_LAST_STATE / AUTO_PLAY
 * PLAYER_ PLAYER_PLAY / PAUSE / NEXT / PREVIOUS / GET_PLAYING_MUSIC /
 *         GET_PLAY_POSITION / GET_PLAY_MODE / SET_PLAY_MODE / CHECK_PLAYING /
 *         REQUEST_AUDIO_FOCUS
 * USER_   USER_CHECK_LOGIN / USER_SHOW_LOGIN_ACTIVITY
 * LIST_   SHOW/PLAY_MY_FAVORITE_SONG, PLAY_MY_SONG_LIST, SHOW/HIDE_PLAYING_LIST,
 *         SHOW/PLAY_RECENT_PLAY_LIST, SHOW/PLAY_DAILY_REC, SHOW/PLAY_NEW_SONG,
 *         SHOW/PLAY_RADIO, PLAY_GUESS_LIKE,
 *         CHECK/ADD/REMOVE/TOGGLE_CURRENT_MUSIC_TO_MY_FAVORITE_LIST
 * SEARCH_ SEARCH_MUSIC({MUSIC_NAME,SINGER_NAME,ALBUM_NAME,AUTO_PLAY,SHOW_ACTIVITY})
 *         SEARCH_ALBUM({SINGER_NAME,...}) 等
 * </pre>
 */
final class KugouBridge {

    private static final String TAG = "KugouBridge";

    // 搜索结果参数键
    static final String K_MUSIC  = "MUSIC_NAME";
    static final String K_SINGER = "SINGER_NAME";
    static final String K_ALBUM  = "ALBUM_NAME";
    static final String K_AUTO   = "AUTO_PLAY";
    static final String K_SHOW   = "SHOW_ACTIVITY";

    private KugouBridge() { }

    /** 酷狗是否已安装。 */
    static boolean installed(Context ctx) {
        try {
            ctx.getPackageManager().getPackageInfo(KgAidl.PKG, 0);
            return true;
        } catch (Exception e) { return false; }
    }

    // ------------------------------------------------------------------
    // 点歌
    // ------------------------------------------------------------------

    /**
     * 语音点歌。走 SEARCH_MUSIC，参数精确（不用再拼搜索词）。
     *
     * @param autoPlay true=搜完直接播；false=只打开搜索结果页
     */
    static boolean search(Context ctx, String song, String artist, String album, boolean autoPlay) {
        Bundle b = new Bundle();
        if (!TextUtils.isEmpty(song))   b.putString(K_MUSIC, song);
        if (!TextUtils.isEmpty(artist)) b.putString(K_SINGER, artist);
        if (!TextUtils.isEmpty(album))  b.putString(K_ALBUM, album);
        b.putBoolean(K_AUTO, autoPlay);
        b.putBoolean(K_SHOW, !autoPlay || TextUtils.isEmpty(song) && TextUtils.isEmpty(artist));
        Log.i(TAG, "SEARCH song=" + song + " artist=" + artist + " album=" + album
                + " autoPlay=" + autoPlay);
        return KgAidl.run(ctx, "SEARCH_MUSIC", b);
    }

    // ------------------------------------------------------------------
    // 播放控制（PLAYER_）
    // ------------------------------------------------------------------

    static boolean play(Context ctx)   { return KgAidl.run(ctx, "PLAYER_PLAY", null); }
    static boolean pause(Context ctx)  { return KgAidl.run(ctx, "PLAYER_PAUSE", null); }
    static boolean next(Context ctx)   { return KgAidl.run(ctx, "PLAYER_NEXT", null); }
    static boolean prev(Context ctx)   { return KgAidl.run(ctx, "PLAYER_PREVIOUS", null); }
    static boolean checkPlaying(Context ctx) { return KgAidl.run(ctx, "PLAYER_CHECK_PLAYING", null); }

    // ------------------------------------------------------------------
    // 收藏（LIST_）
    // ------------------------------------------------------------------

    /** 收藏当前播放的歌曲。 */
    static boolean addFavorite(Context ctx) {
        return KgAidl.run(ctx, "LIST_ADD_CURRENT_MUSIC_TO_MY_FAVORITE_LIST", null);
    }

    /** 取消收藏当前曲。 */
    static boolean removeFavorite(Context ctx) {
        return KgAidl.run(ctx, "LIST_REMOVE_CURRENT_MUSIC_TO_MY_FAVORITE_LIST", null);
    }

    /** 切换收藏状态（推荐：不用先查是否已收藏）。 */
    static boolean toggleFavorite(Context ctx) {
        return KgAidl.run(ctx, "LIST_TOGGLE_CURRENT_MUSIC_TO_MY_FAVORITE_LIST", null);
    }

    /** 是否已收藏（返回 null 表示查询失败）。 */
    static Boolean isFavorite(Context ctx) {
        if (!KgAidl.ensure(ctx)) return null;
        Bundle r = KgAidl.exec("LIST_CHECK_CURRENT_MUSIC_IN_MY_FAVORITE_LIST", null);
        if (r == null) return null;
        return r.getBoolean(KgAidl.R_SUCCESS, false);
    }

    // ------------------------------------------------------------------
    // 列表 / 推荐
    // ------------------------------------------------------------------

    /** 播放我的收藏（讯飞侧被拦的说法，这里原生支持）。 */
    static boolean playMyFavorite(Context ctx) {
        return KgAidl.run(ctx, "LIST_PLAY_MY_FAVORITE_SONG", null);
    }

    /** 显示收藏列表页。 */
    static boolean showMyFavorite(Context ctx) {
        return KgAidl.run(ctx, "LIST_SHOW_MY_FAVORITE_SONG", null);
    }

    static boolean playDailyRec(Context ctx)   { return KgAidl.run(ctx, "LIST_PLAY_DAILY_REC", null); }
    static boolean playRecent(Context ctx)     { return KgAidl.run(ctx, "LIST_PLAY_RECENT_PLAY_LIST", null); }
    static boolean playNewSong(Context ctx)    { return KgAidl.run(ctx, "LIST_PLAY_NEW_SONG", null); }
    static boolean playRadio(Context ctx)      { return KgAidl.run(ctx, "LIST_PLAY_RADIO", null); }
    static boolean playGuessLike(Context ctx)  { return KgAidl.run(ctx, "LIST_PLAY_GUESS_LIKE", null); }
    static boolean showPlayingList(Context ctx){ return KgAidl.run(ctx, "LIST_SHOW_PLAYING_LIST", null); }

    /** 播放指定歌单。param 里需要歌单 id；键名待实测确认。 */
    static boolean playSongList(Context ctx, String listId) {
        if (TextUtils.isEmpty(listId)) return false;
        Bundle b = new Bundle();
        b.putString("LIST_ID", listId);
        return KgAidl.run(ctx, "LIST_PLAY_MY_SONG_LIST", b);
    }

    // ------------------------------------------------------------------
    // 应用
    // ------------------------------------------------------------------

    /** 启动/唤到前台，可带自动续播。 */
    static boolean startApp(Context ctx, boolean autoPlay) {
        Bundle b = new Bundle();
        b.putBoolean("AUTO_PLAY", autoPlay);
        boolean ok = KgAidl.run(ctx, "APP_CHECK_FORE", b);
        if (!ok) ok = KgAidl.run(ctx, "APP_RETURN_LAST_STATE", null);
        return ok;
    }

    static boolean exitApp(Context ctx) { return KgAidl.run(ctx, "APP_EXIT", null); }
}
