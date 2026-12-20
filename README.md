# S-Music

S-Music 是一个个人使用的 Android 音乐播放器，采用 Kotlin + Jetpack Compose + Media3（ExoPlayer）开发，音源层兼容 **落雪音乐（LX Music）自定义音源脚本**，内置 QuickJS 运行时与可用的内置音源。

> 仅用于个人学习与音乐欣赏，请尊重版权，支持正版音乐。

当前版本：**v3.11-beta**（versionCode 17）

## v3.11-beta 更新亮点

这一版逐条对照 legado-with-MD3 源码修复 v3.10 反馈的问题，并给 debug 版加上完整的运行日志：

1. **顶栏改回 legado 同款紧凑单行小顶栏**
   - 参考 `GlassTopAppBar.kt` / `AppCouiTopBar.kt`：Miuix、COUI 顶栏不再传 `subtitle`（之前传 subtitle 触发大标题，顶栏过高）；Material `GlassPageHeader` 改为 56dp 单行（22sp 标题），`HomeApp` 列表顶部避让由 76dp 降为 56dp + 8dp。
   - Miuix 顶栏改用 `MiuixBlurredTopBar`（`progressiveTextureBlur(24f, ProgressiveBlur.Top, curve 2.2)` + `BlendColorEntry(tint α 0.62)`，滚动 48dp 淡出），并把 `MiuixTopAppBar` 的 `color` 设为 `Color.Transparent`，不再用不透明底色盖住模糊层；COUI 顶栏同样透明并垫 `couiProgressiveBlur(Top)`。
2. **上下栏模糊真正采到内容**
   - 参考 `AppScaffold.kt`：内容不再被 Scaffold 的 padding 顶到栏下。新增 `LocalPageBarInsets` / `rememberPageContentPadding` / `pageBarTopInset`，三套界面的列表统一用 `contentPadding` 让位，滚动时内容从透明顶栏 / 悬浮底栏后面经过；Material 的 `MaterialLibrary` / `MaterialLocal` / `MaterialMine` / `MaterialSettings` / `MaterialSources` 也去掉了外层 `padding(top, bottom)`，改为列表内 `rememberPageContentPadding`。
3. **修复底栏按钮失灵（尤其是“推荐”点不进去）**
   - 根因：旧 `CapsuleDock` 用整栏手势判定点击，且闭包捕获了初始 `selectedIndex = 0`，从别的页点回“推荐”时被判定为已选中而跳过。
   - 参考 `FloatingBottomBar.kt`：每个 tab 独立 `clickable(role = Role.Tab, indication = null)`，回调与选中态改用 `rememberUpdatedState`；整栏 `pointerInput` 只在移动超过 `touchSlop` 后才接管拖拽，不消费点击。
4. **修复 Material 风格切换闪退 / 进不去**
   - 参考 `AppTheme.kt`：`SMusicTheme` 在组合期同步 `ThemeState`（之前只在 `SideEffect` 写，切换瞬间会出现主题与界面错配帧）；Material 动态取色改用非 composable 的 `dynamicColorScheme` 并在 `remember` 里 `runCatching` 兜底，失败回退基线配色；内容用 `movableContentOf` + `rememberUpdatedState` 保持身份，与 legado 一致。
5. **悬浮底栏液态玻璃与指示滑块重写**
   - 容器：Material `vibrancy + blur(12dp) + lens(10dp) + Highlight.Default + Shadow`，按压缩放（`layerBlock` 内缩放）；COUI `colorControls(1.25) + blur + Highlight`；Miuix 悬浮底栏直接使用 Miuix 原生 `GlassNavigationBar`（与 legado HyperOS 4 路径一致）。
   - 滑块：参考 legado `FloatingBottomBar` 的指示器 —— Material 用 `rememberCombinedBackdrop(页面采样源, 隐藏图标副本采样源)` 做 `lens(10dp*p, 14dp*p, true)` 折射 + 高光 / 阴影 / 内阴影，`onDrawSurface` 画指示色 ×(1-p) + 3% 黑，带速度形变；COUI 用玻璃胶囊 + 高光；关闭玻璃时退化为半透明指示色。
6. **COUI / MIUIX 推荐页改为卡片式**
   - `MiuixDiscover`、`CouiDiscover` 重做为完整推荐流：搜索栏、最近搜索、每日推荐渐变大卡片（播放全部）、猜你喜欢两列大卡片（`MiuixSongCard` / `CouiSongCard`）、热门推荐两列文字卡片、最近播放横向大卡片、音源状态卡片；搜索结果仍在同一页内切换显示（平台筛选、结果列表、加载更多）。
7. **Debug 运行日志**
   - `AppLog` 增强：每次启动写入会话分隔线、debug 版带线程名、内存 800 行 / 文件 512KB 上限、`file()/clear()/share()`；导出走 FileProvider 分享完整 `app.log` 并同步复制到外部私有目录。
   - 新增日志点：应用 / Activity 启动、主题切换（`setUiStyle` / `setLiquidGlass` / `setCapsuleDock`）、Material 动态取色失败回退、三套界面切页、玻璃采样源就绪（引擎与底色）、解析与播放链路等；设置页「诊断日志 → 运行日志」可展开最近 120 行并导出。

## v3.10-beta 更新亮点

这一版按 legado-with-MD3 的做法**完全重写液态玻璃与悬浮底栏**，并接入真实依赖库：

1. **引入官方库（`app/build.gradle.kts`）**
   - `io.github.kyant0:backdrop:2.0.1`（AndroidLiquidGlass：`layerBackdrop` 采样 + `drawBackdrop` 的 vibrancy / blur / lens / Highlight / Shadow）、`io.github.kyant0:capsule:2.1.3`（Shapes：`ContinuousCapsule` 连续胶囊）、`com.materialkolor:material-kolor-material3:6.1.0`（MaterialKolor 动态取色）。
   - Miuix 原生模糊 / 玻璃：`miuix-blur` / `miuix-glass` / `miuix-material`（0.9.5-rc06）；COUI 原生模糊：`coui-blur`（2.3.0）。
2. **液态玻璃完全重写（`LiquidGlass.kt`）**
   - 删除 v3.7/v3.8 自研 AGSL 引擎；`AppGlassBackdrop` 按引擎持有各自的采样源：Material 用 Kyant0 `LayerBackdrop`，Miuix 用 `miuix-blur` 的 `LayerBackdrop`，COUI 用 `coui-blur` 的 `LayerBackdrop`。
   - 悬浮胶囊玻璃：Material = `vibrancy + blur(12dp) + lens(10dp) + Highlight.Default + Shadow.Default`；Miuix = `blur + CapsuleLensShader 胶囊透镜（runtimeShaderEffect）+ GlassEdgeStrokes 描边`（与 legado `MiuixBarEffects.kt` 一致）；COUI = `colorControls(1.25) + blur`。
   - 顶栏玻璃：Material = `vibrancy + blur(12dp) + lens(24dp) + 高光 + 4% 阴影`；Miuix = `progressiveTextureBlur(ProgressiveBlur.Top, curve 2.2)`；COUI = `progressiveBlur(ProgressiveBlur.Top)`。Android 13 以下或开关关闭时全部退化为纯色，不再自绘。
   - 播放页（`PlayerScreen.kt`）改用 Kyant0 玻璃面板与采样源。
3. **玻璃不再改变背景、卡片与配色**
   - 删除 `AmbientBackground` 的玻璃分支（开启液态玻璃不再换成高饱和光晕背景）；`surfaceCard` / `MiuixGlassCard` / `CouiGlassCard` 恢复纯色原生卡片；`SMusicTheme` 的配色不再因玻璃开关变化。
   - Miuix / COUI 的 `Scaffold` 容器色恒为原生 surface / backgroundWithCard，顶栏与底栏保持原生组件，只是背后垫上原生玻璃采样层。
