# DESIGN.md

鸭嘴兽启动器的界面设计契约，覆盖桌面端与安卓端。改界面前先读这份文件。

本文件只约定「怎么选、从哪取、不许做什么」。色值、文案、时长等具体数据只存在下列真源里，本文件不另立第二套。实现与这里冲突时以真源为准，并回来修正本文件。

## 真源

| 管什么 | 真源（相对仓库根） | 怎么取 |
| --- | --- | --- |
| 色板与语义色 | `core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/theme/LauncherTheme.kt` | `LauncherTheme` / `resolve` / `paletteOf`，以及 `ThemeColors` 的 24 个角色 |
| 颜色注入 | `ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/Theme.kt`、`androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview/Theme.kt` | 两端各有一份 `PlatypusTheme`，只做「core 色值 → `MaterialTheme.colorScheme`」；页面读 `MaterialTheme.colorScheme.*` |
| 字号阶梯 | 桌面 `ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/Theme.kt` 的 `PlatypusTypography` | 页面读 `MaterialTheme.typography.<角色>` |
| 界面缩放 | `core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/settings/UiScale.kt` | `normalize` / `scaleOf` / `nearestStop` 与常量 |
| 文案 | `core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/i18n/UiText.kt`、`UiStrings.kt`、`LauncherLanguage.kt`（同目录） | 键在 `UiText`，文本在 `UiStringsZhCn` / `UiStringsEnUs` |
| 当前语言 | 桌面 `ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/Language.kt` 的 `LocalUiStrings` | 页面从它取 `UiStrings`，不自己读设置 |
| 动效 | 桌面 `ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/Motion.kt`、安卓 `androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview/Motion.kt` | 时长只用 `Motion.FAST/BASE/SLOW`，过渡用本端 `motion*` 助手；两端换页位移各用所在端 `Motion.SHIFT_IN/SHIFT_OUT`（dp） |
| 间距 | 桌面 `ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/Space.kt`、安卓 `androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview/Space.kt` | 间距与内边距只取所在端的 `Space.XS/SM/MD/LG/XL/XXL`；控件宽高与图标尺寸不在此列 |
| 安卓触控目标 | `androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview/TouchTargets.kt` | 自建点击走 `Modifier.touchTargetClickable(...)`；最短边至少 `TouchTarget = 48.dp` |
| 圆角 | 本文件「布局、间距与圆角」及两端各自的 `DesignContractTest.kt`（桌面 `ui/src/jvmTest/.../ui`、安卓 `androidApp/src/test/.../launcher/preview`） | `RoundedCornerShape` 只用 4 / 8 / 12dp；胶囊形与圆点用 `CircleShape` |
| 模式差异 | 桌面 `ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/UiMode.kt` | `UiMode` 与 `UiPolicy` 回答「这一档显示什么、动不动」 |

### 现状边界

- 自定义字号阶梯 `PlatypusTypography` 只在桌面端定义；安卓端没有覆盖 `Typography`，用 Material 3 的默认角色。
- `UiMode` / `UiPolicy` 与 `UiScale` 的接入目前只在桌面端；安卓端没有同名对象，不要把桌面端的模式或缩放分支直接照搬过去。
- `Motion` 两端各一份，时长不完全相同：桌面 `SLOW=260`，安卓 `SLOW=240`。两端都有 `SHIFT_IN=12.dp`、`SHIFT_OUT=8.dp`；桌面另有 `MotionResize`、`MotionItem`、`motionIndeterminate`，安卓端当前只有 `motionMillis`、`motionTween`、`motionColorAsState`、`motionFloatAsState`、`motionDpAsState`、`MotionFade`、`MotionCrossfade`。
- `Space.kt` 与 `DesignContractTest` 两端各一份：桌面在 `ui` 源集，安卓在 `preview` 包，同名同值但不跨源集共享。安卓的 `Space` 是 `internal`，只在本端预览端内使用。
- 48dp 的触控下限目前只管安卓的自建点击入口。Material 3 内建控件与桌面不在本次静态核对范围；桌面仍按鼠标目标验收，不套用移动端触控尺码。

## 颜色

