package com.ge11.bridge;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.util.Log;

import org.json.JSONObject;

/**
 * 路路音乐 v1.1（com.lulumusic.car）AIDL 客户端（手写 Binder 代理，无需引入 AIDL 生成代码）。
 *
 * <p>服务端契约（路路音乐 v1.1 / versionCode 43）：
 * <pre>
 * Service    : com.lulumusic.car.voice.LuluVoiceService（exported=true，与主进程同进程）
 * action     : com.lulumusic.car.action.LULU_VOICE_SERVICE
 * interface  : com.lulumusic.car.voice.ILuluVoice
 * descriptor : com.lulumusic.car.voice.ILuluVoice
 * 唯一方法   : String execute(String action, String paramsJson)   // transaction code = 1
 * 返回值     : 永远为合法 JSON：
 *              {"success":true,"code":0,"message":"ok","data":{...}}
 *              {"success":false,"code":错误码,"message":"中文原因"}
 * </pre>
 *
 * <p>和 KgAidl 一样：绑定后 5 秒无新指令自动解绑，不常驻占用路路服务进程。
 */
final class LuluBridge {

    private static final String TAG = "LuluBridge";

    static final String PKG  = "com.lulumusic.car";
    static final String CLS  = "com.lulumusic.car.voice.LuluVoiceService";
    static final String ACT  = "com.lulumusic.car.action.LULU_VOICE_SERVICE";
    static final String DESC = "com.lulumusic.car.voice.ILuluVoice";
    static final int TX_EXECUTE = 1;

    // ---- action 常量（与服务端 LuluVoiceService 一致）----
    static final String A_PING                      = "PING";
    static final String A_SEARCH_MUSIC              = "SEARCH_MUSIC";
    static final String A_PLAYER_NEXT               = "PLAYER_NEXT";
    static final String A_PLAYER_PREVIOUS           = "PLAYER_PREVIOUS";
    static final String A_PLAYER_PAUSE              = "PLAYER_PAUSE";
    static final String A_PLAYER_PLAY               = "PLAYER_PLAY";
    static final String A_PLAYER_TOGGLE             = "PLAYER_TOGGLE";
    static final String A_FAVORITE_ADD              = "FAVORITE_ADD";
    static final String A_FAVORITE_REMOVE           = "FAVORITE_REMOVE";
    static final String A_LIST_PLAY_FAVORITE        = "LIST_PLAY_MY_FAVORITE_SONG";
    static final String A_LIST_PLAY_DAILY_REC       = "LIST_PLAY_DAILY_REC";
    static final String A_LIST_PLAY_NEW_SONG        = "LIST_PLAY_NEW_SONG";
    static final String A_LIST_PLAY_RECENT          = "LIST_PLAY_RECENT_PLAY_LIST";
    static final String A_LIST_SHOW_PLAYING_LIST    = "LIST_SHOW_PLAYING_LIST";
    static final String A_LIST_PLAY_RADIO           = "LIST_PLAY_RADIO";
    static final String A_APP_EXIT                  = "APP_EXIT";
    static final String A_GET_STATE                 = "GET_STATE";

    private static final long BIND_WAIT_MS = 900;
    private static final long IDLE_UNBIND_MS = 5000;

    private static IBinder binder;
    private static boolean bound;
    private static boolean handshaked;
    private static Context appCtx;

    private static final Handler idleHandler = new Handler(Looper.getMainLooper());
    private static final Runnable idleUnbind = new Runnable() {
        @Override public void run() {
            synchronized (LuluBridge.class) {
                if (bound) {
                    Log.i(TAG, "idle " + IDLE_UNBIND_MS + "ms, unbinding");
                    doUnbind();
                }
            }
        }
    };

    private LuluBridge() { }

    static boolean installed(Context ctx) {
        try { ctx.getPackageManager().getPackageInfo(PKG, 0); return true; }
        catch (Exception e) { return false; }
    }

    private static void touchIdle() {
        idleHandler.removeCallbacks(idleUnbind);
        idleHandler.postDelayed(idleUnbind, IDLE_UNBIND_MS);
    }

    // ------------------------------------------------------------------
    // 连接与握手（PING）
    // ------------------------------------------------------------------

    static synchronized boolean ensure(Context ctx) {
        if (binder != null && binder.isBinderAlive() && handshaked) return true;
        if (!bound) {
            try {
                Intent i = new Intent(ACT);
                i.setComponent(new ComponentName(PKG, CLS));
                appCtx = ctx.getApplicationContext();
                bound = appCtx.bindService(i, conn, Context.BIND_AUTO_CREATE);
                Log.i(TAG, "bindService -> " + bound);
            } catch (Throwable t) {
                Log.e(TAG, "bind failed", t);
                return false;
            }
            if (binder == null) {
                try { Thread.sleep(BIND_WAIT_MS); } catch (InterruptedException ignore) { }
            }
        }
        if (binder == null) {
            Log.w(TAG, "binder not ready after bind");
            return false;
        }
        if (!handshaked) handshaked = handshake();
        return handshaked;
    }