4. **Material 动态取色改用 MaterialKolor**
   - `SMusicTheme` 用 `rememberDynamicColorScheme(seedColor = 壁纸主色, isDark, style = PaletteStyle.TonalSpot)` 生成完整 Monet 调色板，始终生效（不再因为开启液态玻璃丢失动态取色）。
5. **悬浮胶囊底栏重写（`CapsuleDock.kt`）**
   - 按 legado `FloatingBottomBar`：64dp 胶囊（Material 用 `ContinuousCapsule`，Miuix / COUI 用 50% 圆角）、`vibrancy/blur/lens` 玻璃材质、按压缩放、指示胶囊弹簧跟随、点按 / 左右拖动 / rubberband 回弹 / 惯性甩动。
   - 底栏固定悬浮规则同 legado：COUI 恒悬浮（设置项禁用并提示），Material / Miuix 跟随「悬浮底栏」开关；关闭时恢复原生通栏底栏。
   - 悬浮模式下底栏与迷你播放条作为浮层盖在预留的底部区域上，页面背景与内容布局不变。

## v3.9-beta 更新亮点

1. **发现改为「推荐」页 + 独立搜索页（`HomeApp.kt`）**
   - 标签「发现」改名「推荐」：搜索入口胶囊、每日推荐大卡片（渐变 + 播放全部）、猜你喜欢两列大卡片（收藏 + 最近播放）、热门推荐两列文字大卡片、最近播放横向大卡片、音源状态卡。
   - 搜索独立成页：页头右侧搜索图标或推荐页搜索胶囊进入，带返回、搜索框、平台胶囊、热门 / 最近搜索与结果列表。
2. **液态玻璃透出内容而不是盖住（`HomeApp.kt` / `CapsuleDock.kt`）**
   - 整页（氛围背景 + 列表内容）录制成 `BackdropSource`，顶栏与底栏改为浮层盖在内容之上：顶栏 `gradualBlur` 对下方内容做 5 层渐进模糊，悬浮底栏用 `glass` 采样内容层做模糊 + 折射 + 色散；内容从栏后滚过仍可见。
   - 顶栏 / 底栏玻璃染色改为更通透（白 0.18 / 黑 0.16），不再整块盖住。
3. **设置改名与独立「外观」页**
   - 设置 → 外观 → 外观设置：界面风格、悬浮底栏、悬浮底栏液态玻璃集中在一页。
   - 「胶囊模式」改名「悬浮底栏」，「液态玻璃」改名「悬浮底栏液态玻璃」（三套界面设置页同步改名）。
4. **Miuix / COUI 恢复原生组件**
   - 移除 v3.7 给 Miuix / COUI 叠加的自绘玻璃顶栏与胶囊底栏，恢复原生 `MiuixTopAppBar` / `MiuixNavigationBar` 与 `CouiTopAppBar` / `CouiNavigationBar`（按 legado 的用法，不额外改风格）。

## v3.8-beta 更新亮点

这一版按用户要求**放弃 v3.7 的主界面与自研玻璃绘制，直接按 `olbyine-music-main` 重写**：

1. **液态玻璃引擎重写（`LiquidGlass.kt`，直接移植 olbyine `Backdrop.kt`）**
   - `BackdropSource` 把氛围背景层录制成 GraphicsLayer；玻璃面板在自己的绘制区域从背景层按坐标采样 → 颜色矩阵提饱和（1.5）→ `RenderEffect` 高斯模糊（大半径自动降采样）→ Android 13+ 串联 AGSL 透镜着色器（圆角矩形 SDF + `circleMap` 法线弯折 + 7 次可见光谱色散）→ 高光着色器按重力方向描边（`TYPE_GRAVITY` 低通滤波）→ 玻璃染色 / 顶部受光 / 底部厚度 / 内圈发丝描边。
   - 渲染效果按参数缓存（WeakHashMap），静止时不重建着色器链；绘制异常全部兜底为半透明纯色，不会因玻璃崩溃。
   - `gradualBlur` 多层渐进模糊用于顶栏（5 层不同强度 + 垂直渐变蒙版 + 染色），底栏胶囊 / 迷你播放条 / 卡片统一走新 `glass` 引擎。
   - 降级：Android 12 模糊 + 饱和度；Android 8–11 半透明纯色。
2. **主界面彻底重写（新增 `HomeApp.kt`，替换旧 `MaterialApp` 主壳与发现页）**
   - 结构按 olbyine 主壳：全屏氛围背景（含底色）作为玻璃采样源 + 大标题页头（`GlassPageHeader`，30sp ExtraBold，玻璃下带渐进模糊）+ 内容页 + 玻璃迷你播放条（底部 2.5dp 进度条）+ 悬浮胶囊底栏（胶囊模式）。
   - 发现页重排为最干净的 LazyColumn 结构：玻璃胶囊搜索框 + 渐变「搜索」按钮 → 可横向滚动平台胶囊 → 空态（热门搜索 / 最近搜索 / 音源状态三张 26dp 玻璃卡片）或结果（计数 + 歌曲行 + 胶囊加载更多）。
   - 资料库 / 本地 / 我的 / 设置 / 音源 / 关于沿用原有页面实现（已改为 `internal` 供新主壳调用）。
3. **胶囊底栏重写（`CapsuleDock.kt`）**
   - 按 olbyine `LiquidTabBar` 实现：64dp 胶囊，`Animatable` 指示胶囊弹簧跟随；点按切换、拖动时 rubberband 回弹、松手按速度惯性甩动到最近项、按压拉伸；开启液态玻璃时为真实折射 + 色散 + 受光高光玻璃。
   - 胶囊模式开关保留（设置 → 材质 → 胶囊模式）；关闭后恢复通栏 `NavigationBar`。Miuix / COUI 开启液态玻璃时同样使用新玻璃顶栏与胶囊底栏，关闭时恢复原生组件。
4. **歌词保持 v3.7 的加大加粗版本**：当前句 31sp Black + 柔光阴影，非当前句 26sp ExtraBold/Bold，译文 16.5sp Bold，递进高斯模糊 1.2 / 2.6 / 4.2 / 5.8dp。

## v3.7-beta 更新亮点

这一版按用户要求继续重构：**新增胶囊模式底栏**、**重写液态玻璃引擎**、**解决 Miuix / COUI 与液态玻璃打架**、**参考 olbyine-music 重构主界面与上下栏模糊**、**歌词再次加大加粗**。

1. **胶囊模式（设置 → 材质 → 胶囊模式，默认开启）**
   - 三套界面共用新的悬浮胶囊底栏 `CapsuleDock`（`CapsuleDock.kt`，参考 olbyine `LiquidTabBar` 与 legado `FloatingBottomBar`）：64dp 高、左右 18dp 悬浮的胶囊，选中指示胶囊用弹簧跟随；支持点按切换、左右拖动实时跟随、松手按速度惯性甩动到最近项、按压整体回弹；开启液态玻璃时整个胶囊为折射玻璃，指示胶囊带主色染色与高光。
   - 设置页「材质」区新增开关并持久化（`Store.capsuleDock` → `Repository` → `AppViewModel` → `ThemeState.capsuleDock / IsCapsuleDock`）；关闭后恢复各界面原本的通栏底栏（`NavigationBar` / `MiuixNavigationBar` / `CouiNavigationBar`）。
2. **液态玻璃引擎重写（`LiquidGlass.kt`）**
   - 参考 olbyine `Backdrop.kt / GlassSystem.kt` 与 legado `MiuixBarEffects.kt / TopBarLiquidGlass.kt`：采样源在模糊后串联饱和度矩阵（vibrancy 1.55），AGSL 着色器升级为折射带 28dp、弯折 1.05、R/G/B 三通道色散 18%、新增重力感应受光方向（`rememberGlassLightState` + `TYPE_GRAVITY` 低通滤波）驱动边缘定向高光。
   - 新增 `Modifier.glassBarBlur(edge)`：顶栏 / 底栏渐进模糊（模糊采样层 + 垂直渐变 DstIn 蒙版 + 玻璃染色 + 主色发丝线），滚动内容从栏下经过时有毛玻璃过渡。
   - 玻璃本体、虹彩染色、镜面高光、内圈虹彩描边保留并加强；三档降级（Android 13+ AGSL / Android 12 模糊 + 饱和度 / Android 8–11 半透明）不变。
