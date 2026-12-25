package com.ge11.bridge;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.util.Log;

/**
 * 酷我车机版（cn.kuwo.kwmusiccar）Intent 契约封装。
 *
 * <p>酷我没有 AIDL 公开接口，走 Intent：
 * <pre>
 * 静态（WelcomeActivity 的 intent-filter，进程不在也能拉起）：
 *   SEARCH_MUSIC / STARTAPP / OPEN_FAVORITE_MUSIC / RANDOM_PLAY_MUSIC
 *   / vip.PLAY_ALL_MUSIC / SEARCH_AND_PLAY_MUSIC_BY_SONGLISTID
 * 动态（registerCarPlayReceiver，酷我进程活着才有）：
 *   COLLECT_MUSIC / OPEN_LYRICS / OPEN|CLOSE_DESKLYRIC / OPEN_PLAYING_LIST
 *   / EXITAPP / KWPLAY_SETTING
 * 媒体键：android.intent.action.MEDIA_BUTTON → cn.kuwo.kwmusiccar.MediaButtonReceiver
 * </pre>
 *
 * <p>{@code kuwo_key} 由原包 {@code check_key=false} 失效，传值仅作兼容。
 */
final class KuwoBridge {

    private static final String TAG = "KuwoBridge";

    static final String PKG = "cn.kuwo.kwmusiccar";
    static final String CLS_WELCOME = "cn.kuwo.kwmusiccar.WelcomeActivity";
    static final String CLS_MEDIA = "cn.kuwo.kwmusiccar.MediaButtonReceiver";

    // ---- 静态 action ----
    static final String A_STARTAPP   = "cn.kuwo.kwmusicauto.action.STARTAPP";
    static final String A_PLAY       = "cn.kuwo.kwmusicauto.action.PLAY_MUSIC";
    static final String A_SEARCH     = "cn.kuwo.kwmusicauto.action.SEARCH_MUSIC";
    static final String A_ALBUM      = "cn.kuwo.kwmusicauto.action.PLAY_ALBUM";
    static final String A_RANDOM     = "cn.kuwo.kwmusicauto.action.RANDOM_PLAY_MUSIC";
    static final String A_FAVORITE   = "cn.kuwo.kwmusicauto.action.OPEN_FAVORITE_MUSIC";
    static final String A_PLAYALL    = "cn.kuwo.kwmusicauto.action.vip.PLAY_ALL_MUSIC";
    static final String A_SONGLIST   = "cn.kuwo.kwmusicauto.action.SEARCH_AND_PLAY_MUSIC_BY_SONGLISTID";

    // ---- 动态 action ----
    static final String A_EXITAPP     = "cn.kuwo.kwmusicauto.action.EXITAPP";
    static final String A_COLLECT     = "cn.kuwo.kwmusicauto.action.COLLECT_MUSIC";
    static final String A_LYRICS      = "cn.kuwo.kwmusicauto.action.OPEN_LYRICS";
    static final String A_DESK_ON     = "cn.kuwo.kwmusicauto.action.OPEN_DESKLYRIC";
    static final String A_DESK_OFF    = "cn.kuwo.kwmusicauto.action.CLOSE_DESKLYRIC";
    static final String A_PLAYLIST    = "cn.kuwo.kwmusicauto.action.OPEN_PLAYING_LIST";
    static final String A_SETTING     = "cn.kuwo.kwmusicauto.action.KWPLAY_SETTING";

    // ---- extra ----
    static final String E_NAME   = "name";
    static final String E_SINGER = "singer";
    static final String E_ALBUM  = "album";
    static final String E_KEY    = "kuwo_key";
    static final String E_COLLECT = "COLLECT";
    static final String E_SETKEY  = "setting_strKey";
    static final String E_SETVAL  = "setting_value";
    static final String E_SONGLIST = "song_list_id";
    static final String SK_EFFECT  = "key_sound_effect";
    static final String SK_QUALITY = "music_quality_when_play";

    static final int EFFECT_OFF = 0, EFFECT_3D = 1, EFFECT_BASS = 2, EFFECT_VOCAL = 3;
    static final int QUALITY_AUTO = 0, QUALITY_STD = 1, QUALITY_HQ = 2;

    private static final String CHANNEL_KEY = "B_jiakong_vh";

    private KuwoBridge() { }

    static boolean installed(Context ctx) {
        try { ctx.getPackageManager().getPackageInfo(PKG, 0); return true; }
        catch (Exception e) { return false; }
    }

    // ------------------------------------------------------------------

    static boolean searchAndPlay(Context ctx, String song, String artist,
                                 String album, boolean autoPlay) {
        if (!installed(ctx)) { Log.w(TAG, "kuwo not installed"); return false; }
        if (TextUtils.isEmpty(song) && TextUtils.isEmpty(artist) && TextUtils.isEmpty(album))
            return play(ctx, autoPlay);
        Intent i = new Intent(A_SEARCH);
        i.setComponent(new ComponentName(PKG, CLS_WELCOME));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (!TextUtils.isEmpty(song))   i.putExtra(E_NAME, song);
        if (!TextUtils.isEmpty(artist)) i.putExtra(E_SINGER, artist);
        if (!TextUtils.isEmpty(album))  i.putExtra(E_ALBUM, album);
        i.putExtra(E_KEY, CHANNEL_KEY);
        Log.i(TAG, "search song=" + song + " artist=" + artist + " autoPlay=" + autoPlay);
        return start(ctx, i);
    }

