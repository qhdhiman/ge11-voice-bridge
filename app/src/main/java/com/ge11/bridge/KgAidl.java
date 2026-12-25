package com.ge11.bridge;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.RemoteException;
import android.util.Log;

import com.kugou.auto.proxy.result.Result;

/**
 * 酷狗车机版 AIDL 客户端（手写 Binder 代理，无需引入酷狗 SDK）。
 *
 * <h3>接口事实（逆向 v1.1.7.4 确认）</h3>
 * <pre>
 * 服务：com.kugou.auto.proxy.AutoSdkAIDLRemoteService
 * action：android.intent.action.AutoSdkAIDLRemoteService
 * exported=true，无 permission（local 版是 false，走不通）
 *
 * IKgAutoInterface（descriptor: com.kugou.auto.proxy.IKgAutoInterface）
 *   TRANSACTION_executeAction          = 1  (String action, Bundle param) -> Bundle
 *   TRANSACTION_addEventListener       = 2  (IEventListener)
 *   TRANSACTION_removeEventListener    = 3
 *   （注：接口声明顺序是 add/execute/remove，但事务码以 Stub 常量优先：
 *     executeAction=1, addEventListener=2, removeEventListener=3）
 * </pre>
 *
 * <h3>门禁：先 APP_CHECK 握手</h3>
 * executeAction("APP_CHECK", {APP_ID, APP_KEY, "android.intent.action.KgAutoSdk.VersionCode"})
 * 通过后服务端把调用者包名加入白名单，后续 executeAction 才可用。
 *
 * <p>凭据由 SecretKeyUtil 的纯本地算法生成（不联网）：
 * <pre>
 * key = md5("kgautosdkkey")           -> ea800fdddfb4693b8455763240abf89b
 * AES key = key[0:16], iv = key[16:32]
 * cipher = AES-CBC-PKCS5(appId, key[0:16], key[16:32])
 * appKey = md5( new String(cipher, "ISO8859-1") )      // getBytes() 默认 UTF-8
 * 唯一限制：appId != md5("kgtest")
 * </pre>
 *
 * <p><b>注意这里有个坑</b>：SecretKeyUtil.encrypt() 把 AES 密文字节用
 * ISO8859-1 转成 Java String，随后 md5(String) 调用无参 getBytes()（UTF-8）。
 * 密文里 >0x7F 的字节按 UTF-8 会变成两个字节，所以不能直接 md5 原始密文。
 * 之前误算成 md5(rawCipher) = d7c344...，服务端 APP_CHECK 一直返回
 * "check appId/appKey fail"。
 * 正确值：ge11bridge → 37732e691e948032ead8913661964dc7
 */
final class KgAidl {

    private static final String TAG = "KgAidl";

    /** 界面反馈回调：每次指令执行成功后回调（在后台线程，UI 需自行切回主线程）。 */
    interface Callback {
        void onResult(String action, boolean ok, String message);
    }

    static volatile Callback callback;

    /** 当前正在处理的语音文本（供界面底栏反馈显示）；由 BridgeReceiver.dispatch 设置。 */
    static volatile String lastPhrase = "";

    static void setPhrase(String phrase) {
        if (phrase != null) lastPhrase = phrase;
    }

    static final String PKG   = "com.kugou.android.auto";
    static final String CLS   = "com.kugou.auto.proxy.AutoSdkAIDLRemoteService";
    static final String ACT   = "android.intent.action.AutoSdkAIDLRemoteService";
    static final String DESC  = "com.kugou.auto.proxy.IKgAutoInterface";

    static final int TX_EXECUTE    = 1;
    static final int TX_ADD_LISTEN = 2;
    static final int TX_RM_LISTEN  = 3;

    static final String APP_ID  = "ge11bridge";
    static final String APP_KEY = "37732e691e948032ead8913661964dc7";
    static final String KEY_VERSION = "android.intent.action.KgAutoSdk.VersionCode";
    static final int SDK_VERSION = 22;   // 必须 >= sSdkWarnVersionCode(0x16)