3. **解决 Miuix / COUI 与液态玻璃打架**
   - 开启液态玻璃时，Miuix / COUI 顶栏改用自绘 `GlassPageHeader`（带顶部渐进模糊），底栏走玻璃胶囊（关闭胶囊模式时原生导航栏改透明底色），Scaffold 容器透明、卡片走 `MiuixGlassCard` / `CouiGlassCard` 玻璃外壳；原生组件自带的底色、阴影不再与玻璃叠加冲突。关闭液态玻璃时恢复各自原生顶栏 / 底栏 / 卡片。
4. **主界面完全重构（Material 3 界面，`MaterialApp.kt` / `AppCore.kt` / `CapsuleDock.kt`）**
   - 新页头 `GlassPageHeader`：30sp ExtraBold 大标题 + 副标题 + 返回圆钮 + 品牌标，液态玻璃下带顶部渐进模糊。
   - 发现页重排：胶囊玻璃搜索框（`BasicTextField` + 搜索图标 + 清空）配主色渐变「搜索」按钮；平台标签改为可横向滚动的玻璃胶囊；空态改为「热门搜索 / 最近搜索 / 音源状态」三张 24dp 圆角玻璃卡片；结果列表带结果计数与平台标签、加载更多改为胶囊按钮。
   - 迷你播放条重做（`MiniPlayerBar`）：66dp 玻璃胶囊，底部新增 2.5dp 主色渐变播放进度条（参考 olbyine `MiniPlayerSurface`）。
5. **歌词加大加粗（`PlayerScreen.kt`）**
   - 当前句 31sp `FontWeight.Black`、放大 1.06、行高 40sp、字距 -0.5sp，加黑色柔光投影；非当前句 26sp（相邻句 `ExtraBold`、更远 `Bold`）、行高 34sp；译文 16.5sp `Bold`；保留 Apple Music 式递进高斯模糊（1.2 / 2.6 / 4.2 / 5.8dp，`Unbounded`，320ms 过渡）与透明度 0.62 / 0.36 / 0.22。

## v3.6-beta 更新亮点

这一版针对 v3.5 的三处回退做了修复，并参考了用户提供的 `legado-with-MD3` 源码（关于页、Miuix / COUI 设置写法、Haze / Mochi / kyant backdrop 玻璃结构）：**恢复并加强液态玻璃的折射/模糊/虹彩效果**、**恢复 Apple Music 歌词的加粗与递进高斯模糊**、**新增三套界面各自的独立「关于」页**。

1. **液态玻璃效果恢复并加强（`LiquidGlass.kt`）**
   - 修复根因：v3.5 把「整页 UI」录制为玻璃采样源，玻璃面板叠在纯色卡片上互相采样，导致既看不到模糊也看不到折射；现在采样源只包含 `AmbientBackground` 的彩色光晕层（液态玻璃开启时提高光晕饱和度与数量），玻璃面板真正折射/模糊底下的色彩。
   - AGSL 折射着色器升级：折射带 26dp、弯折量 0.85、R/B 色散 14%、饱和度提亮（vibrancy 1.4–1.5）、边缘受光提亮；叠加虹彩染色（主色 → 辅色 → 薄荷绿）、左上镜面高光、顶部内沿高光、底部厚度阴影、内圈虹彩描边（2dp 主色/辅色渐变）与外圈受光描边。
   - 玻璃本体改为更通透的浅色亮玻璃 / 深色烟玻璃，让底下的折射色彩透出来；三档降级（Android 13+ AGSL 折射 / Android 12 模糊 / Android 8–11 半透明）不变。
   - 播放页新增独立玻璃采样源（模糊封面氛围背景），底部工具胶囊在开启液态玻璃后是真实折射玻璃；Miuix / COUI 的卡片也接入液态玻璃外壳（`GlassCards.kt`，开启时容器透明 + 玻璃面板，关闭时保持原生卡片）。
2. **Apple Music 歌词恢复粗体 + 递进高斯模糊（`PlayerScreen.kt`）**
   - 当前句 26sp `FontWeight.Black`、放大 1.04，译文 15sp SemiBold；非当前句按距离递进 `Modifier.blur` 1.4 / 3.0 / 4.6 / 6.2dp（`BlurredEdgeTreatment.Unbounded`，320ms 过渡），配合透明度 0.52 / 0.32 / 0.20 与缩放 0.97 / 0.94。
3. **新增独立「关于」页（`AboutPages.kt`）**
   - 参考 legado `MiuixAboutScreen`：大 Logo + 应用名 + 版本胶囊 + 一句话简介，分组卡片包含项目主页（GitHub）、检查更新（Releases）、开源许可（LICENSE）、第三方开源组件（Compose / Material 3、Media3、Miuix、COUI、OkHttp、Coil、QuickJS Wrapper、Coroutines，点击跳转各自仓库）、免责声明与隐私说明、诊断日志（崩溃报告数 / 列表 / 导出全部 / 清空 / 刷新）。
   - 三套界面各有一套原生实现：`MaterialAboutPage`（Material 3 玻璃卡片）、`MiuixAboutPage`（Miuix 卡片 + `ArrowPreference` 分组，头部版式对齐 legado）、`CouiAboutPage`（`PreferenceCategory` + `CardListGroup`）；「我的」与「设置 → 关于」入口均可进入，顶栏标题/副标题/返回随之切换。
   - 注：`SaltPlayerSource-12.9.0` 目录内只有翻译与说明文档，没有 Kotlin 源码可供参考，播放器部分沿用 v3.5 的 Apple Music 版式并按要求恢复歌词效果。

## v3.5-beta 更新亮点

这一版把 UI 体系彻底重置：Miuix 与 COUI 不再是「换色主题」，而是两套**彼此独立、整套由各自官方组件库搭建的专属界面**；液态玻璃重置为克制的中性玻璃材质开关；播放页按 Apple Music 的「正在播放」版式重做。

1. **三套彼此独立的专属界面（结构级重写）**
   - `SMusicRoot` 只负责共享的播放页 / 通知权限 / 全局提示，按 `UiStyle` 分发到 `MaterialApp`、`MiuixApp`、`CouiApp` 三个完全独立的界面实现；删除了旧版「按风格在共享组件里写分支」的 `PlatformComponents.kt`、`Components.kt`、`SearchScreen.kt`、`LibraryScreen.kt`、`LocalScreen.kt`、`MineScreen.kt`、`SettingsScreen.kt`、`SourcesScreen.kt`。
   - 新增 `AppCore.kt`（共享数据与外观件：本地扫描、在线音源库、封面 / 徽标 / 迷你播放条 / 歌曲菜单与添加到歌单弹层、`surfaceCard`、`AmbientBackground`）与 `AppControllers.kt`（本地音乐与音源管理的共享状态、权限与文件选择、导入对话框），三套界面只共享逻辑，不共享版式。
2. **Miuix 专属界面（`MiuixApp.kt`，全部真实 Miuix 组件）**
   - 骨架：`Scaffold`（含弹层宿主）+ 可折叠大标题 `TopAppBar`（`MiuixScrollBehavior` + 列表 `nestedScroll`）+ 通栏 `NavigationBar / NavigationBarItem` + 底部迷你播放 `Card`；页面背景与分隔遵循 HyperOS 规范（16dp 卡片、纯色、无描边无投影）。
   - 控件：搜索与本地过滤用 `TextField`，主按钮 `Button(buttonColorsPrimary())`，资料库 / 平台切换 `TabRow`，分组标题 `SmallTitle`，设置页全部用 `RadioButtonPreference` / `SwitchPreference` / `ArrowPreference`，歌曲菜单用 `OverlayBottomSheet`（位于 Scaffold 弹层宿主内）。