    static boolean play(Context ctx, boolean autoPlay) {
        if (!installed(ctx)) return false;
        Intent i = new Intent(A_STARTAPP);
        i.setComponent(new ComponentName(PKG, CLS_WELCOME));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra("auto_play", autoPlay);
        i.putExtra(E_KEY, CHANNEL_KEY);
        return start(ctx, i);
    }

    static boolean favorite(Context ctx) {
        if (!installed(ctx)) return false;
        Intent i = new Intent(A_FAVORITE);
        i.setComponent(new ComponentName(PKG, CLS_WELCOME));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(E_KEY, CHANNEL_KEY);
        return start(ctx, i);
    }

    static boolean random(Context ctx) {
        if (!installed(ctx)) return false;
        Intent i = new Intent(A_RANDOM);
        i.setComponent(new ComponentName(PKG, CLS_WELCOME));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(E_KEY, CHANNEL_KEY);
        return start(ctx, i);
    }

    static boolean playAll(Context ctx) {
        if (!installed(ctx)) return false;
        Intent i = new Intent(A_PLAYALL);
        i.setComponent(new ComponentName(PKG, CLS_WELCOME));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(E_KEY, CHANNEL_KEY);
        return start(ctx, i);
    }

    static boolean playSongList(Context ctx, String id) {
        if (!installed(ctx) || TextUtils.isEmpty(id)) return false;
        Intent i = new Intent(A_SONGLIST);
        i.setComponent(new ComponentName(PKG, CLS_WELCOME));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        i.putExtra(E_SONGLIST, id);
        i.putExtra(E_KEY, CHANNEL_KEY);
        Log.i(TAG, "playSongList id=" + id);
        return start(ctx, i);
    }

    // ---- 动态 action ----

    static boolean sendRuntime(Context ctx, String action, String boolKey, Boolean boolVal,
                               String setKey, Integer setVal) {
        if (!installed(ctx)) return false;
        Intent i = new Intent(action);
        i.setPackage(PKG);
        if (boolKey != null && boolVal != null) i.putExtra(boolKey, boolVal.booleanValue());
        if (setKey != null) {
            i.putExtra(E_SETKEY, setKey);
            if (setVal != null) i.putExtra(E_SETVAL, setVal.intValue());
        }
        i.putExtra(E_KEY, CHANNEL_KEY);
        Log.i(TAG, "runtime action=" + action);
        try { ctx.sendBroadcast(i); return true; }
        catch (Exception e) { Log.e(TAG, "runtime action failed", e); return false; }
    }

    static boolean collectCurrent(Context ctx, boolean add) {
        return sendRuntime(ctx, A_COLLECT, E_COLLECT, Boolean.valueOf(add), null, null);
    }
    static boolean openLyrics(Context ctx) { return sendRuntime(ctx, A_LYRICS, null, null, null, null); }
    static boolean deskLyric(Context ctx, boolean on) {
        return sendRuntime(ctx, on ? A_DESK_ON : A_DESK_OFF, null, null, null, null);
    }
    static boolean openPlayingList(Context ctx) { return sendRuntime(ctx, A_PLAYLIST, null, null, null, null); }
    static boolean exitApp(Context ctx) { return sendRuntime(ctx, A_EXITAPP, null, null, null, null); }
    static boolean setSoundEffect(Context ctx, int id) {
        return sendRuntime(ctx, A_SETTING, null, null, SK_EFFECT, Integer.valueOf(id));
    }
    static boolean setPlayQuality(Context ctx, int id) {
        return sendRuntime(ctx, A_SETTING, null, null, SK_QUALITY, Integer.valueOf(id));
    }

    static boolean sendMediaKey(Context ctx, int keyCode) {
        if (!installed(ctx)) return false;
        Intent i = new Intent(Intent.ACTION_MEDIA_BUTTON);
        i.setComponent(new ComponentName(PKG, CLS_MEDIA));
        i.putExtra(Intent.EXTRA_KEY_EVENT,
                new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, keyCode));
        i.putExtra(E_KEY, CHANNEL_KEY);
        Log.i(TAG, "sendMediaKey keyCode=" + keyCode);
        try { ctx.sendBroadcast(i); return true; }
        catch (Exception e) { Log.e(TAG, "sendMediaKey failed", e); return false; }
    }

    static boolean pause(Context ctx) {
        return sendMediaKey(ctx, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE);
    }

    // ------------------------------------------------------------------

    private static boolean start(Context ctx, Intent i) {
        try { ctx.startActivity(i); return true; }
        catch (Exception e) { Log.e(TAG, "start failed: " + i.getAction(), e); return false; }
    }

    /**
     * 酷我进程是否存活（动态注册的接收器需要进程活着）。
     * API 19 上 getRunningAppProcesses 可见全部进程。
     */
    static boolean alive(Context ctx) {
        try {
            android.app.ActivityManager am =
                    (android.app.ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return true;
            java.util.List<android.app.ActivityManager.RunningAppProcessInfo> ps =
                    am.getRunningAppProcesses();
            if (ps == null || ps.isEmpty()) return true;
            for (android.app.ActivityManager.RunningAppProcessInfo p : ps) {
                if (p.processName != null && p.processName.startsWith(PKG)) return true;
            }
            return false;
        } catch (Throwable ignore) { return true; }
    }
}
