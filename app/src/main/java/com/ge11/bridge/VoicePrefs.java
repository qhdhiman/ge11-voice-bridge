package com.ge11.bridge;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 「我的口令」：用户自定义的语音口令 → 酷我歌单 ID。
 *
 * <p>存 SharedPreferences（App 私有目录），零权限。
 * 口令文本在 BridgeReceiver 里做去空格包含匹配（长口令优先）。
 */
final class VoicePrefs {

    private static final String FILE = "bridge_cmds";

    private VoicePrefs() { }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** 全部口令：keyword → 酷我 song_list_id。插入有序（LinkedHashMap 语义由 key 排序模拟：口令长的优先）。 */
    static Map<String, String> all(Context ctx) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, ?> e : sp(ctx).getAll().entrySet()) {
            Object v = e.getValue();
            if (v instanceof String && !TextUtils.isEmpty((CharSequence) v))
                out.put(e.getKey(), (String) v);
        }
        return out;
    }

    /** 用当前会话文本匹配自定义口令（去掉空格后 contains）；命中返回歌单 ID，否则 null。 */
    static String matchCustom(Context ctx, String normalizedText) {
        String bestKw = null, bestId = null;
        for (Map.Entry<String, String> e : all(ctx).entrySet()) {
            String kw = e.getKey().replace(" ", "");
            if (!kw.isEmpty() && normalizedText.contains(kw)) {
                // 口令越长优先级越高
                if (bestKw == null || kw.length() > bestKw.length()) {
                    bestKw = kw; bestId = e.getValue();
                }
            }
        }
        return bestId;
    }

    static void put(Context ctx, String keyword, String songListId) {
        if (TextUtils.isEmpty(keyword)) return;
        sp(ctx).edit().putString(keyword.trim(), songListId == null ? "" : songListId.trim()).apply();
    }

    static void remove(Context ctx, String keyword) {
        sp(ctx).edit().remove(keyword).apply();
    }
}