    // ---- 返回值键 ----
    static final String R_SUCCESS = "EXECUTE_SUCCESS";
    static final String R_MSG     = "EXECUTE_ERROR_MSG";
    static final String R_CODE    = "EXECUTE_ERROR_CODE";
    /** 成功结果的载荷：Result 子类（VoidResult/BooleanResult/...）。 */
    static final String R_ACTION_RESULT = "EXECUTE_ACTION_RESULT";

    /** 已连接的 Binder。 */
    private static IBinder binder;
    private static boolean bound;
    private static boolean handshaked;
    /** 供 unbind 使用（Service 回调里拿不到原始 context）。 */
    private static Context appCtx;

    /**
     * 空闲自动解绑。
     *
     * <p>Binder 绑定本身不耗 CPU、不阻止休眠，但保持连接会让酷狗的服务进程
     * 常驻（系统不会回收被绑定的服务），对内存有限的 GE11 车机是浪费。
     *
     * <p>策略：每次调用成功后重置计时器，{@link #IDLE_UNBIND_MS} 内无新调用
     * 则解绑。5 秒足够覆盖"连说两句"的场景（如"播放晴天"→"下一首"），
     * 又不至于长时间占着。
     */
    static final long IDLE_UNBIND_MS = 5000;
    private static final Handler idleHandler = new Handler(Looper.getMainLooper());
    private static final Runnable idleUnbind = () -> {
        synchronized (KgAidl.class) {
            if (bound) {
                Log.i(TAG, "idle " + IDLE_UNBIND_MS + "ms, unbinding");
                doUnbind();
            }
        }
    };

    /** 重置空闲计时器。任何一次成功调用后都要调。 */
    private static void touchIdle() {
        idleHandler.removeCallbacks(idleUnbind);
        idleHandler.postDelayed(idleUnbind, IDLE_UNBIND_MS);
    }

    private KgAidl() { }

    // ------------------------------------------------------------------
    // 连接与握手
    // ------------------------------------------------------------------

    /**
     * 确保已连接并握手。
     *
     * <p>bindService 是异步的：首次调用时 binder 还没回来。这里最多等
     * {@link #BIND_WAIT_MS}，避免"第一条语音指令丢失"。
     *
     * <p>注意：不要在主线程（BroadcastReceiver.onReceive）里死等——
     * 桥接的 Receiver 是 goAsync 之外同步执行，但 bindService 回调走主线程
     * Looper，所以只能在 onReceive 里传入的 Handler 上等待。
     * 实际做法：bind 之后在 onReceive 里延迟重试（见 BridgeReceiver）。
     */
    static final long BIND_WAIT_MS = 800;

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
            // 给 onServiceConnected 一点时间（它在主线程排队，我们可能也在主线程）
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

    /** 异步预连接：在应用启动/收到广播时先热一下，避免首条指令慢。 */
    static void warmUp(final Context ctx) {
        new Thread(() -> { try { ensure(ctx); } catch (Throwable ignore) { } }).start();
    }