3. **COUI 专属界面（`CouiApp.kt`，全部真实 COUI 组件）**
   - 骨架：`Scaffold` + `TopAppBar`（`COUIScrollBehavior` 滚动折叠大标题）+ 通栏 `NavigationBar` + 迷你播放 `Card`（24dp 圆角）；所有列表加 `overScrollVertical()` 与顶栏 `nestedScrollConnection`。
   - 设置页严格按 COUI 规范书写：`PreferenceCategory` + `Card` + `CardListGroup { item { SwitchPreference / ArrowPreference / RadioButtonPreference } }`，不手写分隔线和行内边距；输入框 `TextField(TextFieldMode.Rectangle)`，按钮 `Button(buttonColorsPrimary())`，歌曲菜单 `OverlayBottomSheet`。
4. **液态玻璃重置为「中性玻璃」材质开关**
   - 去掉上一版被诟病的蓝紫粉染色、彩色外发光与彩色描边，只保留：背景实时模糊 + AGSL 边缘折射（轻微色散）+ 玻璃本体 + 左上镜面高光 + 顶部内沿高光 + 底部厚度阴影 + 发丝描边。
   - 深浅自适应：浅色主题是「亮玻璃」（乳白半透明 + 深色发丝边），深色主题是「暗玻璃」（烟灰半透明 + 亮边）；开关只改变材质，不再把整个调色板改成暗色（`withGlass()` 仅标记 `glass = true`），Material 3 基线改为中性蓝、COUI 回归 ColorOS 蓝 `#0080FF`。
   - 三档降级保持不变：Android 13+ AGSL `RuntimeShader` 折射，Android 12 系统 `BlurEffect` 模糊，Android 8–11 半透明表面；无背景采样时自动退回普通半透明卡片，绝不抛异常。
5. **播放页更接近 Apple Music**
   - 模糊封面氛围背景 + 大圆角方形封面（播放时放大、暂停时回缩，轻点切换歌词）+ 左对齐粗体歌名与歌手 + 音质小标。
   - 可点按 / 拖动的细进度条（拖动加粗），左侧已播放、右侧剩余 `-m:ss`；随机 / 上一首 / 白色圆形播放暂停键（缓冲转圈）/ 下一首 / 循环（单曲循环 `RepeatOne`）。
   - 底部玻璃工具胶囊（歌词 / 音质 / 待播队列 / 添加到歌单），开启液态玻璃时为真实玻璃面板；右上角打开深色「音质与接下来播放」弹层；歌词左对齐大号粗体、当前句纯白放大、远处逐级淡出、自动滚动、点句跳转；顶部下滑可收起播放页。

## v3.4-beta 更新亮点

这一版把液态玻璃从「独立皮肤」改为可叠加在任意风格上的**开关**，Miuix 与 COUI 接入官方 Compose 组件库，播放页按 Apple Music 的「正在播放」版式重做（界面体系在 v3.5-beta 中进一步重写为三套专属界面）。

1. **液态玻璃改为「材质」开关（不再独占一套风格）**
   - 设置页新增「材质 → 液态玻璃」开关（Miuix / COUI 下就是组件库真实的 `SwitchPreference`），可叠加在 Material 3 / Miuix / COUI 任意风格之上；旧版本选过「液态玻璃」的用户自动迁移为「Material 3 + 液态玻璃开」。
   - 液态玻璃按系统能力三档降级：**Android 13+** 背景采样 → 高斯模糊 → `RuntimeShader`（AGSL）圆角矩形 SDF 折射——边缘带内按法线向内弯折采样并做 R/B 色散；**Android 12** 背景模糊 + 玻璃染色/高光/描边；**Android 8–11** 半透明渐变玻璃体 + 双层描边（无模糊）。再叠加蓝紫粉鲜亮染色、左上镜面高光、顶部内沿高光、底部内阴影与彩色外发光。
   - 开关开启后，全应用的 `glassSurface`（卡片、顶栏、悬浮底栏、迷你播放条、按钮、输入框等）自动切换为实时折射玻璃；关闭则回到所选风格的实体表面。
2. **Miuix / COUI 真正接入官方组件库**（`top.yukonga.miuix.kmp:miuix-*-android:0.9.5-rc06`、`io.github.suqi8.coui.kmp:coui-*-android:2.3.0`）
   - 两套风格分别由真实的 `MiuixTheme` / `COUITheme` 包裹（`ThemeController` 下发 HyperOS 蓝 / ColorOS 绿与深浅色），不再是自绘模拟外观。
   - 顶栏：`SmallTopAppBar`（标题 + 副标题 + 返回图标，自带状态栏 insets）；底栏：`NavigationBar` + `NavigationBarItem`（COUI 使用 `coui-icons` 的 Search / Music / Folder / Contacts 真实图标）；资料库标签：`TabRow`；设置页：`SmallTitle`/`PreferenceCategory` + `Card` + `SwitchPreference`（跨平台匹配、液态玻璃开关）+ `ArrowPreference`（数据管理与诊断操作）；主按钮：`Button`（`ButtonDefaults.buttonColorsPrimary()`）。
   - 移除了旧版手写的 Miuix/COUI 底栏与风格模拟色块，风格切换即切换整套组件库骨架。
3. **播放页重做为 Apple Music 风格**
   - 背景：整张封面放大模糊 + 深色渐变蒙层；大圆角方形封面带深投影，播放时放大、暂停时回缩；左侧歌名 + 强调色歌手，右侧收藏与添加到歌单。
   - 进度条：可点按 / 拖动的细胶囊条（拖动时加粗并显示圆形滑块），左侧已播放时长，右侧剩余 `-m:ss`。
   - 控制区：随机 / 上一首 / 白色圆形播放暂停键（加载时转圈）/ 下一首 / 循环（单曲循环换 `RepeatOne`），整块托盘在液态玻璃开启时变为真实玻璃面板；底部「歌词 / 输出 / 待播」三枚功能胶囊。
   - 歌词：左对齐大号粗体、当前句纯白放大、远处逐级淡出，自动滚动、点击任意一句跳转；音质与播放队列改为深色底部弹层。
4. **构建工具链升级**（为接入上述两个组件库）
   - Kotlin 2.5.0（AGP 内置）/ AGP 9.5.3 / Gradle 9.9.4 / Compose BOM 2026.12.00 / compileSdk 37.2 / build-tools 37.0.0；minSdk 保持 26。

## v3.3-beta 更新亮点

这一版重做液态玻璃材质、重排底部导航为「发现 / 资料库 / 本地 / 我的」，新增本地音乐扫描播放，并细磨播放页与 Apple Music 歌词。

1. **底部导航改为 发现 / 资料库 / 本地 / 我的**
   - 发现：搜索与热门发现页；资料库：收藏 / 最近 / 歌单；本地：扫描设备音频（MediaStore，Android 13+ 请求 `READ_MEDIA_AUDIO`），支持搜索过滤、全部播放、重新扫描，本地歌曲可直接播放并在线匹配歌词；我的：个人卡片、收藏/最近/歌单统计、设置与音源管理入口（更多个人功能后续加入）
2. **液态玻璃彻底重做**
   - 新的玻璃材质：真实背景模糊（36dp）+ 蓝紫粉鲜亮染色 + 左上镜面高光 + 顶部内沿高光 + 底部内阴影（玻璃厚度）+ 双层玻璃描边（外圈亮白 / 内圈冷光）+ 彩色外发光
   - 背景改为高饱和蓝 / 紫 / 粉 / 青大光斑深空底，让模糊后的玻璃有真实通透感
   - 顶栏渐进模糊、悬浮底栏可拖动指示胶囊（独立高亮玻璃胶囊 + 彩色辉光）、迷你播放条、播放页控制坞与全部按钮均使用实时背景模糊