- 页面与组件只读 `MaterialTheme.colorScheme` 的语义角色，不自己定义页面级色值。仅两处例外：`Theme.kt` 负责把色板注入 `colorScheme`；`SettingsPage.kt` 的主题预览需要按被预览的主题取 `Color(palette.*)`，不能用当前 `colorScheme` 代替。除此之外不得直接读 palette。
- 主文字用 `onSurface` / `onBackground`，次要说明用 `onSurfaceVariant`；页面底色用 `background`，卡片与独立模块用 `surface` / `surfaceVariant`；主操作、选中态用 `primary`（其上的字用 `onPrimary`）；强调容器用 `primaryContainer` / `onPrimaryContainer`、`secondaryContainer` / `onSecondaryContainer`；错误与危险用 `error` / `onError` / `errorContainer` / `onErrorContainer`；分隔线与描边用 `outlineVariant` / `outline`。
- 四套色板：`NATURAL`（深）、`PERRY`（浅）、`MOSS`（深）、`GLACIER`（浅）。`AUTO` 跟随系统：深色选 `NATURAL`，浅色选 `PERRY`。设置里存的是 id 字符串（如 `natural`），认不出的值退 `AUTO`。
- 配色比例按 60% 背景、30% 模块、10% 强调。强调色只点在主操作、选中与关键进度上，不铺大面积。
- 正文对比度与强调色上的文字对比度至少 4.5:1，`core/src/test/kotlin/io/github/huang404yan/platypus/core/engine/theme/LauncherThemeTest.kt` 守着。不改角色、只为眼前一处变好看去覆盖颜色。
- 改色只改 `LauncherTheme.kt` 的 `paletteOf`；加主题要同时改枚举、色板与测试，不能只在页面里加一层 tint。
- 不照抄任何第三方产品、品牌或外部设计规范的配色。整包换色或加第五套「XX 风格」都不接受。
- 桌面 `ui` 原有的三处字面色值已改成语义角色：`NewsPage.kt` 与 `ScreenshotsPanel.kt` 的图片加载占位用 `onSurface.copy(alpha = 0.12f)`，`LaunchPage.kt` 的全屏遮罩用 `scrim.copy(alpha = 0.45f)`。新代码不得新增 `Color(0x...)` 或 `Color.Black/White` 等具名色（只允许 `Transparent` / `Unspecified` 这类无彩色实例）。

## 字号与字体

桌面端的字号阶梯（以 `PlatypusTypography` 为准，这里是便于选型的快照）：

| 角色 | 字号 / 行高（sp） | 字重 |
| --- | --- | --- |
| headlineSmall | 24 / 32 | SemiBold |
| titleLarge | 22 / 28 | SemiBold |
| titleMedium | 16 / 24 | Medium |
| titleSmall | 15 / 21 | Medium |
| bodyLarge | 16 / 24 | Normal |
| bodyMedium | 15 / 22 | Normal |
| bodySmall | 13 / 19 | Normal |
| labelLarge | 14 / 20 | Medium |
| labelMedium | 13 / 18 | Medium |
| labelSmall | 12 / 17 | Medium |

- 页面与组件不写 `fontSize = ...sp` 或 `lineHeight = ...sp`；桌面只有 `Theme.kt` 的字号阶梯定义本身有，安卓走 Material 3 默认角色，两边页面都被 `DesignContractTest` 扫描。标题层级用 headline / title，正文与说明用 body，按钮、标签和短说明用 label。
- 字体用平台默认；只有日志、路径、哈希、代码这类等宽内容用逻辑字族 `FontFamily.Monospace`。
- 不打包字体文件（`.ttf` / `.otf` / `.ttc` / `.woff*`），不写死商业字族（如 `Microsoft YaHei UI`、`Consolas`），不引入外部网页字体；需要新字体一律先讨论分发与许可。
- 不靠压字号或截断来适配语言与缩放。长文案优先允许换行；数字、路径等长内容可省略显示，但完整值要有可达之处。

## 布局、间距与圆角

- 桌面默认窗口 1280×820；最小逻辑尺寸 800×540dp，由 `app-desktop/src/main/kotlin/io/github/huang404yan/platypus/desktop/Main.kt` 按系统 DPI 与界面缩放换算出物理像素。窄窗口的 `compact` 分支按容器宽小于 1100dp 判定（`ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/App.kt`）。每页至少在默认与最小两种宽度下看一遍。
- 整页纵向可滚动，状态横幅放在页面上方能一直看到。
- 间距六档在本端 `Space.kt`（4 / 8 / 12 / 16 / 24 / 32dp）；没有单独的圆角对象，圆角按角色只取 4 / 8 / 12dp，胶囊形与圆点用 `CircleShape`。两端各自的 `DesignContractTest` 用同一组数字守住这些规则。
- `padding` / `spacedBy` / `PaddingValues` / `absolutePadding` 与 `Spacer` 的宽高只写本端 `Space.*`，`0.dp` 作为零值可保留；圆角只写 `RoundedCornerShape(4.dp/8.dp/12.dp)` 或 `CircleShape`。批量迁移必须先按调用语义分类再改，不能把控件宽高和图标尺寸当成间距替换。安卓首版按移动端尺寸档位归并，静态核对不等于视觉走查。
- 控件宽高与图标尺寸不受间距尺度约束。
- 安卓的自建点击入口统一走 `TouchTargets.kt` 的 `Modifier.touchTargetClickable(...)`，可点击区域最短边至少 48dp。视觉图形可以保留 24dp 的星标等原尺寸，但承载点击的外层不能跟着图形缩。助手把 `clickable` 与 `sizeIn` 的 48dp 约束绑在一起；`DesignContractTest` 禁止页面绕开这个入口，并钉住宽高两个下限。

