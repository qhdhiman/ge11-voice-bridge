package com.ge11.bridge;

/**
 * GE11 原车广播协议常量（逆向自固件 APK）。
 *
 * <p>来源：
 * <ul>
 *   <li>发送端 {@code v_Jsbd_VR_GE11.apk}
 *       → {@code com.jsbd.vr.control.ControlCommon}</li>
 *   <li>接收端 {@code 伴听 2.1.85} → {@code cn.com.ecarx.xiaoka.receiver.*}</li>
 * </ul>
 *
 * <p><b>注意</b>：这里只保留语音点歌相关的常量。
 * 方向盘（{@code MUSIC_CTRL}）等通道由酷我自己处理，桥接不参与。
 */
public final class Ge11Protocol {

    /**
     * 讯飞语音点歌。发送方 {@code ControlCommon.playMusicByJsonTOBanTing()}：
     * <pre>
     * Intent i = new Intent("com.jsbd.vr.netmusic");
     * i.addFlags(0x20);              // FLAG_INCLUDE_STOPPED_PACKAGES
     * i.putExtra("value", cmdJson);
     * context.sendBroadcast(i);      // 无 permission，全局广播
     * </pre>
     * 酷我<b>没有</b>注册这个 action，所以必须由桥接接管。
     */
    public static final String ACT_VR_NETMUSIC = "com.jsbd.vr.netmusic";

    /** 语音报文，JSON 字符串。 */
    public static final String EX_VR_VALUE = "value";

    private Ge11Protocol() { }
}
