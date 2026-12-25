package com.ge11.bridge;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 默认语音接收播放器设置。
 *
 * <p>不带「酷我」「路路」前缀的语音指令，默认发给这里选定的播放器。
 * 默认仍为酷狗，保持旧行为不变。
 */
final class PlayerPrefs {

    static final String KUGOU = "kugou";
    static final String KUWO  = "kuwo";
    static final String LULU  = "lulu";

    private static final String FILE = "bridge_settings";
    private static final String KEY_DEFAULT = "default_player";

    private PlayerPrefs() { }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /**
     * 生效的默认播放器：优先保存的偏好；若所选播放器未安装，
     * 按 酷狗 → 路路 → 酷我 顺序回落到已安装的播放器；都没装才返回偏好值。
     */
    static String getDefault(Context ctx) {
        String v;
        try { v = sp(ctx).getString(KEY_DEFAULT, KUGOU); }
        catch (Throwable t) { v = KUGOU; }
        if (!isValid(v)) v = KUGOU;
        if (installed(ctx, v)) return v;
        String[] fallback = {KUGOU, LULU, KUWO};
        for (String c : fallback) {
            if (installed(ctx, c)) return c;
        }
        return v;
    }

    /** 原始保存值（不校验是否已安装，仅用于设置页展示排查）。 */
    static String getRaw(Context ctx) {
        try { return sp(ctx).getString(KEY_DEFAULT, KUGOU); } catch (Throwable t) { return KUGOU; }
    }

    static void setDefault(Context ctx, String v) {
        if (!isValid(v)) return;
        sp(ctx).edit().putString(KEY_DEFAULT, v).commit();
    }

    static boolean isValid(String v) {
        return KUGOU.equals(v) || KUWO.equals(v) || LULU.equals(v);
    }

    static boolean installed(Context ctx, String v) {
        if (KUGOU.equals(v)) return KugouBridge.installed(ctx);
        if (KUWO.equals(v))  return KuwoBridge.installed(ctx);
        if (LULU.equals(v))  return LuluBridge.installed(ctx);
        return false;
    }

    static String label(String v) {
        if (KUWO.equals(v)) return "酷我音乐";
        if (LULU.equals(v)) return "路路音乐";
        return "酷狗音乐";
    }
}
