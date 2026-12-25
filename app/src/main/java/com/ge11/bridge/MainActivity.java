package com.ge11.bridge;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * v2 界面：语音指令手册。
 *
 * <p>设计目标：
 * 1) 美观：深色车机风格、圆角卡片、分色分区；
 * 2) 把《语音指令说明》做成可交互的指令清单：用户看界面就知道有哪些口令，
 *    点按任意指令卡片即通过 {@link Ge11Protocol#ACT_VR_NETMUSIC} 广播直接执行
 *    （与讯飞语音走同一条路由，不绕过 BridgeReceiver）。
 */
public class MainActivity extends Activity {

    // ---- 配色 ----
    private static final int C_BG        = 0xFF0B1218;
    private static final int C_HEADER    = 0xFF0F1B24;
    private static final int C_CARD      = 0xFF13202A;
    private static final int C_CARD_EDGE = 0xFF203545;
    private static final int C_CARD_DOWN = 0xFF1B3341;
    private static final int C_TEXT      = 0xFFEAF2F8;
    private static final int C_SUB       = 0xFF8FA3B5;
    private static final int C_DIM       = 0xFF5F7486;
    private static final int C_CYAN      = 0xFF2EC4DD;
    private static final int C_AMBER     = 0xFFFFB84D;
    private static final int C_LULU      = 0xFFFF8FB3;
    private static final int C_GREEN     = 0xFF4CD964;
    private static final int C_RED       = 0xFFFF6B6B;

    private static final int MP = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WC = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final String[] TAB_TITLES = {"酷狗指令", "酷我指令", "路路指令", "我的口令", "默认设置"};

    private LinearLayout page;
    private ScrollView scroll;
    private final TextView[] tabViews = new TextView[TAB_TITLES.length];
    private TextView subtitle;
    private TextView footer;
    private int tabIndex = -1;
    private String pendingPhrase = "";

    private EditText kwInput;
    private EditText idInput;
    private TextView prefsList;

    /** KgAidl 在后台线程回调执行结果，这里切回主线程更新底部状态栏。 */
    private final KgAidl.Callback resultCb = new KgAidl.Callback() {
        @Override public void onResult(final String action, final boolean ok, final String message) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    String phrase = KgAidl.lastPhrase;
                    if (phrase == null || phrase.length() == 0) phrase = pendingPhrase;
                    if (ok) {
                        setFooter("✓ 已执行「" + phrase + "」", C_GREEN);
                    } else {
                        String why = (message == null || message.length() == 0) ? "" : "：" + message;
                        setFooter("✗ 「" + phrase + "」未执行" + why, C_RED);
                    }
                }
            });
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        KgAidl.callback = resultCb;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);

        root.addView(buildHeader(), new LinearLayout.LayoutParams(MP, WC));
        root.addView(buildTabBar(), new LinearLayout.LayoutParams(MP, WC));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(6), dp(24), dp(28));
        scroll.addView(page, new ViewGroup.LayoutParams(MP, WC));

        root.addView(scroll, new LinearLayout.LayoutParams(MP, 0, 1f));
        root.addView(buildFooter(), new LinearLayout.LayoutParams(MP, dp(44)));

        setContentView(root);
        updateSubtitle();
        selectTab(0);
    }

    // =====================================================================
    // 头部 / 标签栏 / 底栏
    // =====================================================================

    private View buildHeader() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setBackgroundColor(C_HEADER);
        h.setPadding(dp(24), dp(14), dp(24), dp(11));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        row.addView(text("音乐语音桥", 26, C_TEXT, true));

        String verName = "2.1";
        try {
            verName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable ignore) { }
        TextView ver = text("v" + verName, 12, C_CYAN, true);
        ver.setPadding(dp(9), dp(3), dp(9), dp(3));
        ver.setBackground(shape(0xFF11313C, 0xFF1E4C5A, 1, 20));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(WC, WC);
        vlp.leftMargin = dp(10);
        row.addView(ver, vlp);

        View spacer = new View(this);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        row.addView(statusChip("酷狗", KugouBridge.installed(this)));
        row.addView(statusChip("酷我", KuwoBridge.installed(this)));
        row.addView(statusChip("路路", LuluBridge.installed(this)));

        h.addView(row);

        subtitle = text("语音指令手册 · 默认：酷狗音乐 · 点按卡片执行", 13, C_SUB, false);
        subtitle.setPadding(0, dp(5), 0, 0);
        h.addView(subtitle);
        return h;
    }

    private View statusChip(String name, boolean installed) {
        TextView tv = new TextView(this);
        tv.setText((installed ? "● " : "○ ") + name + (installed ? " 已安装" : " 未安装"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTextColor(installed ? C_GREEN : C_DIM);
        tv.setPadding(dp(10), dp(4), dp(10), dp(4));
        tv.setBackground(shape(0xFF11202A, 0xFF1D3342, 1, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WC, WC);
        lp.leftMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private View buildTabBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(dp(24), dp(10), dp(24), dp(6));
        bar.setBackgroundColor(C_BG);
        for (int i = 0; i < TAB_TITLES.length; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(TAB_TITLES[i]);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(20), dp(7), dp(20), dp(7));
            tv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { selectTab(idx); }
            });
            tabViews[i] = tv;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WC, WC);
            lp.rightMargin = dp(10);
            bar.addView(tv, lp);
        }
        return bar;
    }

    private View buildFooter() {
        footer = new TextView(this);
        footer.setText("点按上方任意指令即可直接执行");
        footer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        footer.setTextColor(C_SUB);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(dp(24), 0, dp(24), 0);
        footer.setBackgroundColor(C_HEADER);
        return footer;
    }

    private void setFooter(String s, int color) {
        if (footer == null) return;
        footer.setText(s);
        footer.setTextColor(color);
    }

    private void selectTab(int idx) {
        if (idx == tabIndex) return;
        tabIndex = idx;
        for (int i = 0; i < TAB_TITLES.length; i++) styleTab(i, i == idx);
        page.removeAllViews();
        kwInput = null; idInput = null; prefsList = null;
        if (idx == 0) buildKugouPage();
        else if (idx == 1) buildKuwoPage();
        else if (idx == 2) buildLuluPage();
        else if (idx == 3) buildCustomPage();
        else buildSettingsPage();
        scroll.scrollTo(0, 0);
        scroll.post(new Runnable() {
            @Override public void run() { scroll.scrollTo(0, 0); }
        });
        setFooter("点按上方任意指令即可直接执行", C_SUB);
    }

    private static int tabAccent(int i) {
        if (i == 0) return C_CYAN;
        if (i == 1) return C_AMBER;
        if (i == 2) return C_LULU;
        if (i == 4) return C_GREEN;
        return C_SUB;
    }

    private void styleTab(int i, boolean sel) {
        TextView tv = tabViews[i];
        int accent = tabAccent(i);
        if (sel) {
            tv.setBackground(shape(accent, 0, 0, 30));
            tv.setTextColor(0xFF08161C);
        } else {
            tv.setBackground(shape(0xFF13202A, 0xFF203545, 1, 30));
            tv.setTextColor(C_SUB);
        }
    }

    private void updateSubtitle() {
        if (subtitle == null) return;
        subtitle.setText("语音指令手册 · 默认：" + PlayerPrefs.label(PlayerPrefs.getDefault(this)) + " · 点按卡片执行");
    }

    // =====================================================================
    // 酷狗指令页
    // =====================================================================

    private void buildKugouPage() {
        addIntro("默认走酷狗（可在「默认设置」切换）。说出句子，或直接点按卡片执行。");

        addSection("点歌", "说出歌名 / 歌手 / 专辑", C_CYAN);
        List<Cmd> sings = new ArrayList<Cmd>();
        sings.add(new Cmd("「播放晴天」", "搜索并播放《晴天》",
                voice("播放晴天", "晴天", "周杰伦", "", "play")));
        sings.add(new Cmd("「我想听七里香」", "按歌名点播《七里香》",
                voice("我想听七里香", "七里香", "周杰伦", "", "play")));
        sings.add(new Cmd("「播放五月天」", "只给歌手：播放该歌手",
                voice("播放五月天", "", "五月天", "", "play")));
        sings.add(new Cmd("「播放范特西」", "只给专辑：播放整张专辑",
                voice("播放范特西", "", "", "范特西", "play")));
        sings.add(new Cmd("「放点音乐」", "三要素为空：继续播放",
                voice("放点音乐", "", "", "", "play")));
        addGrid(sings);

        addSection("播放控制", null, C_CYAN);
        List<Cmd> ctrl = new ArrayList<Cmd>();
        ctrl.add(new Cmd("「下一首」", "切到下一首", simple("下一首")));
        ctrl.add(new Cmd("「上一首」", "回到上一首", simple("上一首")));
        ctrl.add(new Cmd("「暂停」", "暂停播放", simple("暂停")));
        ctrl.add(new Cmd("「继续播放」", "继续 / 恢复播放", simple("继续播放")));
        addGrid(ctrl);

        addSection("收藏", null, C_CYAN);
        List<Cmd> fav = new ArrayList<Cmd>();
        fav.add(new Cmd("「播放我的收藏」", "播放收藏夹歌曲", simple("播放我的收藏")));
        fav.add(new Cmd("「播放红心歌曲」", "收藏夹的备用说法", simple("播放红心歌曲")));
        fav.add(new Cmd("「收藏这首歌」", "收藏当前歌曲", simple("收藏这首歌")));
        fav.add(new Cmd("「取消收藏」", "取消收藏当前歌曲", simple("取消收藏")));
        addGrid(fav);

        addSection("推荐 · 列表", null, C_CYAN);
        List<Cmd> lists = new ArrayList<Cmd>();
        lists.add(new Cmd("「播放每日推荐」", "每日推荐歌曲", simple("播放每日推荐")));
        lists.add(new Cmd("「猜你喜欢」", "猜你喜欢 / 推荐", simple("猜你喜欢")));
        lists.add(new Cmd("「播放最近播放」", "最近听过的歌", simple("播放最近播放")));
        lists.add(new Cmd("「播放新歌」", "新歌推荐", simple("播放新歌")));
        lists.add(new Cmd("「播放电台」", "进入电台", simple("播放电台")));
        lists.add(new Cmd("「播放列表」", "显示当前播放列表", simple("播放列表")));
        addGrid(lists);

        addSection("退出", null, C_CYAN);
        List<Cmd> exit = new ArrayList<Cmd>();
        exit.add(new Cmd("「退出音乐」", "关闭酷狗音乐", simple("退出音乐")));
        exit.add(new Cmd("「不听了」", "同 退出音乐", simple("不听了")));
        addGrid(exit);

        addTip("提示：说「播放我的收藏」若提示没有收藏，改说「播放红心歌曲」。\n收藏、推荐类指令需酷狗已登录账号；列表类页面需酷狗车机定制界面支持。");
    }

    // =====================================================================
    // 酷我指令页
    // =====================================================================

    private void buildKuwoPage() {
        addIntro("说「酷我…」开头即路由到酷我音乐。若本机未安装酷我，会自动回落到酷狗。");

        addSection("酷我专属指令", "指令前加「酷我」", C_AMBER);
        List<Cmd> list = new ArrayList<Cmd>();
        list.add(new Cmd("「酷我播放晴天」", "在酷我搜索并播放",
                voice("酷我播放晴天", "晴天", "周杰伦", "", "play")));
        list.add(new Cmd("「酷我下一首」", "酷我切到下一首", simple("酷我下一首")));
        list.add(new Cmd("「酷我上一首」", "酷我回到上一首", simple("酷我上一首")));
        list.add(new Cmd("「酷我暂停」", "酷我暂停播放", simple("酷我暂停")));
        list.add(new Cmd("「酷我继续播放」", "继续 / 恢复播放", simple("酷我继续播放")));
        list.add(new Cmd("「酷我播放我的收藏」", "打开我的收藏", simple("酷我播放我的收藏")));
        list.add(new Cmd("「酷我收藏这首歌」", "收藏当前歌曲", simple("酷我收藏这首歌")));
        list.add(new Cmd("「酷我取消收藏」", "取消收藏当前歌曲", simple("酷我取消收藏")));
        list.add(new Cmd("「酷我播放列表」", "打开播放列表", simple("酷我播放列表")));
        list.add(new Cmd("「酷我歌词」", "打开歌词", simple("酷我歌词")));
        list.add(new Cmd("「酷我桌面歌词」", "打开桌面歌词", simple("酷我桌面歌词")));
        list.add(new Cmd("「酷我随机播放」", "随机播放模式", simple("酷我随机播放")));
        list.add(new Cmd("「酷我无损」", "切换高音质", simple("酷我无损")));
        list.add(new Cmd("「酷我退出」", "退出酷我音乐", simple("酷我退出")));
        addGrid(list);

        addTip("提示：酷我指令在未安装酷我时会按「去掉酷我前缀」回落到酷狗，例如「酷我下一首」= 酷狗下一首。");
    }

    // =====================================================================
    // 路路音乐指令页（v1.1 AIDL）
    // =====================================================================

    private void buildLuluPage() {
        addIntro("带「路路」前缀走路由到路路音乐；若已把路路设为默认，直接说下面的指令（去掉前缀）即可。");

        addSection("点歌", "说出歌名 / 歌手 / 专辑", C_LULU);
        List<Cmd> sings = new ArrayList<Cmd>();
        sings.add(new Cmd("「路路播放晴天」", "搜索并播放《晴天》",
                voice("路路播放晴天", "晴天", "周杰伦", "", "play")));
        sings.add(new Cmd("「路路我想听七里香」", "按歌名点播《七里香》",
                voice("路路我想听七里香", "七里香", "周杰伦", "", "play")));
        sings.add(new Cmd("「路路播放五月天」", "只给歌手：播放该歌手",
                voice("路路播放五月天", "", "五月天", "", "play")));
        sings.add(new Cmd("「路路播放范特西」", "只给专辑：播放整张专辑",
                voice("路路播放范特西", "", "", "范特西", "play")));
        sings.add(new Cmd("「路路搜晴天」", "只搜不播：打开搜索结果页",
                voice("路路搜晴天", "晴天", "周杰伦", "", "search")));
        addGrid(sings);

        addSection("播放控制", null, C_LULU);
        List<Cmd> ctrl = new ArrayList<Cmd>();
        ctrl.add(new Cmd("「路路下一首」", "切到下一首", simple("路路下一首")));
        ctrl.add(new Cmd("「路路上一首」", "回到上一首", simple("路路上一首")));
        ctrl.add(new Cmd("「路路暂停」", "暂停播放", simple("路路暂停")));
        ctrl.add(new Cmd("「路路继续播放」", "继续 / 恢复播放", simple("路路继续播放")));
        addGrid(ctrl);

        addSection("收藏", "需路路已登录", C_LULU);
        List<Cmd> fav = new ArrayList<Cmd>();
        fav.add(new Cmd("「路路播放我的收藏」", "播放收藏夹歌曲", simple("路路播放我的收藏")));
        fav.add(new Cmd("「路路播放红心歌曲」", "收藏夹的备用说法", simple("路路播放红心歌曲")));
        fav.add(new Cmd("「路路收藏这首歌」", "收藏当前歌曲", simple("路路收藏这首歌")));
        fav.add(new Cmd("「路路取消收藏」", "取消收藏当前歌曲", simple("路路取消收藏")));
        addGrid(fav);

        addSection("推荐 · 列表", null, C_LULU);
        List<Cmd> lists = new ArrayList<Cmd>();
        lists.add(new Cmd("「路路播放每日推荐」", "每日推荐歌曲", simple("路路播放每日推荐")));
        lists.add(new Cmd("「路路猜你喜欢」", "猜你喜欢 / 推荐", simple("路路猜你喜欢")));
        lists.add(new Cmd("「路路播放最近播放」", "最近听过的歌", simple("路路播放最近播放")));
        lists.add(new Cmd("「路路播放新歌」", "新歌推荐", simple("路路播放新歌")));
        lists.add(new Cmd("「路路播放列表」", "显示当前播放列表", simple("路路播放列表")));
        addGrid(lists);

        addSection("退出", null, C_LULU);
        List<Cmd> exit = new ArrayList<Cmd>();
        exit.add(new Cmd("「路路退出音乐」", "退出路路音乐", simple("路路退出音乐")));
        exit.add(new Cmd("「路路不听了」", "同 退出音乐", simple("路路不听了")));
        addGrid(exit);

        addTip("提示：路路音乐 v1.1 暂不支持电台；收藏 / 推荐类需路路已登录账号。\n以下卡片均带「路路」前缀，任何默认设置下都能准确路由到路路；设为默认后可省略前缀。");
    }

    // =====================================================================
    // 默认设置页：切换默认语音接收软件
    // =====================================================================

    private void buildSettingsPage() {
        addIntro("选择哪一款音乐软件接收不带前缀的语音指令。\n带「酷我」前缀 → 酷我；带「路路」前缀 → 路路音乐；其余按这里的默认播放器执行。");

        addSection("默认语音接收软件", "切换后立即生效，无需重启", C_GREEN);
        final String cur = PlayerPrefs.getDefault(this);
        addDefaultOption(PlayerPrefs.KUGOU, "酷狗音乐", "能力最全：点歌 / 控制 / 收藏 / 推荐 / 列表",
                C_CYAN, KugouBridge.installed(this), PlayerPrefs.KUGOU.equals(cur));
        addDefaultOption(PlayerPrefs.KUWO, "酷我音乐", "经典车机版酷我（Intent 契约）",
                C_AMBER, KuwoBridge.installed(this), PlayerPrefs.KUWO.equals(cur));
        addDefaultOption(PlayerPrefs.LULU, "路路音乐", "路路音乐 v1.1 语音版（AIDL Service）",
                C_LULU, LuluBridge.installed(this), PlayerPrefs.LULU.equals(cur));

        String raw = PlayerPrefs.getRaw(this);
        String warn = "";
        if (PlayerPrefs.isValid(raw) && !raw.equals(cur)) {
            warn = "\n注意：之前保存的默认「" + PlayerPrefs.label(raw) + "」当前未安装，已自动回落到酷狗音乐。";
        }
        addTip("当前默认：「" + PlayerPrefs.label(cur) + "」。\n显式前缀优先于默认：例如默认设为路路后，说「酷我下一首」仍走酷我。\n「我的口令」里保存的自定义口令固定走酷狗歌单接口，不受此设置影响。" + warn);
    }

    private void addDefaultOption(final String key, final String name, String desc,
                                  int accent, final boolean installed, boolean selected) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(16), dp(10), dp(16), dp(10));
        card.setMinimumHeight(dp(64));
        card.setClickable(true);
        card.setFocusable(true);
        card.setBackground(pressable(
                shape(selected ? 0xFF152B34 : C_CARD,
                        selected ? accent : C_CARD_EDGE, selected ? 2 : 1, 12),
                shape(C_CARD_DOWN, accent, 1, 12)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(name, 16, installed ? C_TEXT : C_DIM, true));
        TextView ds = text(desc, 12, C_SUB, false);
        ds.setPadding(0, dp(3), 0, 0);
        texts.addView(ds);
        card.addView(texts, new LinearLayout.LayoutParams(0, WC, 1f));

        String stateText = !installed ? "未安装" : (selected ? "● 当前默认" : "○ 点击切换");
        int stateColor = !installed ? C_DIM : (selected ? accent : C_SUB);
        TextView state = text(stateText, 13, stateColor, selected);
        state.setPadding(dp(10), 0, 0, 0);
        card.addView(state, new LinearLayout.LayoutParams(WC, WC));

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!installed) {
                    setFooter("✗ 未安装「" + name + "」，无法设为默认", C_RED);
                    return;
                }
                String before = PlayerPrefs.getDefault(MainActivity.this);
                if (key.equals(before)) {
                    setFooter("当前默认已是「" + name + "」", C_SUB);
                    return;
                }
                PlayerPrefs.setDefault(MainActivity.this, key);
                updateSubtitle();
                page.removeAllViews();
                buildSettingsPage();
                setFooter("✓ 默认语音接收已切换为「" + name + "」", C_GREEN);
            }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MP, WC);
        lp.topMargin = dp(10);
        page.addView(card, lp);
    }

    // =====================================================================
    // 我的口令页（保留原有自定义口令功能）
    // =====================================================================

    private void buildCustomPage() {
        addIntro("给酷狗歌单起个口令：说出该口令，桥接会播放对应歌单。\n口令含「收藏」二字会被讯飞内置拦截，请换别名（如「我的民谣歌单」）。");

        addSection("添加 / 删除口令", "口令 → 酷狗歌单 ID", C_SUB);

        kwInput = new EditText(this);
        kwInput.setHint("口令，如：播放我的民谣歌单");
        kwInput.setSingleLine(true);
        kwInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        kwInput.setTextColor(C_TEXT);
        kwInput.setHintTextColor(C_DIM);
        kwInput.setBackground(shape(C_CARD, C_CARD_EDGE, 1, 10));
        kwInput.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(MP, WC);
        klp.topMargin = dp(4);
        page.addView(kwInput, klp);

        idInput = new EditText(this);
        idInput.setHint("酷狗歌单 ID");
        idInput.setSingleLine(true);
        idInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        idInput.setTextColor(C_TEXT);
        idInput.setHintTextColor(C_DIM);
        idInput.setBackground(shape(C_CARD, C_CARD_EDGE, 1, 10));
        idInput.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(MP, WC);
        ilp.topMargin = dp(10);
        page.addView(idInput, ilp);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(MP, WC);
        blp.topMargin = dp(12);

        TextView save = actionButton("保存口令", true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String kw = kwInput.getText().toString().trim();
                String id = idInput.getText().toString().trim();
                if (kw.length() == 0) { setFooter("✗ 口令不能为空", C_RED); return; }
                if (id.length() == 0) { setFooter("✗ 歌单 ID 不能为空", C_RED); return; }
                VoicePrefs.put(MainActivity.this, kw, id);
                refreshPrefs();
                kwInput.setText("");
                idInput.setText("");
                setFooter("✓ 已保存口令：" + kw, C_GREEN);
            }
        });
        btns.addView(save, new LinearLayout.LayoutParams(WC, WC));

        TextView del = actionButton("删除口令", false);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(WC, WC);
        dlp.leftMargin = dp(10);
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String kw = kwInput.getText().toString().trim();
                if (kw.length() == 0) { setFooter("✗ 请先在第一个框输入要删除的口令", C_RED); return; }
                VoicePrefs.remove(MainActivity.this, kw);
                refreshPrefs();
                kwInput.setText("");
                setFooter("− 已删除口令：" + kw, C_SUB);
            }
        });
        btns.addView(del, dlp);
        page.addView(btns, blp);

        addSection("已有口令", null, C_SUB);
        prefsList = new TextView(this);
        prefsList.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        prefsList.setLineSpacing(0, 1.25f);
        prefsList.setPadding(dp(14), dp(10), dp(14), dp(10));
        prefsList.setBackground(shape(C_CARD, C_CARD_EDGE, 1, 10));
        page.addView(prefsList, new LinearLayout.LayoutParams(MP, WC));
        refreshPrefs();
    }

    private TextView actionButton(String label, boolean primary) {
        TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(22), dp(9), dp(22), dp(9));
        b.setClickable(true);
        b.setFocusable(true);
        if (primary) {
            b.setTextColor(0xFF07151B);
            b.setBackground(pressable(shape(C_CYAN, 0, 0, 22), shape(0xFF9BE8F4, 0, 0, 22)));
        } else {
            b.setTextColor(C_SUB);
            b.setBackground(pressable(shape(0xFF13202A, C_CARD_EDGE, 1, 22),
                    shape(C_CARD_DOWN, C_CARD_EDGE, 1, 22)));
        }
        return b;
    }

    private void refreshPrefs() {
        if (prefsList == null) return;
        Map<String, String> m = VoicePrefs.all(this);
        if (m.isEmpty()) {
            prefsList.setText("（还没有自定义口令）");
            prefsList.setTextColor(C_DIM);
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : m.entrySet()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append("· ").append(e.getKey()).append("   →   歌单 ").append(e.getValue());
        }
        prefsList.setText(sb.toString());
        prefsList.setTextColor(0xFF9AD0FF);
    }

    // =====================================================================
    // 页面通用组件
    // =====================================================================

    private void addIntro(String s) {
        TextView tv = text(s, 13, 0xFF9FB9CC, false);
        tv.setLineSpacing(0, 1.2f);
        tv.setPadding(dp(14), dp(9), dp(14), dp(9));
        tv.setBackground(shape(0xFF10222C, 0xFF1B3B4A, 1, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MP, WC);
        lp.topMargin = dp(4);
        page.addView(tv, lp);
    }

    private void addTip(String s) {
        TextView tv = text(s, 12, C_DIM, false);
        tv.setLineSpacing(0, 1.25f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MP, WC);
        lp.topMargin = dp(16);
        page.addView(tv, lp);
    }

    private void addSection(String title, String hint, int accent) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        int top = page.getChildCount() == 0 ? dp(10) : dp(18);
        h.setPadding(0, top, 0, dp(8));

        View bar = new View(this);
        bar.setBackground(shape(accent, 0, 0, 2));
        h.addView(bar, new LinearLayout.LayoutParams(dp(4), dp(16)));

        TextView tv = text(title, 16, accent, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(WC, WC);
        tlp.leftMargin = dp(8);
        h.addView(tv, tlp);

        if (hint != null) {
            TextView h2 = text(hint, 12, C_SUB, false);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(WC, WC);
            hlp.leftMargin = dp(12);
            h.addView(h2, hlp);
        }
        page.addView(h, new LinearLayout.LayoutParams(MP, WC));
    }

    /** 三列卡片网格。 */
    private void addGrid(List<Cmd> cmds) {
        LinearLayout row = null;
        for (int i = 0; i < cmds.size(); i++) {
            int col = i % 3;
            if (col == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MP, WC);
                if (i > 0) rlp.topMargin = dp(10);
                page.addView(row, rlp);
            }
            View card = makeCard(cmds.get(i));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(62), 1f);
            if (col > 0) clp.leftMargin = dp(10);
            row.addView(card, clp);
        }
        if (row != null) {
            int rem = cmds.size() % 3;
            if (rem != 0) {
                for (int j = 0; j < 3 - rem; j++) {
                    View sp = new View(this);
                    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, 1, 1f);
                    slp.leftMargin = dp(10);
                    row.addView(sp, slp);
                }
            }
        }
    }

    private View makeCard(final Cmd c) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), 0, dp(12), 0);
        card.setClickable(true);
        card.setFocusable(true);
        card.setBackground(pressable(
                shape(C_CARD, C_CARD_EDGE, 1, 10),
                shape(C_CARD_DOWN, C_CYAN, 1, 10)));

        TextView ph = text(c.phrase, 16, C_TEXT, true);
        ph.setSingleLine(true);
        ph.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(ph);

        TextView ds = text(c.desc, 12, C_SUB, false);
        ds.setSingleLine(true);
        ds.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ds.setPadding(0, dp(2), 0, 0);
        card.addView(ds);

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { execute(c); }
        });
        return card;
    }

    private TextView text(String s, float sizeSp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable shape(int fill, int stroke, int strokeDp, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp((int) radiusDp));
        if (stroke != 0) g.setStroke(dp(strokeDp), stroke);
        return g;
    }

    private StateListDrawable pressable(GradientDrawable normal, GradientDrawable pressed) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, pressed);
        s.addState(new int[]{android.R.attr.state_focused}, pressed);
        s.addState(new int[]{}, normal);
        return s;
    }

    // =====================================================================
    // 执行：构造与原车语音一致的广播，走 BridgeReceiver 同一路径
    // =====================================================================

    private void execute(Cmd c) {
        pendingPhrase = c.phrase;
        setFooter("▶ 已发送「" + c.phrase + "」…", C_SUB);
        send(Ge11Protocol.ACT_VR_NETMUSIC, c.json);
    }

    private void send(String action, String json) {
        Intent i = new Intent(action);
        i.setPackage(getPackageName());
        i.putExtra(Ge11Protocol.EX_VR_VALUE, json);
        sendBroadcast(i);
    }

    private static String simple(String rawText) {
        return voice(rawText, "", "", "", "play");
    }

    private static String voice(String raw, String song, String artist, String album, String command) {
        try {
            JSONObject o = new JSONObject();
            o.put("rawText", raw);
            o.put("song", song == null ? "" : song);
            o.put("artist", artist == null ? "" : artist);
            o.put("album", album == null ? "" : album);
            o.put("command", command == null ? "play" : command);
            return o.toString();
        } catch (Exception e) {
            return "{\"rawText\":\"" + raw + "\",\"command\":\"play\"}";
        }
    }

    private static final class Cmd {
        final String phrase;
        final String desc;
        final String json;

        Cmd(String phrase, String desc, String json) {
            this.phrase = phrase;
            this.desc = desc;
            this.json = json;
        }
    }

    @Override protected void onDestroy() {
        if (KgAidl.callback == resultCb) KgAidl.callback = null;
        super.onDestroy();
    }
}
