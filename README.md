<div align="center">

# 汽泡音乐 · BubbleMusic

**纯粹、高质感、在线 + 本地无损一体化的现代 Android 音乐播放器**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Media3](https://img.shields.io/badge/Media3-ExoPlayer%201.5.1-00C853?style=flat-square)](https://developer.android.com/media/media3)
[![Android](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0+)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com/)

</div>

---

## 项目简介

**汽泡音乐 (BubbleMusic)** 是一款基于 **Kotlin + Jetpack Compose + Media3** 打造的在线与本地一体化 Android 音乐播放器。界面汲取极致留白与沉浸式呼吸感设计，摒弃广告、开屏与商业化冗余，兼顾**在线高品/无损流媒体探索**与**本地 FLAC / WAV 高解析音频播放**，提供从发现、切歌、歌词到桌面悬浮窗的完整日常主力体验。

---

## 核心特性

### 沉浸式播放与「听歌模式」
- **上下滑切歌**：全屏 `VerticalPager` 丝滑切换曲目，冷启动即刻进入流光过渡并自动播放，后台播放中重新打开桌面图标无缝续播不重头。
- **85% 推挤式听歌模式抽屉**：在播放页从左向右滑（或点击左上角模式入口）推开左侧抽屉，右侧保留约 15% 实时播放页视野；内置默认/熟悉/新鲜模式与 **18 项真实可点播场景宫格**（驾车、通勤必听、深夜 EMO、DJ模式、助眠定时、Chill 放松、粤语、欧美、国风、本地无损、红心精选、黑胶唱盘等）。
- **随封面呼吸的氛围画布**：基于 `Palette` 自动提取专辑主色与点缀色，结合实时频谱能量呈现动态流光背景。

### 在线音乐与本地无损一体化
- **在线探索与检索**：涵盖「发现」推荐歌单/每日推荐/新歌速递、「榜单」飙升/热歌/新歌/原创榜、热搜与综合搜索（单曲 / 歌单 / 专辑）及相似歌曲无限漫游。
- **扫码登录 + 游客兜底**：未登录时自动获取游客 Cookie 保障搜索与试听；在「我的」支持网易云二维码扫码登录并持久化 Cookie，解锁个人歌单、红心同步与高音质档位。
- **边听边存 & 离线下载**：内置 512MB `SimpleCache` 流式缓存；支持将在线曲目通过 `MediaStore` 免权限下载至系统 `Music/汽泡音乐/` 目录，本地与其他播放器均可直接读取。
- **本地无损曲库**：基于 Android SAF（Storage Access Framework）免存储权限读取本地文件夹，支持自动刷新同步、清理本地已删除曲目、自动匹配同名 `.lrc` 歌词与内嵌专辑封面。

### 64-bit 音频 DSP 引擎与音质管理
- **高精度母带处理链**：自研 `SodaMasteringAudioProcessor` 内部全程采用 64-bit Double 浮点运算并输出 TPDF 抖动 16-bit PCM，彻底兼容大体积高码率本地 FLAC（24-bit/48kHz+）无电流杂音。
- **双页音质与音效控制台**：可在播放页音质/音效标签、全屏歌词页及「我的」设置随时呼出，支持标准 / 极高 / 无损 FLAC / Hi-Res 在线音质切换与多套声学预设调节。

### 全屏歌词与智能桌面悬浮歌词
- **防误触全屏歌词**：点击歌词进入全屏沉浸滚动页；点击对应歌词行跳转进度、点击空白返回播放页，手动滑动后无操作自动回弹跟随当前播放句。
- **智能桌面悬浮歌词**：程序内不冗余展示，通过系统媒体通知栏「**词**」按钮一键开关；**仅在切出至桌面或其他应用时自动浮现，返回 App 即刻隐藏**。
  - **常态样式**：纯透明无边框单行居中歌词，柔和阴影清晰可读，支持自由上下拖动。
  - **点击交互**：轻点歌词展开半透明圆角快捷浮层（返回 App、锁定防误触、关闭、字号/配色切换、上一首 / 播放暂停 / 下一首、红心收藏），闲置 4.5 秒自动收起。

---

## 技术栈

| 领域 | 技术方案 |
| :--- | :--- |
| **语言与并发** | Kotlin 2.4 · Coroutines · StateFlow / SharedFlow |
| **界面框架** | Jetpack Compose · Material Design 3 · Edge-to-Edge 自适应布局 |
| **音频引擎** | AndroidX Media3 (ExoPlayer 1.5.1 · MediaSessionService · SimpleCache · OkHttpDataSource) |
| **本地存储** | Room 2.7 (KSP) · DataStore Preferences · SAF / MediaStore |
| **网络与图片** | Retrofit 2 · OkHttp 4 · Coil Compose · Palette KTX |
| **测试框架** | JUnit 4 · Robolectric 4.16 · Compose UI Test |

---

## 目录结构

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # 沉浸式单 Activity 入口
├── QipaoApplication.kt              # 手动依赖容器 (AppContainer) 与全局前后台监听
├── core/
│   ├── design/                      # 商业级设计组件库 (Shimmer、微动效、均衡条、列表行)
│   ├── dsp/                         # 64-bit PCM DSP 处理器与多预设声学引擎
│   ├── lyrics/                      # LiveLyricsBus 响应式桥接 & 单行桌面悬浮歌词管理
│   └── player/                      # Media3 后台播放服务、512MB 缓存路由、通知高清封面生成
├── data/
│   ├── local/                       # Room 数据库/DAO、DataStore 配置、LRC 歌词解析器
│   ├── remote/                      # NetEase Enhanced API 接口定义与在线数据仓库
│   └── repository/                  # 本地曲库扫描、元数据提取与收藏/歌单持久化
├── feature/
│   ├── discover/                    # 发现页、官方榜单页、热搜与综合搜索页
│   ├── dsp/                         # 音质与音效双页底部控制台
│   ├── library/                     # 本地/下载曲库与歌单/专辑/歌手详情页
│   ├── player/                      # PlayerViewModel、上下滑播放页、听歌模式抽屉、全屏歌词
│   ├── sheets/                      # 播放队列、加入歌单、曲目详情与更多操作弹窗
│   └── studio/                      # 「我的」个人中心与网易云扫码登录弹窗
└── ui/
    ├── QipaoRootApp.kt              # 5 槽位底栏、85% 推挤手势与全局导航壳层
    ├── components/                  # 专辑封面、波形进度条等通用组件
    └── theme/                       # 色彩体系、等宽数字排版与圆角规范
```

---

## 快速开始与后端配置

### 1. 环境要求
- Android Studio Ladybug / Meerkat 或更高版本
- JDK 11+
- Android SDK（Min SDK 24 / Android 7.0+）

### 2. 在线 API 域名配置与隐私安全提醒

本项目在线音乐能力对接 [NeteaseCloudMusicApiEnhanced](https://github.com/NeteaseCloudMusicApiEnhanced/api-enhanced) 协议。当前代码默认配置为作者的个人免费 Vercel 实例：

- **配置文件位置**：`app/src/main/java/com/example/data/remote/NeteaseApiService.kt`
- **当前默认地址**：`https://netease-cloud-music-api-pearl-sigma-25.vercel.app/`

> [!WARNING]
> **隐私与稳定性提醒**
> 1. 上述 Vercel 域名为**个人免费测试实例**，存在 Vercel 免费额度、并发限流或随时变更/下线的可能，**强烈建议二次开发或长期自用时自行部署私有后端**，并将 `NeteaseApiService.kt` 中的 `BASE_URL` 替换为您自己的域名。
> 2. 扫码登录产生的用户 `Cookie` 仅保存在设备本地 DataStore 中，**请勿在源码、日志或公开仓库中硬编码或提交任何个人账号 Cookie、API Key 及密钥文件**（签名文件与本地敏感配置请通过 `.gitignore` 妥善隔离）。

### 3. 构建与运行测试

```bash
# 构建 Debug APK
./gradlew assembleDebug

# 运行本地 JVM 与 Robolectric 单元测试
./gradlew :app:testDebugUnitTest
```

---

## 开源免责声明

本项目（**汽泡音乐 / BubbleMusic**）遵循开源精神发布，**仅供个人技术学习、Android 音视频架构研究与非商业交流使用**：

1. 本项目本身不存储、不托管、不分发任何音频文件或受版权保护的媒体内容，所有在线数据均由用户自行配置的第三方公开接口实时获取。
2. 请尊重音乐创作者与版权方的合法权益，支持正版音乐；**严禁将本项目或衍生版本用于任何商业盈利、非法传播或侵犯第三方权益的用途**。
3. 使用者因违反当地法律法规或滥用第三方接口所产生的一切责任均由使用者自行承担，项目作者不承担任何连带责任。如涉及版权或合规问题，请及时联系删除相关引用。