    private static final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            binder = b;
            Log.i(TAG, "connected: " + n);
        }
        @Override public void onServiceDisconnected(ComponentName n) {
            binder = null; handshaked = false;
            Log.w(TAG, "disconnected");
        }
    };

    /** APP_CHECK 握手：成功后本包名进入服务端白名单。 */
    private static boolean handshake() {
        Bundle p = new Bundle();
        p.putString("APP_ID", APP_ID);
        p.putString("APP_KEY", APP_KEY);
        p.putInt(KEY_VERSION, SDK_VERSION);
        Bundle r = exec("APP_CHECK", p);
        boolean ok = r != null && r.getBoolean(R_SUCCESS, false);
        Log.i(TAG, "handshake -> " + ok + (r == null ? " (null)" : " msg=" + r.getString(R_MSG)));
        if (!ok) doUnbind();   // 握手失败不必占着连接
        return ok;
    }

    // ------------------------------------------------------------------
    // 核心调用
    // ------------------------------------------------------------------

    /** 调用 executeAction。返回 null 表示通信失败。 */
    static Bundle exec(String action, Bundle param) {
        IBinder b = binder;
        if (b == null) return null;
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESC);
            data.writeString(action);
            // AIDL 对可能为 null 的 Parcelable 参数写 1 表示非 null；Bundle 内部
            // 自带 "长度0=空Bundle"，所以传 null 时要显式写 0，服务端读到的就是 null。
            if (param != null) {
                data.writeInt(1);
                param.writeToParcel(data, 0);
            } else {
                data.writeInt(0);
            }
            boolean ok = b.transact(TX_EXECUTE, data, reply, 0);
            if (!ok) { Log.w(TAG, "transact false: " + action); return null; }
            reply.readException();
            if (reply.readInt() == 0) return null;
            Bundle b0 = Bundle.CREATOR.createFromParcel(reply);
            // 关键：从 Parcel 直接创建的 Bundle 默认使用引导类加载器，
            // 反序列化 com.kugou.auto.proxy.result.* 会 ClassNotFoundException。
            // 必须显式指定桥接自己的类加载器。
            b0.setClassLoader(KgAidl.class.getClassLoader());
            return b0;
        } catch (Throwable t) {
            Log.e(TAG, "exec failed: " + action, t);
            return null;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    /**
     * 执行并返回是否成功。
     * 服务端统一用 EXECUTE_SUCCESS 表示业务成功。
     */
    static boolean run(Context ctx, String action, Bundle param) {
        if (!ensure(ctx)) {
            Log.w(TAG, "not ready, skip " + action);
            notifyResult(action, false, "播放器服务未就绪");
            return false;
        }
        Bundle r = exec(action, param);
        if (r == null) {
            touchIdle();
            notifyResult(action, false, "播放器无响应");
            return false;
        }
        boolean ok = false;
        String failMsg = null;
        try {
            ok = r.getBoolean(R_SUCCESS, false);

            // 注意：酷狗成功时返回的 Bundle 里【没有】EXECUTE_SUCCESS，
            // 只有 EXECUTE_ACTION_RESULT（Result 的 Parcelable 子类）。
            // 只有错误分支才会带 EXECUTE_SUCCESS=false。
            if (!ok && r.containsKey(R_ACTION_RESULT)) {
                Parcelable p = r.getParcelable(R_ACTION_RESULT);
                if (p instanceof Result) {
                    Result res = (Result) p;
                    ok = res.isSuccess();
                    if (!ok) {
                        failMsg = res.getErrorMsg();
                        Log.w(TAG, action + " fail: " + failMsg
                                + " code=" + res.getErrorCode());
                    }
                }
            }
            if (!ok && !r.containsKey(R_ACTION_RESULT)) {
                if (r.size() == 0) {
                    // 异步动作（如 SEARCH_MUSIC）成功时不回数据，空 Bundle 视为已受理
                    ok = true;
                } else {
                    failMsg = r.getString(R_MSG);
                    Log.w(TAG, action + " fail: " + failMsg
                            + " code=" + r.getInt(R_CODE, -1));
                }
            }
        } catch (Throwable t) {
            // 返回 Bundle 里可能带其他 Parcelable，解析失败不能把语音线程打死
            Log.w(TAG, action + " result parse failed: " + t);
            ok = false;
            failMsg = "结果解析失败";
        }
        if (ok) Log.i(TAG, action + " ok");
        notifyResult(action, ok, failMsg);
        touchIdle();          // 用完开始计时，5s 空闲后自动解绑
        return ok;
    }

    private static void notifyResult(String action, boolean ok, String msg) {
        notifyUi(action, ok, msg);
    }

    /** 供酷狗/路路/酷我路由共用：把执行结果反馈给界面底栏（无界面时为空操作）。 */
    static void notifyUi(String action, boolean ok, String msg) {
        Callback c = callback;
        if (c == null) return;
        try { c.onResult(action, ok, msg); } catch (Throwable ignore) { }
    }

    /** 立即解绑（含取消空闲计时）。 */
    static void unbind() {
        idleHandler.removeCallbacks(idleUnbind);
        synchronized (KgAidl.class) { doUnbind(); }
    }

    private static void doUnbind() {
        idleHandler.removeCallbacks(idleUnbind);
        try {
            if (bound) appCtx.unbindService(conn);
        } catch (Throwable ignore) { }
        bound = false; handshaked = false; binder = null;
        Log.i(TAG, "unbound");
    }
}
