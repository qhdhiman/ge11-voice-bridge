package com.ge11.bridge;

import android.text.TextUtils;
import android.util.Log;

import org.json.JSONObject;

/**
 * 讯飞语音报文解析。
 *
 * <p>报文体来自 v_Jsbd_VR_GE11 的 {@code VoiceMusic.MusicToJosn()}：
 * <pre>
 * {"rawText":"我想听周杰伦的晴天","operation":"play","song":"晴天",
 *  "artist":"周杰伦","album":"","command":"play","category":"","source":""}
 * </pre>
 */
final class VoiceJson {

    private static final String TAG = "VoiceJson";

    private VoiceJson() { }

    static Voice parse(String json) {
        if (TextUtils.isEmpty(json)) return null;
        try {
            JSONObject o = new JSONObject(json);
            Voice v = new Voice();
            v.song    = o.optString("song", "");
            v.artist  = o.optString("artist", "");
            v.album   = o.optString("album", "");
            v.command = o.optString("command", "");
            if (TextUtils.isEmpty(v.command)) v.command = o.optString("operation", "");
            if (TextUtils.isEmpty(v.command)) v.command = "play";
            v.rawText = o.optString("rawText", "");
            v.category = o.optString("category", "");
            return v;
        } catch (Exception e) {
            Log.w(TAG, "parse failed: " + json, e);
            return null;
        }
    }

    /** 语音报文实体。 */
    static final class Voice {
        String song = "";
        String artist = "";
        String album = "";
        String command = "play";
        String rawText = "";
        String category = "";

        /** 三要素全空 = 不是点歌句。 */
        boolean isEmpty() {
            return TextUtils.isEmpty(song) && TextUtils.isEmpty(artist) && TextUtils.isEmpty(album);
        }

        /** command=="search" 时只搜不播。 */
        boolean autoPlay() {
            return !"search".equals(command);
        }

        @Override public String toString() {
            return "Voice{song=" + song + ", artist=" + artist + ", album=" + album
                    + ", cmd=" + command + ", raw=" + rawText + "}";
        }
    }
}