## 状态与操作

- 加载中、为空、失败、有内容是四种不同状态，各自有能认出来的文字，不能共用一块沉默的空白。
- 空状态不只说「没有」：用 `EmptyGuideCard` 给标题、为什么空、最多三条下一步，并给能直接点的按钮。
- 失败说清「发生了什么 + 下一步做什么」，不把异常堆栈原文当用户文案。
- 长任务（下载、导入）显示阶段与真实进度，能取消，切页不打断（runner 在进程级，见 `docs/34-jie-mian-baohuo.md`）。
- 结果与状态放在页面上方的持久位置（如 `InstallStatusBanner`），不能只靠一闪而过的提示；每个操作都要有即时反馈。
- 一组操作只放一个主按钮；危险操作二次确认；同一个动作在两端的名字尽量一致。默认焦点、按钮顺序符合同类软件习惯，标签长短稳定不抖动。
- 键盘焦点要可见，焦点描边同帧出现，不等动画结束。控件要有可访问名，读屏能读出它是干什么的。

## 模式、缩放与语言

- `UiMode.FULL` / `UiMode.SIMPLE`，默认 `SIMPLE`（`UiMode.DEFAULT`）。模式只改渲染，不动盘上数据，不要求重启。
- 两种模式的所有显示差异都收在 `UiPolicy` 里；页面问「这一块出不出现、动不动」，不写 `if (mode == SIMPLE)`，也不新造并行的「少动一点」开关。
- `UiPolicy.reducesMotion(mode)`：`SIMPLE` 为 true（不建动画，它兼作性能档），`FULL` 为 false。
- `UiScale`：80–150%，步进 10%，默认 100%；`normalize` 把 ≤0 当作 100。整棵树一起缩，与系统 DPI 叠加；缩放不增删任何入口——「露多少」归 `UiMode`，「多大」归 `UiScale`。走查 80 / 100 / 125 / 150%。
- `LauncherLanguage`：`zh_cn`（简体中文）、`en_us`（English）。设置空串或认不出的值 = 跟随系统；系统主语言是 `zh` 前缀（含 zh-TW、zh-HK）算简体中文，其余退 English。选择器里的语言名用它自己的写法（简体中文 / English）。
- 所有用户可见文字从 `UiStrings` 取：纯句子 `strings[UiText.XXX]`；带数字、单复数或语序会变的整句走 `UiStrings` 的方法（如 `goTo`），不在页面里拼。新增文案：加 `UiText` 键，`UiStringsZhCn` 与 `UiStringsEnUs` 一起补，两种语言都要读得通顺。
- 页面里不写死可见文案，尤其不要直接写中文。
- 桌面端在 `App.kt` 根部注入 `LocalUiStrings`；切语言整树即时重组，不重启。

## 动效