3. **播放页与歌词细磨**
   - 播放页以封面 + 光晕作为独立模糊源，控制坞 / 返回 / 音质 / 循环 / 收藏 / 功能胶囊都是真实模糊玻璃；播放键改为玻璃珠质感渐变按钮；进度条加粗到 5dp 并带发光圆点；封面页下滑可收起播放页
   - 歌词改为 Apple Music 式左对齐：当前句 30sp ExtraBold 纯白柔光，非当前句按距离 1.4 / 3.4 / 5.6 / 7.5dp 递进模糊并缩小淡出，当前句保持屏幕偏上位置自动滚动

## v3.2.1-beta 更新亮点

- **移除「LX 绿意盎然」风格**：风格列表精简为 4 套（Material 3 / MIUIX / COUI / 液态玻璃）；默认风格改为 Material 3；旧版本保存的 `lx` / `green` 等皮肤键自动回落到默认风格，无需重新设置。
- 同步清理 LX 专属调色板、播放页 LX 封面形态与设置页说明文案。

## v3.2-beta 更新亮点

这一版针对你提供的两份崩溃日志定位并修复了前台服务闪退，按官方 UI 库规范重做 MIUIX / COUI 风格，补上液态玻璃的滑动交互与背景模糊，并把歌词改成 Apple Music 的粗体 + 递进模糊样式。

1. **修复播放闪退（`ForegroundServiceDidNotStartInTimeException`）**
   - 崩溃日志 `crash-20261220-000002.log` 显示：`Context.startForegroundService()` 后 `PlaybackService` 未在系统超时（约 10 秒）内调用 `startForeground()`，被系统判定 `ForegroundServiceDidNotStartInTimeException` 杀掉（日志里 onCreate 后约 30 秒才 onDestroy）
   - 根因：Media3 的 `MediaSessionService` 只在播放真正进入「进行中」时才调用 `startForeground()`，而 `PlayerManager.loadCurrent` 在解析成功后就 `startForegroundService()`，解析/缓冲稍慢就会超时
   - 修复：`PlaybackService.onCreate` 立刻用占位通知调用 `ServiceCompat.startForeground(1001, …, FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)` 进入前台，再让 Media3 用同一通知 ID / 渠道原地更新（`DefaultMediaNotificationProvider.Builder().setNotificationId(1001).setChannelId("default_channel_id")`）；`onStartCommand` / `onUpdateNotification` 兜底补调，`onTimeout` 主动 `stopSelf()`，全链路异常捕获写日志
   - 另一份 `exit-…-REASON_CRASH.log` 为早期无日志版本的异常退出（系统未给堆栈），新版本会由 CrashLogger 生成带堆栈与崩溃前日志的报告
