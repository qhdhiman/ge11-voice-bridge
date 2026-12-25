# GE11 音乐语音桥（ge11-voice-bridge）

吉利 GE11 车机（Android 4.4.2 / API 19）的讯飞语音点歌桥接应用。  
监听原车讯飞语音点歌广播 `com.jsbd.vr.netmusic`，把语音指令路由给车机上的音乐 App。

> 当前版本：**v2.1**（versionCode 6）  
> Release 下载：[v2.1](https://github.com/qhdhiman/ge11-voice-bridge/releases/tag/v2.1) · [v2](https://github.com/qhdhiman/ge11-voice-bridge/releases/tag/v2) · [v1](https://github.com/qhdhiman/ge11-voice-bridge/releases/tag/v1)

## 支持的音乐 App

| 播放器 | 包名 | 接入方式 | 语音前缀 |
|---|---|---|---|
| 酷狗音乐车机版 | `com.kugou.android.auto` | AutoSDK AIDL（`AutoSdkAIDLRemoteService` / `IKgAutoInterface`） | 无（默认） |
| 酷我音乐车机版 | `cn.kuwo.kwmusiccar` | Intent 契约（`cn.kuwo.kwmusicauto.action.*` 等） | 「酷我」 |
| 路路音乐 v1.1 语音版 | `com.lulumusic.car` | AIDL（`LuluVoiceService` / `ILuluVoice.execute`） | 「路路」/「路路音乐」 |

- 默认接收无前缀语音指令的播放器可在 App 的「**默认设置**」里切换：酷狗音乐 / 酷我音乐 / 路路音乐。
- **显式前缀优先于默认**：无论默认设为谁，说「酷我下一首」仍走酷我，说「路路播放晴天」仍走路路。
- 路路音乐需安装 **v1.1 语音版**（versionCode 43，带导出的 `LuluVoiceService`）；路路 v1.0 无该服务会回落酷狗。

## 功能

- 语音点歌：歌名 / 歌手 / 专辑；「只搜不播」
- 播放控制：下一首 / 上一首 / 暂停 / 继续播放 / 放点音乐
- 收藏：播放我的收藏 / 红心歌曲 / 收藏这首歌 / 取消收藏
- 推荐与列表：每日推荐 / 猜你喜欢 / 最近播放 / 新歌 / 电台（路路暂不支持）/ 播放列表
- 退出音乐 / 不听了
- **指令手册式界面**：每张卡片即一条语音口令，点按直接执行；底部显示成功或失败原因
- **默认设置**：切换默认接收语音的播放器，未安装自动回落
- **我的口令**：自定义口令 → 酷狗歌单 ID（SharedPreferences 本地保存）

### 指令手册（默认播放器）

| 类别 | 示例口令 |
|---|---|
| 点歌 | 播放晴天、我想听七里香、播放五月天、播放范特西 |
| 播放控制 | 下一首、上一首、暂停、继续播放 |
| 收藏 | 播放我的收藏、播放红心歌曲、收藏这首歌、取消收藏 |
| 推荐 / 列表 | 播放每日推荐、猜你喜欢、播放最近播放、播放新歌、播放电台、播放列表 |
| 退出 | 退出音乐、不听了 |
| 酷我专属 | 酷我播放晴天、酷我下一首、酷我暂停、酷我续播、酷我播放我的收藏、酷我歌词、酷我桌面歌词、酷我随机播放、酷我无损、酷我退出 |
| 路路专属 | 路路播放晴天、路路下一首、路路上一首、路路暂停、路路继续播放、路路播放我的收藏、路路收藏这首歌、路路取消收藏、路路每日推荐、路路猜你喜欢、路路最近播放、路路新歌、路路播放列表、路路退出音乐 |

各播放器支持的指令以其接口能力为准，详见界面各标签页与 [docs/v2.1-说明.md](docs/v2.1-说明.md)。

## 界面预览

| 路路指令页（v2.1） | 默认设置页（v2.1） |
|---|---|
| ![路路指令](docs/previews/v2.1-lulu.png) | ![默认设置](docs/previews/v2.1-settings.png) |

## 工作原理

```
讯飞语音（com.iflytek.platformadapter）
   │ sendBroadcast(com.jsbd.vr.netmusic, extra "value"=JSON, FLAG_INCLUDE_STOPPED_PACKAGES)
   ▼
BridgeReceiver（exported=true, priority=1000）
   │ 解析 rawText/song/artist/album/command
   │ 前缀/默认播放器 路由
   ├──► KugouBridge → KgAidl（手写 Binder → AutoSdkAIDLRemoteService）
   ├──► KuwoBridge  → 酷我 Intent 契约 / MEDIA_BUTTON
   └──► LuluBridge  → 手写 Binder → LuluVoiceService.execute(action, paramsJson)
```

- 零常驻：没有 Service、没有开机广播、不申请权限；广播到达时按需拉起桥接进程。
- 酷狗 / 路路 AIDL 均为手写 `Parcel` 调用，参数与返回值用原生类型/Bundle/JSON，避免跨 APK Parcelable 类加载问题。
- 酷狗 / 路路 绑定后空闲 5 秒自动解绑，不常驻占用播放器进程。
- 详细逆向/实现说明见 [docs/v2.1-说明.md](docs/v2.1-说明.md)。

## 构建

环境：JDK 17（或 Android Studio 自带 JBR）、Android SDK Platform 33 / Build-Tools 33.0.2、Gradle 7.6.x。

1. 在仓库根目录创建 `local.properties`：
   ```properties
   sdk.dir=/path/to/your/Android/Sdk
   ```
2. 构建：
   ```bash
   bash build.sh
   ```
   - 会优先使用 `GRADLE_BIN`；其次 `./gradlew` / `PATH` 中的 `gradle`；最后尝试 `~/.gradle/wrapper/dists/gradle-7.6.3-bin` 里的发行版。
   - 产物：`dist/音乐语音桥-v<versionName>.apk`。
   - 也可直接用 Android Studio 打开本目录构建 debug 包。

## 目录结构

```
GE11VoiceBridge/
├── app/
│   ├── build.gradle                 版本号/签名/编译配置
│   └── src/main/
│       ├── AndroidManifest.xml      Manifest：仅 MainActivity + BridgeReceiver
│       └── java/com/ge11/bridge/
│           ├── BridgeReceiver.java  讯飞语音总入口 + 三播放器路由
│           ├── Ge11Protocol.java    com.jsbd.vr.netmusic / extra "value"
│           ├── VoiceJson.java       语音 JSON 解析
│           ├── VoicePrefs.java      我的口令（自定义口令→歌单）
│           ├── PlayerPrefs.java    默认播放器设置/回落逻辑
│           ├── KugouBridge.java     酷狗语义封装
│           ├── KgAidl.java          酷狗 AutoSDK AIDL 客户端（手写 Binder）
│           ├── KuwoBridge.java      酷我 Intent 契约封装
│           ├── LuluBridge.java      路路音乐 AIDL 客户端（手写 Binder）
│           └── MainActivity.java    v2.1 指令手册式界面
│       └── java/com/kugou/auto/proxy/...  酷狗返回 Result 的 Parcelable 同构桩类
├── docs/                            说明与界面预览
├── release-notes/                   各版本 Release 说明
├── release-assets/                  各版本历史 APK（供 Release 工作流上传）
├── build.sh                         构建脚本
└── .github/workflows/release.yml   推送 v* tag 自动创建 Release
```

## 版本历史

| 版本 | 说明 | 下载 |
|---|---|---|
| v1.3 | 修复酷狗 1.1.7.4 AIDL 握手 APP_KEY、返回结果 Parcelable 反序列化、空 Bundle 判成功 | [v1 Release](https://github.com/qhdhiman/ge11-voice-bridge/releases/tag/v1) |
| v2.0 | 界面大改：指令手册式卡片、点击执行、底部成功/失败反馈 | [v2 Release](https://github.com/qhdhiman/ge11-voice-bridge/releases/tag/v2) |
| v2.1 | 接入路路音乐 v1.1 AIDL；新增默认语音接收播放器切换；5 标签界面 | [v2.1 Release](https://github.com/qhdhiman/ge11-voice-bridge/releases/tag/v2.1) |

> 仓库 Git 历史从 v2.1 源码开始；`v1`/`v2` Release 附件为对应历史 APK 构建产物。
> GitHub Release 附件统一使用 ASCII 文件名 `ge11-voice-bridge-v<version>.apk`（例如 `ge11-voice-bridge-v2.1.apk`）。

## 已知限制

- 酷狗：收藏 / 推荐类需酷狗已登录账号；列表类页面需酷狗车机定制界面支持。
- 路路音乐 v1.1：`LIST_PLAY_RADIO` 返回 code=501（暂不支持电台）；收藏 / 推荐 / 歌单需路路已登录；搜索与播放需网络。
- 酷我：需安装 `cn.kuwo.kwmusiccar`；未安装时前缀指令回落到酷狗。
- 仅适配 Android 4.4.2（API 19）验证；高版本系统行为可能不同。