- 时长只用三档（毫秒）：桌面 `FAST=120`、`BASE=180`、`SLOW=260`；安卓 `FAST=120`、`BASE=180`、`SLOW=240`。细微变化（颜色、悬停、按下）用 `FAST`，常规（换页、二级项、列表变化）用 `BASE`，整页入栈用 `SLOW`。不写裸数字 `tween(250)`，不加第四档；安卓端不超过 300ms。
- 曲线用 `Motion.standard`（对称）或 `Motion.decelerate`（进场）。
- 两端换页的位移只取所在端 `Motion.SHIFT_IN = 12.dp`、`Motion.SHIFT_OUT = 8.dp`，调用处按 `LocalDensity` 的 `roundToPx()` 换算。桌面用于一级页与副页面入栈，安卓用于一级页切换；不再使用 `full / 24`、`it / 20` 这类随容器宽度变化的分片。两端单测各自钉住两个常量且上限 16dp。
- 过渡用所在端 `Motion.kt` 的助手：`motionColorAsState`、`motionFloatAsState`、`motionDpAsState`、`MotionFade`、`MotionCrossfade`，桌面还有 `MotionResize`、`MotionItem`。保留的裸 `AnimatedContent` 只在桌面 `App.kt` 与安卓 `MainActivity.kt`，一级页的位移已取上面的常量，安卓二级切换的淡入淡出也由 `Motion` 的时长助手包住；不在其他页面直接写 `AnimatedVisibility(`、`Crossfade(`、`animate*AsState(`、`rememberInfiniteTransition(`：那样简洁档仍会建动画，白白耗性能。
- 简洁档（`LocalReduceMotion.current == true`）下助手直接给目标值或根本不建动画对象，不是把时长改成 1ms。这个不变量不能被破坏。
- 不确定进度的流动高光在简洁档固定为 `0.5f`；它只是装饰，进度信息必须另有文字（阶段、已下载量等）。同理，任何状态在静止截图里也要认得出，不能只靠动效传达。
- 唯一允许循环的动效是不确定进度；其余都短促收尾。

## Do / Don't

| 要做 | 不要 |
| --- | --- |
| 用 `MaterialTheme.colorScheme.*` 与 `MaterialTheme.typography.*` | 页面里写 `Color(0x...)`、`fontSize = ...sp`、直接引用字体族 |
| 文案经 `UiStrings`，中英同步 | 页面里硬编码中文或英文 |
| 时长取 `Motion.FAST/BASE/SLOW`，过渡走助手 | 裸 `tween(数字)`、直接 `AnimatedVisibility`、自造第四档 |
| 模式差异收进 `UiPolicy` | 页面里 `if (mode == SIMPLE)`，或加并行开关 |
| 改真源后回来核对本文件 | 把色板或字号表复制到页面里，或另造第二份 token |
| 用项目自己的四套色板 | 照搬第三方品牌、外部设计规范的颜色、字体、图标或整套样式 |
| 平台默认字体 + 逻辑 `FontFamily.Monospace` | 打包字体文件、写死商业字族、引入外部字体 |
| 间距用 `Space.*`，圆角只用 4 / 8 / 12dp 或 `CircleShape` | 新造间距/圆角取值，把控件宽高当间距改，或按正则批量替换 |
| 安卓自建点击走 `touchTargetClickable`，热区最短边至少 48dp | 在页面直接写 `clickable` / `toggleable` / `selectable` / `combinedClickable`，或只放大图形却把实际热区留在 24dp |

## 验收

提交前对照：

- [ ] 用到的颜色、字号、文案、时长、模式分支都能在真源表里找到出处
- [ ] 四套主题都看过（`AUTO` 两种深浅也看过）；深浅由主题决定，不靠页面判断
- [ ] 中文与英文；80 / 100 / 125 / 150% 缩放；默认 1280×820 与最小 800×540 逻辑尺寸；窄窗口断点 1100dp 上下
- [ ] 加载 / 为空 / 失败 / 有内容区分清楚；空状态给下一步；失败说原因与下一步
- [ ] 简洁档不建动画，完整档只用三档时长；状态不依赖动效也能认出来
- [ ] 键盘焦点同帧可见；控件有可访问名
- [ ] `LauncherThemeTest`、`MotionTest`、桌面 `DesignContractTest` 与 `./gradlew build` 通过；安卓以 `:androidApp:testDebugUnitTest --tests io.github.huang404yan.platypus.launcher.preview.DesignContractTest` 与 `:androidApp:compileDebugKotlin` 核对。两端 `DesignContractTest` 各自检查间距、圆角、字号直写、字面色、裸动效调用，以及所在端的换页位移；安卓另查自建点击入口是否统一保留 48dp 热区
- [ ] 按 `docs/73-gongneng-zongluxian-100fen.md` 第七节第 7 条做用户视角走查

## 相关文档

- `CONTRIBUTING.md` 的「界面与交互」：提交前行为准则。
- `docs/35-jiemian-ke-yongxing.md`：可用性问题与来历。
- `docs/76-dongxiao-yu-zhuti-fangan.md`：动效与主题方案及拍板记录。批 1 的尺度收口与批 2 的换页位移已落地，见该文第十二、十三节；简洁档单层化等未做项仍是计划，引用前先核对代码。
- `docs/73-gongneng-zongluxian-100fen.md` 第七节：验收流程，第 7 条是用户视角验收。