2. **MIUIX / COUI 按官方库规范实现（不再只是换配色）**
   - 参考 [compose-miuix-ui/miuix](https://compose-miuix-ui.github.io/miuix/zh_CN/) 与 [suqi8/coui](https://suqi8.github.io/coui/zh_CN/)：
   - **MIUIX（HyperOS / Miuix）**：纯色浅灰底、16dp 卡片无描边无阴影、大标题顶栏（左右 26dp、29sp）、通栏底部导航（1dp 发丝分隔线 + 56×28dp 选中胶囊 + 24dp 图标 + 11sp 标签）、设置分组标题用主色 14sp SemiBold、列表行垂直 8dp
   - **COUI（ColorOS 17）**：24dp 大圆角卡片 + 柔和投影（浅色 10dp 低透明、深色更深）、分组内分隔线对齐标题并距卡片边缘 16dp、顶栏 16dp 边距 / 30sp 大标题、通栏胶囊底栏（56×30dp 指示胶囊 + 11sp 标签）、设置分组标题 16sp Bold
   - 设置页「风格选择」的预览缩略图改为按各风格真实版式绘制（卡片圆角、顶栏、底栏形态、玻璃高光各不相同）
3. **液态玻璃：真实背景模糊 + 可滑动底栏**
   - 新增 `LiquidGlass.kt`：用 Compose 1.8 的 `GraphicsLayer` 录制页面内容为背景纹理，`BlurEffect`（API 31+）生成模糊层，`liquidGlassSurface` 在裁剪形状内按屏幕坐标偏移绘制模糊背景 + 高光渐变 + 玻璃描边；顶栏支持渐进模糊（`progressive = true`）
   - 悬浮底栏的选中指示胶囊可**左右拖动**：拖动时实时跟随手指，松手吸附到最近标签并弹簧回弹切换页面
   - 液态玻璃风格下 MiniPlayer、顶栏、悬浮 Dock 都显示实时模糊的玻璃表面
4. **Apple Music 风格歌词**
   - 当前句：27sp ExtraBold + 收紧字距 + 柔光阴影；非当前句：24sp Bold，按距离 1.6dp / 3.0dp / 4.5dp 递进模糊并衰减透明度与缩放，切换时 420ms 动画
   - 依然轻点封面或左右滑动切换，无专门歌词按钮

## v3.1-beta 更新亮点

这一版重点修复闪退、加入可自动导出的崩溃诊断日志，并把界面重写为现代简约风格、重做液态玻璃。

1. **修复闪退（根因 + 全面加固）**
   - 根因定位：直连解析内部是同步 OkHttp（`Net.getString` / `verifyUrl`），此前在 `PlayerManager.loadCurrent`（`Dispatchers.Main.immediate`）中直接调用，会触发 `NetworkOnMainThreadException` 或卡死主线程 → 已在 `Repository.tryDirect()` 外包 `withContext(Dispatchers.IO)`
   - `SMusicApp.onCreate` / `AppGraph.init`、`PlaybackService.onCreate / onTaskRemoved / onDestroy`、`Repository.init`、`PlayerManager` 启动播放服务、`LxSourceEngine` 初始化与销毁全部加异常捕获并写入日志；初始化失败不再直接闪退，而是显示「启动异常」页（可「重试启动」或「导出日志」）
   - QuickJS 运行时保持懒加载、异常回传脚本；release 混淆保留 `com.whl.quickjs.**`
2. **诊断日志与 Debug 自动导出**
   - 新增 `Diagnostics.kt`：`AppLog` 内存环形缓冲 400 行 + 追加写入 `files/diagnostics/app.log`；`CrashLogger` 通过 `setDefaultUncaughtExceptionHandler` 捕获 Java 崩溃，并在下次启动读取 `ActivityManager` 历史退出原因（Native 崩溃 / ANR / 信号终止 / 初始化失败等）连同系统堆栈与崩溃前日志写成报告
   - **Debug 版**：崩溃后的下一次启动约 0.9 秒自动弹出系统分享面板导出最新一份未导出的报告；所有版本也可在「设置 → 诊断日志」查看报告列表、单份/全部导出、删除/清空、展开并导出 `app.log`
   - 报告同时写入应用私有 `files/diagnostics/` 与 `Android/data/<包名>/files/diagnostics/`，通过 FileProvider 授权分享，也可 `adb pull`
3. **现代简约 UI 重写（结构级，不是换配色）**
   - 骨架改为「大标题顶栏 + 悬浮胶囊底栏 + 悬浮播放条」，去掉抽屉导航；卡片圆角 18–26dp、无描边（玻璃风格除外）、胶囊按钮、分段标签、歌单 2 列网格、圆角封面
   - 搜索 / 音乐库 / 音源 / 设置 / 播放页全部重写；播放页控制区改为悬浮「控制坞」卡片，大圆角封面 + 高光反射 + 大号歌名
   - 液态玻璃按 origo-x / legado-with-MD3 的思路重做：模糊封面动态背景（放大 1.18 + 72dp 高斯模糊）+ 缓慢呼吸的蓝 / 粉 / 青光晕 + 顶部渐进压暗 + 高光渐变卡片 + 高光描边 + 渐变播放键；非玻璃风格改为主题柔和渐变 + 两团主题色光晕
   - 歌词改为 Apple Music 风格：当前句 23sp 加粗高亮，邻近句按距离衰减透明度与缩放，上下渐隐遮罩；仍然轻点封面或左右滑动切换，无专门歌词按钮
4. **音源线路补强**
   - QQ 增加寻回解析 `api.xunhuisi.store`（`music_url`，完整音轨）；酷我增加车载端 `nmobi.kuwo.cn` 线路；酷狗增加海棠 `kg_song_kw.php` 线路，全部经过音频文件头与截断 / 试听片段校验

## v3.0-beta 更新亮点

这一版以 [lyswhut/lx-music-mobile](https://github.com/lyswhut/lx-music-mobile) 为蓝本**完全重构界面**，同时修好了网易云歌曲无法播放的问题。

1. **界面按 LX Music 移动版重构，彻底摆脱「AI 风」**
   - 整体骨架改为 LX Music 的结构：透明顶栏（汉堡菜单 + 当前页标题 18sp）→ 抽屉导航（Logo + 大字品牌 + 图标菜单）→ 内容页 → 底部常驻播放条（6dp 顶角、进度线、方形封面、标题/歌手、播放/下一首）
   - 导航精简为 **搜索 / 音乐库 / 音源 / 设置** 四个入口；「音乐库」内用下划线标签切换 收藏 / 最近 / 歌单，二级页面有独立返回栏
   - 配色回归 LX 默认主题：主色 `#4DAF7C` 绿意盎然、浅绿 30% 底 `#DFEFE6`、白卡片 + 1dp 发丝分隔线、深色文字 `#212121`；圆角收敛到 2–6dp，去掉大面积玻璃渐变、光斑和 18–26dp 大圆角
   - 列表、卡片、按钮、弹层（BottomSheet / Dialog）、搜索框全部改为扁平紧凑的 LX 式排版；**五套风格（LX / Material 3 / MIUIX / COUI / 液态玻璃）仍然可在设置里切换**，现在统一为 LX 布局骨架，只切换配色、材质与播放页主视觉
   - 播放页按 LX Music 的 `PlayDetail` 重做：顶栏（收起 + 歌名/来源 + 音质）→ 主视觉区（方形封面 / 歌词，**轻点封面或左右滑动切换**，无专门歌词按钮）→ 2dp 细进度条 + 时间 → 上一首 / 播放 / 下一首 + 循环 + 收藏 → 底部文字操作（音质 / 线路 / 歌单）；歌词逐句高亮、非当前行淡出、可点句跳转，液态玻璃风格下保留模糊封面与上下渐隐遮罩
2. **修复网易云歌曲无法播放**
   - 根因定位：App 原先的网易云搜索走 eapi 加密 `/api/cloudsearch/pc`（`interface.music.163.com/eapi/batch`），实测返回 HTTP 200 但响应体为空，导致搜索不到歌或拿不到可用 ID；且 VIP 歌曲的 `enhance/player/url` 返回 `url:null`、`outer/url` 只会 302 到下载页
   - 搜索改为三线路：**明文 `POST music.163.com/api/cloudsearch/pc`** 优先（兼容新旧字段结构，含封面/时长/各档音质），失败再回退 eapi 与旧版 `search/get/web`
   - 播放新增 **网易云 海棠解析线路**：`musicapi.haitangw.net`（备用 `music.haitangw.cc`）`wy_song_kw.php`，按音质映射 `standard / exhigh / lossless`，实测 VIP 歌曲可返回完整 4.1MB / 10.3MB / 52.8MB FLAC 音轨，且通过现有音频头与截断校验
   - 原有 `enhance` / `outer` 线路保留为后备；直连全部失败时仍会自动回退内置 fish_music 音源脚本
3. **音源引擎稳定性修复**
   - `Net.normalizeUrl`：对脚本返回的 URL 统一做 OkHttp 规范化 / 非法字符百分号编码，避免未编码中文、空格导致请求抛异常
   - 脚本 HTTP 请求过滤 `content-length / host / connection` 等受限请求头；请求异常时立即把错误回传给脚本，不再卡到超时；初始化超时 15s → 25s
   - 音源启用/回退逻辑改为按 `sourceId` 精确校验，当前音源解析失败时记录日志并自动用内置 fish_music 重试
   - 旧版本遗留的默认风格（液态玻璃）与旧内置音源记录会自动迁移 / 清理，升级后默认进入 LX 风格

## 安装包

- 正式签名版（推荐）：`dist/S-Music-v3.11-beta.apk`（已混淆压缩）
- 调试版（可共存，含崩溃自动导出）：`dist/S-Music-v3.11-beta-debug.apk`（包名带 `.debug` 后缀）
- 校验值：`dist/SHA256SUMS.txt`

安装：将 APK 传到 Android 手机（Android 8.0 及以上）后点击安装，首次播放时允许通知权限即可获得后台播放与锁屏控制。

## 已实现功能

- **发现页**：搜索框 + 平台标签（全部 / QQ / 网易 / 酷狗 / 酷我）+ 聚合结果列表；未搜索时展示最近搜索、热门搜索与音源状态
- **资料库**：收藏 / 最近播放 / 自建歌单三个标签；歌单支持新建、添加歌曲、移除歌曲、删除；「播放全部」一键入队
- **本地音乐**：MediaStore 扫描本机音频（MP3 / FLAC / M4A 等），支持搜索过滤、全部播放、重新扫描，本地歌曲支持后台播放与在线歌词匹配
- **我的**：个人卡片、收藏 / 最近 / 歌单统计、设置 / 音源管理 / 关于入口
- **播放器**：Apple Music 风格正在播放页 —— 封面模糊氛围背景、大圆角封面（轻点切歌词、下滑收起）、左对齐标题与歌手、收藏与歌单入口、可点按/拖动的细进度条（剩余时长 `-m:ss`）、白色圆形播放键与随机 / 上一首 / 下一首 / 循环、底部玻璃工具胶囊（歌词 / 音质 / 待播 / 添加到歌单）；歌词左对齐粗体、当前句放大、远景渐隐、点击跳转；音质切换与播放队列为深色底部弹层
- **音质切换**：标准 128K / 高品质 320K / 无损 FLAC / Hi-Res 24bit（取决于歌曲与音源支持情况，自动降级）
- **后台播放**：Media3 `MediaSessionService` 前台服务、通知栏与锁屏媒体控制、音频焦点与耳机拔出暂停
- **音源中心**：当前音源状态卡、文件导入 `.js`、链接导入、粘贴代码、在线音源库（fish_music / 轻量 / Huibq / 星海 / 聚合）、已安装音源启用与删除、运行日志
- **设置**：界面风格（Material 3 默认 / Miuix / COUI，后两者为真实官方组件库）、**材质 → 液态玻璃开关**（可叠加任意风格）、播放解析策略（智能 / 脚本优先 / 仅直连）、跨平台匹配开关、默认音质、音源管理、数据清理、**诊断日志（崩溃报告列表 / 导出 / 删除 / 清空 / app.log 查看与导出）**、关于（独立页面）
- **崩溃诊断**：Java 未捕获异常、Native 崩溃、ANR 与异常退出均会生成报告；Debug 版崩溃后下次启动自动弹出分享面板导出
- **数据持久化**：收藏、历史、歌单、音源脚本、搜索历史、默认音质、界面风格、解析策略与匹配开关全部保存在应用私有存储

## 音源与播放说明

- S-Music 使用与落雪音乐移动版相同的 `user-api-preload.js` 和 QuickJS 协议，支持 `globalThis.lx` 的 `EVENT_NAMES`、`on`、`send`、`request`、`utils`（Base64 / MD5 / AES / RSA）以及 `setTimeout` / `clearTimeout`。
- 内置音源：`assets/sources/fish.js`（fish_music 1.9.0，作者「大鱼吃小鱼」，来自 `pdone/lx-music-source` 社区源集合）。默认按需启用，播放时直连解析失败会自动使用它取链；QuickJS 引擎只在首次需要脚本解析时才懒加载。
- 直连解析线路（作为快速通道，失败才走脚本）：
  - 网易云：**海棠解析**（`wy_song_kw.php`，standard / exhigh / lossless）→ `enhance/player/url` → `song/media/outer/url`
  - 酷狗：`m.kugou.com getSongInfo` → 海棠 `kg_song_kw.php`（备用 `music.haitangw.cc`）
  - 酷我：`mobi.kuwo.cn convert_url_with_sign` → 车载端 `nmobi.kuwo.cn`（带 `user` 参数）
  - QQ 音乐：**寻回解析** `api.xunhuisi.store`（`music_url`）→ `api.vkeys.cn/v2/music/tencent`
  - 每条地址都会校验 HTTP 200/206、音频文件头（ID3 / MPEG / ADTS / fLaC / OggS / MP4 ftyp）以及是否被截断为试听片段
- 在「音源」页可以导入任意兼容 LX Music 的自定义源脚本，也可以从在线音源库下载社区脚本并校验。
- 第三方音源接口可能随时失效或限流；若某首歌无法播放，可在播放页点「重试」、在「设置 → 播放解析」切到「音源脚本优先」，或到「音源」页换一个社区脚本。
- 第三方 UI 组件库：
  - [Miuix](https://compose-miuix-ui.github.io/miuix/zh_CN/)（`top.yukonga.miuix.kmp:miuix-ui-android` / `miuix-preference-android` / `miuix-icons-symbol-android` 0.9.5-rc06）；
  - [COUI](https://suqi8.github.io/coui/zh_CN/)（`io.github.suqi8.coui.kmp:coui-ui-android` / `coui-preference-android` / `coui-icons-android` 2.3.0）。
  - 液态玻璃的分档降级与 AGSL 折射思路参考了阿里云开发者社区文章《Miuix + Mochi：Jetpack Compose 液态玻璃…》（`developer.aliyun.com/article/1792371`）与 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)，代码为本项目独立实现。
- 界面多风格开关的交互参考了 [tiann/KernelSU](https://github.com/tiann/KernelSU) 与 [HapeLee/legado-with-MD3](https://github.com/HapeLee/legado-with-MD3)（两者均以 Miuix 偏好项 `SwitchPreference` 承载材质/风格开关），代码为本项目独立实现；播放页布局参考 Apple Music。

## 技术栈

- Kotlin 2.5.0（AGP 9 内置 Kotlin，Compose Compiler Plugin 2.5.0）/ Jetpack Compose（Compose BOM 2026.12.00，Material 3）/ Coroutines
- Android Gradle Plugin 9.5.3 / Gradle 9.9.4 / compileSdk 37.2（minorApiLevel 2）/ build-tools 37.0.0 / targetSdk 35 / minSdk 26 / JDK 21
- Miuix `0.9.5-rc06`、COUI `2.3.0`（真实 Compose 组件库）
- Media3 ExoPlayer + MediaSessionService 1.6.1
- QuickJS Android Wrapper `wang.harlon.quickjs:wrapper-android:2.4.0`
- OkHttp 4.12 / Coil 2.7 / org.json

## 项目结构

```
app/src/main/java/com/smusic/app/
├── MainActivity.kt / SMusicApp.kt / AppViewModel.kt / Diagnostics.kt（AppLog + CrashLogger）
├── data/        Models、PlatformApis（四大平台搜索/歌词 + Net 工具）、DirectResolver（直连解析 + 跨平台匹配 + 截断/试听片段校验）、LyricParser、Repository、Store、UiStyle
├── source/      LxSourceEngine（QuickJS 运行时与 lx 协议桥接）、CryptoUtils
├── player/      PlayerManager（队列/解析/播放状态）、PlaybackService（MediaSessionService）
└── ui/          Theme（三套界面调色板 + MiuixTheme / COUITheme 真实主题包裹 + 液态玻璃开关状态）
                 LiquidGlass（三档降级液态玻璃：GraphicsLayer 采样 + BlurEffect + AGSL RuntimeShader 折射）
                 AppCore（共享数据与外观件：本地扫描 / 在线音源库 / 封面 / 迷你播放条 / 弹层 / surfaceCard）
                 AppControllers（本地音乐与音源管理的共享状态、权限与对话框）
                 SMusicRoot（按 UiStyle 分发到三套界面 + 共享播放页 / 提示）
                 MaterialApp（Material 3 极简界面）
                 MiuixApp（Miuix 专属界面，全部真实 Miuix 组件）
                 CouiApp（COUI 专属界面，全部真实 COUI 组件）
                 PlayerScreen（Apple Music 风格正在播放页）
app/src/main/assets/
├── lx-preload.js                 来自 LX Music 移动版的预加载脚本（Apache-2.0）
└── sources/fish.js               内置 fish_music 音源脚本（社区落雪音源）
```

## 本地构建

本项目所有 SDK、Gradle 缓存与构建产物都放在 D 盘：

- Android SDK：`D:/Android/Sdk`
- Gradle 缓存：`D:/gradle/.gradle`
- 签名文件：`keystore/smusic-release.jks`

```bat
set JAVA_HOME=D:\Program Files\Java\jdk-21.0.12.1_windows-x64_bin\jdk-21.0.12.1
set ANDROID_HOME=D:\Android\Sdk
set ANDROID_USER_HOME=D:\Android\.android
set GRADLE_USER_HOME=D:\gradle\.gradle
gradlew.bat assembleRelease
```

> 工具链需要 JDK 21、Android SDK Platform 37.2（`platforms;android-37.2`）与 build-tools 37.0.0；Gradle 发行包走腾讯云镜像（见 `gradle/wrapper/gradle-wrapper.properties`）。

单元测试（平台在线接口测试需要可访问音乐平台的网络）：

```bat
gradlew.bat testDebugUnitTest --tests "com.smusic.app.*"
```

## 验证情况（v3.11-beta）

- `compileDebugKotlin` / `testDebugUnitTest` / `lintDebug` / `assembleDebug` / `assembleRelease` 全部通过；release APK 已签名并通过 `apksigner` 校验（证书 SHA-256 `6ad29729…531f` 未变），`aapt2` 确认为 `versionCode=17 / versionName=3.11-beta`（debug 为 `3.11-beta-debug`）。
- **17 个 JVM 单元测试全部通过**；`lintDebug` 0 error（58 条 warning 为历史遗留提示）。
- 构建环境没有可用的模拟器 / 真机，新版基于 AndroidLiquidGlass / Miuix blur / COUI blur 的悬浮底栏与顶栏玻璃、MaterialKolor 动态取色的实际渲染尚未实机验证；建议先装 debug 版。

## 版本历史

- **v3.11-beta**（当前）：对照 legado-with-MD3 源码修复 v3.10 反馈 —— 顶栏改紧凑单行小顶栏并透明化（MiuixBlurredTopBar / couiProgressiveBlur），内容改为列表内让位让上下栏真正采到滚动内容；修复底栏按钮失灵（每 tab 独立 clickable + rememberUpdatedState，拖拽不抢点击）；修复 Material 风格切换闪退（组合期同步 ThemeState、dynamicColorScheme + runCatching 兜底、movableContentOf）；重写悬浮底栏玻璃与指示滑块（Material combined backdrop + lens 折射 / 高光 / 内阴影 / 速度形变，COUI 玻璃胶囊 + 高光，Miuix 用原生 GlassNavigationBar）；COUI / MIUIX 推荐页改为卡片式推荐流；debug 版新增完整运行日志（会话分隔、主题 / 切页 / 采样源 / 解析日志，设置页可展开与导出）。
- **v3.10-beta**：完全重写液态玻璃与悬浮底栏 —— 引入 AndroidLiquidGlass（kyant backdrop）/ Shapes（ContinuousCapsule）/ MaterialKolor 与 Miuix、COUI 原生模糊库；`LiquidGlass.kt` 改为按引擎的官方库实现（Material vibrancy+blur+lens，Miuix blur+胶囊透镜 AGSL+描边，COUI blur+提饱和）；玻璃只作用于顶栏与悬浮底栏，不再换背景、改卡片、改配色；Material 用 MaterialKolor 动态取色；`CapsuleDock` 按 legado FloatingBottomBar 重写（COUI 恒悬浮）；播放页迁移到新玻璃 API。
- **v3.9-beta**：发现改「推荐」页（每日推荐大卡片、猜你喜欢 / 热门推荐两列大卡片、最近播放横向大卡片）+ 独立搜索页；整页内容录制成 BackdropSource，顶栏 gradualBlur 与悬浮底栏 glass 采样内容层，玻璃透出内容而非盖住；设置新增「外观」页并改名「悬浮底栏」「悬浮底栏液态玻璃」；Miuix / COUI 恢复原生顶栏与导航栏。
- **v3.8-beta**：放弃 v3.7 主界面与自研玻璃绘制 —— 液态玻璃引擎直接移植 olbyine `Backdrop.kt`（BackdropSource 采样 + 饱和度矩阵 + RenderEffect 模糊降采样 + AGSL 透镜弯折/7 次光谱色散/定向高光 + 多层渐进模糊 + 效果缓存 + 异常兜底）；新增 `HomeApp.kt` 完全重写主壳与发现页（大标题页头、玻璃胶囊搜索、平台胶囊、三张玻璃卡片空态、歌曲列表、玻璃迷你播放条 + 进度条、悬浮胶囊底栏）；胶囊底栏按 olbyine `LiquidTabBar` 重写（rubberband 拖动 / 惯性甩动 / 按压拉伸）；Miuix / COUI 玻璃模式共用新顶栏与胶囊底栏。
- **v3.7-beta**：新增胶囊模式（三套界面共用悬浮胶囊底栏：弹簧指示器、点按 / 左右拖动 / 惯性甩动 / 按压回弹，可在设置 → 材质开关）；液态玻璃引擎重写（模糊后饱和度矩阵 + AGSL 三通道色散 / 折射 28dp / 1.05 + 重力感应定向受光 + 顶栏 / 底栏渐进模糊 `glassBarBlur`）；解决 Miuix / COUI 与玻璃打架（玻璃开启时自绘玻璃顶栏 + 玻璃胶囊 / 透明导航 + 玻璃卡片）；Material 主界面重构（大标题页头、胶囊搜索框、渐变搜索按钮、横向平台胶囊、热门 / 最近 / 音源卡片、带进度条的玻璃迷你播放条）；歌词加大加粗（31sp Black / 26sp ExtraBold / 译文 16.5sp Bold + 柔光阴影）。
- **v3.6-beta**：恢复并加强液态玻璃（采样源只取氛围背景层、AGSL 折射 26dp/0.85 + 色散 + vibrancy + 虹彩染色/内圈虹彩描边 + 镜面高光，播放页与 Miuix/COUI 卡片接入玻璃）；恢复 Apple Music 歌词粗体与递进高斯模糊；新增 Material / Miuix / COUI 三套独立「关于」页（Logo、版本、项目主页、检查更新、开源许可、第三方组件、免责声明、隐私、诊断日志）。
- **v3.5-beta**：UI 体系彻底重置 —— 三套彼此独立的专属界面（`MaterialApp` / `MiuixApp` / `CouiApp`，Miuix 与 COUI 整套界面分别由各自官方组件库搭建）；液态玻璃重置为中性玻璃材质开关（去掉彩色染色与外发光、深浅自适应、三档降级）；播放页按 Apple Music 重做（模糊封面背景、大圆角封面、细进度条、白色圆形播放键、玻璃工具胶囊、粗体递进模糊歌词、音质与待播队列弹层）。
- **v3.4-beta**：界面体系重置 —— 液态玻璃改为独立「材质」开关并三档降级（Android 13+ AGSL 折射 / Android 12 模糊 / 低版本半透明）；Miuix `0.9.5-rc06` 与 COUI `2.3.0` 官方组件库真实接入（真实主题、顶栏、底栏、Tab、按钮、设置分组 / SwitchPreference / ArrowPreference、COUI 导航图标）；播放页重做为 Apple Music 风格；工具链升级至 Kotlin 2.5.0 / AGP 9.5.3 / Gradle 9.9.4 / compileSdk 37.2 / JDK 21。
- **v3.3-beta**：底部导航改为发现 / 资料库 / 本地 / 我的；新增本地音乐扫描播放与「我的」页面；液态玻璃材质与背景重做（真实模糊 + 双层描边 + 高光内阴影 + 彩色外发光）；播放页控制坞与控件玻璃化、下滑收起、新进度条；Apple Music 左对齐歌词与递进模糊。
- **v3.2.1-beta**：移除 LX 绿意盎然风格（4 套风格：Material 3 默认 / MIUIX / COUI / 液态玻璃），旧 LX 配置自动回落。
- **v3.2-beta**：修复 `ForegroundServiceDidNotStartInTimeException` 播放闪退（onCreate 立即前台占位通知 + Media3 同通知 ID）；按 Miuix / COUI 官方规范重做两套风格（圆角、顶栏、通栏底栏、分组标题、风格预览图）；液态玻璃改为 GraphicsLayer 真实背景模糊 + 渐进模糊顶栏 + 可拖动底栏指示胶囊；歌词改为 Apple Music 粗体 + 非当前句递进模糊。
- **v3.1-beta**：修复直连解析在主线程调用导致的闪退并全面加固初始化/服务异常；新增 AppLog + CrashLogger 崩溃诊断（Java 崩溃 / Native 崩溃 / ANR / 异常退出），Debug 版崩溃后下次启动自动导出；界面结构级重写为现代简约悬浮 Dock 风格；液态玻璃重做（模糊封面动态背景 + 流动光晕 + 高光渐变描边）；Apple Music 风格歌词；补强 QQ / 酷我 / 酷狗直连线路。
- **v3.0-beta**：按 LX Music 移动版完全重构界面（抽屉导航 + 透明顶栏 + 底部播放条 + 扁平紧凑列表，默认 LX 绿意盎然风格）；五套风格可切换并统一为 LX 骨架；修复网易云搜索（明文 cloudsearch）与 VIP 播放（海棠解析线路）；音源引擎 URL 规范化与错误回传修复。
- **v2.2-beta**：新增 Material 3（Material You 动态取色、NavigationBar、跟随系统深浅色）并设为默认；四套风格可切换；内置 fish_music 音源；直连解析拒绝 11 秒/60 秒试听片段；跨平台匹配阈值收紧。
- **v2.1-beta**：Apple Liquid Glass 风格与 Apple Music 歌词播放页；三套皮肤结构级重做；封面⇄歌词手势切换；崩溃修复；音源层始终显示原曲。
- **v2-beta**：直连解析引擎 + 跨平台换源 + 地址校验；设置页与皮肤；解析策略可选。
- **v1.0.0**：首个完整版本，落雪 LX 音源运行时、四平台搜索/歌词、黑胶播放页、歌单与后台播放。

## 第三方声明

- `lx-preload.js` 及 LX 自定义音源协议来自 [lyswhut/lx-music-mobile](https://github.com/lyswhut/lx-music-mobile)（Apache-2.0）；界面布局与配色参考其默认主题。
- 内置音源脚本 `fish.js`（fish_music 1.9.0）来自 [pdone/lx-music-source](https://github.com/pdone/lx-music-source) 社区源集合，版权与可用性由原作者负责。
- 在线音源库仅提供社区脚本索引，脚本版权与可用性由原作者及上游接口负责。