    private static final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            binder = b;
            Log.i(TAG, "connected: " + n);
        }
        @Override public void onServiceDisconnected(ComponentName n) {
            binder = null; handshaked = false; bound = false;
            Log.w(TAG, "disconnected");
        }
    };

    private static boolean handshake() {
        String raw = exec(A_PING, "{}");
        boolean ok = false;
        String msg = null;
        if (raw != null) {
            try {
                JSONObject o = new JSONObject(raw);
                ok = o.optBoolean("success", false);
                msg = o.optString("message", "");
            } catch (Throwable t) {
                msg = "返回不是合法 JSON";
            }
        }
        Log.i(TAG, "handshake -> " + ok + (raw == null ? " (no reply)" : ""));
        if (!ok) {
            Log.w(TAG, "handshake fail: " + msg);
            doUnbind();
        }
        return ok;
    }

    private static void doUnbind() {
        idleHandler.removeCallbacks(idleUnbind);
        try {
            if (bound && appCtx != null) appCtx.unbindService(conn);
        } catch (Throwable ignore) { }
        bound = false; handshaked = false; binder = null;
        Log.i(TAG, "unbound");
    }

    // ------------------------------------------------------------------
    // 核心调用
    // ------------------------------------------------------------------

    /** 调用 execute(String action, String paramsJson)。返回 null 表示 Binder 通信失败。 */
    static String exec(String action, String paramsJson) {
        IBinder b = binder;
        if (b == null) return null;
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESC);
            data.writeString(action);
            data.writeString(paramsJson == null ? "{}" : paramsJson);
            boolean ok = b.transact(TX_EXECUTE, data, reply, 0);
            if (!ok) { Log.w(TAG, "transact false: " + action); return null; }
            reply.readException();
            return reply.readString();
        } catch (RemoteException e) {
            Log.w(TAG, "remote exception: " + action, e);
            return null;
        } catch (Throwable t) {
            Log.w(TAG, "exec failed: " + action, t);
            return null;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    /**
     * 执行一个路路命令并解析统一返回 JSON。
     *
     * @return true 表示服务端 success=true。
     */
    static boolean run(Context ctx, String action, String paramsJson) {
        if (!installed(ctx)) {
            notifyUi(action, false, "未安装路路音乐");
            return false;
        }
        if (!ensure(ctx)) {
            Log.w(TAG, "not ready, skip " + action);
            notifyUi(action, false, "路路音乐服务未就绪");
            return false;
        }
        String raw = exec(action, paramsJson);
        if (raw == null) {
            Log.w(TAG, action + " no reply");
            notifyUi(action, false, "路路音乐无响应");
            touchIdle();
            return false;
        }
        boolean ok = false;
        String msg = null;
        int code = -1;
        try {
            JSONObject o = new JSONObject(raw);
            ok = o.optBoolean("success", false);
            code = o.optInt("code", -1);
            msg = o.optString("message", "");
            if (ok) {
                String data = o.optString("data", "");
                Log.i(TAG, action + " ok" + (data.length() > 0 && !"null".equals(data) ? " data=" + data : ""));
            } else {
                Log.w(TAG, action + " fail: " + msg + " code=" + code);
            }
        } catch (Throwable t) {
            Log.w(TAG, action + " result parse failed: " + raw, t);
            ok = false;
            msg = "返回解析失败";
        }
        notifyUi(action, ok, ok ? null : (msg == null || msg.length() == 0 ? "code=" + code : msg));
        touchIdle();
        return ok;
    }

    /** 借助酷狗桥接已有的界面回调通道，把路路执行结果反馈给 v2 界面底部状态栏。 */
    private static void notifyUi(String action, boolean ok, String msg) {
        KgAidl.notifyUi(action, ok, msg);
    }

    // ------------------------------------------------------------------
    // 语义化封装
    // ------------------------------------------------------------------

    static boolean search(Context ctx, String song, String artist, String album, boolean autoPlay) {
        try {
            JSONObject p = new JSONObject();
            p.put("song", song == null ? "" : song);
            p.put("artist", artist == null ? "" : artist);
            p.put("album", album == null ? "" : album);
            p.put("autoPlay", autoPlay);
            return run(ctx, A_SEARCH_MUSIC, p.toString());
        } catch (Throwable t) {
            Log.w(TAG, "build search params failed", t);
            return false;
        }
    }

    static boolean play(Context ctx)    { return run(ctx, A_PLAYER_PLAY, "{}"); }
    static boolean pause(Context ctx)   { return run(ctx, A_PLAYER_PAUSE, "{}"); }
    static boolean toggle(Context ctx)  { return run(ctx, A_PLAYER_TOGGLE, "{}"); }
    static boolean next(Context ctx)    { return run(ctx, A_PLAYER_NEXT, "{}"); }
    static boolean prev(Context ctx)    { return run(ctx, A_PLAYER_PREVIOUS, "{}"); }

    static boolean addFavorite(Context ctx)    { return run(ctx, A_FAVORITE_ADD, "{}"); }
    static boolean removeFavorite(Context ctx) { return run(ctx, A_FAVORITE_REMOVE, "{}"); }

    static boolean playMyFavorite(Context ctx) { return run(ctx, A_LIST_PLAY_FAVORITE, "{}"); }
    static boolean playDailyRec(Context ctx)   { return run(ctx, A_LIST_PLAY_DAILY_REC, "{}"); }
    static boolean playNewSong(Context ctx)    { return run(ctx, A_LIST_PLAY_NEW_SONG, "{}"); }
    static boolean playRecent(Context ctx)     { return run(ctx, A_LIST_PLAY_RECENT, "{}"); }
    static boolean playRadio(Context ctx)      { return run(ctx, A_LIST_PLAY_RADIO, "{}"); }
    static boolean showPlayingList(Context ctx){ return run(ctx, A_LIST_SHOW_PLAYING_LIST, "{}"); }
    static boolean exitApp(Context ctx)        { return run(ctx, A_APP_EXIT, "{}"); }
    static boolean getState(Context ctx)       { return run(ctx, A_GET_STATE, "{}"); }
}
