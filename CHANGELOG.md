# 更新记录

测试线（`0.8.0-preview.N`）与正式线（`1.0.0` 起）共用这一份记录，新的在上。

这个文件取代了以前「一个版本一个 `RELEASE-NOTES-<版本>.md`」的做法：那种写法每发一版就在仓库根多一个文件，
翻历史要一个个点开，而且发布时间一久就分不清哪个是最新的。现在只有这一个文件，**发版时在顶上追加一节**，
GitHub Release 的说明也从这里取对应小节。

格式约定（改这个文件时照着来）：

- 版本号作为二级标题，标题里带发布日期 `YYYY-MM-DD`。
- 每节固定四段：**多了什么**（新功能，写清「为什么这么做」而不是只写「做了什么」）、**修了什么**、
  **已知限制**（用户不用当 bug 报的）、**校验**（跑了多少单测、怎么验的）。
- 已知限制只写「现在确实不支持的」，修掉之后要从这一节删掉：留着会让用户以为还是坏的。

两条线的分工（re 正式版 / re 测试版）、产物目录与命名规则见 [`releases/README.md`](releases/README.md)。

## 版本索引

| 版本 | 日期 | 一句话 |
|---|---|---|
| 0.8.0-preview.27 | 未发布 | 实例能复制了：照着现有的一份再建一份，可以选只带版本文件、连存档一起、或者连存档和模组一起；复制出来的那份自动登记进列表；设置能导出成一份文件带到别的机器，账号、应用 ID 和 CurseForge Key 不会跟着走；实例能写备注了，卡片上直接显示一行，写进搜索能搜到，复制实例时不会跟着复制走；实例能整个备份成一个 zip 再还原到别的机器，包里带着名字、内存和备注，还原出来不会盖掉已有的实例；设置 → Java 多了一张诊断卡，把找到的几份 Java 按「能不能用」判一遍，缺哪一版、位数对不对、路径还在不在都直接说；诊断页多了一张网络卡，能看出域名解析得出来吗、请求到底走不走代理，下载不动的时候不用再瞎试；服务端页多了一张「查一个服务器」卡，填个地址就能看到它在不在、几个人在线、MOTD 与延迟；服务端起不来时控制台顶上会直接说是什么原因（缺前置、客户端模组、端口被占、EULA 没同意…），不用再贴一屏日志问；实例详情里能改多人服务器列表了，改之前先留一份备份，改坏了能退回去；启动页的日志能按级别与来源筛了，筛过之后复制和导出只带筛出来的行，提示里也会写明条件；顶栏多了一个放大镜，`Ctrl+F` 打开就能一次搜实例、模组和页面，找「内存在哪改」不用再一层层翻；界面能整体放大缩小了，设置里拖一下滑条，80% 到 150% 随便挑；配色从两套加到四套，两深两浅，夜里嫌刺眼、白天嫌发闷都有得换；列表空着的时候不再只给一句灰字，改成一张带按钮的引导卡——该扫描、该换目录、该新建，一眼看到该点哪儿；服务端能装的核心从 5 种加到 11 种：Purpur、Leaves、Folia、Mohist 各是各的接口，Velocity 与 Waterfall 是代理端——它们不写 eula、不吃 nogui、要的 Java 也按代理版本算，装完直接能起；装游戏时能选 Legacy Fabric 了，和主线 Fabric 各是各的版本目录；装了 LiteLoader 的实例会说清为什么装不了、该去哪儿装；配色默认改成跟系统的深浅色走，标题栏也跟着换；开源版去掉了「测试启动」，扫到或登记过的实例就能启动；服务端能整目录备份了，还能按点执行命令或重启、崩了自动拉起来（默认关）；游戏目录能换盘了，只复制不删原件，搬完设置与实例登记一起改过去；手上已有的服务端能直接接管了，只读识别并备份原开服脚本；账号文件加了格式版本，旧版本不会再把新版本写的字段写没了；实例能上锁了，锁着的删不掉也改不了设置，启动与复制照旧；版本列表会存一份在本地，断网时接着用上一份并在页面上写明「用的是缓存」；存档里的世界能改游戏模式、难度、硬核与允许作弊了，改之前先留一份 `level.dat.bak`，种子明说改不了；进游戏截的图能在实例详情里按天看缩略图了，点一张用系统看图程序打开，启动器不负责删 —— 删错了系统回收站还能捞；存档页每个世界多一颗「进这个世界」，点一下直接用它启动（1.20 及以后进游戏即进世界，更早的版本照常启动但会说明停主菜单），与直连服务器二选一、以存档为准；屏幕阅读器现在能念出顶栏图标、锁与收藏、以及二十多处进度条正在做什么，`checkAccessibleNames` 守着这条不许倒退；「更多」下面多了一页新闻，按时间从新到旧列官方公告，带标题、日期、摘要与配图，点一条交给系统浏览器打开，切到此页或点刷新才联网、断网时不留旧新闻冒充新的；构建时会读每个依赖自己的 pom 核对许可证，白名单外的许可直接让构建失败，175 条依赖的清单跟着安装包一起发；装游戏前会先核加载器与游戏版本对不对得上，对不上就当场说清该换哪个加载器，不再把它报成网络失败；百宝箱整页也会说英文了，这是第一页正文，往后一页页搬；而且迁过的页再写死中文会让构建直接红；设置页也整页说英文了，两百多条中文一次搬完，带数字和单复数的句子另外做成方法，失败提示的前后缀拼接由一处统一（英文要空格、中文不要）；实例详情页也整页说英文了，分区名与「存档与模组在」那行的共用说明跟着语言走；实例页也整页说英文了，登记、收藏、锁定、备注、分组每一步的成败提示与新建、复制、还原、删除的整套流程都跟着语言走；启动页整页也会说英文了，连接、登录、Java、日志与崩溃报告每一步都跟着语言走；帮助页整本手册也说英文了，八章从第一次打开到出问题都是英文原文；联机页整页也会说英文了，开服、进服、端口、公网地址与踢人每一步的提示都跟着语言走；实例详情里的「已装模组」区也整页说英文了，扫描、装入、启用停用、更新与冲突提示每一步都跟着语言走；存档页整页也会说英文了，世界列表、备份、还原、改设置与进世界每一步的提示都跟着语言走；下载页整页也会说英文了，加载器那排与进度卡每一步的提示都跟着语言走；服务端页整页也会说英文了，加载器那一排的填法提示、顶部状态条与装完那张卡每一步都跟着语言走；账号页整页也会说英文了，申请应用 ID 那四步说明、微软登录码还剩几秒、外置登录与移除账号每一步的提示都跟着语言走 |
| 0.8.0-preview.26 | 2026-12-01 | 副页面按 Esc 能关了；下载完成那 5 秒不再随切页重来；登记在别的游戏目录的实例不再凭空消失；托盘菜单贴底边会往上翻；下载页那条无限动画也受「少动一点」管了；新建实例先挑版本，扫出来的能一次全登记；动效只跟界面模式走，「少动一点」那格勾选框删掉了；同一个版本再装一次是新建一条实例，不再盖掉原来那份；设置写盘改成一个 `edit {}`，界面里不再手抄 26 个字段；长任务能同时跑 3 个（设置里有一格可调）；底层接口开始立契约，模组搜索与安装改走新的失败约定，界面也换到新入口、旧的安装器删掉了；长任务的槽位规则搬进底层、安卓那边六份一样的长任务骨架也收成一处，顶栏胶囊点开能看见是哪几个在跑，主页运行卡片的「结束游戏」换成实心红按钮；存档的备份、还原、删除改走新的失败约定，失败与取消分成两件事；清理游戏垃圾也一样，「一个都没删成」不再是「清掉了 0 个」；桌面与移动两条线的边界、以及「长任务作用域只许一处」这两条规矩，从「靠人记」变成跑构建就会红；装陶瓦失败会说清楚卡在哪一步、取消不再被当成失败；「装了同版本就另存一份」这条规则从安装流程里抽成 `InstanceAllocator`；安卓那边开始有单测了；点取消不再被当成失败红一片，底层补上三个把结果翻回去的扩展，「suspend 里吞掉取消」也成了跑构建就会红的一条；全仓的 HTTP 请求收成一个接口，下载器不再自己开连接；陶瓦联机那一格也收进来了，core 的业务代码里一处自己开连接的地方都不剩；起外部程序也收成一个接口，安装器、开服、进游戏、查端口全走同一处，core 里再自己 new 进程会直接让构建红；写盘统一成一个原子替换——目标文件已存在也照写成功，写不进去时原来那份一个字节都不动；「这个路径在不在那个目录里」也收成一处，七个地方各判各的规矩合成一套；存档与设置也不再一路传 `File`，换成统一的路径类型；模组、光影、资源包，以及版本规划与六个安装器也都换过来了，「正在装」标记也收同一套路径；实例这一层（含被 35 处依赖的 `InstanceLayouts`）、版本规划与六个安装器、模组光影资源包、存档与设置都换成了统一的路径类型，`File` 不再一路传到底；顺带修掉 `options.txt` 每进一次游戏多一行空行的毛病；剩下的十个包（账号、联机、服务端、整合包、下载、安装、Java 运行时）和两端所有调用点也换成了统一的路径类型，core 的业务代码里只剩 `platform/` 那一层还认识 `File`，再自己 new 一个会让构建红；设置、实例、服务端、账号这四个配置文件的路径只由一处算出来，端上不再自己拼；checkPlatformAccess 之前漏扫了整个 ui 模块，改完清单从 12 条变 30 条；端上不再绕过接口去调平台层，这条规矩也挂进了 check，界面里二十多处自己拼路径、自己起进程的调用全收回底层；开服脚本、目录在不在、EULA 算不算同意这三件事从界面搬进 core，装的时候说好了点启动又说没同意的那种矛盾不会再出现；四个加载器安装器失败都改成返回值，卡在哪一步与下一步建议跟着结果一起带上来，不再靠自定义异常；「契约层反过来去 import 实现」也成了一条跑构建就会红的规矩；光影包、资源包、数据包的搜索与安装，以及模组/包的启用停用与删除，失败也都改成返回值，卡在哪一步与下一步建议跟着结果一起带上来；检查更新也一样，404 是地址不对、403 是限流，不再统一说「连不上」；在启动器里搜 Modrinth 装整合包这一路也换了，连不上网站与文件本身坏了不再共用一句「导入失败」；服务端控制台那套起进程、连 RCON、截日志的逻辑从界面文件搬进底层，界面文件里只剩画界面；六处「只删登记、不动磁盘」的移除改成两段式确认，点一下变「确认移除？」再点才执行；下载失败不再一律说成「网络或镜像的问题」，按内容坏/网络断/服务器不给/盘写不进分开说；整合包少下几个文件不再等于白导一遍，缺的那几个可以单独补；整合包也能直接从 FTB 与 Technic 两个平台装（清单由平台下发，不再下整包；这两个平台都没有服务端搜索，是本地过滤出来的，Technic 只给 MD5 所以不逐个核校验，界面上写明了）；账号令牌不再明文写进 accounts.json，诊断包里日志正文的令牌也会抹掉；装到一半失败不会在 versions/ 里留半个版本，装之前就在的实例一个字节都不动；加载器版本列表能只看稳定版；快照、远古与愚人节版本也能装了，挑版本的地方多了个「范围」开关；界面能切中英两种语言了——地基铺在 `core/engine/i18n/`，漏翻是编译期错误，设置 → 界面里选，切换立刻生效，这一批先改完导航层；启动参数分成 JVM 与游戏两栏，目的给错那一栏会直接起不来，整合包作者写的游戏参数也不再丢；自己开的服务端能看见谁在线、能把人踢下线（陶瓦房间没有成员表，那一半明确不做）；资源包能排顺序了（拖也行、点也行），顺序写回游戏自己的 options.txt 那一行；安卓那边也有自己的组装根了，页面不再一页一页自己去造仓库；安卓端打开网址与复制文字也统一走一个入口了；安卓那边页面读写文件也不再自己动手了，六个页面里 17 处直连平台层全部收进 core，安卓的豁免只剩组装根一条；存档页那四个动作以前点「取消」也会红一片，现在取消和失败分开说；陶瓦联机装的时候也一样，装坏了和点了取消不再是同一句红字 |
| 0.8.0-preview.25 | 2026-11-22 | 托盘开关挪进设置且默认关着；右键菜单改用 Swing 弹、中文不再是方块；托盘图标换成透明底小图、单击就能打开启动器；收起时那条提示改成自绘卡片，不再走会划出白条的系统通知；引导窗只能点按钮关，点空白不再算跳过；绿色版冷启动录了一份 AOT 缓存 |
| 0.8.0-preview.24 | 2026-11-22 | 按用户试用后提的 17 条问题回修（两批十二条）：成年鸭嘴兽图标、下载源默认镜像、默认内存按物理内存自动算、正式版不再让人填微软 ID、下载进度挪到显眼处、选择框放大；Forge 全量版本可选、加载器安装有进度、装加载器不再多出一个原版实例、版本设置里能删实例、隔离有了全局默认、语言能写进 `options.txt`；安卓能叠 Fabric/Quilt、文件权限与账号授权回来都立即生效、单个大文件拆四段并发下、版本设置里能按清单查完整性并只补坏掉的几个文件、安卓实例详情也能查完整性并删实例；安卓端补上存档管理（世界列表、备份、还原、导入 zip、自动备份策略）、图形后端自下载与首次打开引导页；界面分完整与简洁两档、统一动效、四类内容统一行骨架、便携模式、诊断包导出；导入同版本同加载器的整合包不再覆盖而是新建一条；版本口径统一为正式版 / 孵化版，两端关于页能跳发布页；版本号从 `1.0.0` 退回孵化线；多开时顶栏报「几个在跑」、点叉收进托盘、任务完成主动提示、Ctrl+1..5 切页、实例能钉在最前、百宝箱清日志与看谁占着盘；Java 该装哪版直接给结论、下载源能测一下哪条快；安卓端补齐同一套动效、浮卡提示、收藏星与实例搜索，资源管理器里手动删掉的实例目录不再留一条点不动的死条目；实例能自己分组并整段收起，装了一堆版本之后终于能按「1.20 联机」「Mod 战斗」这样摆 |
| ~~[`1.0.0`](#1002026-11-16已作废)~~ | 已作废 | 原本要当第一个正式版（preview.20 的全部内容进正式线、安卓包名去掉 `.preview`、空壳回归可选开关），用户试用后判定问题不少、不算正式版；代码已退回 `0.8.0-preview.21`，正式线从修好之后重新开始 |
| 0.8.0-preview.20 | 未发布 | 侧栏顺序重排、模组清单带图标、内存只留设置页一条连续滑条、下载页只下载、默认游戏目录搬出 C 盘、Java 自动补与可删、孵化版启动门禁、正式版按账号验一次、开源版可打空壳包、陶瓦跟官方最新版走、联机补公网 IPv4 直连 |
| 0.8.0-preview.19 | 未发布 | 侧栏身份标志、顶栏五项均分与两端可折叠、启动参数下移 |
| 0.8.0-preview.18 | 未发布 | 副页面不再叠字、启动页身份三格与版本卡片网格、目录与 Java 收成可折叠 |
| 0.8.0-preview.17 | 未发布 | 桌面改成顶部五项 + 左栏二级、启动页身份三格与内存三态、版本设置七个分区、联机分两栏 |
| 0.8.0-preview.16 | 未发布 | Quilt 安装器、服务端配置页代发控制台命令、安卓端账号页、两侧侧栏收成七项 |
| [`0.8.0-preview.15`](#080-preview152026-11-15) | 2026-11-15 | 分出正式版与开源版两条通道、正式版应用 ID 改由构建方注入、开发记录移出仓库、更新记录合并成一份 |
| [`0.8.0-preview.14`](#080-preview142026-11-15) | 2026-11-15 | CurseForge 的 files 列表、服务端控制台走 RCON、玩家帮助页、安卓启动准备与 JNI 层 |
| [`0.8.0-preview.13`](#080-preview132026-11-15) | 2026-11-15 | 整合包能导出 CurseForge、存档自动备份、服务端配置扩到 33 键、陶瓦联机 |
| [`0.8.0-preview.12`](#080-preview122026-11-15) | 2026-11-15 | 服务端开服前查端口、开起来能接管控制台、properties 表单与白名单 |
| [`0.8.0-preview.11`](#080-preview112026-11-14) | 2026-11-14 | 两套配色与深色标题栏，安卓端同步 |
| [`0.8.0-preview.10`](#080-preview102026-11-14) | 2026-11-14 | 安装包不再内置 Client ID，正版登录改成自己申请 |
| [`0.8.0-preview.9`](#080-preview92026-11-14) | 2026-11-14 | 能登录正版了，多账号并存 |
| [`0.8.0-preview.8`](#080-preview82026-11-14) | 2026-11-14 | 进度只准前进不后退、实例页改成分页 |
| [`0.8.0-preview.7`](#080-preview72026-11-14) | 2026-11-14 | 左栏把下载拆成七项、模组页与整合包页成形 |
| [`0.8.0-preview.6`](#080-preview62026-11-14) | 2026-11-14 | 切页不再打断长任务、联机页能「点一下就进」 |

> 更早的 `0.8.0-preview.1`–`5` 是仓库公开前的内部迭代，说明留在对应 tag 的 Release 里，没有并进这份记录。

## 0.8.0-preview.27（未发布）

> 攒着的一批，凑够了一起发。

### 多了什么

- **服务端核心 11 种**（`core/engine/install/ServerKinds.kt` + `ServerInstaller.kt`，入口在服务端页的加载器一排）。
  以前只能装原版、Paper、Fabric、Forge、NeoForge，其余非原版核心一律被当成 Paper 处理；现在补了 Purpur、Leaves、Folia、Mohist 和两种代理端（Velocity、Waterfall）。
  分派不按核心名而是按「东西从哪儿来」：fill.papermc.io 一套接口管 Paper / Folia / Velocity / Waterfall，Purpur 只回构建号、md5 还得再问一次详情接口，
  Leaves 照 PaperMC v2 的形状，Mohist 的 latest 是对象不是数组——按来源分派，fill 家族四个项目共用一条下载路径，以后 fill 上挂新项目只加一行映射。
  填了构建号找不到就失败、不悄悄换成最新：填 196 要的就是 196，装成 207 却不吭声比报错更糟。
  Purpur 上游不给 sha256 时退化成不校验，但会在结果里写明「这一次没核对文件完整性」——少一道检查用户有权知道。
  代理端单独算三件事：不写 `eula.txt`、开服脚本不带 `nogui`（多给一个参数会被当成未知选项直接退出）、Java 按代理版本算而不是游戏版本
  （Velocity 3.x 起要 17、4.x 要 21，Waterfall 固定 17；套游戏版本那套会算出 Java 8，拿到的是一个双击就报错的脚本）。
  加载器一排 11 颗按钮按宽度折行；版本号提示也跟着核心变——选代理端时会提醒这里填的是代理版本（例如 3.4.0）而不是游戏版本。
  文档里写的第 12 种 Taiyitist 没做：官方域名 `taiyitistmc.top` 的 DNS 记录已经不存在，只剩 GitHub 组织，没有发布渠道就没有可下的文件，
  加一个永远装不上的按钮不如不加。
- **空状态引导**（`core/engine/guide/EmptyGuide.kt`，入口在版本选择页与下载页）。
  以前列表空着只有一行灰字（「还没有扫描。填入目录后点「扫描」。」），读完还得自己想「那我该点哪儿」。
  现在按「为什么空」分七种情形，每种给一句标题、一句原因、最多三条按顺序的下一步，外加一颗能直接点的按钮：
  还没扫描给「扫描这个目录」、目录不对给「换一个目录…」、一个版本都没有给「新建实例」、
  被搜索筛空给「清空搜索」、版本清单拉失败给「重新拉版本清单」。
  清单还在路上时说「正在拉」而不是「没有版本」——首帧里它只是还没到手，说成失败是冤枉它；
  拉失败时步骤里留着「手填版本号」这条退路，那是清单没了以后唯一还能走的路。
  没有可做动作的卡（正在拉、这一档没版本）不画按钮：一颗点下去什么都不做的按钮比不画更伤。

- **四套配色**（`core/engine/theme/LauncherTheme.kt`，入口在设置 → 界面 → 配色）。
  在原有的「自然原色」「特工蓝橙」之外加了两套：「苔原绿」（墨绿底 + 嫩芽黄绿）与「冰川蓝」（雾白底 + 砖红）。
  两深两浅，覆盖「夜里嫌暖橙刺眼」和「白天嫌亮橙当不了文字色」两种最常见的抱怨。
  每套的 24 个色值都过 WCAG 对比度与不透明检查；说明文字收进 core，桌面与安卓说的是同一句。

- **界面缩放**（`core/engine/settings/UiScale.kt`，入口在设置 → 界面）：小屏幕看不清、大屏幕嫌空都能调。
  八档 80%–150%，步长 10；整棵树按同一个比例缩，不是只放大字号 —— 按钮、图标、间距一起变。
  这一格是叠在系统缩放之上的额外倍数，100% 就等于完全听系统的，所以不另给「跟随系统」档。
  拖一下立刻生效并记下来，不用点「保存」；写盘失败会退回原值并说明。
  换机迁移时会跟着设置文件走。

- **全局搜索**（`core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/search/GlobalSearch.kt`、`ModIndex.kt`，入口在顶栏放大镜与 `Ctrl+F`）。
  想改内存却记不住在「设置」的哪一格，装了上百个模组想找某一个在哪个实例里 —— 以前只能一层层翻。
  现在一个输入框同时搜三类：**实例**（名字、备注、分组、加载器、游戏版本）、**模组**（文件名）、**页面**（一级页与二级项）。
  结果按「实例 → 模组 → 页面」分组，点页面直接切过去（带二级项），点实例 / 模组打开那个实例的设置页。
  **模组索引只列文件名、不解压 jar**：解包读元数据一屏就是几百次，搜索框会卡两三秒，卡住比搜不到更难受。
  搜的是「想起了什么随手找一下」，所以做成弹窗而不是一级页 —— 关掉之后当前页原样还在。

- **日志能按级别与来源筛了**（`core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/launch/LogFilter.kt`，入口在启动页日志区上方）。
  整合包与模组的日志动辄几百行，出了事只能整段复制去问人。现在日志框上面多一排级别（TRACE / DEBUG / INFO / WARN / ERROR / FATAL，默认不限）、
  一个来源下拉和一个关键词框，三个条件是「且」的关系；标题跟着变成「日志 · 显示 12 / 500 行 · WARN 以上」。
  **复制与导出只带筛出来的行，提示里会写明「只含当前条件」**——不说清楚的话，拿这份日志去问人，对方看到的东西比现场少一截。
  认不出级别的行（裸 stdout）按 INFO 算：默认露面，选了「WARN 以上」就看不见，这是选择的结果而不是漏掉了。
  **没设条件时原样返回同一个列表**，一个字符都不改，顺序也不动。

- **多人服务器列表能编辑了**（`core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/nbt/ServerList.kt`，入口在实例详情总览）。
  进游戏加一个服务器要开游戏，换个机器还得再加一遍。现在实例详情「这个实例在哪」那排按钮里多一颗「多人服务器…」，
  直接读该实例游戏目录下的 `servers.dat`：名字、地址一条一行，能加、能改、能删，地址填 `play.example.com` 或 `play.example.com:25566`。
  **改之前先把原文件留一份 `servers.dat.bak`**，备份没成功就不写——这个文件游戏自己也会改，写坏了没有第二份。
  `servers.dat` 是 NBT 格式，为此在 `core/engine/nbt/NbtTag.kt` 自己写了一份最小 NBT 编解码（12 种 tag、认 gzip、坏文件不炸），
  将来读写别的 NBT 也能直接用。

- **服务端起不来时直接说原因**（`core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/server/ServerAdvice.kt`，入口在服务端控制台）。
  服务端启动失败时，日志区上方会出现一条横幅，认出的是哪一类原因：EULA 没同意、端口被占、Java 版本不对、缺前置模组、
  客户端模组混进服务端、模组文件坏了、加载器库不全、核心文件不全、世界版本不兼容、存档读不出来、配置文件写坏了、
  内存不够、写不进磁盘。每条都写「发生了什么」与「下一步做什么」，不用再贴一屏日志去问。
  认出几个就说几个（缺前置后面常常还跟着主类找不到，只报一条会让人以为补完前置就好了）；一个都认不出时**不出横幅**，
  不给一句谁都用得上的废话。

- **服务器状态查询**（`core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/server/ServerStatusReader.kt`，入口在服务端页）。
  想看看某个服现在开没开、里面几个人，以前只能进游戏看一眼。现在服务端页多一张「查一个服务器」卡：填 `play.example.com` 或 `play.example.com:25566`，
  它会按游戏自己的状态协议真连一次，回来看在线人数、MOTD、延迟、服务端版本与协议号。
  人数服务端不报时写「人数没报」，不写 `0 / 0` —— 那看起来像一个空服，实际是它没说。MOTD 里那些颜色码会剥掉，两行会折成一行。
  连不上、超时、域名不存在、对面那个端口上跑的不是 Minecraft，各给一句不同的话与下一步；查的是远端某个服，和诊断页查「这台机器能不能上网」是两件事，所以没并进诊断页。

- **网络诊断**（`core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/diagnosis/NetworkDiagnosis.kt`，入口在更多 → 诊断）。
  下载不动的时候，以前只能靠猜：是 DNS 坏了、是被墙了、还是系统代理挂着但启动器没走。
  现在诊断页多一张「网络」卡，把三个下载会用到的域名挨个解析一遍，再把本机代理设置一起判：
  一个都解析不出来（本机网络或 DNS 断了）、只有某一个不行（域名写错或被挡）、解析偏慢、请求会走系统代理、代理设置读不出来，各说各的。
  「复制诊断信息」那段文字也会带上这几行，贴出去别人就能直接指出问题。

- **Java 环境诊断**（`core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/runtime/JavaDiagnosis.kt`，入口在设置 → Java）。
  以前这一页只摊开「有哪些 Java」，剩下一串路径得自己判断能不能用。现在多一张卡，按能出问题的地方一条条判：
  路径指不到文件、标着「启动器托管」却不在 `java/` 下、位数与这台机器不符、实例要的那一版没有、同一主版本装了好几份。
  三档：问题（现在这样起不来）、提醒（能用但可能是坑）、正常。问题永远排在最上面。
  判据在 core 里做成纯函数，不启动进程、不真读盘（文件在不在走可注入的回调），三端共用同一套。

- **实例能整个备份成一个 zip 了**（`core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/instance/InstanceArchive.kt`，入口在实例列表的「还原实例…」与实例详情的「备份整个实例…」）。
  以前只有存档能备份，整个实例（含模组、配置、资源包）要搬去另一台机器只能整个目录拷，拷完还得手填一遍名字和内存。现在打成一份 zip，包里带一份 `platypus-instance.json` 记着这份实例叫什么、给多少内存、写了什么备注、归在哪个组。
  **还原绝不覆盖**：撞名一律排成 `_2`/`_3`，连版本文件也跟着改名 —— 不改名启动器按新名字找不到版本，解出来就是死的。
  还原出来是「未登记」状态，界面顺手登记进列表；万一登记没成功，文件也都在，提示里会说清楚。
- **实例能写备注了**（`core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/instance/InstanceNotes.kt`）。
  一份装了几十个模组的实例，过两天就忘了哪一份是干什么的。现在实例卡片上多一行「加备注」，点开写一句就行，卡片上直接显示这一行；
  详情页总览也有一张「备注」卡，改完点保存，想反悔点还原。
  备注存进 `instances.json`，不写进版本目录 —— 版本目录会被整合包导出和实例复制带走，而这句话是写给你自己看的。
  上限 200 字，换行会保留（卡片上折成一行显示），也进实例搜索：搜「TACZ」能搜到写了「试 TACZ 的，崩了就删」的那份。
  复制实例时备注不继承：新的一份是另开的坑，顶着原话只会让人以为那是同一份。

- **实例能复制了**（`core/engine/instance/InstanceCopier.kt`、`ui/CopyInstanceDialog.kt`）。
  想在同一个版本上试两套模组、又不想把现在这套弄坏，以前只能自己到 `versions/` 里拷目录再手动改 json 里的 id —— 改漏一处，两条实例就指向同一份文件，删一个另一个也跟着坏。
  现在实例卡片上多一颗「复制…」：新的一份叫什么（留空就按 `_2`、`_3` 自动排号）、带走什么，在对话框里选。
  带走什么分三档：**只复制版本文件**（默认，几十 KB，适合「同一版本换个加载器再装一遍」）、**连存档一起**、**连存档和模组一起**（后者连带 `config` / `resourcepacks` / `shaderpacks`，适合把一套调好的环境整个搬走）。
  默认选最少的那一档：多带东西不可逆（多占盘），少带东西再复制一次就行。
  复制完那份会自动登记进列表，内存、隔离、启动参数照抄原来那份，「最近玩过」和「钉在最前」这两格清零 —— 它是一份新的，不是原来那份的延续。
  底层不是新写的一套搬运：版本壳照旧走早就在用的 `InstanceDuplicator`（只搬顶层文件、把 json 里的 id 改成新的、安装标记与日志不带走），要带的子目录走 `LocalFiles.copyTree`（逐目录报进度、目标里已有的文件不覆盖）。

- **设置能搬走了**（`core/engine/settings/SettingsTransfer.kt`，入口在设置 → 其他 → 「换机迁移」）。
  换台机器重装一遍启动器，以前只能一项一项照着重填。现在可以导出一份 JSON，在新机器上导入。
  带走的只有「换个地方也成立」的 16 项偏好：离线用户名、默认内存、隔离、游戏语言、配色、界面模式、界面语言、减少动画、托盘开关、下载源、并发数、自动备份策略。
  **刻意不带的 10 项**：账号、应用 ID、CurseForge Key 属于凭据，不写进一个会被随手发出去的文件；游戏目录、上次启动的实例、部署地址、几个时间戳属于本机状态，导过去是别人的东西。
  导入是「以现在这份为底、文件里有的才覆盖」，不是整份替换：拿一份只写了内存的文件导进去，别的设置不会跟着回出厂值。
  文件不对（空的、不是 JSON、顶层不是对象、字段类型不对、不是鸭嘴兽的设置文件）与盘写不进去分开说 —— 前者该换文件，后者该查权限。

- **装游戏时能选 Legacy Fabric 了**（`core/engine/loader/LegacyFabricMeta.kt` + `LegacyFabricInstaller.kt`，下载页与一键装各一行入口）。
  Legacy Fabric 是给 1.8 到 1.13 那批老版本做加载器的一条独立上游，和主线 Fabric 不是同一个站。
  装出来的版本目录叫 `<游戏版本>-legacyfabric-<加载器版本>`，不和主线 Fabric 撞名 —— 同一个游戏版本装两种加载器，两条实例都留着。
  版本列表按数字比：`0.15.10` 排在 `0.15.9` 后面，不会因为字符串比大小被当成更新的一版。
  已经装好的实例会被扫描识别出来（先认 legacyfabric 再认 fabric），卡片上标 Legacy Fabric，不会被当成普通 Fabric。

- **LiteLoader 的实例现在能看出是什么了**（`core/engine/loader/LoaderSupport.kt`）。
  启动器不支持装 LiteLoader：它不换主类，而是往 Forge 的启动参数里叠一段 `tweakClass`，要另做一套参数拼装。
  以前这种实例在列表里就是一行「LiteLoader」，没有任何解释。现在实例详情页多一张卡、启动页侧栏多一行，说清这是什么、为什么下载页里找不到它、想装该用官方安装器装进游戏目录再回来重新扫描。
  只写已经确认的事：全仓没有 `tweakClass` 的参数拼装代码，所以文案不断言「能不能启动」。

- **配色默认跟系统走了**（设置 → 界面，`core/engine/theme/LauncherTheme.kt`）。
  原来的「跟随版本」是按版本号挑深浅：孵化版浅色、正式版深色。装哪个版本不该决定界面颜色，现在改成跟系统的深色/浅色模式走 —— 系统深色给「自然原色」，浅色给「特工蓝橙」。
  桌面的窗口标题栏也跟着当前配色换深浅，不再固定一套。
  自己手选过某一套的照旧记住，不会被系统设置掰回去。

- **开源版不再需要「测试启动」这个绕行口了**（`ui/LaunchPage.kt`）。
  以前孵化版没填应用 ID 时，「启动游戏」会被拦下，侧栏留了一个「测试启动（跳过 ID 检查）」的勾选框绕过去。
  那条门禁其实挡错了东西：应用 ID 只影响「用正版账号登录」这一条路，离线身份不需要它。现在两端一致 —— 扫描到或登记过的实例就能启动，没填 ID 只是正版登录走不通。

- **服务端能自己管自己了：整目录备份、按点做事、崩了自动重启。** 服务端页多一张「备份与定时」卡。
  备份把整个服务端目录（配置、模组、世界、日志）打成 zip，放在目录里的 `platypus-backups/`，
  默认留 10 份，先写临时文件再换名 —— 中途失败不会留下半个包。定时任务按 24 小时制填时刻，
  命令留空表示那一刻重启；崩溃自动重启默认关，打开后按 10→30→60 秒退避、连续 3 次没起来就停手。
  三点说明：打包会跳过备份目录自己，否则第二份会把第一份塞进去越滚越大；清理只在本次备份成功之后做，
  失败还删旧的等于把唯一退路拿走；手动点「停止」不计入崩溃次数 —— 服务端被 stop 之后多数仍返回非 0，
  只看退出码会把用户自己停的算成崩溃。

- **游戏目录能换盘了。** 设置 → 启动里多一张「数据目录换盘」卡：填一个新位置，先点「检查」
  看要搬多少、那边装不装得下、有没有拦得住的问题，再点「开始搬迁」。
  只复制、不删除 —— 旧目录原封不动留着，确认新的能进游戏之后你自己删。
  目标必须是空目录：覆盖等于替你删了另一份数据。复制完会把设置里的默认游戏目录、
  每个实例的目录、每个服务端的目录一起改过去，不会出现「文件在新盘、启动器还指旧盘」。

- **手上已有的服务端能直接接管了。** 服务端页多一张「接管已有服务器」卡：选目录、点「检查」，
  它会认出这是什么核心、哪个版本、原脚本里设了多少内存、端口是多少，并写明**依据**
  （哪个文件名、哪条目录、哪行日志）。确认无误再点「接管」，就登记进列表。
  全程只读 —— 唯一的写操作是把原开服脚本复制一份成 `start.bat.before-platypus`（原文件一个字都不动，
  已有备份就不覆盖）。认不出具体核心时按原版记并明说，不猜；版本优先取 `logs/latest.log` 里那句
  `Starting minecraft server version …`，比文件名可靠。

- **账号文件有了格式版本，旧版本不会再把新版本写的字段写没了。** `platypus/accounts.json` 从裸数组
  改成 `{ "formatVersion": 2, "accounts": [...] }`。以前的情况是：新版本加了字段之后，旧版本读的时候
  会把不认识的字段默默丢掉，再存一次就永久删了 —— 对账号来说这不是少个设置，是升级过的那份被降级程序写坏。
  现在的规则是：写之前先看盘上那份的版本号，比这个程序认识的更新就**只读不写**，并说清原因。
  读仍然照常（能看列表、能登录、能进游戏），老形状的裸数组也还读得动。

- **断网也能看版本列表了。** 以前网络一断，下载页、新建实例、服务端页三处同时只剩红字，能做的只有等网络好。
  现在清单拉成功就顺手在 `platypus/manifest-cache.json` 存一份原文，下次联不上就用上一份，并在页面上写明
  「联不上版本服务器，用的是本地缓存的版本列表（更新于 2026-12-04 08:12）。」——是提示不是错误，红字不会跟着一起出来。
  缓存跟数据目录走：便携模式下在启动器目录里，整个数据目录拷走也跟着走。缓存文件坏了、空了、读不出来，一律当没有，照旧报网络错误，
  不会拿一份半截清单去糊弄。安装时如果版本 json 拉不下来，还会退回玩家目录里已经有的那份（重装同一个版本、或者把 `.minecraft` 拷到新机器都是这种情形），
  但只认精确路径，不按名字模糊匹配——同族版本挨在一起时猜错，装出来的是用户没要的那一个。
  安卓端这一版没接：那里的清单地址是硬编码直连，取数也不走 core，得先把取数层接过来，是另一件事。

- **存档里的世界能改设置了**（`core/engine/saves/WorldEdit.kt`，入口在存档页每个世界后面的「设置…」）。
  这里以前只能备份、还原、删。想给一个老世界从生存改成创造、或者把难度降到和平，得进游戏用指令改；服务器上那份存档还得借别人的工具。
  现在五项能改：世界名、游戏模式、难度、硬核、允许作弊，改完下次进游戏生效。
  **种子不给改**：它只在生成世界时用一次，写进 `level.dat` 不会重算已经生成的地形 —— 改了也看不出任何变化。
  与其放一颗按下去没反应的按钮，不如在对话框底下直接写清「种子、生成器、地形类型改不了」，省得人试半天。
  **写之前先留备份**：原文件复制成 `level.dat.bak`，已经有一份就不再覆盖 —— 那份最早的才是玩家心里的「原来那版」；备份没写成就不往下写。
  **写进去再读一遍**：写成功立刻用同一套代码读回来。读不回来就说成「写进去了，但读不回来」并给出把 `.bak` 改回去的步骤，
  而不是弹一句「已保存」把人送走 —— 那种情况下玩家下次进游戏看到的还是旧设置，问题会拖到更晚才被发现。
  **读到什么给什么**：文件里没有的键显示成「没设」，不拿 0 顶上。难度 0 是和平、游戏模式 0 是生存，缺键读成 0 等于替玩家做了选择。
  认不出的键（生成器、地形类型、结构开关）原样带过去，只动认得的这五项。

- **进游戏截的图能按天看了**（`core/engine/screenshots/Screenshots.kt`、`ui/ScreenshotsPanel.kt`）：
  实例详情多一颗「截图…」，进去是 `screenshots/` 里所有图的缩略图墙，按「今天 / 昨天 / 日期」分组，最新的在最上面。
  **只读文件头**：一张 4K 截图好几 MB，为了两个数字把整张读进内存不值；PNG 的宽高固定在第 16、20 字节，读 24 字节就够，
  认不出就当「不知道尺寸」，不拿 0 去画一个 0×0 的框。
  **只读不删**：启动器没有回收站实现，删了就是真没了 —— 存档能先备份再删，截图不能（备份一堆图比图本身还占地方）。
  所以这里只有「打开截图目录」，删错了系统回收站里还能捞回来。
  混在里面的 jpg 也列出来，说明文件与子目录跳过；超过 2000 张就只列最新的并明说一句。

- **选一个存档，启动后直接进去**（`core/engine/launch/LaunchArguments.kt`、`LaunchPlanner.kt`、`ui/SavesPanel.kt`、`ui/LaunchPage.kt`）：
  存档页每个世界多一颗「进这个世界」，点完回启动页，那一行会写明「这次启动会直接进存档「X」（目录名）」并给一颗「不进了」。
  **传目录名不传世界名**：`--quickPlaySingleplayer` 吃的是 `saves/` 下一层的目录名，而 `level.dat` 里的名字可以重名；
  拿名字当参数会在两个同名世界之间挑错一个，表现出来就是「点了 A 进去了 B」。所以界面上两样都显示。
  **与直连服务器互斥，存档优先**：两个参数一起给游戏不知道听谁的，先算存档、命中就把服务器地址清空，并在启动页说一句为什么。
  **老版本说清不生效**：版本文件里没有 `--quickPlaySingleplayer` 的（1.20 之前）照常启动，但会写明「进去会停在主菜单」，不让它静默。

- **看不见的符号也有了名字**（`core/engine/ui/AccessibleNames.kt`，入口在顶栏各图标、锁与收藏、以及各页进度条）：
  顶栏那几个图标、锁与收藏的小图形、还有二十多处进度条，对屏幕阅读器以前是一片空白 —— 它们是 Canvas 画的，里面没有文字可念。
  现在每一处都念得出自己是什么、点一下会怎样（「已锁定，点一下解锁（解锁后才能删除或改设置）」），念出来的就是界面上写的那句话。
  文案收在 core 里由桌面与安卓共用，同一个动作两端说同一句。
  顺带两处：右上角那个运行中标记以前屏幕上只有一个数字，分不清是游戏还是任务，现在念的时候会说是哪一类；
  完成提示只活六秒，读屏不主动念就等于没告诉人，改成「有礼貌的即时播报」，出现时会被读出来。
  `checkAccessibleNames` 挂进了 `check`：带 `IconButton(` 与 `ProgressIndicator(` 的控件，往后十二行找不到名字就让构建失败。
  没查 `Canvas(` —— 名字挂在可点的外层容器上，逐图要求会把装饰插图也当成缺口，那种检查只会被白名单糊住。

- **「更多」下面多了一页新闻。** 按时间从新到旧列官方公告，每条是标题、日期、一段摘要和一张配图，点「阅读全文」交给系统浏览器打开。
  数据来自 `launchercontent.mojang.com` 的 `v2/news.json`，实测 100 条里筛出 33 条 Java 版公告 —— **筛的是 `newsType` 数组里有没有 `Java`，不是 `category`**：category 会把基岩版与 Java 版混标在同一栏，按它筛连基岩版的公告都会列进来。
  最多取 30 条，日期按「今天 / 昨天 / 11月27日 / 2025年11月27日」四种写法显示，跨年的才带年份。
  切到这一页或点左栏刷新才联网，打开启动器不会自己去拉；**断网时不拿旧新闻冒充新的** —— 版本清单断网要退到上一份（版本号是稳定的），新闻正相反，把一个月前的公告当今天的比页面空着更误导，所以新闻只在会话里存着。
  刷新失败时保留上一次的列表、只在顶上多一行红字，不清空重画成错误页 —— 用户点刷新是想看看有没有新的，「这次没拿到」不等于「你现在什么都没有」。
  配图另开一路缓存：既有的 `rememberIconBitmap` 只吃本地 `File`、键是路径加修改时间，新闻配图没有本地文件，为画一张图往用户盘上落缓存不合适。

- **依赖许可清单（SBOM）。** 构建时逐条读每个依赖自己的 pom 判定许可证，不再靠人记得核。
  175 个 jar 里绝大多数是传递依赖，pom 里的许可有三种写法（「The Apache Software License, Version 2.0」「Apache-2.0」「The Apache License, Version 2.0」），所以判定是按片段包含匹配而不是字符串相等。
  `gradle/license-allowlist.txt` 是**白名单**：不在表里的一律让构建失败 —— 黑名单的漏洞是新来一个没见过的许可会自动通过，恰好是最该有人看一眼的时候没人看。当前三种：Apache-2.0（173 条）、0BSD（XZ）、LGPL-2.1-or-later（JNA，动态链接未改源码）。
  pom 里压根没写许可的（`com.google.guava:listenablefuture`，整个 jar 只有一个 358 字节的空接口）走 `@module` 坐标判定，**依据必须写在行里**。
  清单 `THIRD-PARTY.txt` 与 `.json` 由 `syncLegalResources` 跟着包走，`createDistributable` 结束后复制到产物根目录 —— 只写进 README，用户装完是看不到的。
  这一道是 22 道构建检查里的第 15 道，挂在 `check` 与九个打包任务上。

- **装之前先核加载器与游戏版本对不对得上。** 以前选错组合，看到的是「拉取失败（已尝试 1 个地址）」——
  因为上游对不存在的版本回的是 `HTTP 400` + 空数组（Fabric、Legacy Fabric）或 `HTTP 404 not_found`（Quilt），
  而 `VanillaInstaller.tryFetch` 里 `response.text.takeIf { response.ok }` 把非 2xx 全当成 null，状态码当场丢掉。
  用户据此去换镜像、重启路由器，而这件事跟网络没关系。
  现在装之前拿一张实测出来的版本下限表核一遍：Fabric 从 1.14 起、Legacy Fabric 到 1.13.2 为止、Quilt 从 1.14.4 起、NeoForge 从 1.20.2 起。
  只认 `1.x` 且段数 2 或 3 的才比，快照号、预发布号、认不出的一律放过 —— **拦错比漏拦更糟**，漏拦时用户至少还看得到上游报错，拦错时他没有任何绕过办法。
  文案直接给下一步：1.14 以下改 Legacy Fabric、1.13.2 以上改主线 Fabric、1.20.1 及更老改 Forge。
  拦点在版本计划出来之后、下载之前，此刻磁盘上只有一个版本 json，失败会连目录一起清掉；下载页也拦一次，不让人先看着进度条跑起来再报错。
  Forge 不判 —— 它自己已经会回「没有为这个版本发布」，再加一层只会多一条误报。

- **界面正文开始逐页支持英文，第一页是百宝箱。** 上一批只把导航层（一级五项、二级十七项、模式名、快捷键表）改成了查表，
  页面正文还是写死的中文 —— 中文用户看不出区别，英文用户进了百宝箱看到的是一整页方块字。
  这一批把百宝箱整页拆成 `TOOLBOX_` 一族 34 个键，中文原句一个字没改；英文自己另写一份，不逐字直译。
  带数字的七句话（`junkLine` / `junkSummary` / `spaceSummary` / `spaceHidden` / `confirmBody` / `cleanResult` / `rootPath`）做成 `UiStrings` 上的方法而不是键：
  英文在那里要变单复数（`1 file` / `12 files`），「合计 … · …」两种语言的语序也不一样，只留一个占位符在外面拼一定会拼错。
  字节换算仍归 `formatBytes` 管，这一层只负责排句子 —— 翻译的人不用懂 KB 与 MB 怎么算，省得每个语言各算一遍算出三个不同的小数位。
  同时加了一道 `checkUiTextMigration`：点名迁完的页面里再出现中文字面量就红，声明了却没人引用的 `TOOLBOX_` 键也红。
  后一条比前一条更要紧：漏翻的字和「键加了但没人接」在界面上长得一样，只有后者会让翻译白做一整页。

- **设置页整页也会说英文了，两百多条一次搬完。** 设置页是「用户把所有开关都翻一遍」的地方，也是文案最密的一页：257 条中文字面量，
  六张 Tab 各说各的，还夹着一堆「按允许范围改成了 X」「默认 24 小时」「同时下几个文件」这种带数字的句子。
  拆成 `SETTINGS_` 一族 166 个键，中文原句仍然一个字没改；英文自己另写一份。
  带数字、带单复数、两种语言语序不同的句子照第一页的规矩做成方法而不是键：
  `savedNote`（一次把「已保存」加三段夹值说明拼完，所以参数是三个 `Triple(下界, 上界, 夹后新值)`）、
  `memoryAutoLine` / `memoryNoTotalLine` / `memoryManualHint`、`gameLanguageFollowLine` / `gameLanguageFixedLine`、
  `connectionsHint` / `connectionsAutoTitle` / `connectionsNowLine`、`parallelHint` / `parallelNowLine`、
  `savesIntervalHint` / `savesKeepHint`、`probeSuggestion`、`importSaveFailed`、`curseKeySaved`、`serverBaseSaved`、`lastSavedAt`、`portableOffHowto`。
  顺手立了一条新规矩：凡是「一句前缀 + 一句异常信息」，都走 `failureLine(prefix, detail)` 而不是在页面里用 `+` 拼。
  中文冒号后面直接接原因，英文必须补一个空格 —— 这个空格以前是写在键里的（`"Could not save: "`），
  于是翻译表里出现了一批「看着一模一样、实际差一个尾随空格」的键，谁也说不清哪些该带、哪些不该带。
  现在键一律不带首尾空白（`UiStringsTest` 有断言守着），空格的事只在 `failureLine` 里按语言决定一次。

- **实例详情页整页也会说英文了，这是第三页正文。** 这一页是「一个实例的全部家当」：分区导航、备注、版本文件、
  完整性检查、占用统计、版本隔离、删除实例，还有删文件与删实例两个确认框 —— 235 条中文字面量，比设置页少一点，但句子更长、更爱带数字。
  拆成 `DETAIL_` 一族 126 个键，中文原句一个字没改；英文自己另写一份。
  带数字的句子照前两页的规矩做成方法，这一批有四十六个，其中最容易写错的是这几个：
  `repairProgress`（「已补 3/10 个 · 1.2 MB / 5.0 MB」四个数据挤在一句里）、
  `memoryClampedLine` / `memoryClampedAside`（内存超出范围时，一句在提示条上、一句缀在「已保存」后面，两处都得说清夹前的范围与夹后的值）、
  `savesInDeleteLine`（删实例时存档是跟着删还是搬走，一句话两种结局）、
  `javaRuntimeButton`（探测到的几份 Java，标出哪一份正好是版本要求的）。
  分区名原来是 `SETUP_SECTIONS` 里的中文字面量，现在第二列换成键，另加 `setupSectionsOf(mode, strings)` 按完整/简洁模式过滤后取文本 ——
  `UiPolicy.setupSections` 的签名跟着改成回键，测试里的断言不受影响。
  「存档与模组在 …（与同目录其他版本共用）」那一行专门做成 `sharedSuffix(isolated)` 而不是键：
  中文括号直接贴上去，英文要在括号前补一个空格，而键本身不许带首尾空白（`UiStringsTest` 守着），这个差异只能由方法承担。

- **实例页整页也会说英文了，这是第四页正文。** 这一页是「一个游戏目录里到底有多少个实例」：
  扫描、登记、收藏、锁定、备注、分组、批量分组、复制、还原、删除，每一步都给一句成败提示 ——
  187 条中文字面量，句子短、动宾结构重复，但几乎每句都带着实例名或数字。
  拆成 `INSTANCE_` 一族 87 个键，中文原句一个字没改；英文自己另写一份。
  带名字与数字的句子照前三页的规矩做成方法，这一批四十七个，最容易写错的是这几个：
  `instanceCountLine`（「找到 4 个实例（共 9 个，已登记 5 · 仅扫描到 4）」再加可选的一句「，2 条提示」，
  没有提示时那句必须整句消失，不能留一个「0 条提示」）、
  `registerAllButton`（同一个按钮在搜索框非空时要改口说「把搜到的全登记」）、
  `cardMemoryLine`（「2048 MB」后面按两个布尔量各缀一截，「跟随默认」与「已登记」是两件事）、
  `batchPartial`（「有 2 个没存上（原因），其余 3 个已保存」，三个数挤在一句里）。
  「后端未装配」的三类早退句按对象归并（登记类三处共用一个键、分组类三处共用一个键），其余各自独立 ——
  同一句话在页面里出现两次就该共用一个键，出现三次以上更是，否则改文案要满页找。
  失败提示沿用上一批立的规矩走 `failureLine(prefix, detail)`；顺带把这一批九条英文键里误带的尾随空格去掉，
  `UiStringsTest` 当场抓到（`INSTANCE_FAIL_REGISTER 在 en_us 下带了首尾空白`），改完空格只由方法决定一次。

- **启动页整页也会说英文了，这是第五页正文。** 这一页是「点一下开始游戏」的那个入口，
  左侧实例卡、右侧状态与身份、下方日志与崩溃报告，每一句都要跟着语言走 ——
  154 条中文字面量，句子里几乎都塞着版本号、实例名、Java 大版本或进程号。
  拆成 `LAUNCH_` 一族 92 个键、33 个带参方法，中文原句一个字没改；英文自己另写一份。
  这一批最容易写错的是这几个：
  `statusExitedLine(code, reachedMenu, diagnosis)`（退出码、是否回到主菜单、诊断建议三件事拼一句，
  没有诊断时那一截必须整句消失）、`cardLoaderLine(loaderLabel, mb, followsDefault)`（Java 内存后面按
  「跟随默认」与否缀不同的一截）、`javaProgressLine(detail, percent)`（下载进度与阶段名各占一半，
  英文括号前要空格、中文不要）、`authFailedLine(prefix, detail, advice)`（三截各有各的来源）。
  四个顶层私有函数（`copyToClipboard` / `exportLogs` / `openCrashDir` / `File.readTextSafe`）与
  `Instance.loaderLabel` 都改成收 `strings: UiStrings = UiStringsZhCn` 的默认参，页面外的调用点不必改；
  `loaderLabel` 内部原先拿中文「原版」当比较词，改成跟 `strings[UiText.INSTANCE_LOADER_VANILLA]` 比 ——
  拿显示文案当判定条件是这一批唯一被迫改的逻辑。

- **帮助页那 8 章手册整本会说英文了，这是第六页。** 这一页跟前五页不是一回事：
  132 条里 130 条是**手册正文** —— 8 章 25 节 82 行散文，讲的全是「按钮在哪」，
  界面一动它就过期，而且得一语一份。给它们建 132 个 `HELP_` 键等于往 `UiStrings.kt`
  两个 `when` 里各铺 900 行、键名还一点信息量都没有，所以正文整体搬进 core 的新文件
  `core/engine/i18n/HelpContent.kt`：两个小结构体 `HelpSectionText(heading, lines)` 与
  `HelpChapterText(id, label, title, intro, sections)`，接口上只加**一个**
  `helpChapters(): List<HelpChapterText>` —— 手册是连续文档，翻章不该有逐章取的开销。
  `ui/HelpPage.kt` 从 474 行缩到 254 行，只留排版、`helpTargetOf(id)` 把章节 id 映射成
  `NavTarget`（导航结构归界面层，core 不该知道主界面是顶部五项还是抽屉）、以及
  `helpChapters(strings = UiStringsZhCn)` 这层薄适配。
  顺带清掉两个既存缺陷：① 正文里 8 处 `**粗体` 星号从来没被渲染过 —— 页面不认 Markdown，
  星号原样显示在界面上，中英两版一律去掉；② 页脚原本写死 `Brand.NAME_ZH`，英文界面下
  也显示中文名，改成按 `strings === UiStringsEnUs` 选 `NAME_EN` / `NAME_ZH`
  （不给 `UiStrings` 加「我是哪种语言」的可见属性 —— 那等于邀请别处拿它做分支）。
  `HelpPageTest` 从 144 行扩到 180 行，新增一条英文手册结构断言：章节 id 与顺序对齐、
  每章标题导语非空、节数与中文一致、每行非空、不含星号 —— 中文那份一直有测试管着，
  英文这份以前没人看。

- **联机页整页会说英文了，这是第七页。** 这一页比前六页碎：111 条散在 11 个私有函数里，
  同一句「看不懂这个地址」出现两次、「运行中 / 已停止」两个徽标也是两处各写一遍，现在各共用一个键。
  带数量的句子照例做成方法：服务端几个、在线几个人，英文那里要变单复数，直接把「个」「人」拼进键值只会拼出 `1 servers`；
  `linkPlayersCapacityLine(online, max)` 还连带把 core 的 `ServerOnline.capacity()` 从写死中文改成收文案参数 ——
  「几个人在线」这句是 core 拼的，它不跟着走，英文界面上就独独这一处还是中文。
  公网地址那段提示里塞了两个插值（端口号、本机在局域网里的那个地址），做成一个方法后英文可以自己重排语序，
  不必按中文的语序把两个值夹进去。
  踢人那四种说法这一批收口：走 RCON 才敢说踢掉、走标准输入只能说发过了、
  服务端没在跑说不用踢、失败说连接还通着 —— 测试里新加一条把英文那份也过一遍，
  以前只有中文在管，英文写错没人发现（第一次跑就是红的：失败那句本来就不带名字，断言写宽了）。

- **已装模组区整页会说英文了，这是第八页。** 这一页 101 条中文字面量清零，替成 `MOD_` 一族 44 个键与 27 个带参方法，
  外加一个 `listSeparator()` —— 冲突清单里「两个文件都声明了」要按语言拼标点，中文是全角「；」、英文是「; 」，
  写成键值就只能二选一。
  数量与单复数照旧交给方法：总数 / 已启用 / 已停用三段、搬进来 / 同名跳过 / 失败三段、找到几个更新、批量结果，
  都复用既有的 `countOf` / `pluralOf`，而不是把数字拼进键值 —— 那样英文只会拼出 `1 mods`。
  `modUpdated(version, fileName, disableNote)` 单独做成方法，是因为中英在「版本号与文件名之间该不该有空格」上不一致，
  按中文语序把两个值夹进去无法在英文里回头。
  `installOne(flow, baseDir, latest)` 多收一个 `strings` 参数（默认中文），这样安装流程里的失败提示不必让调用方一层层往下传；
  `setEnabled` / `deleteMod` 直接复用既有的 `packToggled` / `deletedFile` / `fileAlreadyGone`，失败一律走 `failureLine`。
  冲突那几段（扫到几个、潜在冲突标题、两个文件各是什么、读不出来、认不出格式、展开与收起）原本散在各分支里各写一遍，这一批收口成方法。

- **存档页整页会说英文了，这是第九页。** 这一页 101 条中文字面量清零，替成 `SAVES_` 一族 44 个键与 29 个带参方法。
  这一页的难点不在条数，在三个「拼出来的句子」：世界列表那行「N 个世界，共 X」、备份那行「N 份备份，都在 …」、
  以及还原/导入完成时的「（N 个文件）」—— 数字后面跟的名词在英文里要变单复数，写成键值只会拼出 `1 worlds`，
  所以照前几批的办法做成 `savesWorldsSummary(count, size)` / `savesBackupSummary(count, dir)` / `savesRestoreDone(name, files)`，
  内部复用既有的 `countOf` / `pluralOf`（这一批给 `pluralOf` 补了 `world` / `hour` / `copy` / `backup` 四个名词，`file` 本来就有）。
  第二处是「前缀 + 明细」：写盘之后读不回来时那句提示，中文直接接路径、英文要空一格，页面自己拼就会两边不一致，
  统一走 `savesEditUnreadable(path)` 与 `failureLine`。
  第三处是 `gameModeLabel` 这个私有函数 —— 它把游戏模式号翻成「生存 / 创造 / 冒险 / 旁观」，写在页面里就永远只有中文；
  这一批删掉它，改用 `savesGameTypeLabel` / `savesDifficultyLabel`，硬核与「游戏模式未知」也各有一个键，
  设置摘要整句由 `savesSettingsSummary(name, gameType, difficulty, hardcore)` 拼，页面只递号。
  `formatTime` 那个私有函数现在多收一个 `strings`（默认中文），「没有记录」跟着语言走；
  `savesActionText(done)` 这个非 Composable 入口也加了 `strings` 默认参，取消那句不再是写死的中文。

- **下载页整页会说英文了，这是第十页。** 这一页 95 条中文字面量清零，替成 `DOWNLOADS_` 一族 27 个键与 25 个带参方法。
  难在两处：加载器那一排原本是五个各写一遍的 `when`，六句状态（还没选原版版本 / 正在查 / 拉取失败 / 这个版本没有 /
  选一个 / 选好了带几个可选）现在都是方法，加载器名当参数递进去，五个 Row 只剩标题与各自的尾巴不同
  （Forge 多一句「官方安装器约 3 分钟」，Legacy Fabric 多一句「最高支持到 1.13.2」）。
  另一处是状态卡那行进度 —— 七段拼出来的（正在 + 步骤名 + 明细 + 速度 + 来源 + 卡住提示 + 已用时间），
  拼法收进 `downloadsRunningLine(...)`，页面只递值；失败那句同理由 `downloadsFailedLine` 收，
  中文用「」、英文用弯引号，页面自己拼迟早两边不一样。
  `pluralOf` 这一批补了 `version`，`downloadsVersionCount` / `downloadsLoaderPicked` 在英文里才说得出 `1 version` / `7 versions`。
  `downloadSourceLabel` 与 `formatProgressDetail` 这两个顶层函数加了 `strings` 默认参（默认中文），
  所以 `FormatHelpersTest` 里断言「镜像 / 官方源」的那几条一行没改。

- **服务端页整页会说英文了，这是第十一页。** 这一页 92 条中文字面量清零，替成 `SERVER_` 一族 57 个键与 19 个带参方法。
  这一页有个别处没有的难处：装服务端是 `ServerRunner` 这个 object 干的活，它拿不到 CompositionLocal，
  所以 `start(...)` 多收一个 `strings: UiStrings = UiStringsZhCn` 形参，由页面把当前语言递进去；
  顺手把原来那个 `private const val SERVER_BUSY_MESSAGE` 常量删了，槽位被占那句话改成键，与一键安装那边同一句。
  十一种核心各自的「版本号怎么填」原来是 `loaderHintOf` 里十个中文分支，现在分支只剩键，
  函数也加了 `strings` 默认参（同上一批 `downloadSourceLabel` 的先例）——它由页面调用，页面里已经拿到 `strings`。
  状态条那四句（正在下载 / 没有装成 / 已就绪 / 看看这里）与进度条的朗读文案一起挪进键表；
  装完那张卡里「目录：」「开服脚本：」「改内存改 user_jvm_args.txt」「eula.txt 已经写成 eula=true」四段同理，
  eula 那段原来是两句字符串相加，现在是一条键。`pluralOf` 上一批已补 `version`，这一批的 `serverVersionCount` 直接复用。
- **账号页整页会说英文了，这是第十二页。** 这一页 91 条中文字面量清零，替成 `ACCOUNT_` 一族 51 个键与 12 个带参方法。
  这一页的难处全在「拼」上：登录成功、重新登录成功、外置登录成功、登录失败、外置登录失败、移除成功、移除失败、
  当前账号那一行、账号行第一行、上次登录那一行，十处都是「前缀 + 名字或地址 + 后缀」凑出来的句子。
  中文把后缀接在名字后面就完事，英文要换语序，所以这一批没有把它们硬拆成三段键，
  而是一律做成方法，由方法决定名字落在句中哪一处 —— `accountLoginDone(relogin, name)` 就是同一个方法按 `relogin` 给出两种开头，三处「…失败：」同理。
  `accountCodeRemaining(seconds)` 也是方法：秒数大于零才说「还剩 N 秒」，等于零只说「输完不用点任何东西。」，
  这一句在两种语言里各是一半，靠 `UiText.ACCOUNT_CODE_NO_WAIT` 借给方法用。
  `accountAuthlibNote(path)` 收的是 `external.jarFile().parent?.text`，路径落在句子里，也做不成键。
  `formatLoginTime(millis)` 加 `strings` 默认参（同前十批那些顶层函数的先例），「没有记录」那半句才是键。
  这一页还有一个坑值得记：`ACCOUNT_OWNS_GAME` 一开始写成了带前导空格的「 · 已验证持有游戏」，
  想省掉页面里的一次拼接，结果 `UiStringsTest` 的「每个键在每种语言下都说得出话」当场红，
  因为它有一条断言：键本身不许有首尾空白。改回不带空格的键、空格交给 `accountLastLoginLine` 补，才绿。
  这条规矩 docs/73 第三批那一段就写过，是自己又踩了一次。

### 校验

- 2026-12-06 账号页文案迁移实跑：`checkUiTextMigration` 的 `migratedUiPages` 加到 12 页，新增 `ACCOUNT_` 前缀；
  这一批里只有 `ACCOUNT_CODE_NO_WAIT` 这一个键是被 `accountCodeRemaining` 借去拼句子的、不进页面，
  所以 `keysUsedInsideStrings` 加了这一条白名单，其余 50 个键都在页面里直接取。
  编译 `:core:compileKotlin :ui:compileKotlinJvm` → `exit:0`、`BUILD SUCCESSFUL in 3m 45s`。
  全量判据第一次 `exit:1`，唯一失败是 `UiStringsTest > 每个键在每种语言下都说得出话`（`UiStringsTest.kt:40`）：
  「`ACCOUNT_OWNS_GAME` 在 zh_cn 下带了首尾空白」——就是上面那条坑；去掉键里的前导空格后复跑。
  全量 `:core:test :ui:jvmTest :androidApp:testDebugUnitTest` + 16 道 check → `exit:0`、`BUILD SUCCESSFUL in 1m 55s`、
  **209 套 2429 例 0 失败 0 错误**（core 167 套 2117 / ui 37 套 282 / androidApp 5 套 30，
  多的一例是 `UiStringsTest > 账号页的英文按语序与语种变`），`[i18n] 检查通过：12 页已全部走键，声明的键都被引用`。
  迁完 `ui/src/jvmMain` 剩 47 个文件 1027 条中文字面量（迁前 48 个 1118 条），
  按条数排队：`ModsPage.kt` 90、`ModpackSection.kt` 85、`ServerConfigPanel.kt` 70。

- 2026-12-06 服务端页文案迁移实跑：`checkUiTextMigration` 的 `migratedUiPages` 加到 11 页，新增 `SERVER_` 前缀；
  这一批的键都在页面里直接 `strings[UiText.XXX]` 取，`keysUsedInsideStrings` 同样没加新白名单。
  编译 `:core:compileKotlin :ui:compileKotlinJvm` → `exit:0`、`BUILD SUCCESSFUL in 1m 31s`；
  中途红过两次，都是同一个手误的两半：先给四条跨行拼接的 get 分支末尾误加了逗号，
  `UiStrings.kt:1718:66 Syntax error: Expecting a when-condition.`（:1718 / :1759 / :3490 / :3531 四处）；
  把逗号删掉时又连带把结尾的引号一起删了，`UiStrings.kt:1718:65 Syntax error: Expecting '"'.` 同一批四处。
  when 分支之间不用逗号、但拼接的最后一句仍要闭合引号——两条合起来才是正确形状。
  全量 `:core:test :ui:jvmTest :androidApp:testDebugUnitTest` + 16 道 check → `exit:0`、`BUILD SUCCESSFUL in 1m 59s`、
  **209 套 2428 例 0 失败 0 错误**（core 167 套 2116 / ui 37 套 282 / androidApp 5 套 30，
  多的一例是 `UiStringsTest > 服务端页的英文按单复数与语种变`），`[i18n] 检查通过：11 页已全部走键，声明的键都被引用`。
  迁完 `ui/src/jvmMain` 剩 48 个文件 1118 条中文字面量（迁前 49 个 1210 条），
  按条数排队：`AccountTab.kt` 91、`ModsPage.kt` 90、`ModpackSection.kt` 85。

- 2026-12-06 下载页文案迁移实跑：`checkUiTextMigration` 的 `migratedUiPages` 加到 10 页，新增 `DOWNLOADS_` 前缀；
  这一批的键都在页面里直接 `strings[UiText.XXX]` 取，`keysUsedInsideStrings` 没加新白名单。
  编译 `:core:compileKotlin :ui:compileKotlinJvm` → `exit:0`、`BUILD SUCCESSFUL in 4m 10s`；
  中途红过一次：`DownloadsPage.kt:1331 Argument type mismatch: actual type is 'Long', but 'Int' was expected.`，
  页面里 `idleSeconds` 是 `Long`，而 `downloadsStallSuffix(seconds: Int)` 收的是 `Int`，
  把方法形参改成 `Long`（接口与两份实现共三处）才过——而不是在页面里 `.toInt()`。
  全量 `:core:test :ui:jvmTest :androidApp:testDebugUnitTest` + 16 道 check → `exit:0`、`BUILD SUCCESSFUL in 2m 8s`、
  **209 套 2427 例 0 失败 0 错误**（core 167 套 2115 / ui 37 套 282 / androidApp 5 套 30，
  多的一例是 `UiStringsTest > 下载页的英文按单复数变`），`[i18n] 检查通过：10 页已全部走键，声明的键都被引用`。
  迁完 `ui/src/jvmMain` 剩 49 个文件 1210 条中文字面量（迁前 50 个 1305 条），
  按条数排队：`ServerPage.kt` 92、`AccountTab.kt` 91、`ModsPage.kt` 90。

- 2026-12-05 存档页文案迁移实跑：`checkUiTextMigration` 的 `migratedUiPages` 加到 9 页，
  新增 `SAVES_` 前缀与 2 个白名单键（`SAVES_WRITE_UNREADABLE` 只被 `savesEditUnreadable` 借去拼路径、
  `SAVES_GAME_TYPE_UNKNOWN` 只被 `savesSettingsSummary` 借去兜底；`SAVES_HARDCORE` 因为页面里直接
  `strings[UiText.SAVES_HARDCORE]` 取，留在页面里、不进白名单）。
  编译 `:core:compileKotlin :ui:compileKotlinJvm` → `exit:0`、`BUILD SUCCESSFUL in 53s`；
  中途红过一次：`LevelDat.Info.gameType` 是 `Int?`，写成 `world.info?.let { ... it.gameType }` 会报
  `SavesPanel.kt:691:66 Argument type mismatch: actual type is 'Int?', but 'Int' was expected.`，改成 `world.info?.gameType?.let` 才过。
  全量 `:core:test :ui:jvmTest :androidApp:testDebugUnitTest` + 16 道 check（`--no-build-cache`）→ `exit:0`、
  `BUILD SUCCESSFUL in 43s`、**209 套 2426 例 0 失败 0 错误 0 跳过**（core 167 套 2114 / ui 37 套 282 / androidApp 5 套 30，
  多的一例是 `UiStringsTest > 存档页的数量说法跟着单复数走`：`savesWorldsSummary` / `savesBackupSummary` /
  `savesRestoreDone` / `savesImportDone` / `savesFileCount` 的单复数，外加两种语言各把世界名、路径、大小带进句子一遍），
  `[i18n] 检查通过：9 页已全部走键，声明的键都被引用`。
  迁完 `ui/src/jvmMain` 剩 50 个文件 1305 条中文字面量（迁前 51 个 1406 条），
  按条数排队：`DownloadsPage.kt` 95、`ServerPage.kt` 92、`AccountTab.kt` 91。

- 2026-12-05 已装模组区文案迁移实跑：`checkUiTextMigration` 的 `migratedUiPages` 加到 8 页，
  新增 `MOD_` 前缀与 1 个白名单键（`MOD_CONFLICT_MUTUAL` 只被 `modConflictPresentLine` 借去拼「双方都声明了」）；
  第一次键名写成 `MOD_MUTUAL`，check 当场报「声明了却没人用」，改成实际引用的名字才绿。
  全量 `:core:test :ui:jvmTest :androidApp:testDebugUnitTest` + 16 道 check → `exit:0`、`BUILD SUCCESSFUL in 31s`、
  **209 套 2425 例 0 失败**（core 167 套 2113 / ui 37 套 282 / androidApp 5 套 30，多的一例是
  `UiStringsTest > 模组区的数量说法跟着单复数走`——`modCountLine` / `modDisabledHeader` / `modUpdateSelected` /
  `modAdoptSummary` / `modConflictTitle` / `modBatchDone` 与两种 `listSeparator` 各断言一遍），
  `[i18n] 检查通过：8 页已全部走键，声明的键都被引用`。
  迁完 `ui/src/jvmMain` 剩 51 个文件 1406 条中文字面量（迁前 52 个 1507 条），
  按条数排队：`SavesPanel.kt` 101、`DownloadsPage.kt` 95、`ServerPage.kt` 92。
- 2026-12-05 联机页文案迁移实跑：`checkUiTextMigration` 的 `migratedUiPages` 加到 7 页、`LINK_` 前缀与 1 个白名单键
  （`LINK_LAN_ADDR` 只被 `linkLanSubtitle` 借去拼句子）一起加进去；
  `:core:compileKotlin :ui:compileKotlinJvm` → `exit:0`、`BUILD SUCCESSFUL in 1m 4s`。
  首次全量判据 `exit:1`：`ServerKickNoticeTest > 换英文也是四种说法` 在 :69 红 —— 英文那句「踢失败」不带名字（和中文一致），
  断言却要求四条都含 `Steve`；改成前三条查名字、第四条查原因后复跑。
  全量 `:core:test :ui:jvmTest :androidApp:testDebugUnitTest` + 16 道 check → `exit:0`、`BUILD SUCCESSFUL in 34s`、
  **209 套 2424 例 0 失败**（ui 侧从 281 增到 282，多的一例就是新的英文断言），
  `[i18n] 检查通过：7 页已全部走键，声明的键都被引用`。
  迁完 `ui/src/jvmMain` 剩 52 个文件 1507 条中文字面量（迁前 53 个 1618 条），
  按条数排队：`InstalledModsSection.kt` 101、`SavesPanel.kt` 101、`DownloadsPage.kt` 95。
- 2026-12-05 帮助页文案迁移实跑：这一批改的不是键表而是「正文放哪」，所以先用机器把顺序钉死 ——
  132 条中文字面量的行号清单与按章拆好的结构化数据都落成 JSON，逐条对完才动文件。
  `HelpContent.kt` 写完先 `:core:compileKotlin :ui:compileKotlinJvm` → `exit:0`、`BUILD SUCCESSFUL in 52s`，
  再跑 `:core:test :ui:jvmTest checkUiTextMigration` → `exit:0`、`[i18n] 检查通过：6 页已全部走键，声明的键都被引用`；
  全量判据 `exit:0`、`BUILD SUCCESSFUL in 25s`，**209 套 2423 例 0 失败**
  （core 167 套 2112 / ui 37 套 **281** / androidApp 5 套 30；比上一批多 1 例就是新加的英文手册断言）。
  帮助页正文里的 8 处 `**` 星号是这一批唯一「顺手修掉的显示缺陷」—— 页面从来没渲染过 Markdown，
  星号一路原样显示；断言里加了「每行不含 `**`」，两种语言都管。
  迁完 `ui/src/jvmMain` 剩 53 个文件 1618 条中文字面量（迁前 54 个 1750 条），
  按条数排队：`LinkPage.kt` 111、`InstalledModsSection.kt` 101、`SavesPanel.kt` 101、`DownloadsPage.kt` 95。
- 2026-12-05 百宝箱文案迁移实跑：先把 `checkUiTextMigration` 写成探针验证它真会红 —— 
  往 `ToolboxPage.kt` 塞一句常量中文、往 `UiText.kt` 塞一个没人用的 `TOOLBOX_PROBE_UNUSED`，检查输出「有 2 处界面文案没走 i18n：」与「键 TOOLBOX_PROBE_UNUSED 声明了却没人用」，`exit:1`；还原后复跑打印「[i18n] 检查通过：1 页已全部走键，声明的键都被引用」、`exit:0`。
  新增 `UiStringsTest` 2 例（34 个 `TOOLBOX_` 键两种语言必须不一样、带数字的句子两种语言都不丢数字）与 `ToolboxDescribeTest` 2 例（不传文案参数时仍是中文、传英文时开头变成 `Cleared`）。
  全量判据 `exit:0`、`BUILD SUCCESSFUL in 22s`，**209 套 2418 例 0 失败**（core 167 套 2108 / ui 37 套 280 / android 5 套 30；上一轮 209 套 2414 例）。
  迁移前 `ui/src/jvmMain` 有 58 个文件 2583 条中文字面量；迁完 `ToolboxPage.kt` 这一页归零，其余按条数排队：`SettingsPage.kt` 257、`InstanceDetailPanel.kt` 235、`InstancePage.kt` 187。

- 2026-12-05 设置页文案迁移实跑：`checkUiTextMigration` 的 `migratedUiPages` 加进 `SettingsPage.kt` 后先绿；
  全量 `:core:test :ui:jvmTest :androidApp:testDebugUnitTest` → `exit:0`、`BUILD SUCCESSFUL in 29s`，
  **209 套 2418 例 0 失败**（core 167 套 2108 / ui 37 套 280 / androidApp 5 套 30）。
  16 道 check（`checkLayerBoundaries` … `checkAccessibleNames`）全绿，`[i18n] 检查通过：2 页已全部走键，声明的键都被引用`。
  中途踩到过一次真红：`UiStringsTest > 每个键在每种语言下都说得出话` 报
  `SETTINGS_SAVED 在 en_us 下带了首尾空白 expected:<Could not save:[ ]> but was:<Could not save:[]>` ——
  正是「空格写进键里」那个老毛病，修法就是上面说的 `failureLine`；改完复跑全绿。
  迁移前 `ui/src/jvmMain` 有 58 个文件 2583 条中文字面量；迁完设置页这一页归零，按条数排队剩：
  `InstanceDetailPanel.kt` 235、`InstancePage.kt` 187、`LaunchPage.kt` 154、`HelpPage.kt` 132、`LinkPage.kt` 111。
- 2026-12-05 实例详情页文案迁移实跑：`checkUiTextMigration` 先绿（`[i18n] 检查通过：3 页已全部走键，声明的键都被引用`），
  再把探针塞回文件尾（`private val i18nProbe = "探针中文"`）验证它真会红：输出「> 有 1 处界面文案没走 i18n：」、`exit:1`；还原后字节级相同。
  `:core:compileKotlin` / `:ui:compileKotlinJvm` 各自 `exit:0`；
  全量 `:core:test :ui:jvmTest :androidApp:testDebugUnitTest` 加 16 道 check 一次跑完 → `exit:0`，
  **209 套 2420 例 0 失败**（core 167 套 2110 / ui 37 套 280 / androidApp 5 套 30；比上一批多 2 例，就是新加的两条 `UiStringsTest`）。
  中途踩到过一次真红：`assertEquals("1 file", en.installedCount(1))` 写成 `assertTrue(....contains("1 file "))` 报
  `UiStringsTest > 实例详情的英文按单复数变 FAILED / java.lang.AssertionError` —— `installedCount` 返回的就是 `1 file`（没有尾随空格），
  带空格去 `contains` 匹配不到；改成整串相等后通过。
  迁移前 `ui/src/jvmMain` 有 58 个文件 2583 条中文字面量；迁完三页归零，按条数排队剩 56 个文件 2091 条：
  `InstancePage.kt` 187、`LaunchPage.kt` 154、`HelpPage.kt` 132、`LinkPage.kt` 111、`InstalledModsSection.kt` 101。
- 2026-12-05 实例页文案迁移实跑：`checkUiTextMigration` 的 `migratedUiPages` 加进 `InstancePage.kt`、
  `scopedKeyPrefixes` 加一条 `INSTANCE_` 后先报红「有 2 处界面文案没走 i18n」——
  `INSTANCE_REGISTER_ALL` / `INSTANCE_REGISTER_ALL_FILTERED` / `INSTANCE_NEW_NEED_DIR` 只被 `registerAllButton` 与 `newCardTarget` 借去拼句子，页面里没有 `UiText.` 直引，
  按先例进 `keysUsedInsideStrings` 白名单。随后塞探针（主体里加一句 `val probe = "探针中文"`）验证它真会红：
  输出 `ui/.../InstancePage.kt:218  "探针中文"`、`exit:1`，还原后 `[i18n] 检查通过：4 页已全部走键，声明的键都被引用`。
  `:core:compileKotlin` / `:ui:compileKotlinJvm` 各自 `exit:0`（第一次红是 4 条：`registeredOneNeedsJava` 形参要 `String` 不是 `Int`，
  以及两处 `if/else` 分支尾巴多了逗号，Kotlin 当成两个表达式）。
  全量 `:core:test :ui:jvmTest :androidApp:testDebugUnitTest` 加 16 道 check 一次跑完 → `exit:0`，
  **209 套 2422 例 0 失败**（core 167 套 2112 / ui 37 套 280 / androidApp 5 套 30；比上一批多 2 例，就是新加的两条 `UiStringsTest`）。
  中途踩到一次真红：`UiStringsTest > 每个键在每种语言下都说得出话` 报
  `INSTANCE_FAIL_REGISTER 在 en_us 下带了首尾空白 expected:<Could not register:[ ]> but was:<Could not register:[]>` ——
  又是那个「空格写进键里」的老毛病，九条 `INSTANCE_FAIL_` 英文值一次修完。
  迁移前 `ui/src/jvmMain` 有 58 个文件 2583 条中文字面量；迁完四页归零，按条数排队剩 55 个文件 1904 条：
  `LaunchPage.kt` 154、`HelpPage.kt` 132、`LinkPage.kt` 111、`InstalledModsSection.kt` 101、`SavesPanel.kt` 101。

- 2026-12-05 加载器版本前置检查实跑：把 `FABRIC_MIN_GAME` 临时改成 `"1.13"` → `LoaderPreflightTest > fabricRejectsVersionsBefore114 FAILED` 加 `BUILD FAILED in 45s`；改回 `"1.14"` 复绿。
- 2026-12-05 启动页文案迁移实跑：`checkUiTextMigration` 的 `migratedUiPages` 加进 `LaunchPage.kt`、
  `scopedKeyPrefixes` 加一条 `LAUNCH_` 后先绿（`[i18n] 检查通过：5 页已全部走键，声明的键都被引用`）；
  第一次跑红是白名单少了七个只被方法借走的键（`LAUNCH_EMPTY_ROOT_HEAD` / `LAUNCH_EMPTY_ROOT_IN_PLACE` /
  `LAUNCH_EMPTY_ROOT_ELSEWHERE` / `LAUNCH_JAVA_MANAGED` / `LAUNCH_FAIL_AUTH_SETUP` / `LAUNCH_BACKUP_FAILED` /
  `LAUNCH_BACKUP_DONE`）。
  `:core:compileKotlin` 与 `:ui:compileKotlinJvm` 各自 `exit:0`（中途一条红是 `javaPreparingLine(requiredMajor ?: 0)`
  写在智能转换已非空的分支里，Kotlin 报 `Elvis operator (?:) always returns the left operand of non-nullable type 'Int'`，去掉 `?: 0`）。
  全量 `:core:test :ui:jvmTest :androidApp:testDebugUnitTest` 加 16 道 check 一次跑完 → `exit:0`、
  `BUILD SUCCESSFUL in 29s`，**209 套 2422 例 0 失败**（core 167 套 2112 / ui 37 套 280 / androidApp 5 套 30）。
  第一次全量跑红过一处：`UiStringsTest > 每个键在每种语言下都说得出话` 报
  `LAUNCH_EMPTY_ROOT_HEAD 在 zh_cn 下带了首尾空白 expected:<…换个目录 ——[ ]> but was:<…换个目录 ——[]>` ——
  破折号后面的分隔空格被写进了键值；把两处键值去掉尾随空格、改由 `emptyRootHintLine` 补一个空格，复跑全绿。
  迁移前 `ui/src/jvmMain` 有 58 个文件 2583 条中文字面量；迁完五页归零，按条数排队剩 54 个文件 1750 条：
  `HelpPage.kt` 132、`LinkPage.kt` 111、`InstalledModsSection.kt` 101、`SavesPanel.kt` 101、`DownloadsPage.kt` 95。

  新增 `LoaderPreflightTest` 11 例（最老那一版必须放过、再老一格必须拦住、Forge 与 Vanilla 永不拦、空串与 `24w14a` 与 `1.20.5-pre1` 与中文都放过、`1.9 < 1.10` 按数字比、`1.14 == 1.14.0`、认不出返回 `null`）。
  全量 `:core:test :ui:jvmTest :androidApp:testDebugUnitTest` → `exit:0`、`BUILD SUCCESSFUL in 26s`，**209 套 2414 例 0 失败**（core 167 套 2106 例 / ui 37 套 278 例 / android 5 套 30 例）。
  上游实测四条边界：Fabric 541 版 / 48 stable、Legacy Fabric 76 / 36、Quilt 452 / 44、NeoForge 归并出 23 个 MC 版本。
- 2026-12-05 依赖许可清单实跑：把白名单里 `0BSD|` 那行删掉再跑 → `依赖许可检查有 4 处问题：` 加 `org.tukaani:xz:1.10 的许可证是「0BSD」，不在 gradle/license-allowlist.txt 里` 加 `BUILD FAILED in 13s`；恢复后 `BUILD SUCCESSFUL in 27s`。
  `[sbom] :core：11 条依赖 / :ui：95 / :app-desktop：105 / :androidApp：101`，汇总 **175 条**（173 Apache-2.0 / 1 LGPL-2.1-or-later / 1 0BSD）。
  `:app-desktop:syncLegalResources` → `BUILD SUCCESSFUL in 25s`，`build/legal-resources/common/` 下 LICENSE 11358B / NOTICE 9306B / THIRD-PARTY.txt 10593B。
  全量判据 `exit:0`、`BUILD SUCCESSFUL in 22s`，208 套 2403 例 0 失败。
  另记：采集任务必须拆进每个模块注册（根任务直读别的模块配置在 Gradle 9 报 `Resolution of the configuration ':core:runtimeClasspath' was attempted without an exclusive lock.`），跨模块只传 tsv 文件、不传配置。
- 2026-12-05 新闻页实跑：`NewsFeedTest` 15 例、`NewsLoaderTest` 4 例、`NewsImageCacheTest` 6 例全绿（筛 Java 与不筛基岩版 / 坏 JSON 只加警告不炸 / 缺字段的条目跳过 / 上限 30 条 / 四种日期写法 / 相对图片地址补绝对 / 404 与 5xx 分开说 / 缓存失败也占位）。
  `dateText` 的年份是显式参数而不是读系统时钟，测试传 2027 断言 2026 年的日期必须带年份 —— 写契约时就顺手写错了一次（`expected:<2025/11/27> but was:<2026/11/27>`），错的不是代码是那条断言。
  全量 `gradlew.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，`BUILD SUCCESSFUL in 36s`，
  **208 套 2403 例 0 失败 0 错误**（core 166 套 2095 / ui 37 套 278 / androidApp 5 套 30；上一轮 205 套 2377 例）。
  另记口径：`:app-desktop:test` 不在判据里 —— 它的 18 个测试文件全是 `fun main()` 形态的无头冒烟，没有一个是 `@Test`，跑起来只会报 `There are test sources present and no filters are applied, but the test task did not discover any tests to execute`。
- 2026-12-05 无障碍实跑：`AccessibleNamesTest` 15 例全绿（每个函数两三条，断言里带实际得到的字符串，红了能直接看到差在哪）。
  `:checkAccessibleNames` 先绿、再拿探针证明会红、然后删掉探针：临时加一个不带名字的 `IconButton` 跑出
  `ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/A11yProbe.kt:5  IconButton(onClick = {}) {` 与 `BUILD FAILED in 12s`。
  全量 `gradlew.bat --no-daemon :core:test :ui:jvmTest :androidApp:testDebugUnitTest :checkAccessibleNames` → `exit:0`，`BUILD SUCCESSFUL in 40s`，
  **205 套 2377 例 0 失败 0 错误**（core 164 套 2076 / ui 36 套 271 / androidApp 5 套 30；上一轮 2362 例）。
- 2026-12-04 多世界实跑：`LaunchArgumentsTest` 33 例、`LaunchPlannerTest` 新增 4 例全绿（带 `--quickPlaySingleplayer` 与目录名 / 没选存档时一条都不出现 /
  老版本选存档会说明这次没生效 / 存档与服务器同时选时只进存档并说一声）。全量三任务 `gradlew.bat --no-daemon :core:test :ui:jvmTest :androidApp:testDebugUnitTest` →
  `exit:0`，`BUILD SUCCESSFUL in 1m`，core 163 套 2061 例、ui 36 套 271 例、androidApp 5 套 30 例，合计 204 套 2362 例，0 失败。
  另记：首次全量时 `TaskCenterTest > 同一个 id 跑着时再开也被拒` 抖了一次，单独重跑与再跑全量均绿，与本轮改动无关。
- 2026-12-04 游戏截图实跑：`ScreenshotsTest` 12 例全绿（目录不在不算错 / 空目录说空 / 认得 png 宽高 / 非图片不列 / 坏 png 照样列只是不知道尺寸 /
  jpg 认得出不解析 / 按时间从新到旧 / 分组今天昨天与日期 / 同一天保持顺序 / 无时间算今天 / 空列表返回空 / 大小写扩展名）。
  测试造的是 `ImageIO` 写出来的**真 PNG**，读尺寸那条不是对着假字节自证。
  全量三任务 `gradlew.bat --no-daemon :core:test :ui:jvmTest :androidApp:testDebugUnitTest` → `exit:0`，`BUILD SUCCESSFUL in 48s`，
  **204 套 2355 例 0 失败 0 错误 0 跳过**（core 163 套 2054 / ui 36 套 271 / androidApp 5 套 30；上一轮 203 套 2344 例）。
- 2026-12-04 世界编辑实跑：`WorldEditTest` 16 例全绿（读出当前设置 / 改完能读回来 / 没设的项原样留着 / 认不出的键原样带过去 /
  世界名给空串不算改 / 什么都没设时拒绝且不动盘 / 游戏模式越界拒绝 / 难度越界拒绝 / 没有 `level.dat` 时拒绝 /
  文件被写坏时拒绝且原文件一个字节都不动 / 第一次改留下备份 / 已有备份不覆盖 / 写出来是 gzip / 三句文案越界返回 null）。
  红绿实测：把 `WorldEdit.keepBackup` 换成 `writeAtomically(..., keepPrevious = true)`（也就是交给原子写去留备份），
  `:core:test` → `exit:1`，原文 `java.lang.AssertionError: 字节数不一样 expected:<5> but was:<133>`；改回 `exit:0`。
  全量三任务 `gradlew.bat --no-daemon :core:test :ui:jvmTest :androidApp:testDebugUnitTest` → `exit:0`，`BUILD SUCCESSFUL in 27s`，
  **203 套 2344 例 0 失败 0 错误 0 跳过**（core 162 套 2043 / ui 36 套 271 / androidApp 5 套 30；上一轮 202 套 2328 例）。

- 2026-12-04 版本清单缓存实跑：`VersionManifestCacheTest` 12 例（读写往返 / 文件不存在返回 null / 坏 JSON 当没有 /
  空版本列表当没有 / 空白文本不写盘 / 再写一次覆盖旧的 / 提示语带时间并说清是离线 / 没时间戳不说具体时间 /
  load 成功不调 fallback / 普通失败退 fallback / fallback 为空时重抛原异常 / 取消原样穿透）与
  `ConfigFilesTest` 6 例（第五个文件 `manifest-cache.json`、五个互不相同、缓存与四个配置同目录）全绿。
  全量五任务 `gradlew.bat --no-daemon :core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug`
  → `BUILD SUCCESSFUL in 49s`，67 actionable tasks，`exit:0`；合计 **202 套 2328 例**（core 161 套 2027、ui 36 套 271、androidApp 5 套 30），
  0 失败 0 错误 0 跳过（上一轮 200 套 2308 例）。

- 2026-12-03 账号文件格式版本实跑：`AccountStoreFormatTest` 7 例全绿（写出来带版本号且令牌仍是密文 /
  老裸数组仍可读 / 更高版本挡 `save` / 更高版本挡 `remove` 与 `removeKey` / 挡写时仍可读 /
  同版本可写 / 缺版本号当老文件）。红绿实测：把只读闸的判据改成恒放行，`:core:test --tests *AccountStoreFormat*` 退 1，
  原文 `AccountStoreFormatTest > newerFormatVersionBlocksRemove FAILED`（`java.lang.AssertionError: Expected value to be true.`）
  与 `newerFormatVersionBlocksWrites FAILED`（`java.lang.ClassCastException: class Outcome$Ok cannot be cast to class Outcome$Failed`）；
  改回退 0。全量五任务
  `:core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`，`grep -c '^e: '` = 0、`grep -c '^w: '` = 0，`BUILD SUCCESSFUL in 45s`，
  **200 套 2308 例 0 失败 0 错误 0 跳过**（上一轮 199 套 2301 例）。

- 2026-12-03 接管已有服务器实跑：`ServerAdoptionTest` 16 例全绿（Paper / Mohist 优先于 Paper / Forge 看 libraries /
  NeoForge 优先于 Forge / 原版看 server.jar / 日志优先于文件名 / `-Xmx6G` → 6144 / 端口从 properties /
  缺端口退默认 / 空目录拒 / 缺目录拒 / 备份且原件不动 / 二次接管不覆盖 / 无脚本跳过备份 / 备份名保扩展名 /
  标题拼装）。全量五任务
  `:core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`，`grep -c '^e: '` = 0、`grep -c '^w: '` = 0，`BUILD SUCCESSFUL in 30s`，
  **199 套 2301 例 0 失败 0 错误 0 跳过**（上一轮 198 套 2285 例）。

- 2026-12-03 数据目录换盘实跑：`GameRootRelocationTest` 13 例、`GameRootRelocationCardTest` 3 例，合计 16 例全绿。
  红绿实测：把 `plan()` 里「目标已存在且非空」那条拦阻改成恒假，`:core:test --tests *GameRootRelocation*` 退 1，
  原文 `GameRootRelocationTest > planRejectsANonEmptyTarget FAILED`（`java.lang.AssertionError: Expected value to be false.`）
  与 `relocateRefusesAndLeavesTheSourceAlone FAILED`（`java.lang.IllegalStateException: 应该失败：Ok(...)`）；改回退 0。
  全量五任务 `:core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`，`grep -c '^e: '` = 0、`grep -c '^w: '` = 0，`BUILD SUCCESSFUL in 43s`，
  **198 套 2285 例 0 失败 0 错误 0 跳过**（上一轮 196 套 2269 例）。

- 2026-12-03 服务端备份与定时实跑：`ServerBackupTest` 9 例、`ServerScheduleTest` 12 例、
  `ServerScheduleCardTextTest` 6 例，合计 27 例全绿。红绿实测：去掉 `excessBackups` 里的 `keep.coerceIn` 时
  `keepIsClampedToTheLegalRange` 红（`expected:<0> but was:<...>`）；把 `dueTasks` 的区间改成闭区间时
  `dueUsesAHalfOpenIntervalSoItFiresOnce` 红。全量五任务
  `:core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`，`grep -c '^e: '` = 0、`grep -c '^w: '` = 0，`BUILD SUCCESSFUL in 52s`，
  **196 套 2269 例 0 失败 0 错误 0 跳过**（上一轮 193 套 2242 例）。
  另：本批给 `ServerRuntime` 新增 7 个进程级 `var`，按 `checkGlobalState` 要求逐条登记进 `build.gradle.kts`
  并写清写入点与「为什么不能透传」，检查输出「能被外部写的进程级可变状态 13 处，都在册」。

- 2026-12-03 客户端加载器两条 + 两处旧口径实跑：`--tests *LegacyFabric*` 与 `--tests *InstanceScannerTest*` 合计 49 例全绿（新增 `LegacyFabricMetaTest`、`LegacyFabricInstallerTest`，`InstanceScannerTest` 补 `detectsLegacyFabric` / `legacyFabricIsNotSwallowedByFabric` / `detectsLiteLoader` 三例）；
  `LoaderSupportTest` 4 例全绿；红绿实测把 `noteOf` 的 LiteLoader 分支临时改成返回 `null`，`:core:test --tests *LoaderSupport*` 退 1，
  原文 `LoaderSupportTest > liteLoaderHasNote FAILED / java.lang.AssertionError at LoaderSupportTest.kt:20`、`noteDoesNotPromiseLaunch FAILED at LoaderSupportTest.kt:51`，改回退 0；
  加载器版本排序把 `.sortedWith { a, b -> compareLegacyFabricVersions(...) }` 换回 `.sortedBy { it.loaderVersion }` 时用例退 1，改回复绿；
  全量五任务 `:core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，`grep -c '^e: '` = 0，
  `BUILD SUCCESSFUL in 1m 36s`，**193 套 2242 例 0 失败 0 错误 0 跳过**（上一轮 190 套 2206 例）。

- 2026-12-02 服务端核心种类实跑：`ServerKindsTest` 20 例（新增 7 例：Purpur 只有构建号与 md5 在详情接口、Leaves 的 build 与 downloads.application、Mohist 的 id 与 file_sha256 且 latest 是对象、11 种核心各自的来源、只有 fill 家族有项目名、代理端 Java 版本四组取值）、
`ServerInstallerTest` 14 例（新增 2 例：代理端脚本不带 nogui、服务端脚本仍带 nogui）全绿；
  红绿实测把 `if (proxy) "" else " nogui"` 改成 `" nogui"`，`:core:test --tests *ServerInstallerTest*` 退 1、
`tests="14" failures="1"`，原文 `java.lang.AssertionError: 代理端带上 nogui 就起不来：...-jar velocity.jar nogui...`，改回退 0；
  全量五任务 `:core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，
`grep -c '^e: '` = 0，`grep -c '^w: '` = 0，**190 套 2206 例 0 失败 0 错误 0 跳过**。

- 2026-12-02 空状态引导实跑：`core/src/test/.../engine/guide/EmptyGuideTest.kt` 16 例 + `ui/src/jvmTest/.../ui/EmptyGuideCardTest.kt` 3 例（`ImageComposeScene` 无窗口渲染，七种情形各画一遍）全绿；
红绿实测把「扫描这个目录」那张卡的按钮文字改成空串，`:core:test --tests *EmptyGuideTest*` 退 1、
`还没扫描时给的是扫描那颗按钮 FAILED` 与 `每张卡都有标题和原因且都不为空 FAILED`（16 例 2 失败），改回退 0；
全量五任务 `:core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，`grep -c '^e: '` = 0，**190 套 2197 例 0 失败 0 错误 0 跳过**。

- 2026-12-02 多主题实跑：`:core:test --tests *LauncherThemeTest*` 15 例全绿（原 13 例，新增「每个选项都有一句说明且不重复」与「跟随版本那行要说出现在到底用的是哪套」）；红绿实测把苔原绿的说明改成空串，`:core:test` 退 1、`每个选项都有一句说明且不重复 FAILED`，改回退 0；全量五任务 `:core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，`grep -c '^e: '` = 0，**188 套 2178 例 0 失败 0 错误 0 跳过**。

- 2026-12-02 界面缩放实跑：`:core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，`grep -c '^e: '` = 0，`BUILD SUCCESSFUL in 35s`，用例合计 **188 套 2175 例 0 失败 0 错误 0 跳过**（上一轮 186 套 2157 例）。
  `UiScaleTest` 8 例、`UiScaleTextTest` 8 例全绿；`SettingsTransferTest` 补 2 例（缩放跟文件走、手改值导入时被夹取），15 例全绿。
  红绿实测：把 `uiScaleSummary` 的 `delta == 0` 分支临时改成「比系统大 0%」→ `:ui:jvmTest --tests *UiScaleTextTest*` `exit:1`，`tests="8" skipped="0" failures="2"`，红的是「默认档说与系统一致」与「手改值先归一化」；改回 `exit:0`、`failures="0"`。

- 2026-12-02 全局搜索实跑：`:core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，`grep -c '^e: '` = 0，`BUILD SUCCESSFUL in 35s`，**186 套 2157 例 0 失败 0 错误 0 跳过**（上一轮 183 套 2112 例）。
  `GlobalSearchTest` 19 例、`ModIndexTest` 9 例、`GlobalSearchTextTest` 14 例全绿；`ShortcutsTest` 补三例（`Ctrl+F` 开搜索、必须只按 ctrl、浮层开着时不认）。
  红绿实测：把 `intentFor` 里 `if (keyCode == KeyEvent.VK_F) return LauncherIntent.OpenSearch` 临时删掉 → `:ui:jvmTest --tests *ShortcutsTest*` `exit:1`，`ctrlFOpensSearch` 与 `hintsMatchWhatTheKeysActuallyDo` 两例红；改回 `exit:0`、12/0/0。
- 2026-12-02 日志过滤实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 29s`，
  用例合计 **183 套 2112 例 0 失败 0 错误 0 跳过**（上一轮 181 套 2082 例；多的 2 套 30 例是 `LogFilterTest` 19 例与 `LogFilterTextTest` 11 例）。
  红绿实测：把 `logExportNote` 的筛过分支临时改成不带条件说明的「已导出 N 行到 <路径>」→ `:ui:jvmTest --tests *LogFilterTextTest*` `exit:1`、
  `tests="11" skipped="0" failures="1"`，红的是「筛过之后导出提示必须说明只含当前条件」；改回 `exit:0`、`failures="0" errors="0"`。
- 2026-12-02 多人列表编辑实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，
  用例合计 **181 套 2082 例 0 失败 0 错误 0 跳过**（上一轮 179 套 2054 例；多的 2 套 28 例是 `ServerListTest` 15 例与 `ServerListTextTest` 13 例）。
  红绿实测：把 `serverListSummary` 的空列表分支临时改成「0 个服务器。」→ `:ui:jvmTest --tests *ServerListTextTest*` `exit:1`，
  `emptyListSaysSoWithoutSoundingLikeAnError[jvm] FAILED`；改回 `exit:0`。
- 2026-12-02 服务端报错横幅实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 37s`。
  用例合计 **179 套 2054 例 0 失败 0 错误 0 跳过**（上一轮 177 套 2025 例；多的 2 套 29 例是 `ServerAdviceTest` 23 例与 `ServerAdviceTextTest` 6 例）。
  红绿实测：把 `Kind.EULA.label` 从「EULA 没同意」临时改成「许可协议」→ `:ui:jvmTest --tests *ServerAdviceTextTest*` `exit:1`，`linesAreHeadlineThenOnePerAdvice` 与 `kindLabelsAreStableChinese` 两例红；改回后 `exit:0`。
- 2026-12-02 服务器状态查询实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 38s`。
  用例合计 **177 套 2025 例 0 失败 0 错误 0 跳过**（上一轮 175 套 2001 例；多的 2 套 24 例是 `ServerStatusReaderTest` 15 例与 `ServerStatusTextTest` 9 例）。
  红绿实测：把 `serverStatusSummary` 里「人数没报」临时改成 `0 / 0` → `:ui:jvmTest --tests *ServerStatusTextTest*` `exit:1`，`unreadPlayersIsSaidOutLoudInsteadOfZeroOverZero` 红；改回后 `exit:0`。
  另有一处是跑测试才发现的真 bug：MOTD 组件逐段清理会把段间空格吃掉（`Server Line 2` 变 `ServerLine 2`），`componentTextAndExtraAreJoinedInOrder` 红过一次，改成先拼原文最后统一清理。
- 2026-12-02 网络诊断实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 36s`。
  用例合计 **175 套 2001 例 0 失败 0 错误 0 跳过**（上一轮 173 套 1980 例；多的 2 套 21 例是 `NetworkDiagnosisTest` 14 例与 `NetworkDiagnosisTextTest` 7 例）。
  红绿实测：把 `networkDiagnosisLines` 里 `1 -> "有 1 个问题"` 临时改成 `"正常"` → `:ui:jvmTest --tests *NetworkDiagnosisTextTest*` `exit:1`，`summaryLineSaysHowManyProblems` 红；改回后 `exit:0`。
- 2026-12-02 Java 环境诊断实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 33s`。
  用例合计 **173 套 1980 例 0 失败 0 错误 0 跳过**（上一轮 171 套 1964 例）。
  红绿实测：把 `javaDiagnosisCounts` 里「提醒」那一行去掉 → `:ui:jvmTest --tests *JavaDiagnosisTextTest*` `exit:1`，`countsAllThreeLevels` / `zeroLevelsAreNotPrinted` / `problemComesFirst` 三例红；改回后 `exit:0`。

- 2026-12-01 整实例备份/还原实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 32s`。
  用例：**171 套 1964 例，0 失败 0 错误 0 跳过**（上一轮 169 套 1944 例；多的 2 套 20 例是 `InstanceArchiveTest` 12 例与 `InstanceArchiveActionsTest` 8 例）。
  红绿实测两处：① 把 `InstanceArchive.restore` 里 `if (targetId != manifest.instance.id) renameShell(...)` 那行注释掉，
  `:core:test --tests *InstanceArchiveTest*` → `exit:1`、`restoreNeverOverwritesAnExistingInstance` 红在 `isFile(dir/1.20.1-fabric_2.json)`；恢复后 `exit:0`。
  ② 把 `backupResultText` 的 `if (result.skipped > 0)` 改成 `if (false)`，`:ui:jvmTest` → `exit:1`、`备份有跳过的文件时要报数[jvm] FAILED`；改回后 `exit:0`。
- 2026-12-01 实例备注实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 36s`。
  用例：**169 套 1944 例，0 失败 0 错误 0 跳过**（上一轮 168 套 1929 例；多的 1 套 15 例是 `InstanceNotesTest` 10 例，加上三个老测试类各补的断言）。
  红绿实测：把 `InstanceNotes.notePreview` 的 `return flat.take(limit).trimEnd() + "…"` 临时改成不带省略号，
  `:core:test --tests *InstanceNotesTest*` → `exit:1`、`InstanceNotesTest > 卡片预览超长补省略号 FAILED`（`java.lang.AssertionError at InstanceNotesTest.kt:86`，日志 `_tmp_b7red.log`）；改回后 `exit:0`（`_tmp_b7green.log`）。

- 2026-12-01 实例复制实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 29s`。
  用例：**166 套 1909 例，0 失败 0 错误 0 跳过**（上一轮 164 套 1894 例；多的 2 套 15 例是 `InstanceCopierTest` 7 例与 `CopyResultTextTest` 8 例）。
  单测钉住的几件事：三档作用域各带哪些目录（`logs` / `screenshots` 不在其中）、名字被占时自动排到 `_3`、给了新名字会 trim、复制出来的那份登记位与历史清零而内存与隔离照抄、版本目录里没有 `<id>.json` 时返回失败并说清缺什么。
  文案那边单独一套：`CopyResultTextTest` 八例，其中一例是补测时发现的真 bug —— 「几个没拷成」和「几个目标里已经有」原来写成 `when` 的二选一，同时出现时后一句会把前一句吞掉，用户只知道一半；改成两句都拼。

- 2026-12-01 设置导入导出实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 36s`。
  用例：**168 套 1929 例，0 失败 0 错误 0 跳过**（上一轮 166 套 1909 例；多的 2 套 20 例是 `SettingsTransferTest` 13 例与 `SettingsTransferActionsTest` 7 例）。
  单测钉住的几件事：凭据与本机状态确实不在导出文件里、十六项 round-trip 一个不丢、文件里没写的字段保持原样、内存越界被夹回区间、五种坏输入各有一句人话、`applied` / `skipped` 数得对、导到另一台机器上不覆盖人家的游戏目录。
  提示文案那边单独一套七例，含一次红绿：把「什么都没导」那句临时改成「导入成功。」，三条断言立刻红。

## 0.8.0-preview.26（2026-12-01）

> 这一批是 `preview.25` 发出去之后按手动走查的结果逐条回修的第一轮（清单在 `docs/64-shouce-zouchai-qingdan.md`，
> 用户把 34 条逐条标了 n / e 并写了自己的感受）。改的全是「明明能点、用起来别扭」的地方，
> 没有新增功能面。这一节攒到 2026-12-01 一起出了包。

### 修了什么

- **副页面按 Esc 关不掉**（`ui/Shortcuts.kt`、`ui/App.kt`，用户走查原话「版本选择按 esc 无效」）。Esc 的判定一直写在 `intentFor` 里，
  但调用方 `KeyboardShortcutHook` 同时收到了两个互斥的参数：`overlayOpen = overlay != null` 与 `enabled = overlay == null`。
  副页面一开，`enabled` 就是 false，分发器在 `if (!enabled) return false` 那一行就把整个按键放走了 —— 连 Esc 都进不到 `intentFor`。
  当初把 `enabled` 设成 `overlay == null` 是为了「副页面开着时别让 Ctrl+1..5 把下面的页换掉」，可那件事本来就该由 `intentFor` 自己判。
  现在删掉 `enabled` 这个参数，改成在 `intentFor` 里 `if (overlayOpen) return null`（位置在 Esc 那一支之后），翻页键还是不认、Esc 照吞。
  `ShortcutsTest` 补了一例 `digitsAreIgnoredWhileAnOverlayIsOpen`：副页面开着时 `Ctrl+1` / `Ctrl+4` 都是 null，而 Esc 仍是 `CloseTop`。
- **下载完成的「留 5 秒」是页面自己计时，切走再切回来从头数**（`ui/DownloadsPage.kt`、`ui/InstallRunners.kt`，用户走查原话「下载页还有一个下载完成后不是留5秒消失吗，似乎切页面就不计时了还是显示」）。
  那 5 秒原来是一个 `remember(phase) { mutableStateOf(false) }` 加一条 `LaunchedEffect(phase) { delay(COMPLETION_HOLD_MS); settled = true }`：
  `remember` 活在下载页里，切到别的页再切回来页面重新进组合树，计时器连值带协程一起丢了，于是又从头数满 5 秒 —— 用户看到的就是「切了页它还在」。
  现在把「装完那一刻」记进进程级的 `OneClickState.finishedAtMillis`（`OneClickRunner.start` 的成功分支写一次 `System.currentTimeMillis()`），
  页面只负责算「还剩多久」：新增 `internal fun holdRemainMs(finishedAtMillis: Long): Long`，已经等够就返回 0、页面直接按「收起来了」渲染，
  `LaunchedEffect` 里 `delay(holdLeft)`。这样切页回来接着数剩下的，不会重来。`finishedAtMillis` 为 0（老状态、测试里手搭的）时按「刚装完」返回完整 5000 ms，行为与改动前一致。
  另补 `ui/src/jvmTest/.../CountdownHoldTest.kt` 五例：没记时刻给满额、刚完成几乎满额、等过头是 0、过半剩一半、时刻在未来不超上限。
- **登记在别的游戏目录里的实例会凭空消失**（`core/instance/VersionNames.kt` 的 `pruneMissing`，用户走查原话「其他目录的登记会不显示在主页」）。
  这个函数负责「登记过、但磁盘上已经没了」的清理：拿这次扫描得到的 `versions/` 名单，把不在名单里的登记条目摘掉。
  问题在于它默认「这次扫的那个目录就是全部」—— 用户把 A 目录的实例登记进来、之后扫的是 B 目录，A 那几条一条都不在 B 的名单里，于是被当成已删除一起摘掉。
  现在多一个 `currentRoot: File?` 参数：**只有登记目录就在这次扫的根底下时**才用名单判活；不在根底下的一律改成直接看那个目录还在不在（`File(directory).isDirectory`）。
  归一化收在 `comparable()` 里（`absoluteFile.toPath().normalize()` 之后统一小写、反斜杠转斜杠、去掉尾斜杠），只拼字符串不碰盘 —— 网络盘、拔掉的移动硬盘上也不会因为 `exists()` 慢而卡住界面。
  十处调用点全部补上第三个参数（桌面 `ui/LaunchPage.kt`、`ModsPage.kt`、`PacksPage.kt`、`ToolboxPage.kt`、`InstancePage.kt`，安卓 `MainActivity.kt` 与 `JavaPage.kt`、`LaunchPage.kt`、`ModsPage.kt`、`PacksPage.kt`、`ToolboxPage.kt`），`VersionNamesTest` 补了对应两例。
- **托盘菜单贴着屏幕底边弹出时会被任务栏盖住**（`app-desktop/.../desktop/Tray.kt` 的 `placeFor`，用户走查原话「在最下面时右键可能导致win任务栏遮挡应根据位置调整出现上方还是下方」）。
  原来 `showMenu()` 直接 `holder.setLocation(MouseInfo.getPointerInfo().location)`，弹出位置就是光标位置、不做任何边界判断，托盘图标本来就在任务栏里，菜单自然往下长、下半截落在任务栏后面。
  新增 `internal fun placeFor(popup: JPopupMenu, where: Point): Point`：用主屏的 `bounds` 减去 `getScreenInsets` 得到可用区，放得下就不动，放不下就往上翻（`maxOf(top, where.y - size.height)`）、右边界同理（`maxOf(left, right - size.width)`）。
  菜单尺寸取 `popup.preferredSize`，为 0（还没布局过）时原样返回，不至于把菜单挪到奇怪的地方。`TraySmoke` 补两条断言：贴右下角时翻转后不越界（实测 `Point[x=1361,y=905]`、菜单 79×51、屏幕 1440×960），屏幕中间的点原样不动。
- **下载页那条来回跑的进度条不受「少动一点」管**（`ui/DownloadsPage.kt` 的 `IndeterminateBar`，用户走查原话「部分关闭下载页视乎不受控制还是有些动画效果」）。
  下载页上大部分动效都走了 `motionMillis`，唯独这条「总进度未知」的循环条是 `rememberInfiniteTransition` + `tween(1200ms)` 写死的，
  设置里关掉动效、或者用简洁档（那一档本身就是「把动效关掉换性能」）之后它照跑。现在读 `LocalReduceMotion`：关掉时不跑动画，只画一条停在中间的高光——仍然表示「这个阶段总进度未知」，但不再动。
- **动效只剩一档开关：跟界面模式走，「少动一点」那格勾选框删掉了**（`ui/Motion.kt`、`ui/UiMode.kt`、`ui/App.kt`、`ui/SettingsPage.kt`，安卓 `launcher/preview/Motion.kt`；用户原话「动画效果还是没减少」→「不是全面取消动画是勾选了减少动画才完全去除动画来达到释放性能」→「动画：减少一些动画选项去除，保留简洁/完整模式后续重新规划」）。
  这一条修了两轮，第一轮修的是「说关其实没关」：原来这一档的语义是「把时长压到 1ms」，`motionMillis` 返回 1，各处的 `animateColorAsState` / `Crossfade` / `AnimatedVisibility` 照建不误。
  看着是瞬间到位，可每一帧仍在插值、仍在重组，该省的 CPU 一点没省。改成**真的不进入动画**：`Motion.kt` 新增五个走同一判断的助手 `motionColorAsState` / `motionFloatAsState` / `motionDpAsState` / `MotionFade` / `MotionCrossfade`，
  关掉时前三个直接返回 `rememberUpdatedState(目标值)`，后两个干脆不建容器（`if (visible) content()`、直接 `content(target)`）；一级页与安卓那两处 `AnimatedContent` 的 `transitionSpec` 改成 `EnterTransition.None togetherWith ExitTransition.None`，结构不变但一帧不跑。
  第二轮修的是「两个开关叠在一起看不出差别」：模式（完整/简洁）本来就已经在管动效 —— 简洁档兼作性能档、一律不留过渡，
  再挂一格独立的「少动一点」，勾了和没勾在完整档下几乎看不出区别，用户点了两圈只会觉得这开关坏了。
  所以把那格勾选框整个删掉，判定收成一个函数 `UiPolicy.reducesMotion(mode)`（简洁档 true、完整档 false），全仓只有 `App.kt` 一处喂给整棵树。
  设置页「动效」那张卡还在，改成一段只读说明「现在是什么档、动效跟着它走」，好让回来找这个开关的人知道它去哪了。
  `LauncherSettings.reduceMotion` 字段留着不动：安卓端那个开关还直连它，删了会让安卓失配；桌面端不再读这个值。
  `motionMillis` 与 `motionTween` 也留着 —— 少数拆不掉的调用点还要它们兜底，但能换的都换了。
- **同一个版本再装一次会把前一份实例盖掉**（`ui/InstallRunners.kt` 的 `OneClickRunner.start`，用户原话「下载又犯老毛病了下载同一个世界会覆盖不是新建一个」）。
  `OneClickInstaller.install` 早就有一条「已存在就另建」的路（`duplicateIfExists = true`：把 `versions/<id>` 复制成 `<id>_2` 再改 id 与 json），整合包导入一直走的是这条，
  唯独下载页的一键安装没传这个参数 —— 而加载器算出来的版本 id 是定死的（`fabric-loader-0.16.x-1.21.4` 这种），第二次安装必然落回同一个目录，
  后果是前一份实例的 `mods/`、`options.txt`、存档目录被悄悄换成新装的。现在一键安装也传 `duplicateIfExists = true`，行为与整合包导入对齐：装第二次得到「版本名 (2)」那一条。

### 多了什么

- **资源包能排顺序了，顺序写回游戏自己的 `options.txt`**（`core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/packs/PackOrder.kt`）。
  以前资源包这一页只能停用和删除，装了好几个包谁盖谁全看游戏自己原先的顺序；而游戏决定这件事的地方是 `options.txt` 里 `resourcePacks` 那一行——
  一行里靠后的包盖住靠前的。这一版启动器读那一行来排序，改动时也只替换这一行，别处一个字不动。
  没做成「启动器自己存一份顺序」是有意的：用户在游戏里拖过顺序的话，游戏只认它自己那份，两份迟早打成两岔。
  写的时候还照顾了四种情况：内置包（`vanilla`、`mod_resources` 这类）永远排最前，界面也拖不动它们；
  那一行里原有但启动器认不出的键（可能是别的模组加的）原样留在中间不删；选中但版本不兼容的包另有一行 `incompatibleResourcePacks`，跟着一起重排；
  排完发现和原来一模一样就不写盘，免得白发一次文件修改时间。
  界面上「上面的盖住下面的」，桌面每行有「上移」「下移」，也能按住条目直接拖到别处——落点取的是「离被拖那一行中心最近的那一行」，
  因为条目高度不一致、行与行之间还有缝，用「中心落在谁的区间里」判断会掉进缝里谁都不接。安卓端只有两个按钮，不做拖拽。
  数据包那一页本来就有（下载页的「数据包」一项），扫描、启停、删除、从本地文件安装跟资源包共用同一套设施；
  它没有顺序这回事——数据包由存档目录或游戏里 `/datapack` 决定启停，`options.txt` 里没有对应的行，所以我们不自己造一份。
- **装到一半失败不会在 versions/ 里留半个版本**（`core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/install/OneClickInstaller.kt`）。
  以前任意一步失败（清单拉不到、文件下到一半、加载器装不上、Java 没装成）都直接返回失败，本次已经写进去的东西全留在 `versions/<id>/` 里：
  扫描器会把它当成一条实例列出来，点启动才发现缺文件，用户只能自己去删目录。现在失败或取消时把**本次新建的版本目录整棵删掉**，
  先撤 `.platypus-installing` 标记再删——标记文件就在目录里，顺序反了会在删的过程中让扫描器仍把它当「正在装」。
  三样不删：共享的 `libraries/` 与 `assets/`（别的实例还在用，重装时能省一大截下载）、已经下好的 Java 运行时、以及**装之前就在的版本目录**。
  最后一条是关键：版本目录名由（游戏版本、加载器、加载器版本）算出来，同参数的目录早就存在时里面是上一个成功实例，可能有存档与配置，
  删它就是删用户数据。还有一处必须挡——版本号传空时算出来的「版本目录」就是 `versions/` 本身，清理前要确认每个候选的父目录确实是 `versions/`，
  否则一次失败会把所有实例连存档一起删掉。清理失败不改变返回值：失败就是失败，不能因为收拾没成而报成功。
- **加载器版本列表能只看稳定版了**（`ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/DownloadsPage.kt` 的 `LoaderPickerRow`，Fabric 与 NeoForge 两条）。
  Fabric 与 NeoForge 的版本清单里混着大量刚推的 beta，光看版本号认不出哪个是稳的。这两行顶上多一个「只看稳定版」勾选框，默认勾着——绝大多数人要的是能跑的那个，
  不是昨天刚发的；旁边给「12 / 40」这样的数字，不然勾上之后还剩几条看不出来。`stable` 单独留一格传进去而不是从标签文字里认，
  因为标签是给人看的，换措辞不该连带改变筛选结果。勾上以后选中的版本若被筛掉，按钮上照旧显示它——正在装的是那个。
  Forge 与 Quilt 的版本接口里没有稳定标记，这两行不渲染开关（一个永远筛不出东西的勾选框比没有更糟）。
- **快照、远古版本、愚人节版本也能装了，界面上多一个「范围」开关**（`core/.../engine/version/VersionMeta.kt` 新增 `scope` / `hasType` / `VersionScope` / `VersionType`，
  新文件 `ui/VersionScopeRow.kt`，桌面下载页 / 实例页 / 服务端页与安卓下载页 / 服务端页五处）。
  以前挑版本只看 `VersionMeta.releases()`，而 manifest 里本来就带 `snapshot`、`old_beta`、`old_alpha` 三类——想装 26w01a 或者 1.0 根本没有入口。
  现在按 `VersionScope(snapshots, ancient)` 筛，两个勾选框只在该类型真的存在于清单里时才出现。类型标签（测试版 / 远古 beta / 远古 alpha）的映射放在 core 的 `VersionType.labelOf`，
  桌面与安卓共用同一句话，不各写一份。安卓只给「显示测试版」不给「远古版本」：能跑 a1.2.6 的机器早就不在手机上了。
  顺带一处细节：选了快照之后把开关关掉，那一行会从列表消失但选中仍是它，所以安卓拉加载器清单用的是**整张清单**的查找结果而不是筛后的列表，
  否则挑完快照再关开关，下载会变成一个什么都不做的空按钮。
- **账号令牌不再明文躺盘上，诊断包里日志正文的令牌也会抹掉**（新增 `core/src/main/kotlin/io/github/huang404yan/platypus/core/platform/crypto/LocalSecrets.kt`；`core/.../engine/auth/AccountStore.kt` 只改 `read()` / `write()` 两个私有函数，`core/.../engine/launch/DiagnosticBundle.kt` 只改 `redact` 一个函数）。
  `accounts.json` 里真正等同密码的只有 `refreshToken` 与 `clientToken` 两格（外置登录那个字段存的是 accessToken，每次刷新都要带），此前是明文 JSON，类注释自己就写着「等价于账号密码」。现在这两格写成 `sealed:` 开头的密文（AES-256-GCM，12 字节随机 IV，128 位认证标签），其余字段（UUID、名字、类型、时间戳）照旧明文——画账号列表、算「能不能进正版服」、诊断包写「谁是谁」都直接读它们，整条记录加密等于解密失败时列表直接空白。
  密钥是账号文件旁边的 `accounts.key`（32 字节 base64，POSIX 上收成仅属主可读写，Windows 交给 NTFS 默认继承）。老文件不用手工迁移：读时按 `sealed:` 前缀判形状，明文原样读得动，下次存盘整表转密文，只往前迁、不往回写。密钥丢了不删账号，只是那两格解不开，重新登录一次就补回来。
  诊断包以前只把家目录换成 `<home>`，日志正文里混进的令牌会原样进包（README 里那句「已经删掉的东西：账号令牌」其实靠的是根本不读 `accounts.json`）。现在 `redact` 多四轮替换——JWT 三段式、`Bearer <串>`、`sealed:` 密文、以及 `refreshToken` / `access_token` / `clientToken` / `authorization` 这类带名字的值，统一换成 `<token>`，字段名留着（看日志的人还知道漏的是哪一格）。所有条目都经 `putText` / `putFile` 走这一处，`logs/`、`crash-reports/`、`instance/`、`in-session.log` 一起覆盖。
  边界如实写在 KDoc 里：密钥与密文同目录，防的是「文件内容被看见」，不防「整个目录被同步走」；三端（Windows / Linux / 安卓）没有共同的系统钥匙串，所以不用 DPAPI，也不用 Android Keystore。
- **整合包少下几个文件不再等于白导一遍：可以只把缺的那几个补齐**（新增 `core/.../engine/install/ModpackRepair.kt`、`core/.../engine/install/ModpackDownloadItems.kt`，界面在 `ui/ModpackSection.kt`）。
  此前下载阶段只要有一个文件没下来，整次导入就判失败：实例虽然已经登记好了、包内文件也解了一部分，
  但界面只留一句「N 个文件没下下来」，用户手上没有第二条路 —— 要么点「开始导入」整包重来（会另存一个新实例，前面那份就废了），
  要么自己去 `mods/` 里翻到底缺哪一个。网络差一点的时候，一百多个模组的包里坏一个就重下几百兆。
  现在分两种情形：**一个都没下来**才算失败（继续解 overrides 只会做出一个必然跑不起来的实例）；
  **只坏了一部分**就把流程走完，把缺的那几条连文件名一起记下来，完成卡片上多一颗「补齐这几个文件」按钮。
  走这条路只下缺的：已经落盘的按大小/sha1 核过就跳过，`.part` 半截文件不删，下载器接着那半截往下写。
  补完再核一遍全清单，齐了才说齐了；没齐就逐条说清是「还是没下下来」还是「下下来了但和清单对不上」——
  前者换下载源，后者是包的清单写错了，两件事的下一句话不一样。
  清单 → 下载项的换算抽成 `ModpackDownloadItems.of / prepareDirs` 一份：第一次导入与「补齐」必须落到同一组目标路径，
  两处各拼一遍迟早有一处写歪（歪了就是「补了但没补到地方」）。目录串行预建也收在那里，规避多线程同时 mkdirs 的竞态。
  `ModpackFileIssue` 多带一个 `file: ModpackFile?`：核对本身用不到它，但补齐那条路要 url / sha1 / size / mirrors，
  只留一句 reason 是补不了的。默认 null 是给只做展示的调用方留的口子 —— 那种情况下补不了，会明说「这份清单没带下载地址」而不是假装成功。
  没装齐时那条完成通知也跟着改：原来不管缺几个都让人「点这里去启动它」，现在缺文件的通知写「还差 N 个」，
  点开落在**下载 → 整合包**页（不是下载页默认的「原版游戏」），因为要让用户去的地方是那颗补齐按钮。
  为此 `LauncherNotice` 多一个 `gotoSub`，与页面一起决定落到二级项 —— 只给页面的旧调用（一键安装装好了）仍用默认二级项。
  `core/src/test/kotlin/io/github/huang404yan/platypus/core/engine/install/ModpackRepairTest.kt` 补四例：补齐后核得干净且落点正确、
  下载器报失败时如实说哪几个没下来、下载说成功但内容对不上时指向核对结果、清单条目没带下载信息时明说补不了。
- **把文件直接拖进窗口就能装**（新增 `ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/DnD.kt`，模组页、光影 / 资源包 / 数据包页、整合包页各挂一个落点）。
  此前三个页面都只有「从本地文件安装…」一颗按钮，手上现成的 jar/zip 得先点开文件选择窗口再一层层找过去；从资源管理器拖过来这条路一直是断的。
  认拖拽这件事本身三页完全相同（只认文件、进入离开各回调一次、松手交出绝对路径），所以收进 `DnD.kt` 一份 ——
  三页各写一遍的话，总有一处会忘了在「离开」时把高亮复位，界面就停在「亮着但其实没在拖」。
  落点用 `rememberUpdatedState` 持有回调：拖拽目标必须整个过程是同一个对象（换对象等于把拖拽状态丢了），而回调每帧都可能是新 lambda。
  拖动时页面顶上出一条提示（「松手就放进这个实例的 mods/」），不画半透明遮罩 —— 遮罩会盖住用户正在看的清单，而这里要说的话只有一行。
  三页的后续动作按各自的语义分开：模组页按 `.jar` 收，一次拖一批，其它后缀的当场说「另外 N 个不是 .jar，没动它们」，装完仍走原来的四条汇总；
  光影 / 资源包 / 数据包页按**当前页的类别**收 `.zip`，不按包内容猜（用户点的是光影页，按内容判成资源包等于偷偷改掉他的意思）；
  整合包页只做只读解析 —— 先把里面的模组、配置、游戏版本列出来，装不装由预览卡决定，所以那一页连目标目录都不用先填。
  一次拖多个整合包时只看第一个并说清其余的等装完再拖（一次只能装一个实例）。
  后缀比较不区分大小写，带点与不带点两种写法都收（`LocalKind.suffixes` 带点、`ModpackImporter.SUPPORTED_EXTENSIONS` 不带点）。
  `ui/src/jvmTest/kotlin/io/github/huang404yan/platypus/ui/DndTest.kt` 补五例：两种后缀写法都认、大小写不分、按原顺序只留命中的、
  `noext` / `.jar` / `a.` 三个都不算命中、后缀表为空时不退化成「什么都收」。
- **整合包能直接从 FTB 与 Technic 平台装，不再只认 Modrinth**（新增 `core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/modpack/FtbModpacks.kt`、`TechnicModpacks.kt`，
  两者共用 `ModpackRemote.kt` 的 `ModpackRemoteVersion` 与 `ModpackFetch.text`；界面在 `ui/ModpackSection.kt` 的来源下拉里多两项）。
  在此之前只认 Modrinth：从 FTB 或 Technic 上看到的包，用户只能自己去网站下 zip 再从「本地文件安装」绕进来。
  两个平台都**没有服务端搜索**，这一点决定了做法：FTB 的 `/public/modpack/all` 只给 95 个 id，`?q` / `?limit` 全被忽略，
  只能按 id 逐个拉详情（每个十几到几十 KB）在本地按名字、简介、标签、作者匹配，于是并发 6 路并把结果留在进程内，第二次搜同一个词不再打网络；
  Technic 固定只有 9 个包，一次全拉下来即可。
  版本清单由平台下发，**不再下整包**：选中版本后只取清单，按清单逐条下 —— FTB 的 `path` 是目录、`name` 才是文件名，拼出来还要过一遍 `ModpackMeta.safeRelativePath`；
  Technic 的清单只有 MD5 没有 sha1，`DownloadItem.sha1` 传空、界面明写「这个来源不逐个核校验」，不为一个来源改下载项的形状。
  几处平台侧的不一致各自在读取处兜住：FTB 的 `clientonly` 语义与直觉相反（`true` 表示「仅客户端」，不是「客户端不需要」），只有 `serveronly == true` 才跳过；
  同一个包内加载器会换（早期是 NeoForge、最新章节改回 Forge），所以按 `types == modloader` 那一条读，不认死名字；
  Technic 的 `builds` 顺序不可靠、`latest` 可能不在列表里，所以取 `recommended` 优先并校验它确实在列表里，不在才退回最后一个。
  六台新主机同时登记进 `Endpoints.REWRITE_HOSTS` 并加取值器 —— 漏登记的后果是空壳发布包里拿不到地址，只有真跑才会炸。
  顺带写清一件事：**CurseForge 的整合包浏览不做**。官方 API 的浏览与搜索面要另外授权，本项目对它只保留「按 jar 指纹反查是哪个项目的哪个文件」这条路；
  功能表里那一格写的 CurseForge 指的就是这个。
  `core/src/test/kotlin/io/github/huang404yan/platypus/core/engine/modpack/RemoteModpackSourceTest.kt` 补例，`EndpointsTest` 补新主机。
- **新建实例先挑版本，不用手敲版本号**（`ui/InstancePage.kt` 新增 `VersionPicker`，用户走查原话「版本管理里面新建实例应是直接下载当前是填版本名还有版本号不是很好用」）。
  原来那张卡只有两个输入框：版本号、实例名。想装「最新正式版」得自己记住 `1.21.4` 这种号再敲进去。现在打开卡片时拉一次官方版本清单（拉不到会自动退镜像），
  把正式版铺成一排可点的 `FilterChip`（新的在前、最多 24 个、横着划），点一下就填进版本号那一格。手填那一格留着 —— 加载器版本、快照、更老的版本清单里不一定有。
  挑了一个清单里没有的号时会明说「「X」不在正式版清单里：会照着这个号去装，号写错了要到下载那一边才会报错」，不至于让人以为填进去就一定装得上。清单没读下来时也只是提示一句，手填照用。
- **扫出一整份 `.minecraft` 之后可以一次全部登记**（`ui/InstancePage.kt` 新增 `registerAll`）。之前每条卡片上挂一个「登记成实例」，装了几十个版本就得点几十次。
  现在列表上方多一个「全部登记（N 个）」按钮，只收眼前这批（搜索词生效时按钮文案变成「把搜到的全登记」）、已经登记过的不动、正在被筛掉的也不动。
  挑 Java 只探测一次再按主版本匹配，不是每条都跑一遍 `detect()` —— 那个要读盘列目录，几十条叠起来会让点一下卡好几秒。
- **顶栏胶囊点开能看见是哪几个在跑，主页的「结束游戏」也显眼了**（`ui/App.kt`、`ui/LaunchPage.kt`，走查 g2 原话「胶囊只能看见有几个在运行具体不行」「主页运行卡片的结束按钮有些不显眼」）。
  胶囊原先只印一个数字，点一下直接跳到启动页 —— 可启动页只列游戏，正在装模组、导整合包、装服务端那几件事根本不在那一页，跳过去反而找不到。
  现在点开是一张清单：先是游戏（名字 + 目录），再单独一段「后台任务」（标题 + 百分比），末行写明「取消要去对应的页面」，想去结束游戏再点「去启动页」。
  数字的算法也分开了：胶囊上印的仍是「几个游戏在跑」，只有游戏一个都没开、后面还挂着长任务时，才改印任务数 —— 两类混成一个数会让人分不清那个「1」是游戏还是装模组。
  主页运行中的卡片给了三件事：一行提示「点「结束游戏」会让它正常退出并存盘」、把原来那颗灰描边按钮换成实心红底、文字从「结束」写成「结束游戏」。
  一颗灰描边按钮和旁边的「版本设置」长得一模一样，用户在图上看见「运行中」之后找不到出口，这就是它不显眼的原因。
- **顶栏和侧栏多一粒「现在用谁」，点一下就到切换处**（core 新增 `core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/auth/IdentityLabel.kt`，
  桌面 `ui/App.kt` 新增 `IdentityPill`，安卓 `MainActivity.kt` 新增 `SideIdentityPill`，走查 a4 原话「切换入口不显眼」）。
  账号列表早就存着（`AccountStore` + `AccountBootstrap`），可切换只在启动页那三格里 —— 一进别的页面，现在用的是谁就看不见了，想换还得先想起来回启动页。
  这里没有再造一个选择器：切换本身已经是一次点击，缺的是「随时看得见」和「看见就能过去」。所以加的是一个只读的标签，
  点它跳到账号页（桌面切到设置的账号分页、安卓切到设置的账号那栏），真正换身份仍然只有启动页与账号页那两处。
  文案判断收进 core 的 `IdentityLabel`，因为同一句话要在四个地方显示（桌面顶栏、桌面账号页、安卓侧栏、安卓账号页），各写一遍必有一处写歪 ——
  桌面账号页原先把外置登录也印成「正版账号」，还不带名字。现在 `short()` 给标签用（「正版 · Steve」那种三段式，类型永远写出来，正版和外置不混成一句），
  `current()` 给账号页那一整句用（外置会带上认证服务器的主机名），`detail()` 补悬停那行（离线讲这名字是从设置里读的还是兜底出来的、外置没填地址时直接说「认证服务器地址缺失」而不是留一段空白）。
  离线名的兜底与启动游戏用的是同一套（空名落 `Dev`），不这么办会出现「顶栏说离线、进游戏叫 Dev」。
  安卓那颗摆在侧栏底部而不是菜单上方：菜单要滚，身份得一直看得见。安卓还要跨页刷新 —— 桌面一个 `App` 持全局状态，安卓是各页各读盘，
  所以换完身份喊一声已有的 `AccountRevision.bump()`，喊在写盘之后（先喊会读回旧值，界面闪一下再变回来）。
  core 补 `IdentityLabelTest` 八例：离线用设置里的名字而不是写死的词、空名与启动兜底一致、类型一定写在标签里、正版与外置不都叫正版、
  外置保留主机名、缺地址时明说、名字为空不产生空标签、离线悬停解释名字来源。

- **「从别的启动器导入」：换过启动器的人不用自己去翻老目录在哪**（core 新增 `core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/instance/ForeignGameRoots.kt`，
  桌面 `ui/ImportFromDialog.kt`、`ui/InstancePage.kt`，安卓 `launcher/preview/ImportFromDialog.kt`、`MainActivity.kt`）。
  以前要让鸭嘴兽接管老游戏目录，只能在「游戏目录」输入框里手敲路径 —— 而 `.minecraft` 这种以点开头的目录在文件管理器里默认不显示，Prism 的实例藏在
  `PrismLauncher/instances/<名字>/minecraft` 这种两三层里，多数人根本说不出自己那份在哪。现在目录行旁边多一个「从别的启动器导入…」，点开列出本机常见位置上真能找到的游戏目录：
  官方的 `.minecraft`、Prism Launcher 与 MultiMC 的实例目录；安卓那边换成 `.minecraft`、`minecraft`、PojavLauncher 的两个位置，并标出每处是哪种来源。
  **只切目录，不复制文件。** 一个版本目录动辄一两个 G，复制没有进度条就是卡死，中途断电还会留下半个目录；而原来的位置本来就能继续玩，存档、模组留在原处才是对的。
  切换之后仍然走原来那条路：扫描 → 「全部登记」。判「这是不是一个游戏目录」用 `versions/` 或 `libraries/` 认，不解析任何启动器的私有配置 —— 那些文件它们改版一次我们就跟着坏一次。
  候选根之外一层不展开（扫描本身不做递归），Prism 那种「实例目录里再套一层 `minecraft/`」的情况在探测时就摊平了，给出的永远是真正的游戏目录。
  桌面这层探测的注入点照 `PortableMode.isEnabled` 的样子做（`env` / `home` / `onWindows` / `onMac` 都是默认参数），单测里不必改机器环境；`ForeignGameRootsTest` 补八例：
  Windows 只认 APPDATA、没有 APPDATA 就返回空、Linux 认 home 与 Flatpak 位置、mac 认 Application Support、Prism 的根标成「装着实例的根」而不是游戏目录本身、
  只列真的游戏目录、同一路径出现两次只算一次、一个都没装是空列表而不是错误。
  过程中踩到一个坑记一笔：第一版用 `LocalFiles.parsePath` 拼这些路径，在 Linux 上跑测试时给 `/Users/me/...` 补上了本机的盘符（`D:/Users/me/...`）。
  探测「别的平台」的路径不能借本机 `parsePath` 的默认平台判断，现在两个分支各自显式钉死 `onWindows = true/false`。
- **分组能批量归、能整组改名或解散**（core `InstanceGroups.kt` 新增 `assignGroup` / `renameGroup`，桌面新增 `ui/BatchGroupDialog.kt`，
  安卓新增 `launcher/preview/BatchGroupDialog.kt`，两端实例页接入）。
  分组本身早就有了（卡片上的「分组」、按组摆、段头），但一次只能改一条：十来个「1.20 联机」的实例要归到一起，得开十次对话框、在同一个组名里打十遍字；
  组名起错了想改，只能把每条重新点一遍，改名这件事在界面上根本不存在。现在补上两处：
  列表上方多一个「批量分组…」，勾选若干条、填一个组名，一次写完；组名留空就是把这些移出分组 —— 加与减走同一个对话框，否则用户每回都得先判断「我现在是加还是减」。
  分段摆着的时候，每个具名段的段头上多一个「改名…」，改完这一组一起换名字，留空就是解散（实例本身不动，回到未分组），填一个已有的组名就是合并。
  落盘仍然只写 `instances.json`，不动版本目录里的任何文件。写盘失败不全盘放弃：逐条存、数出失败几条、把第一个报错原文带回去，剩下的照存 ——
  写十条只是第二条撞上文件锁，把前一条也回滚掉只会让用户重勾一遍。
  顺手把「已经在目标组里的那几条」从待写列表里摘掉（`assignGroup` 只返回真变了的），不然重复点一次会把整批的修改时间全刷一遍。
  批量分组要顺手登记：只扫描到的外部实例不在 `instances.json` 里，不登记下次扫描分组就没了。
  `InstanceGroupsTest` 补七例：整组改名只动该组的那几条、新旧名字一样就什么都不动、改名叫空串就是解散、给不存在的组改名返回空、
  批量归组不重复动已经在组里的、批量归组顺手把没登记的收进来、组名也走归一化（全角空格要被收成一个半角）。
- **界面能切中英两种语言了**（`core/engine/i18n/`、`ui/Language.kt`、`ui/SettingsPage.kt`、`ui/App.kt` 与导航那一串）。
  以前六千多条中文字面量直接写在 Compose 调用里，加一种语言等于把每个文件重抄一遍，翻漏了要跑到那一页才知道。
  现在文案有键：`UiText` 是键表、`UiStrings` 是接口、简体中文与英文各一份实现，`when` 穷尽让「漏翻」变成编译期错误而不是运行时一片空白。
  当前语言由界面层的 `LocalUiStrings` 下发（照 `LocalReduceMotion` 的形态，不加进程级全局量，`checkGlobalState` 的登记表不用动）；
  设置 → 界面里多一张「语言」卡：跟随系统 / 简体中文 / English，选完立刻生效、不用重启、也不用点保存。
  空串就是跟随系统，认不出的值也退跟随系统（不弹窗）；系统语言的映射只管两条：`zh` 开头的一律认成简体中文（`zh`、`zh-CN`、`zh-TW`、`zh-HK` 都算 ——
  繁体与简体同属中文使用者，先按简体给总比给英文有用），其余一律英文 —— 认不出的多半是非中文机器，给它英文至少看得懂。
  语言存在 `LauncherSettings.launcherLanguage`，与 `uiMode`、`theme` 一样不进 `normalize` 的白名单、认不出让读取方退默认。
  **这一批只把导航层改完**：一级五项、二级十七项、简洁模式的组标题、两档模式名、快捷键表、帮助页的「去这里」、语言卡本身；
  其余页面正文仍是中文，按页往后搬，英文模式下现在是中英混排 —— 刻意的，一轮把六千条翻完既验不了也没意义。
  与「游戏语言」是两件事：后者写进实例的 `options.txt` 给游戏用（`core/engine/launch/GameLanguage.kt`），前者只改启动器自己的字，两套值域分开、互不复用。
  顺带把 `ui/Shortcuts.kt` 的 `SHORTCUT_HINTS` 从进程级常量改成 `shortcutHints(strings)` —— 「去「启动」」这句话要按当前语言查表，语言是渲染时才知道的，常量摆不住。
  安卓端这一批没接：它自己有独立的一份 `Tab` 枚举与 33 页，字段共享，等桌面这边的键表稳定了再搬。
  `LauncherLanguageTest` 九例（空串跟随系统、认不出也跟随系统、认得的值不看机器语言、大小写与空白归一、每个 id 读回自己、
  中文系统认成简体、非中文系统退英文、id 唯一且每项都有名字、与游戏语言是两个值域），`UiStringsTest` 四例（每种语言拿到自己那份、
  每个键在每种语言下都说得出话且不留首尾空白、两种语言确实不一样、带参数那句两边都带得进页面名）；
  `NavigationTest` 补「两套语言下每一项都说得出话」与「英文下确实换了话」，`ShortcutsTest` 补「换语言后那张表跟着换」。

- **启动参数分成 JVM 与游戏两栏了**（`core/engine/instance/Instance.kt`、`InstanceEdits.kt`、`launch/LaunchPlanner.kt`、`install/ModpackImporter.kt`，
  桌面 `ui/InstanceDetailPanel.kt` 与安卓 `preview/InstanceDetailScreen.kt`）。
  以前实例只有一个「额外 JVM 参数」框，可真正的参数有两类：`-Xmx4G`、`-XX:+UseG1GC` 这类交给 java 自己解析，`--width 1280`、`--server` 这类交给游戏本体。
  两类塞进同一栏的结果不是「没生效」而是「起不来」——`-Xmx` 跑进游戏参数位，java 根本收不到，游戏那边又把它当非法参数；反过来 `--width` 塞进 JVM 栏，java 启动器直接不认。
  下游其实早就分开了（`LaunchArguments` 里 `extraJvmArgs` 拼在 `-cp` 之前、`extraGameArgs` 拼在版本参数之后），缺的只是实例模型上没有第二个字段，
  于是整合包清单里的 `extraGameArgs` 只能记一句「当前实例模型还不保存游戏参数」的告警 —— 用户装了包，作者写好的窗口尺寸与调试参数默默丢了。
  现在 `Instance` 多一个 `extraGameArgs`（与 `extraJvmArgs` 并列，老 json 缺这个字段照读），两栏共用同一套规整规矩（`InstanceEdits.argsOf`：一行一个、去首尾空白、丢空行），
  界面在「内存与启动参数」卡里摆两个框，各自的说明写清「交给谁」与「放错会怎样」；整合包的 `extraGameArgs` 也跟 JVM 参数一样真写进实例。
  `fromInput` 的新参数 `gameArgsText` 默认 null 表示「这次不改它」——老调用点不传就保持原值，不会顺手把用户存好的游戏参数清空。
  拼装顺序上实例里的排在本次临时带的之前、都排在用户手填之后（手填的仍然最优先）。
  `InstanceEditsTest` 补「游戏参数与 JVM 参数用同一套规矩」「游戏参数单独存、不会串到 JVM 那一栏」「不传游戏参数时不改它」，`LaunchPlannerTest` 补两例钉住两栏各就各位。
- **自己开的服务端能看见谁在线、能把人踢下线**（新增 `core/engine/server/ServerOnline.kt`，`ui/LinkPage.kt` 多一张「在线玩家」卡）。
  联机这块一直只有「开/关」和一行原始日志，服务端开起来之后谁在里面、满没满、要把人清出去，都得自己开控制台敲命令再读回执。
  现在服务器那栏多一张卡：发一次 `list`，把回执解析成名单与上限（认 1.13 起的 `There are 2 of a max of 20 players online` 与老版 `2/20` 两种写法、
  带颜色的回执先剥色码、前面被插件加了前缀也认得出），每人一颗「踢下线」，踢完立刻重新问一次来复核。
  坑主要在两个地方。**回执不是都有回执**：服务端只挂标准输入时命令发得出去但没有任何返回，所以「服务端没给回执」与「回执看不懂」分成两种结果分开说 ——
  前者该再点一次或去控制台看，后者该把原话原样贴给用户。**名字要先校验**：RCON 不区分参数与下一条命令，把随手拼进来的名字传进去，里面混一个换行就是命令注入，
  所以 `kickCommand` 只放行 `[A-Za-z0-9_]{1,16}`（Minecraft 用户名本身的值域），不合法返回 null 由界面挡下。
  四类发送结果四套说法，只有 RCON 真有回执才敢说「已踢掉」；走标准输入那一路明说「服务端不回执，踢没踢掉去控制台看」。
  **房间侧踢人明确不做**：陶瓦联机的协议只有 `/state` 那一串状态端点与 `room/url/difficulty` 几个字段，`TerracottaState` 里根本没有成员表，
  局域网发现听的组播公告也只有 MOTD 与地址端口 —— 没有数据就没有功能，不去猜协议。卡片底下那句写清了「只能踢自己开的服务端」。
  `ServerOnlineTest` 九例（新版与老版回执、0 人是空名单而不是解析失败、单人 player 单数、插件前缀、色码、空回执与认不出的区别、踢人命令合法、换行与中文与超长被拒），
  `ServerKickNoticeTest` 五例钉住四种结果的四种说法互不撞、且只有 RCON 那一路敢说「已踢掉」。

### 内部重构

- **`File` 从 core 的业务代码里退干净了**：`core/src/main` 的 `import java.io.File` 从 88 行 / 56 个文件降到 **5 行 / 5 个文件**，全在 `platform/`，其余目录里再自己 new 一个 `File` 会让 `checkEngineBoundaries` 直接红。
  起因不是「代码难看」：12 处原子写各写各的，有两处是「删成功而改名失败，原文件跟着没了」；7 份「这个路径在不在那个目录里」语义各异，同一件事在 zip 解压里被拦下、在删目录那里放过去。现在路径是 `contract/fs/FsPath`（纯值，不碰盘），读写是 `platform/fs/LocalFiles`，「在不在里面」只有 `PathCompare` 一份。
- **设置写盘改成一个 `edit {}`，不再在界面里手抄 26 个字段**（新架构第一步，规划在 `docs/65-xin-jiegou-guihua.md`）。
  起因是这条链太脆：`ui/SettingsPage.kt` 里有 10 处 `repository.save(base.copy(...))`，而 `LauncherSettings` 有 26 个字段 ——
  每加一格设置就要在 10 个地方补一行，漏一处就把那一格悄悄冲回默认（托盘开关那批就是这么发现的：
  点「配色」会把「收进通知区」的勾抹掉）。这类知识不该存在调用点里。
  现在 `SettingsRepository` 多一个默认方法 `suspend fun edit(keepUserFilled: Boolean = true, block: (LauncherSettings) -> LauncherSettings)`，
  调用方只说「我要改哪一格」：`repository.edit { it.copy(theme = picked.id) }`。`JsonSettingsRepository` 覆写它，
  把「读盘 → 改 → 归一化 → 护住用户手填的三格 → 留 .bak → 落盘」全放进同一把 `Mutex` 里 ——
  默认实现是 load 加 save 两次加锁，中间能被另一处写盘插队，所以有真仓库在时走覆写那条。
  桌面端 10 处、安卓 3 处 `base.copy(` 全部清零（`SettingsPage.kt` 里 `base.copy(` 与 `repository.save(` 现在都是 0 处），
  另外 `AccountBootstrap.markActive/saveClientId`、`LaunchPage.pickIdentity`、`UiModeChooser`、`FirstRunDialog`、安卓 `SavesScreen` 也一并改走它。
  补了三例单测：只改点名的那一格时其余字段原样留着、改完重开仓库读得到、20 个并发 `edit` 交替改两格谁都不吞谁。
- **动效助手补齐，裸调动画清零**（新架构第二步）。`Motion.kt` 原本已有五个助手，还剩三处直接调 Compose 动画：
  `DownloadsPage` 的 `animateContentSize`、那条无限循环的 `rememberInfiniteTransition`、`PacksPage` 的 `Modifier.animateItem()`。
  它们各自都写了 `if (LocalReduceMotion.current)` 分支，看着是接了开关，实际是「每处都要记得接一次」。
  现在补三个助手 `MotionResize()` / `motionIndeterminate(label)` / `LazyItemScope.MotionItem()`，判断只在 `Motion.kt` 里写一次，
  调用点不再出现 `LocalReduceMotion`。三个时长与五个旧助手一个没动 —— 这一步只搬判断，不改造动效本身。
- **托盘冒烟里那条按 Esc 的断言改成确定性派发**（`app-desktop/src/test/.../TraySmoke.kt`）。
  它原来用 `Robot` 真按键，而 `Robot` 把键发给**前台**窗口：锚点 dialog 刚 `setVisible` 时前台还没跟过来，
  探针里量到 `focused=true` 但 `escHits=0`，也就是键根本没进来 —— 连跑三次挂两次，只能靠重试遮住。
  改成 `KeyboardFocusManager.dispatchEvent` 直接投给焦点窗口，走的仍是 AWT 真实的按键分发链（只跳过「系统把键送到哪个窗口」这一步）；
  焦点窗口拿不到时才退回 `Robot`。改完连跑三次全绿，断言本身的覆盖面没变。
- **三个长任务开始共用一个「槽位中心」**（新架构第三步 3a，规划在 `docs/65` 第二节 2.2）。
  一键安装、整合包导入、服务端安装这三处原来是三个同形的单例，各自写了「一个 SupervisorJob 的 CoroutineScope 加一个 job 字段」，
  于是「同时只跑一个」这条规矩也被抄了三遍，想放开并发就得改三处 —— 漏一处就成了「下载能并发、导入不能」，用户看到的是「有时候行有时候不行」。
  新增 `ui/.../TaskCenter.kt`：三个槽位 id（`ONE_CLICK` / `MODPACK` / `SERVER`）、一个 `parallelLimit`（**这一版固定 1**）、一份 `running` 列表。
  `OneClickRunner` 先搬进来：删掉自己的 `scope` 与 `job`，`start` 改成先 `TaskCenter.open(ONE_CLICK) { … }` 再在里面置状态，
  `cancel` 改成 `TaskCenter.cancel(ONE_CLICK)`。**行为逐条不变**：槽位满时 `open` 返回 false，外面那层「上一次安装还在跑，先等它结束」的提示照旧。
  协程用 `CoroutineStart.LAZY` 建、登记完再 `start()`，否则 `launch` 到登记之间有个极窄窗口：已经在跑但表里没有，那时点「取消」找不着它。
  补 `TaskCenterTest` 五例：上限 1 时第二件被拒、同一 id 不许叠、上限调到 3 就能跑三件、取消后槽位立刻还回来、任务自己抛异常也不泄漏槽位。
  判据 `ui/src/jvmMain` 里 `CoroutineScope(SupervisorJob` 从 5 处收到 1 处；剩下 3 处是 `ModpackRunner` 与 `ServerRunner`（3b 再搬）
  以及 `ServerRuntime`（它只转发服务端输出、不管任务生命周期，不该进任务中心）。
- **三个长任务真的能同时跑了，并发上限进了设置**（新架构第三步 3b，规划在 `docs/65` 第二节 2.2）。
  3a 把三个同形单例收进了 `TaskCenter`，但 `parallelLimit` 还写死 1 —— 那一版刻意只搬家不改行为。这一步做两件事：
  把 `ModpackRunner` 与 `ServerRunner` 也搬进 `TaskCenter`（各自删掉自己的后台作用域与 `job` 字段），
  再把上限从写死改成设置里的一格 `LauncherSettings.parallelTasks`（默认 **3**，可选 1–4，`normalizeParallelTasks` 把 0 与负数回落到默认值 ——
  老设置文件里没有这一格，反序列化出来就是 0，不回落的话「没设过」会变成「一个都不许跑」）。
  `App.kt` 的 `LaunchedEffect(backend)` 里灌一次、设置页改完就地覆写，和下载源、隔离默认值那几个进程级全局量同一个套路。
  设置页「下载」那一栏新增「同时进行几个长任务」一张卡（1/2/3/4 四个按钮，当前值置灰），点完立刻写盘、立刻生效 ——
  与「同时下几个文件」同一套：用户调大这个数就是想马上再开一个，非要他再按一次「保存」会以为这一格没用。
  这一格的写盘走 `repository.edit { it.copy(parallelTasks = …) }`，**只改这一格**，没有沿用同文件里那几个函数「把 26 格手抄一遍」的写法。
  拿不到槽位时的表现也改了：老代码在三个 Runner 里都是静默 `return`，用户点了按钮只看到界面不动；
  现在 `open` 返回 false 之后调用方要说一句人话（整合包那边还会点名「现在在跑：xxx」），
  并且要把已经摆出去的 `Running` 撤回，否则进度条会一直转、取消按钮也停不下来。
- **契约层立起来，先只加文件不动现有代码**（新架构阶段 1 第一步，规划在 `docs/67-xin-jiegou-zonggang.md` §一）。
  这一步不接任何调用点，判据是「新东西能编译、老东西一行没改」。
  新增 `core/.../contract/` 六个文件：`Outcome.kt`（`Ok` / `Failed` / `Cancelled` 三态加 `FailureReason`）、
  `LoaderKind.kt`、`GameDir.kt`（`value class` 只装绝对路径字符串，因为契约层不许出现 `java.*`）、
  `mod/ModCatalog.kt`（`ModProject` / `ModVersionFile` 原样搬来）、`mod/ModSource.kt`、`mod/ModInstaller.kt`。
  `Cancelled` 单独立一态是这一步最要紧的一条：此前点取消没反应，根因是 `CancellationException` 被 `catch (e: Exception)` 当失败吞掉，
  界面画红叉而不是回到空闲。现在这条语义写进类型，`onFailed` 明写「取消不触发」。
  `LoaderKind`、`ModProject`、`ModVersionFile` 三处是**搬家不搬引用**：原位置留一行 `typealias`，
  54 个引用 `LoaderKind` 的文件、17 个引用 `ModProject` 的、10 个引用 `ModVersionFile` 的一行未改 —— 这一步不该顺带改 81 个文件。
  `core/build.gradle.kts` 末尾加 `checkContractBoundaries` 并挂到 `check`：扫 `contract/` 下所有 `.kt`，
  命中 `import java.|javax.|android.`、`object`、顶层 `var` 任一条就红，目录还不存在时放行（只管「建了以后不许破」）。
  没有为这几条引 detekt / ktlint：全仓本来没有静态检查工具链，为一条规则引一套框架，升级 Kotlin 时要跟着升、报错还是它自己的方言。
- **模组搜索接上契约层，搜不到时给一句能读的原因**（阶段 1 第二步）。
  新增 `ModrinthSource : ModSource`，把 Modrinth 的读路径（搜索 / 查版本 / 批量查项目）从抛 `IOException` 改成返 `Outcome`。
  三步失败各有各的说法：没填服务地址给 `SHELL_HINT`、网络异常提示查网络与下载源、响应解析不了说「解析失败」并带上原文。
  最要紧的一条是**取消必须原样抛**：`catch (e: CancellationException) { throw e }` 排在所有 `catch` 之前。
  此前点取消没反应，根因就是 `CancellationException` 被当成失败吞掉；包成 `Outcome.Cancelled` 同样不行 —— 那等于替上层宣布「这件事结束了」。
  请求函数做成构造参数（默认值即真发请求），单测注入假的就能不联网验证失败路径；新增 10 例单测覆盖成功、空关键词、网络异常、坏 JSON、意外异常、取消原样抛、查不到的项不算失败、空参数不发请求。
  这一步**没删**旧的 `ModInstallStep` / `ModInstallProgress` / `ModInstallResult`：它们是写路径的类型，和读路径不是一件事，删了要连带动 6 个文件改字段名。
- **模组安装接上契约层，一个失败不再牵连整批**（阶段 1 第三步）。
  新增 `ModInstallEngine : ModInstaller`。与老的 `ModInstaller.installFile` 有两处不同，都是为了让这段逻辑可测：
  下载器与哈希函数从构造参数进来（默认就是真的 `HttpDownloader` 与 `ModUpdateChecker.sha1Of`），单测塞个把字节写进目标路径的假下载器，
  一次网络都不发就能验证「已存在且 sha1 对得上就跳过」「对不上就重下」「overwrite 强制重下」「不是 jar 就拒」「文件名带目录只取最后一段」「一个失败不影响同批其它」「下载器谎报成功但文件不在」「取消必须原样抛」。
  失败不抛而是收进结果：装一棵依赖树时一个前置被作者撤了，不该让其余九个白装；只有「连 `mods/` 都建不出来」才返 `Outcome.Failed`。
  新旧两套暂时并存 —— 界面还在用老的 `ModInstaller` 对象，换过去是下一步的事（那步要连带动 6 个文件改字段名）。
- **界面改走新的安装入口，旧的 `ModInstaller` 删掉了**（阶段 1 第四步）。
  第三步只做到「新实现存在」，界面还在调老的 `object ModInstaller` —— 两套并存的时候改一处要看两份代码，
  这正是这轮重构要消灭的东西，所以这一步把调用点全换过去、把老对象连同三个旧类型一起删了。
  新增 `ModInstallFlow`：把「查版本 → 挑一个 → 交给安装器」串起来，界面只说「装这个 slug」。
  它带出 `ModInstallOutcome(chosen, result)`，因为装完界面要立刻展开前置树，而依赖表在 `ModVersionFile` 上、
  不在 `ModInstallResult` 上；不带出来界面就得自己再查一遍版本，等于把挑选规则复制进界面。
  另分出一个 `installFile` 走「只装不查」：更新这条路上版本在检查更新时就定了，查了反而会和刚看到的版本不一致。
  搜索改成直接 `ModrinthSource().search(ModQuery(...))`，失败从 `FailureReason.message` 取那一句人话。
  网络那一段另抽成 `internal object ModrinthHttp`（`fetchText` / `postJson`）：它原先是老 `ModInstaller` 的内部函数，
  却被 6 个文件当「HTTP 工具」借着用，于是「想查一次 Modrinth」就得先认一个安装器。
  搬出来之后删安装器不牵连它们，行为逐字不变（超时、UA、非 2xx 的报错文案都一样）。
  三个 e2e 冒烟（`ModsE2e` / `ModUpdateE2e` / `FabricE2e`）与新入口对齐，失败分支改成先判 `Outcome` 再取结果。
- **长任务的槽位规则搬进 core，界面侧只剩一层薄壳**（阶段 2 第一二步）。
  长任务此前只收在 `ui/TaskCenter.kt` 里：一个 `LinkedHashMap` 管槽位、一个 `@Volatile` 管上限、一个 `StateFlow<List<String>>` 管「谁在跑」—— 而列表里只有槽位 id（`one-click` / `modpack` / `server`），没有标题，所以顶栏胶囊只能印数字、印不出是哪几个。
  这套规则搬到 core 的 `contract/task/TaskRunner.kt`（纯契约：`TaskSpec` / `TaskSnapshot` / `TaskPhase` / `TaskKind` / `TaskProgress` / `TaskId` / `TaskJob`）与 `task/DefaultTaskRunner.kt`（实现）。三件事跟着定了下来：
  ① **先登记再开跑**。协程用 `CoroutineStart.LAZY` 建好、登记进表、挂上完成回调，最后才 `start()`。直接 launch 会有一个极窄的窗口「已经在跑但表里查不到」，那一瞬间点取消找不到它。
  ② **到上限就拒，不排队**。排队会让用户点完按钮看不到任何反应 —— 而「槽位满」这句提示是老版本就有的、用户已经熟悉的东西，改排队等于把可预期的拒绝换成一段沉默。真要排队，改 `DefaultTaskRunner.start` 里那一处判断就够。
  ③ **取消不摘登记，摘的是完成回调**。协程真正收尾时才 `forget`，且先比一次 `handlers[id] !== job` —— 否则「取消 → 立刻重开同一个槽位」时，旧任务迟到的回调会把新登记删掉。
  界面侧的 `TaskCenter` 保留成一个薄壳：把三个字符串 key 翻成 `TaskSpec`、记住 key 到 `TaskId` 的对照。留着它是因为一键安装、整合包导入、服务端安装三个调用方只认 `open(ONE_CLICK) { … }` 这种写法，而组装根 `LauncherBackend` 还没把 runner 带出来；等 runner 进了组装根，这一层可以整个删掉，调用点直接拿实例。
  同时给 `TaskSpec` 加 `title`：三个调用方各传一句人话（「安装 1.21.4」「导入 xxx.zip」「开 Fabric 服务端 1.21.4」），不传就退回种类名。这是胶囊能列出「哪几个在跑」的前提。
  新增 `DefaultTaskRunnerTest` 11 例，钉的是这套规则本身：上限为 1 时第二件被拒、同一个 key 不叠两回、上限调到 3 能同时跑三件、拿不到槽位时那段活一次都不跑、跑完记成 `Done` 并把进度清掉、取消后名额还回来且记录留成已取消、抛异常收成 `Failed` 且槽位不泄漏、返 `Failed` 与抛异常等价、终态可抹而在跑的不可抹、不占槽位的准备动作不算名额、取消后重开同一个槽位只留新的那一条。
- **安卓那边六份一样的长任务骨架也收成一处**。`JavaInstallRunner` / `GraphicsInstallRunner` / `ModInstallRunner` / `PackInstallRunner` / `ServerInstallRunner` / `DownloadJobRunner` 原先各写一份进程级作用域加一个可空 `Job`，六个文件六份，连注释都差不多。现在都收到新增的 `AndroidTasks` 里，它持一个 `DefaultTaskRunner`，各处只留一个 `job: TaskJob?`。
  走的是不占名额的那条路（`backstage`）：这六个任务各自维护 `busy` / `progress` / `message` / `failed` / `doneAt`，还有装好的 jre 路径、服务端目录、图形后端是哪一套这类具体结果 —— 比任务快照表达的多，页面也都在读各自那份状态。收作用域这一步的收益是「不再各起一个进程级作用域」与「取消统一成 `TaskJob.cancel()`」，把状态机也并进快照是另一件事。
- **存档的备份、还原、删除改走新的失败约定**（阶段 3 第一条链路）。
  `Saves` 这四个动作原先用三种方式说同一件事：`scan` / `backups` 静默返回、`backup` / `delete` 抛 `IOException`、
  `restore` / `importZip` 返一个带 `ok` 字段的 `RestoreResult`。同一个「存档目录里已经有这个名字了」，
  在界面层要被当成异常、在别处又要先判 `ok` 再取 `target` —— 忘了判就拿一个 null 去用。
  现在四个都返 `Outcome`，`RestoreResult` 换成 `RestoredWorld(dir, name, files)`：成功时它有值，失败时理由是 `FailureReason`。
  **「目标已存在」不收成异常**：它是可预期的情况，不是出错，所以走 `Outcome.Failed` 并把话写在 `reason.message` 里，
  界面照旧弹给用户，只是不再需要先判 `ok`。`stage` 用三个常量（`备份存档` / `还原存档` / `删除存档`），与界面上那三个按钮同词。
  `scan` 与 `backups` 保持静默不退成 `Outcome`：它们的失败语义就是「这一层读不出来」，等价于空表，
  改成三态只会让每个调用方多一层 `when`。`delete` 内部先 `backup`，那条失败现在透传而不是被包成一个新异常。
  调用点两处各加一个四行的 `valueOrThrow()`（桌面 `SavesPanel` 与安卓 `SavesScreen`）：
  两个页面的动作外壳都是「置忙 → 跑 → 说话 → 刷新」，把三态翻回异常正合适，外壳一行没改；
  `SavesAutoBackup.run` 的 `try/catch` 改成 `when`，三个分支各自记进 `failed[世界名]`。
  `SavesTest` 那 16 例的断言改成两态（成功取 `value`、失败取 `reason.message`），用例数没变。
- **清理游戏垃圾改走新的失败约定**（阶段 3 第二条链路）。
  `JunkCleaner.clean` 原先返 `JunkCleanOutcome`，里面一个 `ok: Boolean get() = failedFiles == 0` 把三件事压成一个布尔：
  全删成、删了一部分、一个都没删成。界面只能反着从数字猜 —— `describeClean` 里就有个 `deletedFiles == 0 && failedFiles > 0` 的分支专门兜这个。
  现在 `clean` 返 `Outcome<JunkCleanOutcome>`：一个都没删成（全被占着）是 `Outcome.Failed`，话写在 `reason.message` 与 `reason.hint` 里；
  本来就没垃圾、或删掉了一部分是 `Outcome.Ok`，后者靠 `JunkCleanOutcome.failedFiles` 说还剩几个没删成。`ok` 这个字段删掉了。
  `stage` 用常量 `JunkCleaner.STAGE_CLEAN = "清理垃圾"`，与按钮同词。
  `scan` 保持原样不退成 `Outcome`：读不出来的目录跳过、结果就是「这些没有」，等价于空清单，多一层 `when` 没收益。
  两个 `describeClean`（桌面与安卓各一份，文案逐字相同）从四分支收成三分支，「一个都没删成」那条删了 —— 它现在走不到这里。
  两个页面的 `doClean` 从 `runCatching{}.getOrNull()` 改成 `when(done)` 三分支，取消单独说一句「清理被取消了，一个文件都没动。」
  新增第 9 例 `一个都没删成算失败，不是做成了零个`：把日志设成只读模拟「游戏还开着占着文件」，
  在任何平台上要么走 `Ok`（删得掉）、要么走 `Failed` 且文件还在，两边都不红。
- **两条线的边界不再靠人记，跑构建就会红**（阶段 3 之后的一件「不换链路、先立规矩」）。
  `docs/67` 的 §八列了五条铁律，此前只有契约层的三条写成了 Gradle 任务，剩下两条一直是「改动时自己记得跑一下 grep」：
  一条是「桌面线与移动线不许互相 import」，另一条是「长任务的 `CoroutineScope` 只许一处」。
  这两条恰恰是长期项目最容易悄悄破的 —— 一次「先把那个函数拿来用」就能让两条线粘在一起，
  而粘上以后「先做桌面、移动暂停」这个约定就名存实亡：改动一端，另一端跟着要改。
  现在根 `build.gradle.kts` 多了 `checkLayerBoundaries`，三条方向规矩加一条作用域规矩：
  桌面（`ui` / `app-desktop`）不许 import 移动线的包与 `android.*`；移动（`androidApp`）不许 import `...platypus.ui` 与 `...platypus.desktop`；
  `core` 不许反过来 import 任何界面层。作用域那条扫 `ui/src/jvmMain`，豁免名单只有 `ServerConsole.kt`（`ServerRuntime` 是常驻的服务端控制台，不是长任务）。
  **双向验过**：塞一个 `import android.os.Bundle` 加 `import ...launcher.preview.MainActivity` 的探针，任务 exit 1 并两处都点名；
  塞一个 `CoroutineScope(SupervisorJob() + Dispatchers.IO)` 的探针，exit 1 并报 `[长任务作用域多了一处]`；删掉探针后恢复 `[layer] 检查通过`。
  挂载用 `subprojects { tasks.matching { it.name == "check" }.configureEach { dependsOn(...) } }`：
  `configureEach` 是惰性的，对之后才注册的任务也生效 —— 安卓的 `check` 由 AGP 延迟注册，用 `getByName` 会直接配不出脚本。
  这一条**只出红绿、不改任何生产代码**：四条基线实测本来就是 0 处（桌面 import 移动线 0、安卓 import 桌面 0、core import 界面 0、安卓 `CoroutineScope(SupervisorJob` 0），
  价值全在「以后不许破」。顺带说清两件**不做**的事：`ModIcons` 的 6 处 `runCatching` 不该改成 `Outcome`（「读不出图标」的正确语义就是没有图标，不是失败）；
  `YggdrasilClient` 也不该改（上层 `AccountBootstrap` 的设计决定就是「换不到就抛，不静默退回离线」，改完只是换形状再换回来）。
- **实例目录的分配从安装流程里抽出来**（`InstanceAllocator`）。
  「装一个已经装过的版本，要不要另存一份」原先写在 `OneClickInstaller` 的第⑤步里，四件套
  （`canDuplicate` / `nextFreeId` / `duplicate` / `copyIndex`）挤在同一个 if 块里，判据与动作混在一起。
  现在是一个 `allocate(gameRoot, desiredId, keepExisting, existedBefore): Allocation`，返回值带 `versionId` / `dir` / `copyIndex`，
  `copied` 就是「这次是不是复制出来的」。复制实例、手工导入这两条以后也能直接用它，不必各自再写一遍。
  多出来的那个 `existedBefore` 参数有具体原因：**安装过程自己会写出 `<id>.json`**，到第⑤步再去问磁盘「这个版本原本在不在」，
  答案永远是「在」，于是一次普通安装也会白复制一份出来。所以调用方要把「开始装之前它就在」这个快照传进来；
  传 `null` 就是按此刻磁盘判断，适合没有中间过程的调用。
- **装陶瓦改走新的失败约定**（阶段 3 第三条链路，只动安装这一段）。
  `TerracottaInstaller.ensure` 原先把什么都抛成 `IOException`，界面那边只有一个 `catch (e: Exception) { notice = e.message }`，
  于是「装好了」与「装失败」在调用点长得一模一样，失败还分不出是网络、是校验、还是目录建不出来。
  现在返 `Outcome<File>`，`stage` 是常量 `安装陶瓦`，`reason.hint` 给一句能照着做的话：
  目录建不出来 → 「看看这个路径能不能写」；解压完没有 exe → 「压缩包可能只下到一半，把这个目录删掉重装」；
  下载全失败 → 给出包名与落点，让人自己下；两处「校验不对」收敛成一个 `checksumFailure()`，hint 说明反复出现多半是网络中间层在动内容。
  **取消不再被当成失败吞掉**：`resolveRelease` 与下载循环里的 `catch (e: Exception)` 前面各加了一条 `catch (e: CancellationException) { throw e }`。
  `resolveRelease` 原本「查不到最新版就退回内置版」这条决定保留 —— 那不是取消，是失败降级。
  桌面侧 `TerracottaSection` 两处调用各加 `.orSpeak()`，把 `Failed` 翻回异常、把 `hint` 拼进话里；动作外壳 `run` 一行没改。
- **安卓那边补上第一批单测**（`androidApp/src/test`）。
  此前 `androidApp/src` 只有 `main`，`build.gradle.kts` 里连 `testImplementation` 都没有，改安卓等于改完只能装到手机上点。
  现在加了两份依赖（`kotlin("test")` + `kotlin("test-junit")`，与 `:core` 同一套断言写法），第一批 9 例只钉不碰 `Context` 的纯函数：
  `fmtBytes` 5 例（1023 仍是 B、1024 进位、每级除 1024、超大不越界跌出 TB、小数点是点不是逗号）、
  `describeClean` 4 例（全清、一个都没删成不说「已清理 0 个」、部分清要报两个数、不能漏英文单位）。
  两个函数都在 `launcher/preview` 包里、`internal fun`，所以测试源集也放在 `androidApp/src/test/kotlin/.../launcher/preview/`。
  不碰 `copyToClipboard` 这类要 `Context` 的：`android.*` 在单测里是「未实现就抛」的桩，为了测它去开 `returnDefaultValues` 是拿假通过换心安。

- **取消不再被当成失败，这条规矩也交给构建看着**（地基评测的第一批）。
  动手前先量了一遍：全仓 132 处 `catch`，67 处在 suspend 上下文里既不保护取消也不重抛；core 占 15 处
  （`OneClickInstaller` 10 处、`AuthlibInjector` / `HttpDownloader` / `ModpackImporter` / `LanDiscovery` / `AndroidJavaRuntimeService` 各 1 处）。
  这些地方都把用户点的「取消」包成了「下载中断」「装 Forge 失败」这类红色失败 —— 也就是 `Outcome` 单独留一个 `Cancelled` 态要解决的同一件事，
  只是发生在还没换到 `Outcome` 的老代码上。改法是在 `catch (e: Exception)` 前面补一行 `catch (e: CancellationException) { throw e }`。
  同一秒把这件规矩做成机器任务 `checkCancellationSafety`，挂在所有 `check` 上：扫 `core/src/main`，
  「suspend 上下文里的 `catch (Exception|Throwable)` 必须在同一条链上先把取消放行」，否则构建报出文件与行号。
  下一步把扫描范围扩到 `ui` 与 `androidApp`，那边的 52 处要等各自阶段迁进来。
- **契约层补三个组合子**，替掉七处手写。`Outcome` 原先只有 `isOk` / `isCancelled` / `map` / `onOk` / `onFailed` / `getOrElse`，
  于是「把 `Outcome` 翻回异常给老的界面外壳」这件事在仓里被写了五遍（`SavesPanel`、`SavesScreen`、`TerracottaSection`、
  `ModDependencyResolver`、两个模组页各一段内联 `when`），「失败退空表」又写了一遍。现在：
  `orThrow()`（失败抛 `IllegalStateException`，取消抛 `CancellationException`）、
  `orThrowWithHint()`（同上，但把 `hint` 接在正话后面，界面上只有一行提示的地方用它）、
  `orEmpty()`（只给 `Outcome<List<T>>`，失败与取消都退空表）。
  三条都在 KDoc 里写清了「什么时候别用」：`orThrow` 是给还没接口收口的老代码的过渡，新代码别用；
  `orEmpty` 只该用在本来就可能什么都没有的读操作上，写操作用它会把一次真的失败说成「零个」。
  抛 `IOException` 的两处（`ModDependencyResolver` 与两个模组页）留在原地：契约层禁 `java.*`，
  把 java 异常搬进契约等于把平台细节一起固化下来。
- **全仓的 HTTP 请求收成一个接口，`platform/` 这个坑位开始有人了**（新架构 `docs/67` §一的三区：`contract` / `engine` / `platform`）。
  此前 `HttpURLConnection` 散在 14 个文件里，每个都自带一份超时、UA、读流与错误文案：
  `ModrinthHttp` 一处、`UpdateChecker` 一处、`VanillaInstaller.fetchText` 一处、`RemoteChecksums.getText` 一处……
  同一个「非 2xx 怎么办」在不同文件里有四种写法，改一次连接超时得翻十四个地方。
  `contract/http/Http.kt` 现在只有四条方法：`execute`（要文本）、`download`（要整份字节）、
  `probe`（要「这条地址有多快」，读够就断开）、`stream`（边读边交给调用方）。
  三条约定写进接口 KDoc：**不抛异常**（失败是 `Outcome.Failed`）、**不重试**（要不要换镜像由下载器决定）、
  **取消必须原样冒出去**（`CancellationException` 不许被包成失败）。
  `platform/http/JvmHttp.kt` 是唯一实现，超时、UA、重定向、代理、单次响应上限五件事都在那里收口。
  四条里最费劲的是 `stream`：它要两段回调（`onStart` 拿到状态码与响应头、`onChunk` 逐块收），
  因为下载器必须**边读边写盘** —— 几十 MB 的 jar 攒成 `ByteArray` 再写会撑爆堆，而 `download` 只能给整份。
  回调里抛出的异常**原样穿过这一层**，不包成 `Outcome.Failed`：写盘满了不能被当成「网络不行」，
  否则上层会换个镜像去重试一个永远不会成功的操作。实现里用 `CallbackFailure` 打个标记，最外层再还原。
  `HttpDownloader` 因此改成从构造参数注入 `Http`（默认 `JvmHttp`），续传、换源、校验、拆段的逻辑一行没动，
  只把「建连接 + 读流」换成 `stream`；`SourceProbe` 从 `object` 变成 `class`（构造参数收 `Http`），
  它的 `fastest` / `describe` 挪进 companion，调用点写法不变。
  迁过去的共 14 个文件：AuthlibInjector / MicrosoftAuthClient / YggdrasilClient / UpdateChecker / ServerPlayers /
  TerracottaRelease / CurseForgeLookup / ModIcons / ModrinthHttp（连带 ModrinthSource）/ RemoteChecksums /
  VanillaInstaller（连带 ComponentIcons、ServerConfigPanel）/ SourceProbe / HttpDownloader。
  最后一个是 `lan/TerracottaClient.kt`，见下一条。
  这一批 `JvmHttpTest` 14 → 18，新增四条都是 `stream` 的：逐块交出、说停就停、非 2xx 不读错误页、回调异常原样穿出。
  `HttpDownloaderTest` 那 20 例一条都没改，全绿 —— 它们覆盖的正是这一批最怕碰坏的地方：续传只请求剩余部分、
  服务器不认 Range 时从头重下、416 清半成品、断网保留半成品、大文件拆段拼回来逐字节一致。
- **陶瓦联机那一格也收进同一个 HTTP 接口，core 的 HTTP 面到此清零**。
  这批收尾落在 `lan/TerracottaClient.kt`：它 7 个对外函数原本全是普通函数，自己开连接、自己设 `Proxy.NO_PROXY`、
  自己判状态码，改一次超时得翻到这个文件里找。现在全部改成 `suspend`，走注入的 `Http`（默认 `JvmHttp`）。
  顺带换来三件事：
  ① **系统代理开着时不再把 127.0.0.1 的请求交给代理**。原来靠 `openConnection(Proxy.NO_PROXY)` 写死在实现里，
  现在写成 `HttpRequest.useProxy = false`，也就是一条跟着请求走的声明；这个坑踩过 —— 代理会把本地回环劫持成 502，
  看上去像陶瓦挂了。
  ② **等守护进程那 20 秒从 `Thread.sleep` 换成 `delay`**，挂起而不是占着线程。
  ③ **这一层能拿假 `Http` 单测了**：新增 `TerracottaClientTest` 14 例，覆盖锁文件两字节大端读端口、
  端口有人写但没人应答时当作没在跑、复位失败只是吞掉（关闭时对方本来就不回响应）、
  已认出端口后取消要原样冒出去、本地回环禁代理且不跟随重定向。
  为了能单测，锁文件路径从现算改成构造参数（默认值仍是原来那个路径），否则测试得去碰真实的 `java.io.tmpdir`。
  唯一的行为改动是 `delay`：`pollMillis` 仍是 200 毫秒，节奏没变。
  清点一下：`HttpURLConnection` 现在全仓只剩 `platform/http/JvmHttp.kt` 十处（唯一实现）、
  四处说明来历的 KDoc、以及桌面与安卓端 5 个文件；core 的业务代码里一处都没有了。
- **起外部程序也收成一个接口，七处各写各的变成一处**。全仓原本有七个地方直接 `ProcessBuilder(...)`：
  一键安装/服务端安装跑安装器、开服控制台、进游戏、查端口占用（netstat）、陶瓦守护进程、打开本地程序。
  每一处都把「取消要不要杀进程」「输出按什么编码读」「超时怎么判」重新答了一遍，答案还不一样：
  只有安装器那处挂了 Job 取消钩子并连派生进程一起杀；其余几处取消后进程留在后台，
  查端口那处超时连 `destroyForcibly` 都只等 1.5 秒，读输出用平台默认编码（中文 Windows 上是 GBK，
  换个环境就成乱码）。现在统一成 `contract/process/ProcessHost.kt` 的接口与 `platform/process/JvmProcess.kt` 的
  唯一实现，四条方法分别对应四种真实语义：
  `run`（跑到底、按行交日志、拿退出码）、`capture`（跑完收成一段文本、有上限）、
  `start`（起了就不等，给一个能逐行读、能写标准输入、能等到退出、能杀的句柄）。
  契约层只放类型与说明，不出现 `java.*`；`ProcessBuilder` / `Process` 只出现在 platform 那一份实现里。
  三个细节写进了 KDoc，每条都对应一个踩过的坑：
  ① **杀进程要连派生进程一起杀** —— `cmd /c start.bat` 里的 java 是 cmd 的子进程，只杀 cmd 的话 java 继续占着端口，
  用户看到的是「实例删不掉」；② **stdout 是字节流不是字符串** —— 中文 Windows 上游戏与安装器按 GBK 写，
  按 UTF-8 解会把中文变成 U+FFFD 且字节一丢拿不回来，所以接口按「行」交付，编码兜底（严格 UTF-8 → 严格 GBK → 宽松 UTF-8）
  放在实现里；③ **超时只能按墙钟判断** —— 安装器几十分钟不打印一行是常态，挂在「读到一行输出」上等于永不超时。
  另外把「客气地请它自己结束」(`requestStop`) 与「强制杀」(`kill`) 分成两个方法：
  游戏收到正常终止信号才会把存档和日志收尾干净，上来就 kill 会留下半截状态。
  顺带一处语义修正：进程已退出时往标准输入写东西，原来抛异常，现在返回 false ——
  开服控制台靠这一位决定「这条命令没送到」要不要显示在界面上。
- **上面这件顺带让「core 里自己起进程」变成跑构建就会红的一条**。新增根任务 `checkProcessBoundaries`：
  扫 `core/src/main` 里除 `platform/` 之外的所有 `.kt`，出现 `ProcessBuilder(` 就失败，
  并挂进每个模块的 `check`，与契约层边界、「桌面与移动互不引用」「长任务作用域只许一处」并列。
  `ProcessHandle.` 故意没纳入：那是查进程（端口占用者、自己的 pid），不起进程，
  也不涉及上面那三条必须统一的细节 —— 第一版把它也扫进去了，结果把 `ServerPorts` 里查 pid 的那一行误判成违规。
  端上（`ui` / `app-desktop`）这一轮不扫：它们各自的调用点已经迁完，但注释里还留着几处说明来历的 `ProcessBuilder` 字样，
  等清理干净再扩。
- **写盘也收成一处了：12 处「先写临时文件再改名」全换成同一个原子替换**。病根是 `File.renameTo`：
  它在 Windows 上目标已存在时**直接返回 false，不抛**。于是同一段代码第一次写是原子的，
  从第二次起就退化成「直接覆盖」——覆盖途中崩掉，用户的设置文件、实例清单、存档备份就没了。
  更糟的是有几处写成了「先 `target.delete()` 再改名」：删成功而改名失败时，原来那份直接没了。
  `GameLanguage.writeLang` 就是这一种，删的是 `options.txt` —— 键位、音量、视距全跟着没。
  现在统一成 `platform/fs/AtomicFiles`：临时文件固定 `<name>.part` 写在同一目录、写完 `flush` 加 `fd.sync()`、
  换上走 `Files.move(ATOMIC_MOVE, REPLACE_EXISTING)`（目标存在也照成功）、网络盘不支持原子改名时只留一种回退；
  任何一步失败都删掉 `.part`、原文件不动。它是同步的，因为 12 处宿主里多数本来就是同步 private 函数，
  把它们全改成 suspend 会牵动几十个构造点，而它们本来就已经跑在 IO 线程上；`JvmFileSystem.writeAtomically` 是它外面的一层薄壳。
  顺带修掉 `ServerProperties.write` 里 `toText()` 被算两遍的小毛病。`ModIcons` / `ComponentIcons` 那种「有更好、没有也行」的仍返回 `null`，
  不把「本来就没有」说成失败。

- **路径越界判断也收成一处了：7 份「这个路径在不在那个目录之内」合并成一个 `PathCompare`**。
  改前这 7 份语义各不相同：有的先 canonical、有的只 `absoluteFile.normalize()`、有的连 `..` 都不处理；
  大小写一半忽略一半敏感。后果是同一件事在 zip 解压里被拦下、在删目录那里放过去 ——
  两个地方各判各的，谁也不知道对方的规矩。
  现在统一成 `platform/fs/PathCompare`：`resolve` / `resolvedText` / `sameAs` / `isInside` / `relativeText`，
  **越界一律返 false**，怎么办是调用方的业务。12 处调用点全换过来（实例删除、空间分析、游戏根目录复制、
  实例迁移、模组目录判定、存档还原的 zip-slip 防线、整合包 overrides 写盘、两个解压器的路径穿越）。
  顺手修掉两处实际偏差：存档还原的 zip-slip 比较原先不带分隔符（`C:/a/stagingX` 会被当成在 `C:/a/staging` 里），
  以及 `relativeOf` 与 `InstanceDeleter.isInside` 对大小写态度正好相反。
  它也是同步的，理由与 `AtomicFiles` 同：用到它的都是同步函数，且本来就在 IO 线程上。
- **存档与设置这些叶子包换成路径类型，`File` 不再一路传到底**。前面三轮把路径契约、原子写、越界判断立起来了，
  但业务代码一个都没用上（`contract/fs` 的 `FsPath` 造好之后一直空着）。这一批把 `saves/` 与 `settings/` 整体换过来，
  `theme/` `search/` `update/` 本来就不碰文件，所以判据那一条落在这两个包上。
  真正的动作在新文件 `platform/fs/LocalFiles`：一个普通 object、函数**同步**。理由和前两个一样 ——
  core 里签名带 `File` 的函数有 275 个，其中 suspend 只有 20 个；为了 15 个挂起接口把 255 个同步函数改成挂起，
  牵动的构造点、测试、界面回调比收益大得多。`JvmFileSystem` 因此退成一层薄壳（每个方法一行
  `withContext(Dispatchers.IO) { LocalFiles.xxx() }`），将来的挂起调用方走接口、今天的同步调用方走工具，两边同一份实现不会分叉。
  `LocalFiles` 比 `FileSystem` 多几样只在实现层用得上的东西：`deleteTree`（目录非空时 `delete` 会拒绝，
  而「这个世界整个不要了」本来没有删除顺序可言）、`exists`/`isFile`/`lengthOrZero` 这些读不出来就当没有的便捷读法、
  `measure`（一次走完给出文件数/总字节/最近修改，存档列表就靠它）、`openZipWriter`/`openZipReader`
  （压缩包面按 `docs/69` 的约定不进路径契约）。双轨互转收在 `platform/fs/FilePaths`（`File.toFsPath` / `FsPath.toFile`），
  P4 结束时归零。
  顺带修掉一个真的会让人以为备份成了的 bug：`Saves.restore` 原先拿规整后的相对路径回 zip 里查条目，
  而规整会改斜杠、丢掉 `./` 段 —— 名字对不上就取不到条目，还原出来是个空目录。
  改成把「原始名」与「规整后的相对路径」成对留着：查用原始名、落盘用规整后的路径。

- **实例这一层也换成路径类型了，包括被 35 处依赖的 `InstanceLayouts`**。P4 的第三个大包。
  `instance/` 17 个文件全部换：`InstanceLayout` 六个字段、`InstanceScanner.scan`、`InstanceDeleter.inspect`、
  `InstanceDuplicator`、`InstanceDetails`、`InstanceIntegrity`、`SpaceAnalyzer`、`JunkCleaner`、`InstanceMigration`、
  `GameRootCopier`、`GameRoots`、`VersionNames`、`PortableMode`、`LocalInstance`、`InstanceAllocator`、`InstallMark`。
  `VersionResolver` 与 `LaunchContext` 也一并换了 —— 它们收的正是实例目录，留着 `File` 就得多绕一次类型。
  这一批的价值不在「类型好看」，在于 `InstanceLayout` 是「游戏根 / 实例目录 / 隔离目录」三者的唯一推导处：
  这三条路径以前在两端的十几个页面里各推各的，改一次规则要翻半天。现在推导只剩一处，
  页面拿到的是 `FsPath`，要显示就 `.text`，要交给只认 `File` 的 JDK 接口就 `.toFile()`，绕路都在眼皮底下。
  两个端上的连带改动不小（桌面 `Main`/`DesktopServices`/`DesktopJavaRuntimeService`、ui 十三个面板、
  安卓十五个页面、十四条冒烟与端到端测试），但都是类型跟进，没有一处改逻辑。
- **顺带修掉一个一直没被发现的小 bug：`options.txt` 每进一次游戏多一行空行**。
  `GameOptions.writeLang` 原先读整份文件再 `.lines()` 往后追加：文件不存在时 `"".lines()` 给的是 `[""]` 一条，
  追加完就成了「空行 + 这一行」，再补一个收尾换行，于是每进一次游戏多一行。用例本来就有
  （`writeLangAppendsWhenAbsent` 断言写出来的是三行），改之前一直是红的 —— 只是之前没人跑到它。
  现在空行一律丢掉、收尾换行统一补上，用例一个字没改。
- **「输入框文本 → 设置文件」收成一个入口**。端上十几处写的是
  `JsonSettingsRepository.defaultFile(File(text).toFsPath())`，解析规矩（抹空白、去引号、转绝对路径）
  每处各抄一遍。现在 `settings/JsonSettingsRepository.kt` 末尾有个 `defaultSettingsFileOf(gameRootText: String)`。
- **四个配置文件的路径只由一处算出来**。设置、实例、服务端、账号这四个文件名原先在 core 里各拼一份（四个仓库各一个 `defaultFile` / `defaultIndexFile`）。四份里只要有一份跟着改，就会出现「设置存进 A、界面去 B 找」，而单看任何一个仓库都发现不了。现在 `contract/settings/ConfigFiles.kt` 是唯一拼法，四个仓库转调它、签名不变；`DesktopServices` 算一次给四个仓库与界面共用同一份，顺手删掉四个重复的私有路径助手。
- **端上越界检查之前漏扫了整个 ui 模块**。`checkPlatformAccess` 按 `src/main/**/*.kt` 扫，而 ui 是 KMP 模块、界面代码在 `src/jvmMain` 下 —— ui 的 21 个文件 34 行从来没被这条规则看过，规矩写着「端上只认 contract」，实际只管住了安卓与 app-desktop。改扫 `src` 下除测试以外的 `.kt` 之后清单从 12 条变 30 条。这条不改，后面把规则挂进 `check` 就是「绿着但只管住了半个端」。
- **端上不再绕过接口去调平台层，这条规矩挂进了 `check`**。清单从 30 条收到 0 条：ui 那 21 行全清（26 处 `LocalFiles.parsePath` 换回契约层的顶层 `parsePath` —— 安卓与 app-desktop 早就是这么写的，ui 漏了；`ManagedJava.rootsOf` 收掉两处 `PathCompare`，去重要按解析后路径而不是字面；`ModpackPreview.archiveBytes` 收掉界面自己问「包多大」）。`LauncherBackend` 长出 `processes`，`DesktopServices` 造一份 `JvmProcess` 同时给 `javaRuntimes`、`gameRuntime` 与联机页那个「拉个 exe 起来」的按钮 —— 三处各 new 一个的话，「挂 Job 杀子孙」「按行读」「编码兜底」就会有两套。剩下的 10 条按「模块 + 具体文件」登记豁免：app-desktop 的 4 个是组装根（它负责把平台实现造出来塞进后端，不认识平台层就没有地方认识了），安卓的 6 个是「安卓线缺一层自己的服务」欠的账，归 docs/68。豁免按文件列而不按目录前缀，前缀会把以后新加的文件一起放过。
- **「认哪个开服脚本」「目录在不在」「EULA 算不算同意」搬进 `core/server/ServerFiles.kt`**。这三件事原先写在界面的 `ServerRuntime` 里，而它还要被「装完服务端顺手验一遍」那条路用到。问题不在重复，在于两处对「已同意」的理解会走偏：界面认 `eula=true`、安装器认 `EULA = TRUE`，用户手改一行就会出现「装的时候说好了，点启动又说没同意」。顺带 `CrashReports.readText` 与 `Saves.exists` 各收掉一处界面直接读盘。
- **四个加载器安装器失败也改成返回值了**：`FabricInstaller` / `QuiltInstaller` / `ForgeInstaller` / `NeoForgeInstaller` 的 `install` 从「返结果、失败抛 `XxxInstallException`」变成 `Outcome<XxxInstallResult>`，四个自定义异常类删掉。
  改的不是写法而是信息去哪了：卡在哪一步这个信息原先只装在异常里，调用方要么再 `catch` 一遍、要么把步骤丢掉 —— ui 与安卓各写了一遍 `catch`，同一件事两套措辞。
  现在卡在哪一步是 `FailureReason.stage`（就是 `XxxStep.label` 那句，与界面步骤名同一句话），下一步做什么是 `FailureReason.hint`（每个步骤新增一句，例如 Forge 的 `CLIENT_JAR` 写「缺原版 jar 就先装一遍原版」）。
  取消仍然原样抛 `CancellationException`，不包成 `Outcome.Cancelled`：包了等于替上层宣布「这件事结束了」，而它只是被叫停。
  Forge/NeoForge 补版本 jar 那处原来把取消折成 `IOException("复制版本 jar 时被取消")`，也一并改成抛取消。
- **契约层的检查补上了反方向那一条**：`checkContractBoundaries` 原来只查「不许 import `java.`/`javax.`/`android.`」「不许有 `object`」「不许有可变全局 `var`」，缺的是「契约层自己不许 import `engine/` 或 `platform/`」。
  这条不补的话，只要有人图省事在契约里 import 一个 `JvmHttp` 当默认参数，平台能力就从接口漏回契约，三区的隔离从那一行开始塌，而现有三条一条都不会红。
  探针验过：往 `Outcome.kt` 第 3 行插 `import ...core.platform.fs.LocalFiles`，检查立刻红并点出 `Outcome.kt:3`，随后已还原。
- **光影包 / 资源包 / 数据包的搜索与安装也改成了返回值**：`packs/PackInstaller` 四个入口
  （`search` / `versionsOf` / `install` / `installFile`）从「返列表或结果、失败抛 `IOException`」
  变成 `Outcome<…>`，`PackFileOps.setEnabled` / `delete` 与同构的 `mods/ModFileOps` 一起换，
  `component/ComponentInventory.kt` 里那层「按类型派发」跟着换。
  这一批的价值不在「少写了 try」：原来六个失败点各抛一句 `IOException`，界面只能把它整个贴出来，
  用户看到的是「装 Complementary 失败：下载失败：连接重置」——三层原因挤成一行。
  现在卡在哪一步是 `FailureReason.stage`（「搜索包」/「查询版本」/「准备目录」/「下载文件」），
  下一步做什么是 `FailureReason.hint`（例如「检查网络后重试；Modrinth 在大陆偶尔连不上，换个时间或挂代理再试。」）。
  两处「不是失败」的判断被显式写出来，免得后面有人当 bug 修：空关键词搜索返 `Outcome.Ok(emptyList())`（用户还没打完字）；
  改名时目标名与原名相同返 `Outcome.Ok(原路径)`（改了等于没改）；删一个本来就不存在的文件返 `Outcome.Ok(false)`。
  `Downloader.download` 返的仍是 `DownloadReport`（不是 `Outcome`），所以 `!report.ok` 那一处是手工构造 `FailureReason` 的唯一点。
  取消一律原样抛 `CancellationException`，不包成 `Outcome.Cancelled` —— 六个端上调用点里有四个原来把取消也写成「失败」，
  这次一并改成「回空闲态」。
- **检查更新失败也改成返回值了**（`core/update/UpdateChecker.kt`）。
  这条链原来只有一个调用形状：`check()` 抛 `IOException`，三处调用点各自 `runCatching` 再把异常翻成一句给人看的话。
  于是「哪一步失败了」在传递中被压成了 `e.message` —— 404（仓库地址填错了）、403/429（这个 IP 被限流了）、
  网络不通（DNS/超时）到了界面上长得几乎一样，用户能做的只有再点一次。
  现在 `check()` 返 `Outcome<UpdateCheckResult>`：`Ok` 里 `latest` 为 null 才是「已是最新」，`Failed` 一律是「这次没查成」，
  原因（`message`）与下一步（`hint`）都由 core 给好，界面只负责把两句拼起来显示。
  非 2xx 的三种文案抽成 `reasonOfStatus(status)` 这个内部纯函数 —— 抽出来只为一件事：它能被单测覆盖，
  而这三句恰好是用户唯一能看到的东西。补了三例：404 说的是地址不对、403/429 说的是限流、其它状态码指到发布页。
  取消仍原样抛 `CancellationException`（不折成 `Outcome.Cancelled`）：用户切走页面不是一次失败，
  两个 `UpdateSection` 的 `Cancelled` 分支都回到 `Idle`，什么都不写。
  三处调用点从 `runCatching{}.fold(...)` 换成 `when`；两个文件里原来那个 `reasonOf(error: Throwable)` /
  `updateReasonOf(error)` 也随之删掉，换成 `describe(reason: FailureReason)`（没有 hint 就只显示原因）。
- **账号的存取也改走返回值了，而且「登录成功但存不下」与「登录失败」分开说**（阶段 3 第四条链路）。
  `AccountRepository` 的 `save` / `remove` / `removeKey` 从返 `Unit`（失败抛 `IllegalArgumentException`）改成 `Outcome<Unit>`，
  `MicrosoftAccountAuth.login` 与 `YggdrasilAccountAuth.login` 从返 `StoredAccount` 改成 `Outcome<StoredAccount>`。
  这条链的病根不是「会崩」，而是**两个完全不同的失败长成一样**：微软那边已经放行了、只是 `accounts.json` 写不进去，
  界面却弹「登录失败」—— 用户于是去怀疑密码和网络，反复重登，而该做的是腾磁盘空间。
  现在存不下时返回的 `FailureReason` 是 `stage = "保存账号"`、`message = "登录成功了，但这个账号存不下来：…"`、
  `hint = "看游戏目录能不能写、磁盘是不是满了；腾出空间再登录一次。"`，与登录本身的失败明确分开。
  另外两处「不是失败」的判断写死在那里免得后面被当 bug 修：删一条本来就不存在的账号返 `Outcome.Ok(Unit)`（目的已经达到）；
  `sessionFor` 里换到新 refresh_token 后回存失败**不拦这次启动**（内存里这份是好的，游戏能照常开，代价只是下次启动拿旧令牌去换）。
  桌面 `AccountTab` 与安卓 `AccountPage` 的四个调用点从 `try/catch` 换成 `when`；两边各自补了 `describe(reason: FailureReason)`，
  删掉了原来那个接 `Throwable` 的 `describe`。
  测试从「断言抛什么异常」改成「断言返哪种终态 + stage 说的是哪一步」：原有两例 `空的刷新令牌挡在写盘之前` / `空的UUID挡在写盘之前`
  现在断言 `stage == "保存账号"`、`message` 指明缺哪个字段、`hint` 非空、且**没写出文件**；新增一例
  `写不进盘时如实说而不是假装存上了` —— 把 `platypus` 这个目录名先占成一个文件让 `makeDirs` 必然失败，验证失败原因带人话与建议、且列表仍为空。
- **一键安装从「抛异常」改成「返回结果」，卡住的那一步与下一步建议跟着一起回来**（阶段 3 第八条链路，也是这一阶段最大的一块）。
  `OneClickInstaller.install` 原来返 `InstallOutcome`、失败时抛 `InstallStepException(step, message)`；
  现在返 `Outcome<InstallOutcome>`，`FailureReason.stage` **直接用 `InstallStep.label`**（"下载游戏文件"这种给人看的话，
  不是 `STEP_03` 那种编号），界面用新增的 `InstallStep.fromLabel` 反查回那一格去打红勾 —— 步骤名从此只有一处定义，
  不用再造第二张「英文枚举名 → 中文」对照表。
  动它的理由不是「异常不好」：`core/install/` 是四个加载器安装器的上游，它先长出第四套步骤描述，后面再想统一就得全改一遍。
  顺带补了两处 hint（下载中断「检查网络或换一个下载源再试」、登记实例失败「看游戏目录能不能写、磁盘是不是满了」），
  以前这两句话只有 message 没有出路，用户看到「下载中断」不知道该不该换源。
  取消仍然走 `Outcome.Cancelled` 并且**界面不弹红字**：回到「没在跑」，已经下好的文件下次跳过。
  跟着改的六处调用点：桌面 `InstallRunners`（新增 `failAt(reason)` 与顶层 `describeFailure(message, hint)`，两者都被下载页、
  实例页、整合包导入共用）、`DownloadsPage` 两处文案、`InstancePage.createInstance`、`ModpackImporter` 里装本体那一段、
  以及五个无头冒烟（`E2eInstall` / `FabricE2e` / `ForgeE2e` / `NeoForgeE2e` / `QuiltE2e`）。
  新增 `InstallStepTest` 四例钉住往返：每个 label 都能反查回自己、label 互不重复、认不出来的返回 null 而不是猜一格、
  label 必须是给人看的中文（不能漏出枚举名）。
- **整合包导入也改走返回值了，包的格式不对与网络断了不再共用同一个异常类型**（阶段 3 第九条链路）。
  `ModpackImporter.import` 原来返 `ModpackImportOutcome`、失败时抛 `ModpackImportException(step, message)`；
  `inspect` 原来返 `ModpackPreview` 且可能抛同一个异常。现在两者都返 `Outcome`，`FailureReason.stage` 用
  `ModpackStep.label`，界面用新增的 `ModpackStep.fromLabel` 反查回那一格去打红勾 —— 与一键安装的 `InstallStep` 同一套做法。
  这条链的病根不是「异常会崩」，而是**十处抛出点里有六处都记 `PARSING`**：用户下了一个损坏的包，
  看到的失败原因与「包里找不到 modrinth.index」一模一样，不知道该重下还是该换源。
  现在每处带自己的 stage 与 hint：下载中断「检查网络或换一个下载源再试」、有文件下失败「已经下好的文件会跳过」、
  建不出实例目录「看游戏目录能不能写、磁盘是不是满了」、打不开压缩包「确认文件完整、没有被别的程序占着」。
  **两处「不是失败」的语义原样保留**：`verifyPackedFiles` 返回的文件缺失清单与 `extractOverrides` 跳过的用户数据仍然只是提示，
  不折成 `Outcome.Failed` —— 实例已经注册好了，把它整条判死会让用户看到一个失败的实例却不知道它少了什么。
  跟着改的四处调用点：桌面 `InstallRunners`（`inspect` 两处、`startImport` 一处，失败文案统一走上一轮那个 `describeFailure`；
  原来那个 `stepOf(error: Throwable)` 整个删掉，改由 `ModpackStep.fromLabel` 反查）、
  `ModpackSection` 里同名的一份 `stepOf` 也一并删（连 `ModpackImportException`、`ModpackStep` 两个 import）、
  以及两个无头冒烟（`ModpackE2e` 的预览与导入、`DuplicateImportSmoke.importOnce`）。
  取消的分支仍然**先写成 `Canceled` 相再抛 `CancellationException`**：抛出是协程的规矩（吞掉会让外层以为跑完了），
  但界面必须知道这次导入断了，否则会一直转灰条。
  新增 `ModpackStepTest` 六例：步骤名往返、互不重复、认不出来的返回 null、除「完成」外不与 `InstallStep` 撞名、
  文件不存在与空文件这两种失败都记在「解析整合包」这一步。
- **远程整合包（在启动器里搜 Modrinth 再装）也改走返回值了，「连不上」与「文件坏了」不再共用一句「导入失败」**（阶段 3 第十条链路）。
  `ModpackBrowser` 的 `search` / `versionsOf` / `download` 原来直接抛 JDK 的 `IOException`，界面侧被同一个兜底捕获接住、
  变成一句没有信息量的「导入失败」。现在三个入口都返 `Outcome`，卡在哪一步进 `FailureReason.stage`（搜索整合包 / 查询整合包版本 /
  准备下载目录 / 下载整合包），下一步建议进 `hint`（网络类问题统一一句「检查网络后重试；Modrinth 在大陆偶尔连不上」）。
  **异常边界只放在 `ModpackBrowser.fetch` 一处**，没有顺手去改它下面的 `ModrinthHttp` —— 那一层还服务着几条没改造的链路，
  在它上面翻类型会把六七个不相关的调用点一起拖进来。**取消不翻**：`CancellationException` 在 `fetch` 里先于 `IOException` 放行，
  否则用户点取消会被显示成「搜索失败」、任务槽位也不释放。
  跟着改三处调用点：桌面 `InstallRunners` 的下版本列表与下载、`ModpackSection` 的搜索。
  新增两例单测（`ModpackBrowserTest` 从 9 例变 11 例）：文件名不是 `.mrpack` 与缓存目录被同名文件占住，都返 `Failed` 且不抛、**都不发请求**。
- **装服务端失败也改成返回值了，卡在哪一步、下一步做什么都跟着回来**（阶段 3 第十一条链路）。
  `ServerInstaller.install` 原来返 `ServerInstallResult`、十二处失败点各抛一句 `IOException`；现在返 `Outcome<ServerInstallResult>`，
  卡在哪一步进 `FailureReason.stage`、下一步建议进 `hint`。这十二句里原本有八句是 JDK 的 `IOException`，
  界面只能整句贴出来，用户看到的是「装 1.20.1 服务端失败：Paper 服务端 sha256 对不上，已删掉重下：https://…」——
  「上游清单坏了」「你选的构建号不存在」「下载坏了」「安装器退出码非零」这四件事在界面上长得一模一样，而下一步完全不同。
  现在 stage 用的是服务端页**自己那套给人看的步骤名**（解析版本 / 下载服务端 / 运行安装器 / 准备目录），没有另造一套枚举；
  十二处失败逐条配了 hint：Mojang 没给服务端 jar →「换一个能直接拿到服务端 jar 的游戏版本」、
  Paper 构建号不存在 →「构建号留空就会用最新的」、sha256 对不上 →「再点一次会重新下载，一直对不上就换一个构建」、
  没选 Java →「先选一个 Java，或者点「自动补 Java」」、安装器退出码非零 →「打开那份日志看第一个报错」。
  **异常边界只在 `install` 一处**：内部用一个私有 `ServerInstallFailure` 携带 `FailureReason`，十二处抛出点改成 `stepFailed(...)`，
  在 `install` 的 `try` 里折成 `Outcome.Failed`。这样既把老的那些 throw 就地留在了原来那一步（不用把四层私有函数全部改成返值），
  又保证这条链对外只有一种失败形状。兜底那层 `catch (e: Exception)` 的 stage 跟着进度走（`var stage` 每次 `onProgress` 时更新），
  所以连没预料到的异常也说得清停在哪一步。取消仍然原样抛，`catch (CancellationException) { throw e }` 排在最前面。
  跟着改两处调用点：桌面 `ServerPage` 的 `ServerRunner.start` 与安卓 `InstallJobs` 的 `ServerInstallRunner.start`，
  都改成 `when (Ok / Failed / Cancelled)`；失败文案走 `describeFailure(message, hint)`（安卓侧内联拼，
  它那个 `describe(reason)` 在 `UpdateSection.kt` 里是文件私有的）。取消分支都回空闲态、不画红字。
  新增两例单测：版本号为空时返 `Failed` 且 `stage == "准备目录"`、目标目录被同名文件占住时同样返 `Failed` 而非抛异常，**两例都不发请求**。
- **服务端控制台从界面层搬进 `core/engine/server/ServerRuntime.kt`**（`docs/73` G5，地基项）。
  原先 `ui/.../ServerConsole.kt` 553 行里同时住着三件不属于界面的东西：进程怎么起、RCON 怎么连与重试、日志怎么截断。
  它自己握着 `CoroutineScope(SupervisorJob)`、`MutableStateFlow`、三份 `var` 进程级状态，而界面只想读状态、按按钮。
  后果不是「文件长」：安卓端要开服就得把整个桌面界面层拖过去，所以服务器那条线在移动端一直只能是画饼。
  现在搬成 `public data class ServerConsoleState` / `public sealed interface CommandSend` / `public object ServerRuntime`（388 行），
  `ui/ServerConsole.kt` 只剩 170 行的 `ServerConsoleCard` Composable：读 `ServerConsoleState`、调 `ServerRuntime` 的方法，自己不持有任何协程与流程。
  五处界面调用点（`ServerPage`、`LinkPage`、`ServerConfigPanel`）与三个测试只多了 `core.engine.server` 的 import，行为一行没动。
  搬迁时一并补了两处该登记没登记的东西：`ServerRuntime` 的 `running` / `rcon` / `pinned` 三份可变状态进 `checkGlobalState` 的登记表（写清是什么、哪里写、为什么不能透传），
  以及 `checkLayerBoundaries` 里给 `ui/ServerConsole.kt` 的那条协程作用域豁免**删掉**——留着一个空名额等于给「再搬一个作用域回来」留门。
  新增 `checkServerConsoleSplit`：扫 `ui/src/**/ServerConsole*.kt`，出现 `MutableStateFlow` / `StateFlow` / `CoroutineScope` / `SupervisorJob` / `ProcessBuilder` / `ProcessHost` 任一样就让构建红，
  把「别搬回去」从靠人记变成跑构建就知道。只扫 `ServerConsole*` 而不扫整个 `ui` 是因为联机页还有一处自己的起进程调用（那条属别的批次），拿这条卡它会误报。
- **六处「只删登记、不动磁盘」的移除改成两段式确认**（`docs/73` L5）。
  先盘了一遍两端的破坏性按钮：真删磁盘的那些（删实例文件、删存档、删模组/光影/资源包、删 Java 运行时）两端早就都有确认框，
  文案也都写清了「删的是什么、能不能反悔」—— L5 缺的不是这些。缺的是另一种：**点一下就从列表里消失，可文件一个都没删**。
  六处是桌面实例卡的「移除登记」（`ui/InstancePage.kt`）、桌面服务端列表的「从列表里去掉」（`ui/ServerPage.kt`）、
  桌面联机服务端列表的「从列表去掉」（`ui/LinkPage.kt`）、桌面账户的「移除」（`ui/AccountTab.kt`）、
  安卓账户的「移除」（`androidApp/.../preview/AccountPage.kt`）、安卓服务端的「去掉」（`androidApp/.../preview/ServerPage.kt`）。
  为什么要拦：这些行消失得太干净，用户分不清「只是不在这显示了」和「东西被删了」；账户那行更微妙，点错了列表当场少一个名字，
  看着像账号被注销，实际只是本地令牌没了，要重新走一遍设备码登录才能回来。
  实现不是弹框，是**按钮自己变字**：点一下从「移除」变「确认移除？」，8 秒内再点一下才执行，不点就自己变回去。
  真删磁盘那些继续用确认框——不可逆的事值得多一次点击和一段说明，能反悔的事再弹框只是让常用操作变慢。
  判断逻辑放 `core/engine/ui/ConfirmArm.kt`（`resolve` / `label` / `nextArmedKey` 三个纯函数 + `WINDOW_MILLIS` / `ARMED_LABEL` 两个常量），
  理由有两条：六处规矩相同，各写一遍必有一处写歪；两端都没有 Compose 交互测试框架，抽到 core 才能被 `core:test` 直接覆盖。
  「现在哪一行在等第二下」不进 `ConfirmArm`，由各页面自己 `remember` 一个 key —— 一页十几行共用一份，交给 Core 管单例还要处理行滚走、列表换掉时的生命周期。
  两端的按钮组件各有一份（`ui/ConfirmButton.kt` 与 `androidApp/.../preview/ConfirmButton.kt`，桌面用的是 Compose Desktop，安卓依赖不了它），
  共享的是判断不是画法。组件里另外处理了两件容易被忘掉的事：到点自动收起（两段式没有取消按钮，挂着不动等于没有退路），
  以及按钮中途被禁用时清掉确认状态（联机页开服时会禁用「从列表去掉」，不清的话等它重新可用时第一下就直接执行了）。
  新增六例单测 `ConfirmArmTest`：第一下只改状态不执行、第二下同一条才执行、换一行不算确认、空 key 永不执行、文案跟着等确认的那行走、超时清掉。
  改完两端按钮文案只多了一句「确认移除？」，其余文案没动。
- **下载失败按性质分类，不再把内容损坏说成「网络或镜像的问题」**（`docs/73` L3）。
  `docs/73` 对 L3 的原判断是「基本已有」：`HttpDownloader` 里 sha1 非空就强校验、空则按 size 比，单看校验本身没缺。
  顺着那条线又核了一遍「缺 sha256」的说法，结论是**伪缺口**：Modrinth 的 hashes 只给 sha1/sha512、Mojang 的 version json 只给 sha1、
  CurseForge 给的是 murmur2 fingerprint，没有哪家数据源真的递 sha256，照字段加进去只会多一个永远为空的校验。
  真缺口在另一头：**失败之后说不清是谁、为什么**。`HttpDownloader` 自己那几句其实已经带了期望/实际
  （「sha1 校验失败：期望 …，实际 …」「大小不符：期望 …，实际 …」），问题出在传到下游只剩一句自由文本，
  于是界面自己拿主意：`InstanceDetailPanel` 补文件失败时直接写「还有 N 个文件没下下来（网络或镜像的问题）」，`InstanceDetailScreen` 连括号都省了。
  内容坏了让人去查网络，等于把用户往错方向支。
  改法不是在界面做关键词匹配——那只是把猜从一处挪到另一处。**在产生失败的那一行标注性质**：
  `DownloadFailure` 多一个 `kind: DownloadFailureKind`（`CONTENT` / `NETWORK` / `SERVER` / `DISK` / `UNKNOWN`，默认 `UNKNOWN` 让只关心 `reason` 的老调用方不必跟着改），
  由 `HttpDownloader` 内部的 `FetchOutcome` 带出来。逐条对应：建目录失败与转正失败 `DISK`；候选地址表为空、HTTP 4xx/5xx、416 拒绝断点 `SERVER`；
  连接重置、提前 EOF、整体流失败 `NETWORK`；大小不符、sha1 不符、续传的半成品读不全 `CONTENT`。
  候选地址是轮着试的，`lastKind` 跟着最后一次尝试走——换了个地址之后性质可能就变了。
  文案归一放 `core/engine/download/DownloadFailureText.kt`（`headline` 几个文件+像什么原因 / `lines` 一行一个「文件名：原因」/ `more` 截断尾 / `describe` 一处拼完整 / `hintFor` 按性质给下一步）。
  `kindSentence` 只在**所有失败同一种性质**时才下断言；混着来就说「原因不止一种，见下面几行」——旧文案正好是一口咬定网络，那才是盖住内容损坏的原因。
  两处界面（桌面 `InstanceDetailPanel`、安卓 `InstanceDetailScreen`）的补文件失败改成 `describe` 的多行结果，不再出现「网络或镜像」这个先入结论；
  安卓 `DownloadPage` 原本就是对的样板（标题 + 明细），顺手也换成同一套拼法，省掉自己 `take(6)`。五个安装器（Fabric / Quilt / NeoForge / 一键装 / 整合包导入）
  与 `MojangJavaRuntimeInstaller` 的「第一个是 X：原因」统一成 `describe(failures, INSTALL_MAX_LISTED)`，
  整合包与一键装那条写死的 hint「检查网络或换一个下载源重试」换成 `hintFor`——内容坏了再去换源是白费力气。
  `ModpackVerifier` 那条「内容与清单不一致（sha1 不符）」补上期望/实际值，保留「sha1」三个字（有测试断言它）。
  新增九例单测 `DownloadFailureTextTest`：多文件说清个数与原因、三种性质各自的说法、混合性质不下断言、明细带文件名与原因、截断与「另有 N 个」、空批次不说话、未知性质不编原因。
  **这批没动的**：`HttpDownloader.trySegments` 里分段下载体积或 sha1 不符时会静默退回单连接，用户看不到「分段下来内容不对」——那是另一件事，记着。


- **安卓侧立起自己的组装根 `AndroidServices`，页面不再一页一页自己造仓库**（`docs/67` 阶段 4 收口，`docs/68` 的 M1）。
  桌面侧早有 `DesktopServices` 一处装配，安卓侧一直散着：三十四个页面里二十八处现造 `JsonInstanceRepository(...)` 这类对象，
  `Theme.kt` 里五个函数各抄一遍同样二十行的「先读默认目录的设置、里面写了别的游戏目录就跳过去读第二份」。
  现在照同目录 `AndroidTasks` 的进程级单例形状立了 `internal object AndroidServices`，收进去四样：设置/实例/服务端/账号四个仓库（按游戏目录现取）、
  四个配置文件位置（全在 `<游戏目录>/platypus/` 下）、存储根与默认游戏目录（原来散在 `MainActivity` 末尾的两个顶层函数）、
  以及那两个反复抄的动作——读设置收成 `settingsOf`（只跳一次，多跳只会让「读到哪份」更难说清，读不到就退第一份），
  探老游戏目录收成 `importTargets`（探四个固定老位置、只认里面真有 `versions/` 的、把当前在用的那个排除掉）。
  它**不实现 `LauncherBackend`**：那接口住在 `:ui`，而安卓只依赖 `:core`（`checkLayerBoundaries` 守着不许 import `...platypus.ui`），
  且安卓页面各自 `remember`，没有「Activity 构造往下传」的链路，硬套反而要凭空造一层。
  顺带清掉一笔旧账：`checkPlatformAccess` 在安卓侧原本红着 1 处（`MainActivity` 直调 `LocalFiles` 探目录），
  这段逻辑收进组装根之后一并转绿，安卓豁免从 6 个（含 1 处红）变成 7 个豁免 0 处红——多出来的那一个是组装根本身，
  理由和桌面那五条一样：组装根如果不认识平台层，就没有地方认识了。
- **安卓端也有了系统外壳**（`docs/67` §九.44，对齐 §九.42 里桌面的那一半）。此前 `Intent.ACTION_VIEW` 在安卓界面上写了四份：`AccountPage` 两处内联、`MainActivity` 的 `openGuideUrl`、`UpdateSection` 的 `openInBrowser`；四份里三份用 `runCatching{}.isSuccess` 把失败吞掉 —— 用户点了没反应，界面上什么说法都没有。`ClipboardManager` 也有一份，被十五处调用。`core/contract/system/SystemShell.kt` 早就把这四件事定成接口，桌面侧也有 `DesktopSystemShell`，只是安卓这一半一直空着。现在补上 `androidApp/.../preview/AndroidSystemShell.kt`：`openUrl` 走 `Intent.ACTION_VIEW`、只放行 http / https，`ActivityNotFoundException` 单独接住说「这台设备上没有能打开浏览器的应用」；`copyText` 走 `ClipboardManager`，标签用包名而不是写死的字符串。`openDirectory` / `openFile` 照实返回 `Failed`：`file://` 的 Intent 从 7.0 起抛 `FileUriExposedException`，配 `FileProvider` 为一条路径不值当，界面上对应的按钮早已改成「复制路径」。界面侧只有 `ShellActions.kt` 两个包装 + 两个翻译，`DiagnosticPage.copyToClipboard` 签名不变、十五处调用点一行没改。同时把 `checkSystemShellAccess` 从四条正则扩到七条（新增安卓 `Intent.ACTION_VIEW` / `ClipData.new*` / `setPrimaryClip`，豁免两份实现），并删掉 `checkPlatformAccess` 上那条 `onlyIf` —— 命令行任务名以 `check` 结尾时整条跳过，等于全量判据永远看不到这条检查红。

- **安卓页面不再自己读写盘：六个文件、17 处直连平台层，全部收进 core**（`docs/67` §九.45，`docs/68` 的 M6）。
  `checkPlatformAccess` 的 `allowedFiles` 里安卓占过六条豁免，规则注释自己写着「还没收编的业务动作，归日后逐条删」。
  这些动作本来就该在 core：诊断页数候选目录下有几个 `versions/`、下载页把版本 json 落到 `versions/<id>/<id>.json`、
  启动页把图形后端从 `natives/default` 复制进实例目录、设置页判断用户填的目录在不在。
  界面认识平台层就意味着同一条规则要写两遍——安卓这边已经因此漏过一次：`JvmBridge.findLibJvm` 只认 `lib/` 与 `lib/server/`，
  而桌面侧的运行时目录结构早多了一档 `aarch64/server`。
  现在三个新出口：`GameDirs`（`probe(dir)` 返回 `GameDirProbe(path, exists, versions)`，目录在不在、几个版本、怎么念这一行，
  数法只有一份）、`VersionJsonWriter.write(gameDir, versionId, text)`（下载页与 `VanillaInstaller` 原本各拼一遍文件名，
  现在合成一处；版本号空着与写不进去各给一句人话）、`LocalFiles.writeFrom(InputStream, FsPath)`（流式写入，
  读一半出错先把目标删掉再报 `Failed`，磁盘上不留半截文件；返回写入的字节数，界面直接显示「已放入 …（N 字节）」）。
  另四处改走 core 里早就有、只是安卓没用过的能力：`AndroidGraphicsInstaller.copyTo` 返回**真复制了几个**——
  原来那段 `runCatching{}.getOrDefault(0)` 会把「失败」与「一个都没复制」压成同一个 0，界面上分不出是哪一种；
  `AndroidJavaRuntimeService.libJvmRelativePath` 替掉只认两档的本地实现；`Saves.exists` 替掉界面自己拼 `saves/` 路径；
  `LaunchPlanner.dumpCommandLine` 替掉启动页自己建 `logs/`、自己写文件、自己把令牌换成 `***` 那一整段。
  判据落在构建里：`allowedFiles` 从 13 条删到 7 条，`grep -rn 'platform.fs.LocalFiles' androidApp/src/main/kotlin` 只剩组装根一处。

- **存档页不再把「取消」说成「失败」：两端各四处 `.orThrow()` 清零**（`docs/67` §九.46，`docs/68` 的 M3 第一批）。
  起因是那句「界面层 51 处 / 安卓 105 处把 `Outcome` 又裹回 `runCatching`」—— 先把口径摸清楚才发现数字指的是 `runCatching` 的**出现次数**。
  逐个读被包函数的签名（`Saves.scan` / `Saves.backups` / `JunkCleaner.scan` / `PackOrder.readKeys` / `PackOrder.sort` /
  `AndroidGraphicsCatalog.renderersOn` / `FabricInstaller.listLoaders`）后确认：绝大多数包的是「不抛也不返 `Outcome`」的纯读函数，
  迁移过去反而要在 core 里凭空造一批不会失败的 `Outcome`。真正把三态翻回两态的只有 **11 处 `orThrow`**。
  第一批做存档链路：桌面 `ui/SavesPanel.kt` 与安卓 `preview/SavesScreen.kt` 的备份 / 删除 / 还原 / 导入四个动作，
  原来都是 `Saves.xxx(...).orThrow()` 被外层 `catch` 接住 —— 用户点取消，屏幕上出现的是一句红字，和「磁盘写不进去」长得一模一样。
  现在 `runAction` 的 block 直接给 `Outcome<String>`，四个动作换成 `.map { … }`，三态压成一句话的活抽成两端各一份 `savesActionText`：
  `Ok` 原样、`Failed` 走既有的 `describeFailure(message, hint)`、`Cancelled` 说「操作被取消了，列表已刷新。」
  安卓导入段那处裸字符串提前返回也改成 `Outcome.Failed(FailureReason(stage = "导入存档包", …))`，带上「换一个文件再试」的下一步。
  两端各补一套 `SavesActionTextTest` 六例，其中一例专门钉「取消那句话里不含『失败』『错误』」。

- **陶瓦联机那两处 `orThrowWithHint` 也清零了：界面层的 `Outcome` 不再被翻回异常**（`docs/67` §九.47，`docs/68` 的 M3 第二批）。
  `TerracottaInstaller.ensure` 在 core 里本来就是三态（返回 `Outcome<FsPath>`，`STAGE_INSTALL = "安装陶瓦"`），
  界面却用 `.orThrowWithHint()` 把它翻回异常、再被 `run` 的 `catch (e: Exception)` 接住 —— 用户点了取消，屏幕上出现的仍是「操作失败：…」。
  现在 `run(label, block: suspend () -> Outcome<String>)`，三态压成一句话的活抽成 `terracottaActionText`：
  `Ok` 原样、`Failed` 走 `describeFailure(message, hint)`、`Cancelled` 说「操作被取消了，陶瓦那边没动。」
  这一步有两处不能照抄存档页：① 存档页的 `runAction` 把整块包进 `withContext(Dispatchers.IO)`，陶瓦这六个动作里要写 Compose 状态，包进 IO 就是跨线程改状态，所以 `run` 不包、由各块自己圈；
  ② 装与更新两步不写成 `.map { … }`，因为 `map` 的 transform 是 `(T) -> R`，在里面改状态等于借 map 干 `when` 的活，展开成 `when` 三支更直白。
  新增 `TerracottaActionTextTest` 六例，与 `SavesActionTextTest` 同构。至此 `ui/src/jvmMain` 与 `androidApp/src/main` 里
  `.orThrow()` / `.orThrowWithHint()` 的**实际调用一处不剩**，只剩四行 KDoc 在讲历史。

### 校验

- 2026-12-01 陶瓦链路 `Outcome` 收编实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 1m 16s`。
  用例：**164 套 1894 例，0 失败 0 错误 0 跳过**（上一轮 163 套 1888 例；多的 1 套 6 例就是 `TerracottaActionTextTest`）。
  红绿实测：把 `terracottaActionText` 的取消分支临时改成 `"操作失败：已取消"`，`:ui:jvmTest --tests *TerracottaActionTextTest*` → `exit:1`、
  `TerracottaActionTextTest[jvm] > 取消不能说成失败[jvm] FAILED`（日志 `_tmp_tcred.log`）；改回原文案后同一条命令 `exit:0`（`_tmp_tcgreen.log`）。
  清理判据：`grep -rn 'orThrow' ui/src/jvmMain androidApp/src/main --include=*.kt` → 只剩 4 行，全是 KDoc 里的历史说明
  （`SavesPanel.kt:140`、`TerracottaSection.kt:143`、`TerracottaSection.kt:496`、`SavesScreen.kt:154`），没有一处是调用。

- 2026-12-01 存档链路 `Outcome` 收编实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 23s`。
  用例：**163 套 1888 例，0 失败 0 错误 0 跳过**（上一轮 161 套 1876 例；多的 2 套 12 例就是两端那两套 `SavesActionTextTest`）。
  红绿实测：把桌面 `savesActionText` 的取消分支临时改成 `"操作失败：已取消"`，`:ui:jvmTest --tests *SavesActionTextTest*` → `exit:1`、
  `SavesActionTextTest[jvm] > 取消不能说成失败[jvm] FAILED`（日志 `_tmp_b4red.log`）；改回原文案后同一条命令 `exit:0`（`_tmp_b4green.log`）。
  清理判据：`grep -rn 'orThrow' androidApp/src/main/kotlin` → 只剩 `SavesScreen.kt:154` 的 KDoc 一处；`ui/src/jvmMain` 只剩
  `TerracottaSection.kt`（1 行 import + 2 处 `orThrowWithHint` 调用）与 `SavesPanel.kt:140` 的 KDoc —— 存档这四个动作在两端的 `.orThrow()` 是 0 处。

- 2026-12-01 安卓页面读写盘收编实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 37s`。
  用例：**core 137 套 1703 例 + ui 20 套 149 例 + 安卓 4 套 24 例 = 161 类 1876 例，0 失败 0 错误**（上一轮 159 类 1854 例；
  多的 2 套 22 例是 `GameDirsTest` 六例、`VersionJsonWriterTest` 五例，以及 `AndroidJavaRuntimeServiceTest` 追加的五例、`AndroidGraphicsTest` 追加的六例）。
  新增的判据都钉在「失败之后留下了什么」上，而不只是「成功时返回值对不对」：`saveLibrary` 那例故意传一个读到一半抛 `IOException` 的 `InputStream`，
  断言返回 `Failed` 且目标路径不存在——这半截文件是上一版 `openOutputStream?.use { copyTo }` 真的会留下的东西。
  `copyTo` 那例断言不覆盖目标已有文件（目标先写 7，复制完首字节仍是 7），因为它的调用点是「补图形后端」，目标已存在时重写只会让用户改过的文件白改。
  `VersionJsonWriter` 那例把返回路径与 `VersionResolver.jsonFile` 的算法对齐——两处各算一遍路径是这一批正在消掉的东西，测的就是它们还是同一个。
  `[platform]` 报「端上只认 core/contract，直接调平台层的只剩双轨互转与 7 个登记在案的文件」，安卓从六条减到一条（只剩组装根 `AndroidServices.kt`）；
  其余十二条机器检查同轮全绿。

- 2026-12-01 安卓系统外壳实跑：`gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 31s`。用例：**core 135 套 1681 例 + ui 20 套 149 例 + 安卓 4 套 24 例 = 159 类 1854 例，0 失败 0 错误**（比上一轮多的 1 套 7 例是 `ShellActionsTest`：成功时用调用点给的句子、失败时用契约给的原因而不是调用点那句、没有下一步提示时不留空壳空格、提示是空串也不当成有内容、取消也要有话说、只在失败时说话时成功返回空、一句原因加一句下一步）。
  `AndroidSystemShell` 本身没写单测：`androidApp/build.gradle.kts` 的注释写明 android.* 在单测里是「未实现就抛」的桩，不为写测试去开 `returnDefaultValues`，所以只测不碰 `Context` 的纯函数。
  这一轮 `[platform]` 真的在 `check` 里跑了（上一轮还得单独拎出来跑）：`checkPlatformAccess` 上那条 `onlyIf` 已删，输出「端上只认 core/contract，直接调平台层的只剩双轨互转与 13 个登记在案的文件」；`[shell]` 报「端上没人自己调桌面壳、AWT 剪贴板、安卓 Intent 与系统剪贴板，系统外壳只有两份实现」。

- 2026-12-01 安卓组装根实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL`。
  十三条机器检查同轮全绿；其中 `[platform]` 单独拎出来跑（`gradle.bat checkPlatformAccess`，它挂在 `check` 上时会被 `:core:check` 顺带跳过）
  报「端上只认 core/contract，直接调平台层的只剩双轨互转与 13 个登记在案的文件」，安卓那 1 处红清零。
  用例：**core 135 套 1681 例 + ui 20 套 149 例 + 安卓 3 套 17 例 = 158 类 1847 例，0 失败 0 错误**（比上一轮多的 1 套 8 例是 `AndroidServicesTest`：
  四个配置文件同目录且名字不撞、显式游戏目录优先于默认、设置里写了别的目录才跳第二次、那格空着就不跳、指的正是自己也不跳、
  只认里面真有 `versions/` 的老位置、当前在用的那个不列出来）。这八例一律传显式目录，不调 `AndroidServices.gameRoot()`——
  那条要读 `Environment.getExternalStorageDirectory()`，本机单元测试拿不到。
  判据不靠感觉：`grep -rn "object .*Services" androidApp/src/main/kotlin` 唯一命中 `AndroidServices.kt:46`；
  页面里 `Json.*Repository(` 0 处（只剩组装根内 5 处装配）。
- 2026-12-01 资源包顺序 / 数据包复核实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 36s`，
  十三条机器检查同轮全绿（`[contract]`、`[cancel]`、`[layout]`、`[donate]` 5 条、`[engine]`、`[imports]` 白名单 8 处、`[pick]`、`[globals]` 6 处、`[layer]`、`[notice]` 6 条、`[process]`、`[console]`、`[shell]`）。
  用例：**core 135 套 1681 例 + ui 20 套 149 例 + 安卓 2 套 9 例 = 157 类 1839 例，0 失败 0 错误**（比上一轮多的 2 套 6 例是 `PackOrderTest` 二十一例、`ReorderTest` 四例；
  上一轮 155 类 1813 例）。
  排序与写盘都按纯函数测：`PackOrderTest` 覆盖引号内逗号不切、残缺输入返回空、内置包置前、认不出的键原样留、无变化不写盘、`incompatibleResourcePacks` 跟着重排、
  以及「界面从上到下 b / a 时，写进盘里的数组是 `[file/a.zip, file/b.zip]`」这条最容易写反的期望；`ReorderTest` 覆盖取最近行、平手取先见的、空表没有落点。
- 2026-12-01 启动参数分离 / 服务端在线玩家实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 43s`，
  十三条机器检查同轮全绿（`[contract]` 15 个文件、`[cancel]`、`[layout]`、`[donate]` 5 条、`[engine]`、`[imports]` 白名单 8 处、`[pick]`、
  `[globals]` 6 处、`[layer]`、`[notice]` 6 条、`[process]`、`[console]`、`[shell]`）。
  用例：**core 134 套 1659 例 + ui 19 套 145 例 + 安卓 2 套 9 例 = 155 类 1813 例，0 失败 0 错误**（比上一轮多的 2 套 19 例是 `ServerOnlineTest` 九例、`ServerKickNoticeTest` 五例，
  以及 `InstanceEditsTest` 与 `LaunchPlannerTest` 里补的几例）。
  两栏参数分开了，判据落在拼装顺序上而不只是「字段存下来了」：`LaunchPlannerTest` 断言实例里的游戏参数进游戏参数位、不进 JVM 那一串，
  本次临时带的排在实例设置之后；`InstanceEdits` 那一侧断言「不传 `gameArgsText` 时原值不变」——这条最容易漏，写反就是老界面上每保存一次都把游戏参数清空。
  回执解析的判据都从一个真实回执字符串进：`There are 2 of a max of 20 players online` 与老版 `2/20` 都要认，中间那个空格第一版写成了必需，老版整条认不出、测试当场红，改成可选才过；
  另有两例把「服务端没回执」与「回执看不懂」分别钉住，这两种在界面上要说不同的话，合并成一种就是让用户去关一个根本没坏的东西。
- 2026-12-01 i18n 地基实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，`BUILD SUCCESSFUL in 47s`，
  十三条机器检查同轮全绿（`[contract]` 15 个文件、`[cancel]`、`[layout]`、`[donate]` 5 条、`[engine]`、`[imports]` 白名单 8 处、`[pick]`、
  `[globals]` 6 处、`[layer]`、`[notice]` 6 条、`[process]`、`[console]`、`[shell]`）。
  用例：**core 133 套 1645 例 + ui 18 套 140 例 + 安卓 2 套 9 例 = 153 类 1794 例，0 失败 0 错误**（比上一轮多的 2 套 16 例是 `LauncherLanguageTest` 九例、`UiStringsTest` 四例、`NavigationTest` 两例、`ShortcutsTest` 一例）。
  语料侧的判据不在这一轮：六千条中文串一条没动，改的是「导航层的话从哪来」——`Page` / `SubTab` / `UiMode` 上的 `label: String` 换成 `textKey: UiText`，
  渲染时经 `LocalUiStrings` 查表。这条换法的好处在编译期：`UiStrings` 用的是 `when (key)` 而非 `else` 兜底，加键不加翻译直接红。
  一处过程记录：`:ui:compileTestKotlinJvm` 第一次跑出 22 条 `e: `，全是测试里旧的 `label` / `SHORTCUT_HINTS` / `goLabelOf(target)` 引用 ——
  测试原本直接断言「启动」「帮助」这些中文字面量，改成查表后断言的是「同一份文案表给出的字」，顺序仍被钉住，但不跟某一国文字绑死。
- 2026-12-01 安装失败回滚 / 加载器稳定版筛选 / 快照与远古版本实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，
  十三条机器检查同轮全绿（`[contract]` 15 个文件、`[cancel]`、`[layout]`、`[donate]` 5 条、`[engine]`、`[imports]` 白名单 8 处、`[pick]`、
  `[globals]` 6 处、`[layer]`、`[notice]` 6 条、`[process]`、`[console]`、`[shell]`）。
  用例：**core 131 套 1632 例 + ui 18 套 137 例 + 安卓 2 套 9 例 = 151 类 1778 例，0 失败 0 错误**（比账号加密那轮多的 9 例是 `OneClickInstallRollbackTest` 五例与 `VersionMetaTest` 四例）。
  共享层动了（`VersionScope` / `VersionType` 在 core、`OneClickInstaller` 的清理也在 core），三条线同轮都过；`releases()` 本身没动，六个老调用点与既有断言一条没改。
  回滚那五例里有一例是直接调 `removeVersionDirsCreatedByInstall` 传 `preexistingVersionIds = setOf("1.20.1")`，断言 1.20.1 目录与它的存档文件仍在、新建的那个被删干净；
  另有一例专门验证「版本号传空时不会把整个 `versions/` 当成版本目录删掉」——这条是清理逻辑最容易写错的地方，写错一次就是删光用户所有实例。
- 2026-12-01 账号令牌加密与诊断包脱敏实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，
  十三条机器检查同轮全绿（`[contract]` 15 个文件、`[cancel]`、`[layout]`、`[donate]` 5 条、`[engine]`、`[imports]` 白名单 8 处、`[pick]`、
  `[globals]` 6 处、`[layer]`、`[notice]` 6 条、`[process]`、`[console]`、`[shell]`）。
  用例：**core 130 套 1623 例 + ui 18 套 137 例 + 安卓 2 套 9 例 = 150 类 1769 例，0 失败 0 错误**（比整合包那轮多的 6 例是账号仓库 5 例与诊断包 1 例）。
  新增的 `LocalSecrets` 放在 `platform/crypto/`（`[engine]` 那条规则管不到它，也不会被契约层的平台类型禁令误伤）；账号仓库只动了读写两个私有函数，`save` / `remove` / 排序 / 字段校验一条没改。
  脱敏那一例是造一份正文里带 `Bearer`、JSON `refreshToken`、`access_token=`、JWT 三段、`sealed:` 密文的日志，断言六个串一个都没留下、`<token>` 出现、普通行没被误伤。
- 2026-12-01 整合包 FTB / Technic 来源实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，
  十三条机器检查同轮全绿（`[contract]` 15 个文件、`[cancel]`、`[layout]`、`[donate]` 5 条、`[engine]`、`[imports]` 白名单 8 处、`[pick]`、
  `[globals]` 6 处、`[layer]`、`[notice]` 6 条、`[process]`、`[console]`、`[shell]`）。
  用例：**core 130 套 1617 例 + ui 18 套 137 例 + 安卓 2 套 9 例 = 150 类 1763 例，0 失败 0 错误**（比缺件补齐那轮多的 28 例是 `RemoteModpackSourceTest` 与 `EndpointsTest` 补的）。
  共享层动了（新增 `FtbModpacks` / `TechnicModpacks` / `ModpackRemote`，`ModpackMeta` 抽出路径归一，`Endpoints` 加六台主机都在 core），三条线同轮都过。
  两个来源的清单都是**按真实响应写的**：FTB 那 95 个 id 逐个拉详情、1026 个文件的样例核过 `path`+`name` 拼法；Technic 的 9 个包与 `recommended`/`latest`/`builds` 三者不一致的情形都覆盖到了。
  平台侧不一致的地方在读取处兜住，不散到调用点：加载器按 `types == modloader` 读（同一个包内会从 NeoForge 换成 Forge）、
  版本取 `maxByOrNull { released }`（列表是由旧到新，取末项不等于取最新）、`clientonly` 不当「客户端不需要」（语义相反，只有 `serveronly` 才跳过）。
- 2026-12-01 整合包缺件补齐实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，
  十三条机器检查同轮全绿（`[contract]` 15 个文件、`[cancel]`、`[layout]`、`[donate]` 5 条、`[engine]`、`[imports]` 白名单 8 处、`[pick]`、
  `[globals]` 6 处、`[layer]`、`[notice]` 6 条、`[process]`、`[console]`、`[shell]`）。
  用例：**core 129 套 1589 例 + ui 18 套 137 例 + 安卓 2 套 9 例 = 149 类 1735 例，0 失败 0 错误**（比拖拽那轮多的 5 例是 `ModpackRepairTest` 四例加 `NoticesTest` 一例）。
  共享层动了（`ModpackFileIssue` 加字段、`ModpackDownloadItems` 抽出、`ModpackRepair` 新增都在 core），桌面线、移动线、以及只编译不测的 `app-desktop` 同轮都过。
  `ModpackRepair` 的下载器做成可注入参数只是为了单测不必起桩服务器，生产调用点一律走默认值 `HttpDownloader()`。
- 2026-11-30 拖拽安装实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest` → `exit:0`，0 条 `e: `，
  十三条机器检查同轮全绿（`[contract]` 15 个文件、`[cancel]`、`[layout]`、`[donate]` 5 条、`[engine]`、`[imports]` 白名单 8 处、`[pick]`、
  `[globals]` 6 处、`[layer]`、`[notice]` 6 条、`[process]`、`[console]`、`[shell]`）。
  用例：**core 128 套 1585 例 + ui 18 套 136 例 + 安卓 2 套 9 例 = 148 类 1730 例，0 失败 0 错误**（ui 比 D4 那轮多的 5 例就是 `DndTest`）。
  本次只动了 ui 层并新增 `DnD.kt` 一个文件，core 的业务代码没碰，共享层零改动。
- 2026-11-29 下载失败分类与文案归一实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `exit:0`，
  十三条机器检查同轮全绿（`[contract]` 15 个文件、`[cancel]`、`[layout]`、`[donate]` 5 条、`[engine]`、`[imports]` 白名单 8 处、`[pick]`、
  `[globals]` 6 处、`[layer]`、`[notice]` 6 条、`[process]`、`[console]`、`[shell]`）。
  用例：**core 125 套 1533 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 144 类 1673 例，0 失败 0 错误**（core 比上一轮多的 9 例就是 `DownloadFailureTextTest`）。
  共享层动了（`DownloadFailure` 与 `DownloadFailureText` 都在 core），桌面线、移动线、以及只编译不测的 `app-desktop` 同轮都过。
  改文案没破既有断言：`HttpDownloaderTest` 断言 `reason` 含「404」与「sha1」、`ModpackVerifierTest` 断言含「sha1」，两处都保留。
- 2026-11-29 六处移除补两段式确认实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `exit:0`，
  十三条机器检查同轮全绿（`[contract]` 15 个文件、`[cancel]`、`[layout]`、`[donate]` 5 条、`[engine]`、`[imports]` 白名单 8 处、`[pick]`、
  `[globals]` 6 处、`[layer]`、`[notice]` 6 条、`[process]`、`[console]`、`[shell]`）。
  用例：**core 124 套 1524 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 143 类 1664 例，0 失败 0 错误**（core 比上一轮多的 6 例就是 `ConfirmArmTest`）。
  共享层动了（`ConfirmArm` 在 core）、桌面线与移动线同轮都编译过，安卓那两处按钮也在这轮的 `compileDebugKotlin` 里。
- 2026-11-29 服务端控制台搬进 core 实跑：
  `gradle.bat --no-daemon :core:check :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `exit:0`，
  十三条机器检查同轮全绿：`[contract]` 15 个文件、`[cancel]`、`[layout]`、`[donate]` 5 条、`[engine]`、`[imports]` 白名单 8 处、`[pick]`、
  `[globals]` 6 处（含新登记的三条 `ServerRuntime.pinned` / `ServerRuntime.rcon` / `ServerRuntime.running`）、`[layer]`、
  `[notice]` 6 条、`[process]`、`[console]`、`[shell]`。
  用例：**core 123 套 1518 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 142 类 1658 例，0 失败 0 错误**。
  两条新检查各自的红绿都单独验过：`checkServerConsoleSplit` 正常态打印「[console] 检查通过：服务端控制台界面文件只剩 Composable」，
  临时往界面文件尾插一行 `MutableStateFlow(0)` 后变 `exit:1` 并报「服务端控制台的界面文件里有 1 处跑逻辑」，探针已删；
  `checkLayerBoundaries` 删掉旧豁免后仍是 `[layer] 检查通过：桌面线与移动线互不引用，界面层一处长任务作用域都没有`（豁免名单已清空，判据从「1 处 + 1 豁免」变成 0 处）。
  共享层动了（`ServerRuntime` 在 core），桌面线与移动线同轮都编译过。

  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :checkEngineBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、五条机器检查同轮跑完（`[contract] 检查通过：13 个文件`、`[layer]`、`[cancel]`、`[process]`、`[engine]`）。
  用例：**core 123 套 1518 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 142 类 1658 例，0 失败 0 错误**（三个结果目录 `grep -rl '<failure|<error'` 均空）。
  比上一轮多的 2 例是 `ServerInstallerTest` 新增的两条失败用例。共享层动了（`ServerInstaller` 在 core），桌面线与移动线同轮都编译过。
- 2026-11-28 远程整合包改返回值实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :checkEngineBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、五条机器检查同轮跑完（`[contract] 检查通过：13 个文件`、`[layer]`、`[cancel]`、`[process]`、`[engine]`）。
  用例：**core 123 套 1516 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 142 类 1656 例，0 失败 0 错误**（三个结果目录 `grep -rl '<failure|<error'` 均空）。
  比上一轮多的 2 例是 `ModpackBrowserTest` 新增的两条失败用例。共享层动了，桌面线与移动线同轮都编译过。
- 2026-11-27 整合包导入改返回值实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :checkEngineBoundaries :checkPlatformAccess :checkDonateLinks :checkNoticeCredits :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、八条机器检查同轮跑完：`[contract] 检查通过：13 个文件`、`[layer]`、`[cancel]`、`[process]`、`[engine]`、`[platform] ... 10 个登记在案的文件`、`[donate] 5 条打赏入口在册`、`[notice] 6 条设计参考`。
  用例：**core 123 套 1514 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 142 类 1654 例，0 失败 0 错误**（三个结果目录 `grep -rl '<failure|<error'` 均空）。
  比上一轮多的 6 例是新增的 `ModpackStepTest`；第一轮跑的时候它里面「除完成外不与 InstallStep 撞名」那条是红的 ——
  真实撞名是 `VERIFYING("核对包内文件")` 之外 `DONE("完成")` 两边都叫「完成」，那条断言改成排除 `DONE` 后转绿，
  这条红过的经验留在测试注释里：`DONE` 只是终点标记，失败永远不会记在它上面。
  判据：`grep -rn 'ModpackImportException' --include=*.kt .` 零命中（旧异常类已删）。
- 2026-11-27 一键安装改返回值实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :checkEngineBoundaries :checkPlatformAccess :checkDonateLinks :checkNoticeCredits :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、八条机器检查同轮跑完：`[contract] 检查通过：13 个文件`、`[layer]`、`[cancel]`、`[process]`、`[engine]`、`[platform] ... 10 个登记在案的文件`、`[donate] 5 条打赏入口在册`、`[notice] 6 条设计参考`。
  用例：**core 122 套 1508 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 141 类 1648 例，0 失败 0 错误**（三个结果目录 `grep -rl '<failure|<error'` 均空）。
  比上一轮多的 4 例是新增的 `InstallStepTest`（步骤名往返 4 条）；另外这一轮第一次编译时 `core` 只报 `ModpackImporter.kt` 一处漏改（它也调 `OneClickInstaller.install`），补完 `ecols=0`。
  判据：`grep -rn 'InstallStepException' --include=*.kt .` 零命中（旧异常类已删，只剩一句 KDoc 提过它的历史）。
- 2026-11-27 账号存取改返回值实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :checkEngineBoundaries :checkPlatformAccess :checkDonateLinks :checkNoticeCredits :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、八条机器检查同轮跑完：`[contract] 检查通过：13 个文件`、`[layer]`、`[cancel]`、`[process]`、`[engine]`、`[platform] ... 10 个登记在案的文件`、`[donate] 5 条打赏入口在册`、`[notice] 6 条设计参考`。
  用例：**core 121 套 1504 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 140 类 1644 例，0 失败 0 错误**（三个结果目录 `grep -rl '<failure|<error'` 均空）。
  比上一轮多的 2 例是 `AccountStoreTest` 新加的 `写不进盘时如实说而不是假装存上了`，以及原来两例 `require` 断言改成的终态断言。
- 2026-11-26 检查更新改返回值实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :checkEngineBoundaries :checkPlatformAccess :checkDonateLinks :checkNoticeCredits :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、八条机器检查同轮跑完：`[contract] 检查通过：13 个文件`、`[layer]`、`[cancel]`、`[process]`、`[engine]`、`[platform] ... 10 个登记在案的文件`、`[donate] 5 条打赏入口在册`、`[notice] 6 条设计参考`。
  用例：**core 121 套 1502 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 140 类 1642 例，0 失败 0 错误**（三个结果目录 `grep -rl '<failure|<error'` 均空）。
  比上一轮多的 3 例是新加的 `reasonOfStatus` 三条：404 说地址不对、403/429 说被限流、其它状态码指到发布页。
  判据：`grep -rn 'fun reasonOf\|fun updateReasonOf' --include='*.kt' ui androidApp` 零命中（旧的两个「异常转文案」函数已删，换成收 FailureReason 的 `describe`）。
- 2026-11-26 包类搜索/安装与启用停用改返回值实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :checkEngineBoundaries :checkPlatformAccess :checkDonateLinks :checkNoticeCredits :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、八条机器检查同轮跑完：`[contract] 检查通过：13 个文件`、`[layer]`、`[cancel]`、`[process]`、`[engine]`、`[platform] ... 10 个登记在案的文件`、`[donate] 5 条打赏入口在册`、`[notice] 6 条设计参考`。
  用例：**core 121 套 1499 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 140 类 1639 例，0 失败 0 错误**（三个结果目录 `grep -rl '<failure|<error'` 均空）。
  四个测试文件跟着改成先拆 `Outcome` 再断言（`PackFileOpsTest` / `ModFileOpsTest` / `ComponentInventoryTest` / `ModUpdateE2e`），
  原先 `assertFailsWith<IOException>` 的五条改成断言 `Outcome.Failed` 并核对 `reason.message`，断言个数一条没减。
- 2026-11-26 契约层反向 import 检查实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :checkEngineBoundaries :checkPlatformAccess :checkDonateLinks :checkNoticeCredits :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、八条机器检查同轮跑完，其中 `[contract] 检查通过：13 个文件`（现役契约文件里本来就零处反向 import，所以加规则当轮不改一行代码）。
  用例：**core 121 套 1499 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 140 类 1639 例，0 失败 0 错误**。
  探针双向验过：插一行反向 import → `exit:1` 并点出 `Outcome.kt:3`；还原 → `exit:0`。
- 2026-11-26 四个加载器安装器改返回值实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :checkEngineBoundaries :checkPlatformAccess :checkDonateLinks :checkNoticeCredits :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、八条机器检查同轮跑完：`[contract] 检查通过：13 个文件`、`[layer]`、`[cancel]`、`[process]`、`[engine]`、`[platform] ... 10 个登记在案的文件`、`[donate] 5 条打赏入口在册`、`[notice] 6 条设计参考`。
  用例：**core 121 套 1499 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 140 类 1639 例，0 失败 0 错误**。
  判据：`grep -rn 'FabricInstallException|QuiltInstallException|ForgeInstallException|NeoForgeInstallException' --include='*.kt' .` 只剩三处说明性 KDoc（讲「以前是这么抛的」），代码里零引用。
- 2026-11-25 端上收口与 `checkPlatformAccess` 挂进 check 实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :checkEngineBoundaries :checkPlatformAccess :checkDonateLinks :checkNoticeCredits :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、八条机器检查同轮跑完：`[contract] 检查通过：13 个文件`、`[layer]`、`[cancel]`、`[process]`、`[engine]`、`[platform] 检查通过：端上只认 core/contract，直接调平台层的只剩双轨互转与 10 个登记在案的文件`、`[donate] 5 条打赏入口在册`、`[notice] 6 条设计参考`，`BUILD SUCCESSFUL in 41s`。
  用例：**core 121 套 1498 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 140 类 1638 例，0 失败 0 错误**。
  探针：往 `ui/ToolboxPage.kt` 插一行 `import io.github.huang404yan.platypus.core.platform.fs.LocalFiles`，`checkPlatformAccess` 立刻红并点出 `ToolboxPage.kt:4`，随后已还原。
- 2026-11-25 配置文件名收口与端上越界检查修正实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :checkEngineBoundaries :checkDonateLinks :checkNoticeCredits :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、七条机器检查同轮跑完：`[contract] 检查通过：13 个文件`、`[layer]`、`[cancel]`、`[process]`、`[engine]`、`[donate] 5 条打赏入口在册`、`[notice] 6 条设计参考`，`BUILD SUCCESSFUL in 15s`。
  用例：**core 120 套 1485 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 139 类 1625 例，0 失败 0 错误**。
- 2026-11-25 第四批（剩下十个包 + 两端调用点）与 `checkEngineBoundaries` 实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、十条机器检查同轮跑完：`[contract] 检查通过：12 个文件`、`[layer]`、`[cancel]`、`[process]`、`[engine] 检查通过：core 里自己 new File 的地方只有 platform 一处`，`BUILD SUCCESSFUL in 37s`。
  用例：**core 118 套 1452 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 137 类 1592 例，0 失败 0 错误**。
  判据：`core/src/main` 的 `import java.io.File` 从 32 行 / 27 个文件降到 **5 行 / 5 个文件**，
  全在 `platform/`（`LocalFiles` `AtomicFiles` `PathCompare` `FilePaths` `JvmProcess`）；`grep -rn 'File(' core/src/main` 只剩 `JvmProcess.kt:119` 一处。
  探针：往 `core/modpack/ModpackExport.kt` 里塞一行 `private val PROBE = File("x")`，`checkEngineBoundaries` 立刻红并点出 `ModpackExport.kt:4`，随后已还原。
  顺带修的真问题：`LocalFiles.makeDirs` 原来走 `File.mkdirs()`，两个线程同时建同一棵树时后到的那个拿到 false、被判成「建不出目录」——下载器十几个协程同时往同一个 `assets/objects/xx` 里写时会偶发 `file-N.bin.part 系统找不到指定的路径`。改成 `Files.createDirectories`（幂等），新增 `ensureDirs` 供并发路径使用，`copy` / `rename` / `openOutput` 也都改走它。
- 2026-11-25 实例这一层换路径类型实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、`[contract] 检查通过：12 个文件`、`[layer] / [cancel] / [process] 检查通过`、`BUILD SUCCESSFUL in 39s`。
  用例：**core 118 套 1452 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 137 类 1592 例，0 失败 0 错误**。
  这一批是纯类型跟进，唯一的行为修正自带用例：`GameLanguageTest` 两条断言原本就写着「写完不该多出空行」，
  改之前一直是红的（`expected [version:3955, fov:0.0, lang:ja_jp] but was [version:3955, fov:0.0, , lang:ja_jp, ]`），
  改的是 `GameOptions.writeLang` 的实现，断言一个字没改。
  判据：`core/src/main` 的 `import java.io.File` 从 61 行 / 56 个文件降到 **32 行 / 27 个文件**；
  `instance/` 从 17 个文件降到 **0**（包里还剩 25 处 `File(` 字面构造，都在与 `java.io.File` 打交道的边界上，
  不是 import）。
- 2026-11-25 版本规划与安装器换路径类型实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、`[contract] 检查通过：12 个文件`、`[layer] / [cancel] / [process] 检查通过`、`BUILD SUCCESSFUL in 33s`。
  用例：**core 118 套 1452 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 137 类 1592 例，0 失败 0 错误**（与前两批同数）。
  这一批同样没加新用例：改的是签名与实现，既有断言一条未放宽 —— `QuiltInstallerTest` 的 371 行变更全是
  `File` → `FsPath` 的类型跟进，断言逻辑没动。
  判据：`version/` 与 `install/` 两个包 `import java.io.File` 从 12 个文件降到 **6 个**
  （`download/Documents` 之类不在本批；剩下的是 `InstallerProcess` 与 `ServerInstaller` 等收 `String` 路径的地方）。
  `core/src/main` 全仓 61 行 / 56 个文件，剩余大头是 `instance` 17、`launch` 10、`runtime` 6，以及 `platform/` 5 与 `contract/` 1（实现层与 KDoc，允许）。
- 2026-11-25 叶子五包换路径类型实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、`[contract] 检查通过：12 个文件`、`[layer] / [cancel] / [process] 检查通过`。
  用例：**core 118 套 1452 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 137 类 1592 例，0 失败 0 错误**（上一批同数）。
  这一批没加新用例 —— 改的是类型与实现，用例数与前一批完全一致正好说明既有断言一条都没被放宽。
  判据：`grep -rn 'import java.io.File' core/src/main --include=*.kt` 在 `saves/` `settings/` `theme/` `search/` `update/`
  五个包 = **0**（要求 0；后三包本来就没有）。`core/src/main` 全仓还剩 88 行，全在 P4 未开的六个大包与 `platform/fs` 自身。
- 2026-11-25 路径越界判断收口实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、`[contract] 检查通过：12 个文件`、`[layer] / [cancel] / [process] 检查通过`。
  用例：**core 118 套 1452 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 137 类 1592 例，0 失败 0 错误**（上一批 136 类 1582 例）。
  增量 = 新增 `PathCompareTest` 10 例。
  判据：`grep -rn 'canonicalPath\|canonicalFile' core/src/main --include=*.kt` 从 18 行降到 **4 行**（要求 ≤6）——
  其中 `JvmFileSystem.kt:285` 是 `resolve()` 自身的实现、`:34` 与 `VersionNames.kt:85` 是解释「为什么不调它」的注释。
- 2026-11-25 写盘原子替换收口实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、`[contract] 检查通过：12 个文件`、`[layer] / [cancel] / [process] 检查通过`。
  用例：**core 117 套 1442 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 136 类 1582 例，0 失败 0 错误**（上一批 133 类 1544 例）。
  增量 = 新增 `AtomicFilesTest` 10 例。
  判据：`grep -rn 'renameTo(' core/src/main --include=*.kt` = **12 行**（要求 ≤13；剩下的 12 行是「还原时旧目录改名并回滚」
  「启用/停用模组改名」「实例 saves 目录搬移」这些**目标必须不存在**的搬移，不是原子写）；
  `grep -rn '"\.tmp"' core/src/main` = **0**（要求 0）。
  一条**明确没测**的：网络盘不支持原子改名时的回退（`AtomicMoveNotSupportedException` 要靠真跨卷或特殊文件系统才触发），
  只在代码里写清楚，要靠真机试。
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :checkProcessBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、`[contract] 检查通过：9 个文件`、`[layer] / [cancel] / [process] 检查通过`、`BUILD SUCCESSFUL in 47s`。
  用例：**core 114 套 1404 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 133 类 1544 例，0 失败 0 错误**（上一批 132 类 1530 例）。
  增量 14 = 新增 `JvmProcessTest` 12 例 + `ServerPortsTest` 净增 2 例（`netstat` 文本解析两例），
  `InstallerProcessTest` 4 例一条未改（只把尾随 lambda 改成具名参数，因为 `run` 多了个 `host` 参数）。
  新增的机器任务双向验过：临时塞 `core/.../core/probe/ProcessProbe.kt`（一行 `ProcessBuilder("cmd", "/c", "dir").start()`）
  → `:checkProcessBoundaries` exit 1 并点名 `ProcessProbe.kt:4`；删掉后恢复 `[process] 检查通过`，目录也一并删了。
- 2026-11-24 陶瓦客户端迁完实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、`[contract] 检查通过：8 个文件`、`[layer] 检查通过`、`[cancel] 检查通过`、`BUILD SUCCESSFUL in 34s`。
  用例：**core 113 套 1390 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 132 类 1530 例，0 失败 0 错误**（上一批 131 类 1515 例）。
  增量 15 = 新增 `TerracottaClientTest` 14 例 + 1 个套；其余测试一条都没改：`TerracottaTest` 那两例只用 `guestPathOf` / `hostPathOf` 两个非 suspend 的内部函数，不受影响。
  期间踩到的一处：`U/ABCD-EFGH-JKLM-NPQR` 格式完全正常，但 34 进制取模 7 不等于 0，真实链路里会被校验位挡下 ——
  测试里当夹具用就红了，改成现算一个合法码（最后一位在字符表里逐个试）。
- 2026-11-24 全仓 HTTP 收口实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、`[contract] 检查通过：8 个文件`、`[layer] 检查通过`、`[cancel] 检查通过`、`BUILD SUCCESSFUL in 43s`。
  用例：**core 112 套 1375 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 131 类 1515 例，0 失败 0 错误**（上一批 131 类 1511 例）。
  增量 4 条是 `JvmHttpTest` 的 `stream` 四条（该文件 14 → 18 例）；`HttpDownloaderTest` 20 例、`SourceProbeTest` 15 例原样全绿。
  `HttpURLConnection` 的分布现在是：`platform/http/JvmHttp.kt` 十处（唯一实现）、三处说明来历的 KDoc
  （`contract/http/Http.kt` / `mods/ModrinthHttp.kt` / `download/SourceProbe.kt`）、
  以及当时还没迁的 core 的 `lan/TerracottaClient.kt`（下一条已迁完）。端上还有 5 个文件
  （`app-desktop/.../desktop/ResumeSmoke.kt` 与 `runtime/MojangJavaRuntimeInstaller.kt`、
  `androidApp/.../preview/` 的 `DiagnosticPage.kt` / `DownloadPage.kt` / `ServerPage.kt`）属于两条线各自的范围，
  按 `docs/67` §五的顺序排在后面。
- 2026-11-24 地基评测第一批（取消保护 + 三个组合子）实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :checkCancellationSafety :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、`[contract] 检查通过：7 个文件`、`[layer] 检查通过`、`[cancel] 检查通过：suspend 里的 catch 都先把取消放行了`、`BUILD SUCCESSFUL in 1m 50s`。
  用例：**core 111 套 1353 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 130 类 1493 例，0 失败 0 错误**（上一批 130 类 1490 例）。
  增量来自 `OutcomeTest` 的 3 条新用例（`orThrow` / `orThrowWithHint` / `orEmpty`），该文件现 9 例。
  新任务双向验过：无探针时通过；塞一个无保护的 `suspend fun` 探针后 exit:1、报「有 1 处 catch 会吞掉取消：CancelProbe.kt:10」，
  同一文件里已保护的 `fine()` 未被点名（说明判据不是「见到 catch 就红」）。探针已删。
  扫描口径：`core/src/main/**/*.kt` 里 132 处 `catch` 中已无「suspend 上下文 + 吞取消」的组合；`ui` / `androidApp` 的 52 处仍在扫描范围外，等各自阶段迁入。
- 2026-11-23 阶段 3 第三条链路（陶瓦安装）+ 实例分配器 + 安卓首批单测实跑：
  `gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :checkLayerBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`
  → `exit:0`、0 条 `e: `、`[contract] 检查通过：7 个文件`、`[layer] 检查通过`、`BUILD SUCCESSFUL in 15s`。
  用例：**core 111 套 1350 例 + ui 17 套 131 例 + 安卓 2 套 9 例 = 130 类 1490 例，0 失败 0 错误**（上一批 128 类 1481 例）。
  增量来自三处：`InstanceAllocatorTest` 8 例、`TerracottaReleaseTest` +2 例（现 17 例）、安卓 `FormatBytesTest` 5 例 + `DescribeCleanTest` 4 例。
  **安卓测试第一次跑起来**：`:androidApp:testDebugUnitTest` 此前从未被调用过，`androidApp/build.gradle.kts` 里连 `testImplementation` 都没有；
  现在 `androidApp/build/test-results/testDebugUnitTest` 下两个 XML、`grep -l '<failure\|<error'` 无命中。
  判据 grep：`InstanceDuplicator` 的四个分配函数除 `InstanceAllocator.kt` 自身外零命中（`stripCopySuffix` 仍被 `InstanceScanner` 用于读取侧正则反解，不在判据内）。
  `:androidApp:testDebugUnitTest` 不会自动挂在 `:androidApp:check` 之外的任务上，日常判据里要显式带上；`checkLayerBoundaries` 是根项目任务，写成 `:core:checkLayerBoundaries` 会报 `Task not found`。
- 2026-11-23 模块边界任务实跑：`gradle.bat --no-daemon :core:check` → `BUILD SUCCESSFUL in 18s`、打印 `[layer] 检查通过：桌面线与移动线互不引用，长任务作用域只有豁免的那一处`（同一次还把 `[contract] 检查通过：7 个文件` 一起跑了）。
  三条方向的基线实测全 0：桌面（`ui/src`、`app-desktop/src`）import `...platypus.launcher.` = 0、`^import android\.` = 0；安卓 import `...platypus.ui.` / `...platypus.desktop.` = 0；core import 三个界面包 = 0、`androidx.*` = 0。
  `CoroutineScope(SupervisorJob` 全仓 3 处：`ui/.../ui/ServerConsole.kt:110`（豁免）、`app-desktop/.../desktop/runtime/DesktopGameRuntime.kt:44`、`core/.../core/task/DefaultTaskRunner.kt:39`（唯一的 runner）。
  探针双向验过：`BoundaryProbe.kt`（`import android.os.Bundle` + `import ...launcher.preview.MainActivity`）→ exit 1、报「模块边界被破坏（2 处）」并两处点名；`ScopeProbe.kt`（`private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)`）→ exit 1、报「（1 处）」；两个探针删掉后 `ls` 复核不存在、任务恢复通过。
  挂载验过 `--dry-run`：`:core:check`、`:ui:check`、`:app-desktop:check`、`:androidApp:check` 的依赖图里都有 `:checkLayerBoundaries`（各 `grep -c` = 1）。
  全量判据复跑：`:core:test :ui:jvmTest :core:checkContractBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 13s`、0 条 `e: `、全量 **127 个类 1471 个用例 0 失败**（core 110 类 1340 例 + ui 17 类 131 例，与本条无关、数字未变）。
- 2026-11-23 阶段 3 第二条链路（清理垃圾）实跑：`gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 38s`、0 条 `e: `、`[contract] 检查通过：7 个文件`。
  全量单测 **127 个类 1471 个用例，0 失败 0 错误**（core 110 类 1340 例 + ui 17 类 131 例；比上一条多 1 例，就是新增的「一个都没删成算失败」）。
  两个 XML 逐个数过：`JunkCleanerTest` 由 8 例变 9 例，`ToolboxDescribeTest` 仍 5 例（第二例改断言，不是加例）。
  这次的改动面是 5 个文件（`JunkCleaner.kt` / `ToolboxPage.kt` 桌面 / `ToolboxPage.kt` 安卓 / 两个测试），121 插入 47 删除。
**关于只读文件能不能删**：这条用例在 Windows 上确定走 `Failed`（实测 PowerShell 里 `[System.IO.File]::Delete` 对 `IsReadOnly` 的文件报 `delete=blocked`，文件仍在）；
  别的平台只读照样能删，那时走 `Ok` 分支，断言退化成「删掉了 1 个」，用例不红。
- 2026-11-23 阶段 3 第一条链路（存档）实跑：`gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 27s`、0 条 `e: `、`[contract] 检查通过：7 个文件`。
  全量单测 **127 个类 1470 个用例，0 失败 0 错误**（core 110 类 1339 例 + ui 17 类 131 例，与上一批同数：这一条只换类型的形状，没有新增用例）。
  类目明细没动的证据：`SavesTest` 仍 16 例、`SavesAutoBackupTest` 仍 8 例，两个 XML 的 `tests=` 与改前一致。
  这一次的改动面是 6 个文件（`Saves.kt` / `SavesAutoBackup.kt` / `SavesPanel.kt` / `SavesScreen.kt` / 两个测试），216 插入 82 删除。
：`gradle.bat --no-daemon :core:test :ui:jvmTest :core:checkContractBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 26s`、0 条 `e: `、0 条 `w: `、`[contract] 检查通过：7 个文件`（契约文件从 6 个变 7 个）。
  全量单测 **127 个类 1470 个用例，0 失败 0 错误**（core 110 类 1339 例 + ui 17 类 131 例；阶段 1 之前是 123 类 1426 例）。
- 契约边界任务是双向验过的：临时塞一个 `ProbeViolation.kt`（含 `import java.io.File`、`object`、顶层 `var`）进 `contract/`，任务 exit 1 并逐条点名，删掉后恢复 `检查通过`。
  **它只管「建了以后不许破」**：`contract/` 目录还不存在时放行，否则那一步之前的任何一次构建都会红。
- S6 的两处界面变化只走到编译与单测这一级，没有无头截图证据：`ui` 是 KMP 且只有 `jvmMain`，没有能驱动 Compose 场景的测试源集。
- 安卓 6 处作用域收口后复核：`grep -rc "CoroutineScope(SupervisorJob" androidApp/src/main/kotlin` → **0**（此前 6 处：`DownloadPage.kt:600`、`GraphicsJobs.kt:45`、`InstallJobs.kt:59`·`:177`·`:274`、`JavaJobs.kt:44`）。
  这一条只到编译级 —— 安卓侧**没有任何单测**（`docs/68` 的 M4 还空着），六个 Runner 的行为改动只有 `:androidApp:compileDebugKotlin` 通过这一个证据。
  胶囊清单靠 `App.kt` 里 `TaskCenter.tasks.collectAsState()` 驱动，三件事（槽位、终态、标题）都有 `DefaultTaskRunnerTest` 与 `TaskCenterTest` 共 23 例兜着。
- 2026-11-22 这一批（Esc、5 秒计时、跨目录实例、托盘菜单翻转、无限动画、版本选择器、全部登记、动效只跟界面模式走、重复安装不再覆盖）实跑：
  `:core:test :ui:jvmTest :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :app-desktop:traySmoke` → `BUILD SUCCESSFUL in 17s`、0 条 `e: `；
  全量单测 **121 个类 1407 个用例，0 失败 0 错误**（core 105 类 1287 例 + ui 16 类 120 例；上一版是 119 类 1392 例，这一批多 13 例：`CountdownHoldTest` 5 例、`ShortcutsTest` 1 例、`VersionNamesTest` 2 例、`MotionTest` 5 例）。
- 动效那五条新断言（`MotionTest`，断言名从「勾了少动一点」改成「不留动效」）量的不是「快不快」，是**有没有建动画**：在 `ImageComposeScene` 里把开关关掉、把目标值从 0 推到 1，只推进一帧，读到的必须已经是 1；不关的时候三帧后仍在 0 与 1 之间、十二帧后才到位。另一对断言钉的是「藏起来的层根本不该被组合」（关掉时组合次数为 0），对照那条则把 `visible` 翻成 true，两种模式都必须组出内容 —— 免得前一条是因为写坏了才恒为 0。
- `:app-desktop:traySmoke` → **36 条断言全 PASS / 0 FAIL**（上一版 34 条，新增的两条是托盘菜单翻转）。
- 2026-11-22 删掉「少动一点」那格勾选框之后复跑：`:core:test :ui:jvmTest :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :app-desktop:traySmoke` → `BUILD SUCCESSFUL in 37s`、0 条 `e: `，
  全量单测仍是 **121 个类 1407 个用例，0 失败 0 错误**（core 105 类 1287 例 + ui 16 类 120 例）—— 删掉的是一个设置项，用例数不变，`UiModeTest` 里那两条改成直接钉 `UiPolicy.reducesMotion`（简洁档 true、完整档 false），`TRAY SMOKE OK`。
- **绿色版本地包**（`dist/Platypus-Launcher-0.8.0-preview.25-win-x64-full-local-1122c.zip`，84,531,257 B，sha256 `06e1b0db76dbcfd1af036b481c95f8f8067e58788e7707cf4b354bd46167a585`）：231 条目、`testzip` 无事；包内 `BuildInfo` 的 `SHELL` = `false`（完整版，地址全在包里），`app/resources/app.aot` 58,392,576 B，解压真跑 1.19 / 0.98 / 0.96 秒出窗口、标题 `鸭嘴兽·孵化版 0.8.0-preview.25`。
- **同一份包换个解压方式就退回两秒多**：资源管理器解压会把 56 个 jar 的修改时间换成当下，AOT 缓存只认「名字 + 大小 + mtime」，于是报 `shared class paths mismatch` 退回常规启动 —— 实测同一份包用资源管理器解 2535 / 2241 / 2278 ms，用 `tar -x -f`（保留时间戳）解 1194 / 980 / 957 ms。这条已写进 `docs/64` 的「怎么用」里。
- 2026-11-22 新架构前两步（设置 `edit {}` 收口 + 动效助手补齐）实跑：
  `:core:compileKotlin` → 0 条 `e: `；`:ui:jvmTest :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 34s`，0 条 `e: `；
  `:core:test :ui:jvmTest :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :app-desktop:traySmoke` → `BUILD SUCCESSFUL in 14s`、0 条 `e: `、`TRAY SMOKE OK`。
  全量单测 **121 个类 1410 个用例，0 失败 0 错误**（core 105 类 1290 例 —— 上一版 1287，这一批 +3 条 `edit` 的用例；ui 16 类 120 例，动效那批断言逻辑没动，只搬了判断位置）。
  验收判据三条对照：`SettingsPage.kt` 里 `base.copy(` **0** 处、`repository.save(` **0** 处；`ui/src/jvmMain` 里裸调 `animateContentSize` / `rememberInfiniteTransition` / `Modifier.animateItem()` **0** 处（只剩 `Motion.kt` 里三处助手内部）；`LocalReduceMotion` 的读取点从 4 个文件收成 2 个（`Motion.kt` 与 `App.kt` 的喂值处）。
  `:app-desktop:traySmoke` 连跑 3 次全部 `TRAY SMOKE OK` / 0 FAIL（改成确定性派发之前是三次挂两次）。
- 2026-11-23 新架构阶段 1 第四步（界面接上新入口、删旧 `ModInstaller`）实跑：
  `:core:test :ui:jvmTest :core:checkContractBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 26s`、0 条 `e: `、`[contract] 检查通过：6 个文件`。
  全量单测 **core 109 类 1328 例 + ui 17 类 129 例 = 1457 例，0 失败 0 错误**（第三步 `1bb2f12` 时是 1318 + 129 = 1447；本步没动 core 的用例，+10 是 `ModInstallFlowTest`，与上一步的 `ModInstallEngineTest` 11 例同批记在这里）。
  判据对照：`grep -rn 'ModInstaller\b\|ModInstallStep\|core.mods.ModInstallProgress'` 在 `.kt` 里只剩契约接口 `ModInstaller` 与 `contract.mod` 那一份，旧的 `object` 与三个旧类型 **0 处**；`ui/.../ModsPage.kt` 与 `InstalledModsSection.kt` 里 `ModInstaller.` 的调用点已全部改成 `ModrinthSource` / `ModInstallFlow`。
  一处过程记录：`tools.edit` 改 import 区时旧串末尾没带换行，导致 `ModScanner`、`InstanceLayouts` 两条 import 被粘成一行（`ModInstallFlowimport`），编译报 39 条语法错；`grep -c '^e: '` 一次报 74 条，全是同一处粘连引起的连锁。改成 `sed -n` 逐行看原文再替换后归零。
  另一处：一条 `w: ` 是老代码里 `URL(String)` 的 Java 弃用提示（`ModIcons.kt:121`），不是这次改出来的，未在本步处理。
- 2026-11-23 新架构阶段 1 第三步（`ModInstallEngine`）实跑：`:core:test :ui:jvmTest :core:checkContractBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 24s`、0 条 `e: `、0 条 `w: `、`[contract] 检查通过：6 个文件`。
  全量单测 **core 108 类 1318 例 + ui 17 类 129 例 = 1447 例，0 失败 0 错误**（第二步 `2e2118c` 时 core 是 1307 例，本次 +11 即 `ModInstallEngineTest`）。
  写这批时踩到一个 Kotlin 坑：`list += 可空值` 会被解析成 `plus` 生成新列表再赋给 `val`，报 `'val' cannot be reassigned`（`ModInstallEngine.kt:99`），要写成 `one.installed?.let { installed += it }`。
- 2026-11-23 新架构阶段 1 第二步（`ModrinthSource`）实跑：`:core:test :ui:jvmTest :core:checkContractBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 24s`、0 条 `e: `、0 条 `w: `、`[contract] 检查通过：6 个文件`。
  全量单测 **core 1307 例 + ui 129 例 = 1436 例，0 失败 0 错误**（第一步 `774b3b2` 时是 1297 + 129 = 1426，本次 +10 即 `ModrinthSourceTest`）。
  本轮踩到两个 Kotlin/JUnit 的坑，都记在这里免得下次重踩：① `(result as? Outcome.Ok)?.value` 对 `Outcome<*>` 报 `Type inference failed`，要先 `assertNotNull(result as? Outcome.Ok<*>)` 再取 `.value`；② `fun x() = runBlocking { if (…) A else B }` 分支返回类型不一致会让 JUnit4 报 `Method ... should be void`（整类 `initializationError`），要写成 `= runBlocking<Unit> { }`。
  另有一条判据没做成：原想测「空地址 → `SHELL_HINT`」，但完整版构建里 `ModrinthMeta.BASE_URL` 恒有值，该分支不可达，只能靠空壳包验证 —— 已换成测「意料之外的异常也收成 `Failed`」。
- 2026-11-22 新架构第 3a 步（`TaskCenter` 落地，一键安装先搬进来）实跑：
  `:core:test :ui:jvmTest :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin :app-desktop:traySmoke` → `BUILD SUCCESSFUL in 17s`、0 条 `e: `、`TRAY SMOKE OK`。
  全量单测 **122 个类 1415 个用例，0 失败 0 错误**（core 105 类 1290 例 + ui **17 类 125 例** —— ui 这一批新增 `TaskCenterTest` 5 例）。
  判据对照：`ui/src/jvmMain` 里 `CoroutineScope(SupervisorJob` 从 **5 → 1**（第 1 处是 `TaskCenter.kt` 自己的；原先 KDoc 里那处引用已改写成「一个 SupervisorJob 的 CoroutineScope 加一个 job 字段」）；`OneClickRunner` 的 `scope` 与 `job` 两个字段已删，`start` 走 `TaskCenter.open`、`cancel` 走 `TaskCenter.cancel`。
  剩下的 3 处：`InstallRunners.kt:322` 是 `ModpackRunner`、`ServerPage.kt:94` 是 `ServerRunner`（两者 3b 搬）、`ServerConsole.kt:110` 是 `ServerRuntime`（只管转发服务端输出，**不改口径、留在外面**）。所以这条判据的终点是 1 处 + 一处明确豁免，不是 0。
- 2026-11-22 新架构第 3b 步（整合包导入、服务端安装搬进 `TaskCenter`，并发上限进设置）实跑：
  `:core:test :ui:jvmTest` → `BUILD SUCCESSFUL in 1m 5s`；`:ui:compileKotlinJvm :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL`、`grep -c '^e: '` = **0**。
  全量单测 **122 个类 1420 个用例，0 失败 0 错误**（core **105 类 1291 例** —— 新增 `parallelTasks 存进设置也不会越界` 1 例；ui **17 类 129 例** —— `TaskCenterTest` 从 5 例增到 9 例）。
  判据对照：`grep -rn 'CoroutineScope(SupervisorJob' ui/src/jvmMain` = **2 处**，只剩 `TaskCenter.kt:52`（自己的）与 `ServerConsole.kt:110`（豁免的 `ServerRuntime`）；
  `LauncherSettings` 有 `parallelTasks` 一格（默认 3、可选 1–4、`normalizeParallelTasks` 回落默认值），设置页「下载」栏有「同时进行几个长任务」卡。
  一处过程记录：新写的 `取消之后立刻重开，旧任务的收尾不许删掉新登记` 这条用例一开始挂了（`AssertionError at TaskCenterTest.kt:134`），
  原因是它假设「`cancel` 之后同一个 id 能立刻再开」—— 实际 `cancel` 只发取消信号、登记要等协程真的收完才摘（这是刻意的：
  先摘的话，等待期间它还在写界面状态，就成了「已取消但还在动」）。用例改成先 `awaitIdle()` 等它收尾再重开，断言的是「收尾后登记表干净、重开只留一条新的」。
- 2026-11-22 契约层第一步（只加文件、不动调用点）实跑：`:core:test :ui:jvmTest` → `BUILD SUCCESSFUL in 56s`；
  `:core:checkContractBoundaries :app-desktop:compileTestKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 39s`、`grep -c '^e: '` = **0**、`[contract] 检查通过：6 个文件`。
  全量单测 **123 个类 1426 个用例，0 失败 0 错误**（core **106 类 1297 例** —— 新增 `OutcomeTest` 6 例；ui 17 类 129 例，这一步没碰 ui）。
  边界任务双向验过：正常状态放行并打印文件数；临时塞一个含 `import java.io.File` + `object` + `var` 的探针文件后退出码 1，
  报 `契约层边界被破坏（2 处）：[平台类型进契约] … / [契约里不许有 object] …`，探针已删。
  一处过程记录：`:core:test --tests "*OutcomeTest*"` 连报两次 `No tests found for given includes`，
  但全量 `:core:test` 里该用例正常跑（`OutcomeTest.xml` 6 例 0 失败）—— 单条过滤与这套 `test-junit` 组合不工作，判据一律走全量跑。
## 0.8.0-preview.25（2026-11-22）

> 这是 `preview.24` 发出去之后又攒的一批：托盘的开关挪进设置并改成默认关、绿色版冷启动录了一份 AOT 缓存、
> 托盘图标与右键菜单又修了两轮（白点、缩进、单击打开）、托盘里那条提示改成自绘的卡片、引导窗只能点按钮关。
> **版本号只往前一个**：`preview.15` 到 `preview.24` 之间跳过的 `.16`–`.23` 那八个号从没发出去过（没有 tag、
> 没有 Release），内容早就并进 `preview.24` 那一节了，所以数从这一版起重新连上，不再跳号。

### 多了什么

- **托盘改成要自己开，默认不装**（`LauncherSettings` 新增 `trayEnabled: Boolean = false`，接线在 `app-desktop/.../desktop/Main.kt`、`ui/App.kt`、`ui/SettingsPage.kt`）。上一版把托盘做成「系统支持就一律装上」，理由写在 `Tray.kt` 里是「点了这么久的叉一直是直接退出」——但装上之后点 × 只是收进通知区、进程还在后台，这件事新用户并不知道，看到的现象是「我明明关了它，怎么还在跑」，而想彻底退出得先知道去托盘图标上右键。所以这个开关默认是关的：**关着就是彻底关掉**，点 × 真的退出进程，界面上不会出现任何「收进托盘」的入口（`onHideToTray` / `onSystemNotice` 在 `trayReady` 为假时传 null），也没有那条「收到这里了」的气泡；打开之后行为跟上一版一致。设置塞在「界面 → 关窗口时」，「收进通知区」那一格的副文案跟着开关换两套说法，让人一眼看出现在这一档是什么意思。**两个状态是分开存的**：`trayWanted` 是用户想不想要（落盘在设置里），`trayReady` 是这一次真的装上没有（系统不支持托盘、图标读不出来都会让它为假）——合成一个的话，装不上的机器上那个勾永远弹回去，看着像开关坏了。
- **绿色版的冷启动从两秒二降到零点九秒**（新增 gradle 任务 `aotCache`，参数写在 `compose.desktop.application.jvmArgs` 里，另在 `Main.kt` 加一个只在打包时用的录缓存开关）。以前双击到首屏要 2.2 秒，其中 JVM 起来之后光是加载那七千个类就占掉一秒多。JDK 25 的 AOT 缓存能把「这次启动将要加载哪些类、怎么链接」提前录成一份文件，下次启动直接映射进来，实测同一台机器 2.17–2.40 秒降到 0.89–0.94 秒。录缓存的活交给构建：`aotCache` 任务在 `createDistributable` 之后拿产物自带的 `runtime` 起一次真实程序（环境变量 `PLATYPUS_AOT_RECORD_MS` 让它把首屏画完再自己退），退出时 JVM 把缓存写到 `build/aot/app.aot`（约 56 MB），再复制进 `app/resources/`，启动参数 `-XX:AOTCache=$APPDIR/resources/app.aot` 让 jpackage 写进 cfg。**参数用正斜杠不是随手写的**：jpackage 生成 cfg 时把反斜杠当转义，`\resources\app.aot` 里的 `\r` 和 `\a` 会变成回车与响铃，那一行就被拆成两行废参数，实测过。`$APPDIR` 由启动器展开，所以整包搬到别的目录、甚至别的盘，缓存照样命中。
  这里有一个不得不绕的坑：**缓存校验绑的是每个 jar 的名字、大小和毫秒级修改时间，不是内容**。同一批 jar 换个目录复制过去能命中，但让它们的时间戳差一秒就报 `shared class paths mismatch`，退回无缓存的启动 —— 而 zip 是 DOS 时间戳，只能存到偶数秒。所以录缓存之前先把 56 个 jar 与 `runtime/lib/modules` 的修改时间统一成一个固定的偶数秒，打包解包一趟之后仍然是同一个值，缓存就跟着走了。**安装版（msi）不带这份缓存**：jpackage 打包时会把 jar 重新复制进 CAB，那一步把修改时间换成了打包时刻，装到用户机上必然对不上，塞进去等于白加 15 MB 还让人多一份困惑。msi 的 cfg 里照旧带着那条参数，文件不在时 JVM 只打一行 warning 就退回常规启动 —— 是降级不是崩溃，两种情况都实测过。

### 修了什么

- **托盘那块又收了三条**（用户原话「图标还是有些问题，字体需要调整一下位置，单击托盘不能启动需右键打开才行」，改动都在 `app-desktop/.../desktop/Tray.kt` 与 `Main.kt`）：
  ① **图标不再是暗方块，也不再带白点**（这条修了两轮）。之前托盘用的是窗口图标那两张 512×512 原画（`platypus-baby.png` / `platypus-adult.png`），它们是**整块深青绿的 RGBA 不透明底**，缩到通知区的 16×16 之后只剩一坨暗色。现在另做两份 32×32 的托盘专用图 `tray-baby.png` 与 `tray-adult.png`，窗口图标仍用原画 —— 任务栏与 Alt-Tab 要的是大图，那两处背景是好的，不能一起换。
  第一轮按「棕鸭子 vs 青绿背景」的红绿差抠（`d = r - g`，`d >= 8` 全不透明、`d <= -4` 全透明、中间线性过渡）。抠完用户反馈「这个图标还有白点」—— 鸭子**眼睛是纯黑**，`r ≈ g`，`d ≈ 0` 正好落在「判为背景」的区间里，于是每只眼睛被抠成了一个洞，透出通知区的白底。实测 `tray-baby.png` 内部有 7 个这样的洞（`(8,7)` alpha 77、`(8,8)` alpha 62、`(14,9)` alpha 124 ……），`tray-adult.png` 有 2 个。检测办法是从画布四边对 `alpha < 128` 做 flood fill，淹不到的透明像素就是内部洞 —— 这个判据现在写进了 `TraySmoke`，洞数必须是 0。
  第二轮换成**用矢量图按图层剥**：WorkBuddy 工作空间里有一份矢量源（`platypus-baby-halfshell-master.svg` / `platypus-mob-master.svg`），但它是「40 个 `<path fill="#rrggbb">`，每层由几百个 8 像素网格矩形拼成」的像素块矢量化结果，不是干净的路径稿 —— 前 31 层全是背景青绿，第 31 层起才是主体。所以不能按颜色删背景（`#1d2f2e` 这种层看着像背景色、其实位置在主体里，删了会掏空鸭子），只能按**图层顺序截断**：只画第 31 层及之后 → 从四边 flood fill 补掉内部洞 → 只保留最大的连通域（去掉背景碎片）→ 主体外的透明区用主体边缘色向外 bleed 60 轮（避免缩放时暗边）→ 裁正方形、四周留 4% 透明边 → LANCZOS 缩到 32 → `alpha < 8` 的像素 RGB 清零。
  结果：`tray-baby.png` 32×32 **2295 B**（内部洞 **0** 个，主体 bbox 3,1–28,30）、`tray-adult.png` 32×32 **1302 B**（洞 0 个，bbox 1,9–30,22）。真装到通知区截图放大看过：幼体在蛋壳里、成年鸭嘴兽侧卧，眼睛与橙嘴都在，白底深底上都干净。栅格化器是本机自己写的（本机没有 cairosvg / resvg / inkscape / ImageMagick），逐矩形填色、后层覆盖前层，与 `branding/source-*.png` 比对 `mean_abs=3.79 / 3.34`，说明矢量源与原位图一致、可以放心当无损源用。
  ② **菜单项左边不再空一大块**。用户说的「字体需要调整一下位置」是 Windows 外观给每个菜单项留的勾选槽（22×22）与箭头槽（4×8），托盘菜单既没有勾选也没有子菜单，那两个槽就是纯空白。压掉它们要同时改四个 `UIManager` 默认值：`MenuItem.checkIcon` 换成零宽图标、`afterCheckIconGap` 归零、`arrowIcon` 换成零宽、`minimumTextOffset` 从 31 降到 8 —— 实测 `leftInset` 49 → 45 → 37 → **15**，四步缺一步都停在上一步。`setMargin` / `setBorder(EmptyBorder)` / `setIcon(零宽)` / `setHorizontalTextPosition(LEFT)` / 强制 `setUI(BasicMenuItemUI())` 这五条路 2026-11-22 逐个试过，`leftInset` 一动不动。**每次弹菜单都重新 `UIManager.put` 一遍**，不能只在启动时做一次：`ui` 模块选目录 / 选文件时会 `setLookAndFeel(系统外观)`，那一下会把覆盖整体换掉，只压一次的话用户点过一次「选择目录」就退回 49 像素。
  ③ **单击图标就打开启动器**，不必再双击（双击时 Windows 先来一次 `clickCount=1` 再来一次 `clickCount=2`，只认第一次，不会开两遍）。收起时那条气泡的文案跟着从「双击图标打开」改成「单击图标打开」。
  顺带把菜单的锚点窗口从 1×1 的 `JWindow` 换成**有主的无装饰 `JDialog`**：`JWindow` 拿不到键盘焦点，菜单开着时按 Esc 关不掉、点屏幕上别处也关不掉（实测 `escClosed=false outsideClosed=false`），只有点中菜单项才收；换成 dialog 之后三条路都成立。不用 `JFrame` 是因为它会在任务栏多出一个咖啡杯按钮、还把焦点从用户正在用的窗口抢走；dialog 给它一个永不 `setVisible` 的隐藏 `Frame` 当主人就不进任务栏。菜单关掉时把焦点还给弹菜单之前的窗口（判 `isShowing`，主窗口收在托盘里时不硬塞焦点）。
- **托盘右键菜单里的中文是方块**（`app-desktop/.../desktop/Tray.kt`，菜单从 AWT `PopupMenu` 换成 Swing `JPopupMenu`）。装好托盘之后菜单里显示的是四个方框 □□□□，`打开鸭嘴兽` 与 `退出` 两行都是。这条修了两轮，第一轮以为是字体没设、第二轮才发现**换字体这条路根本走不通**，结论记在这里免得下次再绕：
  ① 现象背后的第一个疑点是字体。AWT 的 `PopupMenu` 默认 `getFont()` 返回 **null**（等于从没设过字体，走系统默认），系统默认那一档在 Windows 上落到 `Segoe UI` / `Tahoma` / `Arial` 一类纯拉丁字族，实测这三者 `canDisplayUpTo("打开鸭嘴兽") ` 都返回 **0** —— 第一个字符就不能画。于是第一轮改成显式设 `Font(Font.DIALOG, Font.PLAIN, 12)`（逻辑字体名，由运行时按字符挑物理字族，本机 `canDisplayUpTo == -1`，且不依赖机器上装没装「微软雅黑」）。
  ② 改完用户试用反馈「图片与文字还是没变」——**还是方块**。写探针逐层证伪：`menu.setFont` 之后 Java 侧 `getFont()` 能正确回读 `Dialog/Dialog/12`，但截图里渲染仍是方块；换成 `Microsoft YaHei UI`（字体确实存在、`canDisplayUpTo == -1`）、`SimSun`、干脆不设，四种组合截图**全部方块**。对照实验：同样的 `Font.DIALOG` 挂到 Swing `JPopupMenu` / `JMenuItem` 上，中文「打开鸭嘴兽 / 退出」完全正常。
  ③ 根因因此落在 AWT 这条渲染链上，不在字体选择上：`sun.awt.windows.WMenuItemPeer.setFont` 只是把一个 native 调用转出去，字体没进 Win32 原生菜单；而托盘菜单是 native 侧画的 —— 点右键时 Windows 发 `WM_CONTEXTMENU`，`awt_TrayIcon.cpp` 的 `WmContextMenu` 回调 `peer.showPopupMenu`，`WTrayIconPeer.showPopupMenu` 再走 `WPopupMenuPeer.show(popupParent, point)`，整套是原生菜单。**只要还是 AWT `PopupMenu`，设什么字体都是方块。**
  ④ 所以改成自己画：`TrayIcon` 用两参构造（不把 AWT 菜单交给系统，`WTrayIconPeer` 那边 `popup == null` 就不弹原生菜单，右键事件仍由 Java 侧 `MouseListener` 收），在 `mousePressed` 与 `mouseReleased` 两处各判 `e.isPopupTrigger`，命中就把提前建好的 `JPopupMenu` 弹在鼠标位置。`JPopupMenu.setDefaultLightWeightPopupEnabled(false)` 必须置最前（否则弹层会被 1×1 的 invoker 裁掉）；`JPopupMenu` 本体与**每一个** `JMenuItem` 都要挂 `TRAY_MENU_FONT` —— 只设菜单不设菜单项时 Swing 渲染的仍是菜单项自己那份字体，这是 AWT 那轮踩过的同一个坑。菜单提成 `internal fun buildMenu()` 是为了让 `TraySmoke` 能直接断言，不必真去点通知区。
- **引导窗点一下空白就跳过，现在只有按钮算数**（`ui/FirstRunDialog.kt`、`ui/UiModeChooser.kt`，用户原话「引导窗点击空白可跳过应点击按钮才对」）。首次运行那扇门与「先选一下怎么看」那页原来都挂着一张 `onDismissRequest`：孵化版点窗外或者按 Esc 等于「先随便看看」，模式选择点窗外等于「按默认档来」。看着像是给了用户一条退路，实际是**手滑一下这页就没了，而人并不知道自己刚选了什么** —— 两页的正式出路本来就摆在按钮上（「知道了 / 先随便看看」「完整 / 简洁」）。现在两个 `onDismissRequest` 都改成空实现，只有点按钮才关。正式版那扇门本来就不许点外关闭，这一改与它对齐了。
- **通知气泡里的图标带白色横条，换成自绘的提示卡**（新增 `app-desktop/.../desktop/ToastCard.kt`，接进 `Tray.kt`）。上一版把托盘图标做成透明底小图之后，任务栏通知区那张是干净的，但**同一次收起弹出来的 Windows 通知里，图标仍然被横着划出好几道白缝**。这条不是我们的图有问题：换纯红方块（`TYPE_INT_RGB`、一点透明都没有）去弹，同一个位置照样被切成条纹；`setImageAutoSize` 开与关、图标预缩到 16/32/48/64、`-Dsun.java2d.uiScale` 设 1 与 2 逐个试，全都一样。最后靠「每行一个颜色」的渐变图定位到根因在 JDK：`sun.awt.windows.WTrayIconPeer` 里 `TRAY_ICON_MASK_SIZE = (16*16)/8 = 32` 是写死的，而 150% 缩放下图标缓冲是 24×24（`Region.clipScale(16, 1.5)`），逐像素掩码「按整幅连续打包、不按扫描行对齐」还要求 Windows 的每行 4 字节对齐 —— 24 位一行（3 字节）塞进 4 字节步长，越往下错得越多，于是白缝横贯主体。100% 缩放下每行正好 2 字节，所以只在这台 150% 的机器上看得见；这段代码从 JDK 9 到 master 一字未改，是上游长期缺陷，我们改不动。
  既然系统这条渲染链两头都不受控（图标错位、停留时长也是系统策略 —— 实测原生 Toast 停了 **12.4 秒**才消失，传 `uTimeoutOrVersion` 从 Vista 起就被忽略），改成自己画：`ToastCard` 是一张 `JWindow` 上的自绘卡片，圆角白底 + 六层错开的半透明阴影 + 左边那张托盘图 + 粗体标题 + 逐像素折行的正文，右下角淡入 200 ms、停 8 秒、淡出 260 ms，鼠标停上去倒计时暂停，点一下就是「打开启动器」。成本是这类提示不再进 Windows 通知中心；这类「收到这里了 / 装好了」本来就是瞟一眼的东西，不需要历史记录。`hintHidden` 与 `mirror` 两条都改走它，`dispose` 时顺手收掉。
  代码里有个坑值得记：卡片宽度常量一开始叫 `WIDTH`，结果卡片被挤成 **1 像素宽**。`CardPanel` 继承 `JPanel`，而 `JPanel` 实现了 `java.awt.image.ImageObserver`，那里有个 `WIDTH = 1` —— 子类里写 `WIDTH` 先解析到继承来的那个，不是 companion 里那个 388。改名 `CARD_WIDTH` 之后正常。

### 已知限制

- **提示卡是自己画的，不进 Windows 通知中心**：收起启动器之后那条提示停 8 秒就没了，没有历史可翻。这是刻意的取舍 —— 系统通知那条链两头都不受控（图标在 150% 缩放下被横切成白缝、停留时长由系统的「轻松使用」设置决定），换成自绘之后像素和时长都由我们说了算。
- 托盘**默认不装**：想要「点 × 收进通知区」得自己去「设置 → 界面 → 关窗口时」打开，关着的时候点 × 就是真退出。

### 校验

- 2026-11-22 这一批（托盘图标透明底 + 菜单缩进 + 单击打开 + 锚点换 dialog）实跑：`:app-desktop:compileKotlin :app-desktop:compileTestKotlin` → `BUILD SUCCESSFUL in 21s`，0 条 `e: `（首跑报了 `JDialog.ModalityType` / `isFocusableWindowState` 两处引用错误，已改成 `java.awt.Dialog.ModalityType` 与 `focusableWindowState`）。全量 `:core:test :ui:jvmTest :app-desktop:compileTestKotlin :app-desktop:traySmoke` → `BUILD SUCCESSFUL in 12s`、`27 actionable tasks: 4 executed, 23 up-to-date`、0 条 `e: `；单测仍是 **119 个类 1392 个用例，0 失败 0 错误 0 跳过**（core 105 类 1283 例 + ui 14 类 109 例，这一批没加 junit 用例）。`:app-desktop:traySmoke` 退出码 **0**、断言从 16 条涨到 **26 条**全过，新增八条：两份 `/icon/tray-*.png` 读得到且都是**带透明通道的 32×32**（`hasAlpha=true size=32x32`，2295 B / 1302 B）、两张图的**内部洞都是 0 个**（旧版是 7 个与 2 个）、菜单项左侧缩进已压掉（`leftover=17 itemW=77 textW=60`，不压缩时是 49）、右键菜单能真的弹出来、弹出后不是 0 尺寸（`79x51`）、**按 Esc 能收起菜单**。Esc 那条是这一轮的核心回归闸门 —— 锚点换回 `JWindow` 它就立刻挂。
- 2026-11-22 这一批（自绘提示卡 + 引导窗只能点按钮）实跑：`:core:test :ui:jvmTest :app-desktop:compileTestKotlin :app-desktop:traySmoke` → `BUILD SUCCESSFUL in 29s`、0 条 `e: `；单测仍是 **119 个类 1392 个用例，0 失败 0 错误 0 跳过**（core 105 类 1283 例 + ui 14 类 109 例，这一批没加 junit 用例）；`:app-desktop:traySmoke` 退出码 **0**、断言从 26 条涨到 **34 条**全过。新增八条：短正文只占一行、长正文最多两行、折出来的每一行都不超过文字区宽度、放不下的部分用省略号收尾（这四条直接测 `ToastCard.wrap`）、提示卡能真弹出来、弹出时尺寸不是 0 也不超过一行高度（实测 **388×80**）、收掉之后 `showing=false`、没有图标时弹提示不抛异常。折行那组是这一轮的核心闸门：把 `wrap` 改回「按字符数切」它立刻挂。
- 提示卡有一个真实的踩坑，是冒烟抓出来的：卡片宽度常量原名 `WIDTH`，实测 `getPreferredSize()` 返回 `Dimension[width=1,height=96]`。加打印才看清 `WIDTH=1` —— `CardPanel` 继承 `JPanel`，`JPanel` 实现了 `java.awt.image.ImageObserver`，那里有 `WIDTH = 1`，子类里的 `WIDTH` 先解析到它，companion 里那个 388 根本没被用上。改名 `CARD_WIDTH` 后是 388×80。这条只有真跑才看得见：编译不报错、探针里手写一个同形状的 `JPanel` 也不复现（那个探针里没有同名的继承常量）。
- 自绘卡的实际观感是自己截图验的：`:app-desktop:cardShot`（临时任务，验完连同 `CardShot.kt` 一起删了）弹一张真卡、`Robot` 截右下角 440×200 —— 白底圆角卡、左侧鸭子图标、粗体标题「鸭嘴兽启动器」、两行正文（末尾「出。」换到第二行），右下角贴着任务栏上沿，没有白缝。
- 2026-11-22 这一批（托盘图标按矢量图重做，去掉白点）：`tray-baby.png` 2235 → **2295 B**、`tray-adult.png` 1202 → **1302 B**，两张都是 32×32 RGBA，**内部洞 0 个**（旧版是 7 个与 2 个），主体 bbox 分别为 `3,1–28,30` 与 `1,9–30,22`。真装到通知区用 `Robot.createScreenCapture` 截图、再放大 5 倍肉眼看：幼体在蛋壳里、成年鸭嘴兽侧卧，眼睛与橙嘴都在，白底与深底上都干净。`:app-desktop:traySmoke` 连跑 **3 次**都是退出码 0、**26 条 PASS / 0 FAIL / `TRAY SMOKE OK`**；全量 `:core:test :ui:jvmTest :app-desktop:compileTestKotlin` → `BUILD SUCCESSFUL in 14s`、0 条 `e: `，单测仍是 **119 个类 1392 个用例，0 失败 0 错误 0 跳过**。
- Esc 那条断言原来偶发失败：`Robot` 发的 Esc 是发给**当前前台窗口**的，而锚点 `JDialog` 刚 `setVisible` 时焦点偶尔还没落上去 —— 实测连跑三次挂两次，不是产品缺陷、是时序。改成「按 Esc → 等 1.2 秒 → 没关就再来一次，最多 3 次」之后连跑 2 次都过。这条重试只写在冒烟里，产品代码没动。
- 2026-11-22 这一批（托盘开关 + 菜单字体）跑 `:core:test :ui:jvmTest :app-desktop:compileTestKotlin` → `BUILD SUCCESSFUL in 57s`（改完代码首跑；复跑 `in 17s`，全 up-to-date），0 条 `e: `；全量单测 **119 个类 1392 个用例，0 失败 0 错误 0 跳过**（core 105 类 1283 例 + ui 14 类 109 例；上一批 119 类 1391 例）。本轮新增 1 例 `trayIsOffByDefaultAndOldFileWithoutItStillLoads`（写一份没有 `trayEnabled` 的老设置文件，读出来必须是 `false`；改成 `true` 存盘再重开仍是 `true`）。托盘本身另外有一个不依赖 junit 的冒烟任务 `:app-desktop:traySmoke`（`app-desktop/src/test/.../TraySmoke.kt`，`fun main()` + `JavaExec`，因为这模块的 `testImplementation` 里没有 junit）：实跑退出码 **0**，**16 条**断言全过 —— 菜单字体能显示中文（`font=Dialog`、`canDisplayUpTo=-1`）、字体名不是物理字族；菜单必须是 Swing 的 `JPopupMenu`（AWT 那套回方块）、菜单本体字体能显示中文、菜单里有两个可点的项、两个菜单项的字体都能显示中文、菜单项文字就是用户看到的那两句（`items=打开鸭嘴兽/退出`）；没装之前 `installed=false`、装上 `png=317022B` 且 `installed=true`、重复 `install` 幂等、`dispose` 之后回到 `false`、关掉后能重新装上、没有图标时弹气泡不抛异常。没有系统托盘的机器上它自己打印 `TRAY SMOKE SKIPPED` 并以 2 退出，不算失败。
- 菜单从 AWT 换成 Swing 这一轮的证据不在单测里（那部分是渲染行为，junit 断不出来），是三个探针量出来的：① `PopupMenu` 的 `setFont` 之后 Java 侧 `getFont()` 能回读 `Dialog/Dialog/12`，但 `Robot.createScreenCapture` 的截图仍是四个方块；② 换成 `Microsoft YaHei UI`（字体确实在、`canDisplayUpTo == -1`）、`SimSun`、不设字体，四种组合截图**全部方块**；③ 同样的 `Font.DIALOG` 挂到 Swing `JPopupMenu` / `JMenuItem` 上截图，中文完全正常。`BUILD SUCCESSFUL in 29s`、0 条 `e: `、119 个类 1392 个用例 0 失败 0 错误 0 跳过（core 105 类 1283 例 + ui 14 类 109 例，这一轮没加 junit 用例）。
- 2026-11-22 这一批（绿色版 AOT 冷启动）实跑：`:app-desktop:aotCache -PskipWix -PwixDir=...` → `BUILD SUCCESSFUL in 50s`，日志 `[aot] 缓存 58654720 字节，用了 26.642 秒`、`[aot] app.aot 已放进 ...\app\resources（绿色版会带上，安装版不带）`。冷启动用 PowerShell `Start-Process` + 遍历 `Get-Process -Name 'Platypus Preview'` 找 `MainWindowHandle -ne 0`（jpackage 是父/子双进程，父进程句柄恒为 0），每轮先杀干净再起、预热一轮不计入：产物原位 **894.3 / 921.8 / 925.7 / 936.6 ms**（无缓存时同机 **2167.3 / 2140.2 / 2227.3 / 2193.7 / 2159.4 ms**）；用 `Compress-Archive` 打成 84,646,865 B 的 zip 再 `Expand-Archive` 解到新目录（模拟下载绿色版），**886.2 / 908.7 / 928.7 / 897 ms** —— 换路径、过一遍 zip 仍然命中。命中判据不是日志里那句 `Opened AOT cache`（文件打开就算，不算数），而是看有没有 `shared class paths mismatch` / `Unable to map shared spaces`，命中时另有 `Using AOT-linked classes: true`。
- 安装版这条路是量出来才放弃的：`msiexec /a` 解包的新 msi **205 个文件、`app.aot NOT FOUND`**、cfg 里参数在（体积 71,061,668 B，与不带缓存的旧包一致）。把缓存硬塞进 msi 后体积涨到 86,020,284 B、解包 206 个文件，但启动仍是 **2150.7 / 2319.5 / 2211.6 ms** —— 抓 jpackage 临时目录（`build/compose/tmp/packageMsi/libs`）轮询到 jar 被重新复制，其 mtime 与 image 里同文件差 29 秒，56 个 jar 逐个比对全是 `same=False`。把 msi 树的 mtime 手工对齐（`shutil.copystat`）之后立刻回到 **907.3 / 923.4 / 950.4 / 953.7 ms**，反证这条链路只差时间戳。

## 0.8.0-preview.24（2026-11-22）

> 这一版是「先退回孵化线、再逐条修」的一批。用户在 `1.0.0` 上试用后提了 17 条问题，
> 判定那一版不算正式版，所以版本号退回 `0.8.0-preview.21`、安卓包名加回 `.preview`，
> 分两批修了十二条，剩下的按批次继续。`preview.21`、`preview.22`、`preview.23` 三版从没发出去过（没有 tag、没有 Release），
> 改动一直攒着，所以这里只有一节，没有并排三个几乎一样的。攒到最后多出来的是界面流畅度那一批：
> 无头帧探针与滚动探针、简洁档兼作性能档、图标解码移出组合线程、服务端命令不再堵界面。

### 多了什么

- **版本与发布的口径统一了，两端「关于」页能直接跳到发布页**（新增 `Brand.RELEASES`，改 `ui/About.kt` 与 `androidApp/.../MainActivity.kt`）。以前同一个东西在不同地方叫不同名字：桌面的两条线叫正式版与孵化版，安卓那条又叫开源版，发布页上还混着「空壳包」「完整包」几套说法，用户看完不知道点哪个。现在统一成两条线、一个叫法：正式版与孵化版。孵化版同时也是开源版（源码完全公开，谁都能自己编一份发出去），桌面端会发产物、移动终端只公开源码，这是它与正式版分工之外唯一的区别。两条线怎么用、怎么自己编，仓库里只留一句「稍后更新介绍」。发布页的附件也归成两类 —— re 测试版只有桌面端、是空壳（不内置应用 ID，也不带服务地址，都由使用者自己填，填过就一直记住）；re 正式版三端齐全、是完整包。顺带把「怎么下载」放进关于页：编译好的包只在发布页、仓库里只有源码，这句话原本只写在 README 里，而拿到包的人不回仓库；页面里给一个「打开发布页」按钮，用系统默认浏览器打开。移动终端的开源版只公开源码、不发安装包，所以那一句只说明有这么回事，不给下载按钮。
- **模组、资源包、光影、数据包现在长同一个样子**（新增 `core/component/` 与 `ui/ComponentList.kt`）。以前这四类各写一套行：模组那套有图标、有启用竖条、有悬停描边，资源包那套只有一行标题加一个删除按钮，停用的包更是连分组都没有，混在启用项中间。现在四类统一折成 `Component`（同一个 id 由「父目录 + 去掉停用后缀的基名」算出来，所以停用改名之后还是同一个条目），行骨架走同一个 `ComponentRow`，图标按类型自己找：模组读 jar 里的 `fabric.mod.json` 或 `mods.toml`，资源包读 zip 根上的 `pack.png`，光影读 `preview.png` 或最浅一层截图。**只统一骨架，不统一额外按钮** —— 模组那行还挂着「更新到 x.y.z」，那是模组独有的动作，塞进公共骨架只会变成一堆按类型分支的参数。停用的项在四类里都归到「已停用 N 个」分组并放在启用列表上面，理由和模组那条一样：停用项通常只有几个，又正是回来要找的那几个。
- **界面分「完整」与「简洁」两档，默认简洁，第一次打开时选一次，之后在设置里随时换**（新增 `ui/UiMode.kt`，`LauncherSettings` 增 `uiMode` 字段）。功能一样多，差别只在收起来多少：简洁模式把不常点的二级项收进一个「更多」分组，启动页整块隐掉「游戏目录与 Java」，版本设置少「高级」与「导出整合包」两节（导出在总览底部还留一个按钮，路没断）。为什么要分两档：默认全平铺对第一次用的人是十几项各不相干的名词，对用熟了的人又是每次都要跨过的那几行。选择放在首次运行那扇门走完之后而不是之前 —— 正式版那扇门关不掉，摆在前面等于给「点两下绕过登录」开路。默认档定为简洁：全平铺那一档要一次性画出来的行多得多，简洁档在低配机与手机上先快一步；两档的功能一样多，选错了在设置里一键换回来，盘上东西不受影响。
- **简洁档同时当性能档用：这一档下动效一律关掉**（新增 `UiPolicy.effectiveReduceMotion`，接线在 `ui/App.kt:157`）。上一版把「简洁」只做成「少显示几个二级项」，用户试完补了一句：*简洁模式意思是关闭动效等影响性能的模式，核心是提升性能用*。所以这一档不再只是**更少的界面**，而是**更便宜的界面** —— 简洁档下所有动画时长压到 1 毫秒，与设置里那个「少动一点」勾选框走同一条通路（`Motion.kt` 的 `motionMillis`），不另写一套分支；一旦分成两条路，「简洁档是不是真的关干净了」以后每加一处动效都要重答一遍。判定收在一个纯函数里（`reduceMotion || mode == UiMode.SIMPLE`）而不是在 `CompositionLocalProvider` 那行直接写 `||`：它能被单测覆盖，以后加第三档也只改这一个地方。这是**单向覆盖** —— 简洁档压过勾选框，切回完整档立刻恢复动效，盘上任何东西都不改。设置页那个勾选框在简洁档下的说明也跟着换，写清「现在是简洁模式，动效已经全部关掉，这里的勾选只影响切回完整模式之后」：不换文案的话，人在简洁档里点它毫无反应，只会以为开关坏了。
- **界面有了统一的动效，并且可以关掉**（新增 `ui/Motion.kt`、`ui/NoticeFade.kt`）。换一级页淡入加一点横向位移（宽度的 1/24，1280 宽约 53 像素），同页换二级项只淡入淡出，副页面从右侧滑进（宽度的 1/8），列表增删有位置过渡，顶栏与左列的选中底色渐变，各处提示条淡入淡出。时长只有三档（120 / 180 / 260 毫秒）并且全仓只在一处定义：按处各写一个数字，同一个「出现」在不同页有不同快慢，看久了像是在卡。设置 → 界面有一个「少动一点」开关，勾上之后所有时长压到 1 毫秒 —— 远程桌面、录屏、低端核显时动画会拖，而自动探测系统设置并不可靠（Windows 上那个开关与这三件事不是一回事），所以给一个谁都能用的直白勾选框。

- **默认内存改成「自动（按物理内存算）」**（新增 `core/instance/MemoryDefaults.kt`）。以前默认值是写死的 2048 MB，发给别人用就出问题：8 GB 的笔记本上装个整合包直接爆内存，64 GB 的工作站上只给 2 GB 又白白浪费一半性能。现在自动值 = 物理内存的 40%，按 128 MB 取整，上限仍然不超过「物理内存减 1 GB」。取四成不是随手定的：剩下六成要留给系统、显存映射、浏览器和 IDE，还有 jpackage 自带的那套运行时；16 GB 的机器给到 6 GB，正好是模组整合包能稳住的区间下沿。设置页多一个开关，关掉就退回手工拖滑条，拖过的值原样保留。这个「自动」与 preview.20 删掉的那个假「自动分配」开关不是一回事：那个从来没接进 `-Xmx`，这一个算出来的数真的会写进 `defaultMemoryMb` 并落到实例上。
- **安卓端也跟着算自动值**（新增 `androidApp/.../preview/MemoryProbe.kt`）。安卓拿不到 ui 模块的 `SystemMemory`（那是 JVM 侧的 object），改走 `ActivityManager.MemoryInfo.totalMem`。抽成一个共享函数而不是在设置页与实例详情页各写一份，是因为两处算出来的数一旦不一致，用户会看到「设置里写 6 GB，实例里说跟随 4 GB」这种自相矛盾的界面；拿不到物理内存时返回 0，`MemoryDefaults.autoMb` 见到 0 会退回 2048。
- **正式版不再让人去填微软应用 ID**（`ui/AccountTab.kt`）。正式版是发给所有人用的，包里内置了发行方申请好的 ID，让每个下载者跑到 Azure 去申请一个自己的，等于把发行方的事推给用户；而且换一次 ID 会让已经存下的 refresh_token 全部作废。现在 `ClientIds.builtin()` 非空时整块「填一个自己的应用 ID」卡片不显示，「第二步：登录」也顺势改名成「登录」（没有第一步了）。孵化版照旧，它本来就不带 ID。
- **安卓端授权完不用再点第二次了**（新增 `androidApp/.../preview/FileAccessGate.kt`）。安卓的文件权限是跳系统设置页去开的，回来时 Activity 只走一次 `onResume`，Compose 层收不到任何信号，于是各页 `remember` 的那个「已授权」还停在 false，界面继续显示「去授权」，用户以为没生效又点一次。现在 `MainActivity.onResume` 里加一个计数器，五个用到授权的页面（下载 / 模组 / 资源包 / 联机 / 实例列表）都从 `rememberFileAccessState` 取这个状态，回来立刻重算。重算时查的是运行时真值而不是记一个标志位：用户在设置页把开关又关掉再回来，界面也要立刻变回未授权。
- **下载进度挪到看得见的地方**（`ui/DownloadsPage.kt`）。原来那块进度条在页面最底下，下载页又长，点完「一键安装」往上滚的人根本不知道已经在下了。现在顶部状态卡改成主题色的 `primaryContainer` 底、标题旁边直接写百分比、下面跟一条进度条；页面中部那份重复的进度显示删掉了：同屏两个百分比只会让人怀疑哪个才是真的。

- **装加载器时能选的不再只有「推荐」与「最新」两档**（`ForgeMeta.parseForgeVersions` + `ForgeInstaller.listVersions`）。原来 Forge 的版本清单只从 `promotions_slim.json` 读，那个文件只有 recommended 与 latest 两个频道，所以界面上永远只有两条，想退回一个旧一点的 Forge 就没得选。现在再拉一份 `maven-metadata.xml`（约 200 KB，条目形如 `1.20.1-47.4.29`），按原版号过滤出全量清单，推荐与最新仍带标签并排在最前，其余按 maven 原顺序跟随。两个文件都拉不到才报错，单靠 promotions 时行为与以前一模一样。
- **加载器自己的安装阶段也有进度了**（`ForgeInstaller` / `NeoForgeInstaller` 的 RUN 段）。这一段是跑官方 installer 的 java 子进程，它只吐日志不报百分比，原来界面上就是一个不动的圈。现在按收到的日志行数报进度、附上已用秒数与最后一行原文；`StepProgress` 新增的 `totalReliable` 把「这是行数不是字节数」这件事告诉界面，界面据此画一条来回扫的不确定进度条，而不是一条永远停在 0% 的实进度条（画成实进度条会让人以为卡住了）。
- **进游戏的语言能定了**（新增 `core/launch/GameLanguage.kt`）。Minecraft 自己的语言写在游戏目录的 `options.txt` 里一行 `lang:zh_cn`，以前启动器一个字都不碰它，中文用户装完第一次进去还是英文。现在设置里多一张「游戏语言」卡，默认「跟随系统」（按系统的 locale 映射，简中→`zh_cn`、繁中→`zh_tw`，其余按语言+国家三级匹配，都不中给 `en_us`），也可以固定成十种之一。落点在 `DesktopGameRuntime.launch` 里起进程之前：游戏一启动就读 `options.txt`，等它起来再改这一局不算数。写入只改那一行、其余行原顺序保留：整份重写会把游戏自己新加的键全丢掉。安卓端同样在 `startGame` 起 JVM 之前写一次。
- **新建实例的隔离有了全局默认**（`LauncherSettings.defaultIsolation` + `Instance.isolatedFollowsDefault` + `InstanceLayouts.effectiveIsolated`）。以前每个实例的 `isolated` 各存一份，新装的恒为「开」，想统一关掉只能一个个点。现在设置里有一张「新建实例默认隔离」卡，新装的版本标上「跟随设置里的默认」，改全局就一起变；单个版本想去掉跟随，到「版本设置 → 高级 → 版本隔离」把那个开关关掉再改，那一刻的生效值会被固化下来，不会因为取消跟随而跳回实例里存的老值。生效判断只加在 `InstanceLayouts.of(instance)` 这一个函数里，三十多个调用点一行没动。
- **安卓下载页能叠加载器了，而且能选具体版本**（`androidApp/.../preview/DownloadPage.kt`）。以前安卓端只有「下一个原版」，装模组加载器得等桌面端装好整个目录再拷过去。现在下载页多一组「原版 / Fabric / Quilt」，选 Fabric 或 Quilt 后会横向列出该游戏版本可用的全部 loader 版本，默认落在第一个稳定版。Forge 与 NeoForge 仍然不在里面，理由写在界面上：它们那个安装器是个 jar，得先起 java 子进程去跑，手机上既没有现成的 java 也没有起子进程的余地。与其给一个点了必然失败的下拉框，不如把原因写清楚。安装顺序是「先铺原版文件，再叠加载器」，因为加载器的 profile json 是 `inheritsFrom` 原版的，反了就起不来；加载器阶段有自己的进度（下载它的几个库时是真百分比，跑别的步骤时是不确定进度条），失败时会明说「原版下好了但加载器没装上，再点一次只补加载器」。装完不需要额外登记实例：安卓的实例列表一贯是扫 `versions/` 得来的，加载器的版本 json 落在那里，扫出来自然带 loader 标识。
- **安装目录里终于有 LICENSE 与 NOTICE 了**（`app-desktop/build.gradle.kts` 的 `syncLegalResources`）。这两份文件一直只躺在仓库根，装到用户机器上以后安装目录里一个字的许可都找不到：拿到了二进制、却看不到它按什么协议发布、里面带了哪些第三方东西。改了两处：① `nativeDistributions.appResourcesRootDir` 指向 `build/legal-resources`，`common/` 下的两个文件由 compose 插件复制进 `app/resources/`（`--app-content`），msi 装完就有；② `createDistributable` 结束再复制一份到产物根目录（贴 `Platypus Preview.exe` 那层），因为绿色版用户第一眼看的是根目录，不会往 `app/resources/` 里翻。为什么不用 `licenseFile`：那个只给 msi 安装向导那一步看，装完就没了，绿色版更没有。
- **可以自己定同时下几个文件了，界面上还说清实际在走哪个源**（对应待办第 2 条，`LauncherSettings.downloadConnections` + `DownloadPreference.connections`）。以前并发写死 16，用户嫌慢只能等。现在设置页「下载」里多一张「同时下几个文件」卡：一个「自动」开关（默认开着，走代码里的 16）、一条 1–64 的滑条、8 / 16 / 32 / 64 四个档位按钮，当前值写在旁边。改完立刻对之后的批次生效，不用重启。**单个文件内部的分段数故意不开放**：实测国内镜像对多段 Range 很敏感（同一份 23 MB 的文件，4 段并发跑过 82 秒，单连接只用 8 秒；还有一次 8 段只回 136 字节），做成可调项等于给用户一个「点几下就更慢」的旋钮。桌面与安卓都能改，安卓那份在设置页同一位置，启动时随 `applyProcessDefaults()` 灌进进程级偏好。
- **单个大文件也会拆成几段同时下了**（`HttpDownloader.trySegments`）。以前的多线程只是「16 个文件并行」，一个文件一条连接；原版安装里常有一两个几十 MB 的大 jar，它一个人就占了总量的多半，那条连接跑满之前整个安装卡在它身上。现在先发一个 `Range: bytes=0-0` 探一下对端认不认分段，认的话按体积切成最多 4 段并发拉（小于 8 MB 不切，单独一段也要至少 4 MB，否则握手开销盖过收益），每段落到自己的 `.part.<序号>`，全下完按序拼进 `.part` 再走原来的整体 sha1 校验与转正。分寸三条：① 服务器不认 Range、或某一段失败，整条退回单连接（断点续传语义原样保住，不会留下半个坏文件）；② 已经有半成品 `.part` 时不分段，接着老进度续传更省；③ 一个批次只给一个条目发分段名额，避免和 16 路文件级并行叠着把对端打到限流。用户点取消时，分段文件清掉后把 `CancellationException` 原样往上抛。若吞掉它，它会落到「这条地址不行」那条兜底分支上，被误当成源站问题去重试，取消就不灵了。
- **版本设置里能删实例了**（`InstanceDetailPanel` 的「高级」分区）。以前要删一个版本得退回实例列表去点卡片上的删除，而人往往是在版本设置里点了一圈才发现这一版不要了。现在「高级」分区最下面有「删除这个实例」：先 `InstanceDeleter.inspect` 统计要删多少文件，对话框里列出绝对路径与体积，存档默认保留（勾了才一起删），确认后改名 `.deleting-<时间戳>` 再递归删。不进回收站，所以文案里写清楚了。删完顺手 `instances.remove` 并关掉详情页，否则面板会停在已经不存在的目录上，点保存又写回一条指向空路径的登记。
- **安卓端实例详情也能查完整性、也能删实例了**（`androidApp/.../preview/InstanceDetailScreen.kt`）。桌面端「版本设置」里的那两件事以前在手机上都没有：出问题只能把整个目录删掉重下，而「删实例」在安卓上甚至要去文件管理器里手删 `versions/` 下的目录、再指望启动器下次扫描时忘掉它（`instances.json` 里仍留着一条指向空路径的登记）。现在详情页多两张卡：「检查文件完整性」与桌面端同一个 `InstanceIntegrity`（清单来自版本 json，含 `inheritsFrom` 合并，逐个比大小与 sha1，前五个问题文件给绝对路径，可以只补那几个）；「删掉这个实例」先 `InstanceDeleter.inspect` 统计文件数与体积再弹确认框，存档默认保留（勾了才一起删），确认后删版本目录、移除 `instances.json` 里那条登记、退回列表并重扫。删除按钮用 `OutlinedButton` 且摆在最下面：那是全应用唯一真的删磁盘文件的地方，手滑代价太大。
- **账号在账号页登录/切换/移除之后，启动页立刻认得**（新增 `androidApp/.../preview/AccountRevision.kt`）。手机上的页面各记各的状态：账号页加完一个身份，切回启动页那边手里还是进来时那份名单：用户看到的就是「明明授权成功了，还说没有账号」，得切走再切回来才好。桌面端不存在这个问题（一个 App 持全局状态）。现在 `useAccount(String)` 与 `forget(account)` 里各 `AccountRevision.bump()` 一次，启动页把 `AccountRevision.value` 当 `LaunchedEffect` 的 key 重读名单。没做成「共享一份账号列表」是因为名单的真相在 `accounts.json`、重读只要几毫秒，多一份内存副本反而要多管一套失效逻辑。
- **安卓端也有存档管理了**（新增 `androidApp/.../preview/SavesScreen.kt`）。桌面的存档页一直有，手机上完全没有，而存档是玩家唯一没法重新下载的东西：世界删了就真没了，重装游戏也不会把它变回来。现在实例详情里多一张「存档与备份」卡，点进去是一整页：世界列表（读 `level.dat` 拿世界名、游戏模式、版本、上次游玩时间，有 `icon.png` 就画缩略图，读不出元数据的世界标红而不是从列表里消失）、每个世界单独「备份 / 删除」、备份列表与「还原…」（还原时可以改名，目标重名要先勾「覆盖它」）、「导入存档包…」走系统的文件选择器（`ActivityResultContracts.OpenDocument`，选完拷进 `cacheDir` 交给 `Saves.importZip`，用完删临时文件）。删除仍然是「先备份再删」：备份失败就整个中止，不会出现「世界没了备份也没成」。自动备份的策略（开不开、隔几小时、每个世界留几份）也在这页里改，写的是同一个 `settings.json`；备份本身的触发点与桌面端一致：游戏**正常**退出后跑一轮（`LaunchPage.startGame` 里 `JvmBridge.start` 返回 `Ok` 之后读一次设置再 `SavesAutoBackup.run`），JVM 没起来或启动时抛了异常都不备，因为那时世界的文件可能正写在一半。为什么单独做一页而不是塞进详情页：「打开目录」在安卓上没有对应动作（改成复制路径到剪贴板），而世界的缩略图与逐行操作把版面撑得很长，塞进详情页会把「检查完整性」「删实例」这些挤到看不见的地方。
- **版本设置里能查文件完整性、只补坏掉的那几个文件**（新增 `core/instance/InstanceIntegrity.kt`，界面在「总览」分区）。启动失败最常见的原因不是 Java 不对，而是 client jar 没下完、某个库少了、`assets/objects` 里某文件是 0 字节：那些情况启动器只会抛一句「缺库」或者干脆闪退，用户既不知道是哪一层的问题，也没有「重下一遍」以外的办法，而重下一遍要几十分钟。现在「版本文件」下面多一块「检查文件完整性」：清单来自版本 json（`VersionResolver` 先把 `inheritsFrom` 链合并，再让 `DownloadPlanner` 生成应有的文件表，所以 Forge / NeoForge / Fabric 这些继承版本也能校验），逐个比大小与 sha1，分「没问题 / 缺了 / 坏了」三类列出来，前五个直接给绝对路径。两个按钮的取舍写在界面上：「逐个算 sha1」查得细但几 GB 的 assets 要几十秒，「只比大小」几秒钟过完但同样大小的坏文件发现不了。查完可以只补那几个有问题的文件，走的是原来那个 `HttpDownloader`：它按 sha1 判断要不要重下，坏文件整份替换、好文件一个字节都不碰，所以不用先手动删掉坏的；断点续传、镜像回退、单文件分段都在里面，没有另写一套下载逻辑。补完自动用同一种方式复核一遍，让界面上的数字是真的变好而不是「应该好了」。检查本身全程只读、不联网，用户点「检查」时不该有任何写盘动作。
- **安卓端「关于」页也能查更新了**（新增 `androidApp/.../preview/UpdateSection.kt`）。桌面端的关于页一直会自动查一次 GitHub Releases 并在有新版时给出下载按钮，手机上却什么都不说：用户在安卓上装完就再也没有「现在是哪一版、有没有新版」的入口，只能自己去仓库翻。现在这一页进来自动查一次，四态与桌面端同一套（查着/已是最新/有新版/查失败），有新版时给出发布日、说明的前几行、apk 附件的体积与「下载 .apk」按钮，底下另有一个「打开发布页」。与桌面端的差别只有一处：安卓不申请安装包权限，下载完由用户点开 apk 手装一次 —— 覆盖安装不会清掉存档与设置，那句话直接写在按钮下面。没有挂 apk 的版本会明说「这一版没挂 apk 安装包」，而不是给一个点了没反应的按钮。
- **安卓端的游戏目录搬进 `/sdcard/Platypus/game`，世界不再跟着启动器目录一起乱**（新增 `core/instance/GameRoots.kt` 与 `core/instance/GameRootCopier.kt`）。以前默认路径写死 `/sdcard/.minecraft`，和别的启动器抢同一个隐藏目录，用户在文件管理器里要开「显示隐藏文件」才看得见；而启动器自己的 Java 运行时在 `Android/data/<包名>/files/java`，安卓 11 起那一层又特别难进。现在什么都没装过时默认用 `/storage/emulated/0/Platypus/game` —— 一层看得见的普通目录，卸载启动器不会删它，存档照样留着。老位置（`.minecraft`、`minecraft`、`games/PojavLauncher/.minecraft`、`Android/data/net.kdt.pojavlaunch/files/.minecraft`）仍然认，只要里面已经有东西就继续用老的，不静默搬家：用户盘上放着几十 GB 的 `versions/` 与存档，搬家一旦半途而废就是既占了双份空间又不知道哪份能用。设置页与「关于」页显示当前目录的来源（鸭嘴兽自己的 / 老位置 / PojavLauncher / 自定义），来源不是新目录时多一个「复制到 game」按钮：只复制不删原件，目标已有同名文件跳过，单文件失败只记一笔不中断，成功后只把新路径填进输入框 —— 写盘仍然是用户点「保存」那一刻的事。选择复制而不是移动，是因为安卓的 `/sdcard` 是 FUSE，跨目录 rename 多半直接 EXDEV，而复制是加法，失手时原件还在。
- **能做成便携版了：数据跟着启动器目录走，不往系统用户目录写东西**（新增 `core/instance/PortableMode.kt`，装配点在 `DesktopServices.create`）。以前设置、账号、实例索引一律落在 `<游戏目录>/platypus/`，换个目录就看不到上次的选择；拷到 U 盘带到别的机器上更是连账号都要重登。现在在启动器目录（贴 `Platypus Preview.exe` 那层）放一个空 `portable.txt`，或者设环境变量 `PLATYPUS_PORTABLE=1`，数据就落到 `<启动器目录>/data/platypus/` 下。为什么用标记文件而不是「解压出来就自动便携」：后者会让用户在桌面随便解一下试用的数据全落在桌面，删掉文件夹就没了，而「我确实想带着走」是一个需要主动表达的意思。环境变量只认 `1`/`true`/`yes`/`on`，设成 `0` 一律按关闭处理 —— 写成 0 的人意思是关，不能因为「字符串非空」反着理解。拿不到启动器目录（比如以无头方式被别的程序调用）时不启用，`data/` 建不出来（只读介质、装在 Program Files 又没有写权限）时也退回常规位置并在控制台说明：那时硬报「已便携」等于骗人，表现会变成「设置保存了下次又回默认值」。便携目录压过游戏目录是刻意的：便携模式下游戏目录常被指到 U 盘里已有的那份 `.minecraft`，拔了盘游戏没了，账号与设置不该跟着一起消失。设置 → 其他里有一张「便携模式」卡，两种状态都写清楚现在数据在哪、要开怎么开、以及**不做自动搬回**（已经写在这份目录里的东西不会自己挪回去）。
- **安卓端的图形后端能自己下了，不用再满世界找 `.so`**（对应待办第 10 条，新增 `core/launch/AndroidGraphics.kt` 与 `androidApp/.../preview/GraphicsJobs.kt`）。安卓上跑 Java 版要一套把 OpenGL 调用转译成 GLES 的原生库（GL4ES 或 Zink，外加 LWJGL 的原生实现、字体、JNA、声音），以前这一层完全空着 —— 启动页只有三个选项按钮加一句「体积与许可证要单独决定，所以这一版不随包分发」，等于把找库这件事推给用户，而它并不在任何一个用户能想到的地方。现在「图形后端」卡片改成：选一个后端（GL4ES 稳妥、Zink 能上 GL 4.x），点「下载图形后端（约 N MB）」，进度条走完落到这个实例的 natives 目录里；已经装好的显示「已就绪」并给一个「删掉这套后端」。清单按 ABI 分四套（arm64-v8a / armeabi-v7a / x86_64 / x86），每个文件的真实字节数逐个核对过并在下载后按长度校验，长度对不上就删掉重来并点名是哪一个 —— 上游换过文件时，早失败一次总比装个坏的上去、到游戏里才毫无线索地闪退强。32 位 x86 上上游没有 `libOSMesa`，所以 Zink 在那套架构上直接不给选；LTW 上游没有预编译库，也如实写「暂时选不了」，手动放入单个 `.so` 的口子留着。来源用 PojavLauncher 的 `v3_openjdk` 分支 jniLibs（安卓上跑 MC 一直在用的那套），主镜像 `gh-proxy.com`、备用 `ghfast.top`、最后退回原生域，链路与 Java 运行时一致。进度放在进程级单例里，切页回来还能看到下到哪儿了。
- **安卓第一次打开会先走一页引导，把三件事一次办完**（对应待办第 11 条，新增 `core/setup/AndroidSetup.kt` 与 `androidApp/.../preview/GuidePage.kt`）。手机跟电脑不一样：电脑上游戏目录里有一份 `java.exe` 就能开始，手机上得由启动器自己下运行时（应用私有目录、外部存储不可执行）、自己下图形转译库，没有这两样，第一个实例建出来也点不动 —— 而这两件事分别藏在「设置 → Java」与「启动 → 图形后端」里，第一次打开的人不会自己去找。现在进应用先到「先准备三件事」：① 下载 Java 17（1.20.1 那一代要的就是它，不下 8 是因为只有老版本用得到）；② 选并下载图形后端；③ 查一次有没有新版。每件都有「已就绪」标记和各自的进度/失败文案，三件都好了主按钮才写「开始使用」，没好也可以点「先进去看看」（缺什么在主界面里还会再提醒一次）。判断层只放纯逻辑（走没走过、还差几件、一句话怎么讲），文件在不在、ABI 支不支持由界面读盘得出，所以它能像 `FirstRun` 那样被单测覆盖。设置里新加 `androidGuideAt` 而没有复用 `firstRunAt`：后者管的是正版账号那扇门，多出来的是 JRE 与图形转译两件事，混在一起以后想单独重走一遍引导就没法做。读不出设置时一律当作「不需要引导」—— 宁可不弹，也不要在读不出设置时把人锁在准备界面；写回失败也照走。
- **可以同时开好几个版本了**（新增 `core/launch/RunningGames.kt`，接线在 `ui/LaunchPage.kt` 与 `ui/App.kt`）。原来的 `busy = phase is Running` 是一个「整页只有一件事」的假设：只要有一个游戏在跑，启动按钮、实例卡片全被锁住，想再开第二个存档或多人的另一个版本，只能把前一个关掉。现在运行状态从页面里搬出来做成一张表（`RunningGames`），记录是「从本启动器起来的进程」，按实例目录归一化后的键索引，切页不丢。启动页侧栏多一句「结束这个版本的游戏」，卡片上标「运行中」并就地给一颗「结束」按钮，顶栏右端挂一个带数量的胶囊，点一下回启动页 —— 切到下载页时看不见还有游戏在跑，是这个改动最容易出的岔子。关窗改成先问一句：一个在跑都没问就让关，「只关启动器」那条会说明游戏会在后台活着、但下次打开看不到这几条记录，想停只能去任务管理器找 java；另一条「结束游戏并退出」会让游戏自己走一遍存盘再关。同一实例不许起两份（会互抢存档目录），这条仍然挡着。
- **能收进托盘了**（新增 `app-desktop/.../desktop/Tray.kt`）。点了这么久的叉一直是直接退出，游戏还在跑的时候退出等于把它扔在后台没人管。现在装了托盘图标：双击叫回窗口，右键有「打开鸭嘴兽」与「退出」，点叉且没有游戏在跑时直接收起，第一次收起会弹一条消息说「收到这里了」。托盘装不上（系统不支持、图标资源读不出来）时一切照旧 —— 界面拿不到托盘状态就不会出现点了没反应的选项，这是 `onHideToTray` 只在 `trayReady` 为真时才传下去的原因。
- **任务做完会主动说一声，窗口在后台时走系统气泡**（新增 `ui/Notices.kt`）。装一个版本、导一个整合包动辄几分钟，这期间人早就切走去干别的了，回来只看到一张「装好了」的卡，还得先想一下是哪个任务。现在完成那一刻在窗口右下角浮一张小卡，写清装的是哪个版本、用了多久，点一下就跳到启动页 —— 启动页本来就按上次游玩选中刚装那个。窗口藏在托盘里时界面上的卡没人看得见，这时候走 `TrayIcon.displayMessage` 弹系统气泡。不用 Snackbar 是因为它要 Scaffold，且会从底部挤走主按钮。
- **键盘能直接切页了**（新增 `ui/Shortcuts.kt` 与 `ui/KeyboardShortcutHook.kt`）。Ctrl+1 到 Ctrl+5 对应顶栏五项，Esc 关掉压在最上面的那层（版本选择 / 版本设置）。走的是 AWT 的全局 `KeyEventDispatcher` 而不是 Compose 的 `onPreviewKeyEvent`：后者要挂在 Window 上，而这些页面状态在 App 那一层，宿主不该为这个改一行。Esc 没副页面时必须放过去，否则下拉框和对话框自己收不到。组合键表在设置 → 界面里列着，顶栏那五项悬停也会写出来 —— 不写出来没人会知道它存在。这张表从 `Page.entries` 生成而不是手抄五行，加一页自动多一行，不会出现「表里还写着旧顺序」。
- **实例可以钉在列表最前面了**（`Instance` 新增 `pinned` 字段，卡片角上一颗自绘五角星，`ui/PinMark.kt`）。装了一堆版本之后，常玩的那两三个每次都要往下翻。排序规则里置顶压过其他一切（包括「登记的在前」）：手动钉上去的意思就是「不管别的规则，这几条我要一直看得到」，压缩包里带一堆外部版本时会特别明显。形参照 PCL 的「收藏的版本」，但落盘方式不同 —— 那家的 `IsStar` 写在版本目录下的 `PCL\Setup.ini` 里，我们把字段放自己的 `instances.json`：那个版本目录可能同时被别的启动器用着，往里塞私货是污染，对方卸载后还得清理。星是画出来的不是 `★` 字符：字体回退不可控，换台机器可能变成豆腐块，而这颗星是卡片上唯一表示「我钉过它」的东西。
- **多了个百宝箱，清日志垃圾与看盘谁占着**（新增 `core/instance/JunkCleaner.kt`、`core/instance/SpaceAnalyzer.kt` 与 `ui/ToolboxPage.kt`，在「更多 → 百宝箱」）。整合包玩久了 `logs/` 与 `crash-reports/` 能吃掉几个 G，而这两样游戏每次启动都会自己重写，删了没有任何后果；`.mixin.out` 同理。清理只碰这三样，存档、模组、配置一个不落，删之前先列清多少个文件多少字节，清完如实报几个被占着没删成。空间分析纯只读：根目录下每一项各占多少，按最大项归一画比例条（按合计算的话一个占 3% 的目录只剩几像素，比不画还难读），便携模式下启动器数据目录单独列一行。形参照 PCL 的「清理游戏垃圾」与「空间分析」，但**没搬它的「内存优化」**：Java 堆是启动参数说了算，替用户「优化内存」在桌面端只有负收益。
- **Java 该装哪个版本，现在直接说结论了**（新增 `core/runtime/JavaRecommender.kt`，接进启动页建议、实例详情「Java」卡、设置 → Java 的三处）。以前只有一个 `findExactMajor`：要么找到正好那个主版本，要么界面上一句「缺 Java N」—— 用户既不知道本机装的是哪几个，也不知道官方清单里有没有 N。现在折成四种结局并给出人话：本机就有（说清是不是启动器自己下的那份）、清单里有可以一键下、清单里一个都没有（把本机已装的几个主版本列出来，让用户自己装一份再回来选）、以及版本 json 还没读到时的「还不知道」。**仍然只认主版本完全相等**，不拿高版本顶：1.16.5 那代 Forge 在 Java 16+ 上会直接崩，悄悄换一份比明确报错更难查。设置 → Java 新增一张「各版本要的 Java」卡，把实例按 `GameJavaRules.requiredMajor` 分组，每组一行写着要几个、本机够不够、不够就当场下载 —— 装了一堆版本之后，“到底缺哪个 Java”这件事第一次能一眼看完。
- **能测一下两条下载源哪条真的快了**（新增 `core/download/SourceProbe.kt`，界面在设置 → 下载）。默认源是国内镜像，但镜像会按 IP 限速：实测过同一台机器上同一个地址从 8 秒掉到 229 毫秒，这种时段「优先国内镜像」反而是拖累，而用户手上没有任何办法看出是哪一边慢。现在多一张「测一下哪条源快」卡：官方源与镜像并发各取 256 KB 版本清单，逐行给出耗时与速度，最快那条标出来，再给一颗「照这个改」把结论直接落成源偏好。**没做成下载时自动测速**：每次下载前先探两条要多花几秒，而镜像在绝大多数国内网络下确实更快，为少数情况让所有人付代价不划算；测速本身也要发 Range 请求，而镜像对多段 Range 敏感（见下条），自动测速反而可能把这一批请求推进限流。单文件分段数依旧不开放，理由不变。
- **安卓端也有了同一套动效、浮卡提示、收藏星，还能搜实例**（新增 `androidApp/.../preview/Motion.kt`、`Notices.kt`、`PinStar.kt`，接线在 `MainActivity.kt`）。安卓这一端一直是「能用就行」：换页是整块内容瞬间替换，装完东西只有原页面那行字，实例列表钉住的星画不出来。现在三样都补上了，形态对着桌面那一份写而不是另发明一套 —— 同一个词在电脑和手机上指两套动效，用户会以为两个软件。① 动效时长 120 / 180 / 260 改成手机用的 120 / 180 / 240，动画一律走 `motionMillis`，设置 → 通用里新加「少动一点」勾选框，勾上全部压到 1 毫秒；这个开关在手机上比桌面更有用 —— 省电模式、老机型、晕动症都希望界面别晃，而手机系统那个「移除动画」开关各家实现不一致，不能指望它。② 浮动提示与桌面同一份语义：装完模组 / 整合包 / 服务端在右下角浮一张卡，五秒自己收掉，最多摞两张，点一下按 `Tab|二级项` 跳过去 —— 手机上切页比桌面更快，装完那一刻人几乎肯定已经不在那一页了，原页面那句 message 等于白写。③ 收藏星改成用手画（`PinStar.kt`）：`ui/PinMark.kt` 只有 jvmMain，桌面的 Composable 在手机上根本编不进去；空心用描边不用淡色实心，淡色在亮色卡片上几乎看不见。④ 实例页加了搜索框，但只在实例多于四条时才出现 —— 手机上滚一屏也只放得下四五条，只有一条版本的人多一个框纯是噪音；卡片上还补了一行「上次玩」，玩过几次之后真正想找的往往就是「上次那个」，没玩过的不写这行，免得把有信息的那几行挤淡。
- **登记的实例被从资源管理器里删掉之后，列表里不会再留一条点不动的死条目**（新增 `core/instance/VersionNames.kt`，接进桌面与安卓共十处扫描点）。实例列表是「`instances.json` 里登记的 + 扫 `versions/` 扫出来的」合并结果：扫描那一半反映磁盘现状，登记那一半永远不会自己消失。于是把版本目录手动删了、或者游戏盘拔了之后，列表里留着一条还带着内存与 Java 配置的条目，点启动要等几秒才报「目录不存在」，点详情是一页空白。现在合并之后过一遍 `pruneMissing`：只从**展示列表**里摘掉，**一行都不写盘** —— 磁盘可能只是暂时不在（移动硬盘拔了、网盘没挂载），真删了登记，插回来的人得重配一遍内存与 Java。判据用扫描时已经列过的 `versions/` 目录名（`ScanResult.versionNames`），不为每条再 `File.exists()` 一次；`null` 表示这次压根没扫到 `versions/`（读盘失败、目录还没建），此时**不动任何条目** ——「没扫到」不等于「里面是空的」，这两个混淆起来会一次性吞掉整个列表。摘掉的条数在页顶给一句灰字，点明「把盘接回来或把目录放回去就会重新出现」，否则用户会以为登记被清掉了。
- **实例能自己分组，按组摆开**（新增 `core/instance/InstanceGroups.kt`、`ui/GroupDialog.kt`、`androidApp/.../preview/GroupDialog.kt`，卡片上多了「分组」按钮）。装到十几个版本之后，列表按「登记的在前、玩过的在前」排也还是找不到东西 —— 真正想找的是「上周联机那几个」「Mod 战斗那套」。现在每条实例可以挂一个组名，页面上多一个「按组摆」开关：命名组按名字排在前面、未分组恒在最后一段，组内仍按原来的顺序（钉住的还在最前）。**默认是不分段**：老用户进来看到的应该还是原来那一整片，突然被切成几段会以为列表错乱或实例丢了，所以只有手动点过「按组摆」、或者刚给某条实例分过组之后才切过去。**一个组是一个字符串，不是标签列表**：列表按段摆，一条实例若属两组就得在两段各出现一次，之后删掉一处、启动另一处、改内存只改了一段，用户会看到同一件事在两个地方不一样 —— 要多个归类就用「Mod-战斗」这种名字。组名统一走 `normalizeGroupName`（首尾空白与全角空格收掉、连续空白折一个、最多 24 字），界面输入与手改 `instances.json` 两条路都过它，否则会出现「Mod」与「Mod 」两个长得一样却算两组的段头。**落盘只写 `instances.json`**，一行都不碰版本目录（那个目录常被别的启动器、整合包、甚至从电脑拷过来的文件夹共用，塞私货是污染，与收藏星同一条理由）；对「仅扫描到」的外部实例也开放分组，保存时会顺手把它登记下来 —— 不登记的话下次扫描分组就丢。手机端是同一套语义，候选组排成竖排文字按钮而不是芯片：竖屏上一行放不下两个多字的组名，芯片会折成参差不齐的两三行，比列表还难扫。
- **列表里的图标不再在组合线程上解码，同一张图也不重复解**（新增 `ui/IconBitmap.kt`）。模组、组件与存档三处的图标原来都是 `remember { file.inputStream().use { loadImageBitmap(it) } }` —— 解一张 40dp 的 png 看着不起眼，但列表一次进来十来个就落在组合线程上，而组合线程一卡整帧就跟着往后挪，滚动时那种「跟手不跟手」的差别就出在这儿。现在统一走 `rememberIconBitmap`：先画首字母占位（本来就有的降级路径），`Dispatchers.IO` 上解完再换图；解过的按「路径 + 长度 + 修改时间」缓存，整合包里换了图、或者存档里截了新缩略图都会重解。坏图也把 null 记下来：文件坏了的话，每次重组都重读一遍、重解一遍、再失败一次，比成功还贵。**它不体现在切页帧时间上** —— 空列表里没有图标负载，改前改后各跑三次，热态切页 33–43ms 对 31–43ms，在噪声内；量它得用滚动负载，数字见下面「校验」里那条滚动探针：60 个真带图标的 jar，同步解一遍 350–360 ms，改成 IO 上解之后同样的滚动逐帧只要 2–3 ms。
- **界面卡不卡，现在有数字可查了**（新增 `app-desktop/src/test/.../FrameProbe.kt` 与 `ui/src/jvmTest/.../ScrollProbe.kt`，两个开发期探针，不进发行包）。上一版只能凭感觉说「切页不流畅」。现在用 `ImageComposeScene` 无窗口渲染整棵树，按 Ctrl+1..5 走真的 AWT 键盘派发切页（与用户按键同一条路径），自己推 16.67 ms 一帧的时钟，量「组合 + 布局 + 绘制」整段；滚动另有一个探针，搭一屏 60 个条目的已装列表，每帧真的发一个 `PointerEventType.Scroll` 再渲染。自带的负载是现场造的（临时目录里 60 个 jar，每个带最小 `fabric.mod.json` 与一张 256×256 渐变噪声图），跑完自己删，所以换台机器 clone 下来直接能跑。**这些数字能被复核**：热态切页首帧 12–25 ms（0.7–1.5 帧），紧接的第二帧 8–12 ms；冷启动首帧 283–392 ms、冷进页 131–234 ms，但那是一次性成本 —— 同一进程第二遍就降到 54.7 ms 与 21.9–45.6 ms，整轮加载 7854 个类里本项目自己只占 518 个（6.6%），大头在 compose 与 JDK。所以「不流畅」的体感来自切过去那一次顿挫，**不是动画逐帧掉帧**：逐帧追踪 16 帧里只有第 0 帧 24.8 ms 超预算，后面 15 帧都是 3–8 ms。


### 修了什么

- **服务端不回包时，点「发送」会把整个界面冻住四五秒**（`ui/ServerConsole.kt` 的 `ServerRuntime.send`）。RCON 的超时是「连接 3 秒 + 回执 5 秒」，而这个函数一直用 `runBlocking` 在**调用线程**上同步等，两处「发送」按钮的回调恰好就在 AWT 事件线程上 —— 服务端进程还在、但 RCON 那边不说话时（装了个大整合包正在加载、或者远端机器卡住），实测界面冻住 **4705 ms**，用户看到的是「点了没反应，过一会儿才刷出五个字」。现在 `send` 改成 `suspend`，等待落进 `withContext(Dispatchers.IO)`，四处调用点（联机页两台服务端卡片、设置面板的发白名单/发 op/踢人）各自在已有的 `rememberCoroutineScope()` 里 `launch`。同一个假 RCON 复测：**界面冻结 4705 ms → 0.76 ms**，命令的往返照旧 4703 ms —— 该等的时间一秒没少，只是不再占着事件线程。顺带一个行为变化：联机页那个输入框现在立刻清空，不等回执。新增回归测试 `ServerCommandThreadingTest`：自造一个「登录成功但一句回执都不发」的假 RCON，把调用放进 `Dispatchers.Swing`（与产品的 `rememberCoroutineScope()` 落在同一条线程上）再量事件线程的等待时间，阈值 500 ms。把 `send` 临时改回 `runBlocking` 时它报 `界面线程被堵了 4706.9692 ms`，改回 `withContext` 后通过 —— 这条测试是能抓住回归的，不是只测「协程里能不能调用」。
- **简洁档当时只「少显示几块」，没有省下动效**。用户补的口径是「简洁模式意思是关闭动效等影响性能的模式，核心是提升性能用」。现在简洁档下所有动画时长压到 1 毫秒，与设置里那个「少动一点」走同一条 `motionMillis` 通路，判定收在一个纯函数 `UiPolicy.effectiveReduceMotion` 里（单向覆盖：简洁档压过勾选框，切回完整档立刻恢复）。设置页那个勾选框在简洁档下的说明也跟着换文案，否则人在这一档里点它毫无反应，只会以为开关坏了。
- **程序更新一次，之前填过的应用 ID 与服务地址可能就没了**（对应待办第 14 条，改动落在 `core/settings/JsonSettingsRepository.kt` 与 `SettingsRepository` 接口）。应用 ID、镜像服务地址、CurseForge Key 这三格，程序自己永远变不出新值，只有用户手动填得出来；而写设置的地方全应用有十几个（点保存、切账号、换配色、换界面模式、换下载源、首次运行那扇门关掉时记一笔……），以前任何一处拿着一份不完整的 `LauncherSettings` 写一次盘，这三格就永久变成空串，用户得重新去申请、重新找地址。现在 `save` 落盘前先看一眼盘上那份：传进来的为空、盘上有值，就留盘上的；用户在界面上**亲手清空**时走 `keepUserFilled = false` 那支，该清就真清（判据是「与打开这一页时读到的那份比，这三格有没有被动过」）。配套两件留档的事：盘上那份解析不出来时（用户手改坏一个括号），先把损坏原文另存一份 `settings.json.broken-<时间戳>` 再写新的，并从那团文字里把三格拣回来 —— 否则改坏一个逗号、重启一次设置就全没了；每次**内容真的变了**的覆盖写之前把上一版留成 `settings.json.bak`，给「被别的调用点冲掉了」留一条回退路（判断内容变化前先抹掉 `updatedAt`，否则「点一下换配色」这种重复落盘会一直刷同一份备份）。
- **跑 Forge / NeoForge 安装器时，进度条上的字一秒变几十遍，最后几行根本看不清**（对应待办第 12 条，新增 `core/install/InstallerRunTicker.kt`）。官方 installer 是外部 java 子进程，不报总进度，只能数它打了多少行；原来每读到一行就往界面上推一次，一次安装实测 **29777 行 / 116 秒**，等于三万次状态更新，进度条看着在抖、每行 detail 又都不一样，想看清它到底在干什么几乎不可能。现在日志仍全量写进 `<版本目录>/<版本 id>-install.log`（排查要看的就是那份文件），推给界面的改成按秒节流：`InstallerRunTicker` 每一行都记账，**行数一笔不漏**，但只每秒吐一次「已跑 N 行 · 已用 M 秒 · 最后一行」，最后一行截到 96 字。第一行一定推出去 —— 否则跑起来头一秒界面毫无变化，又要怀疑没开始。时间源可注入，单测用假时钟走完一秒，不真的 sleep。装 Forge、NeoForge 与服务端 installer 三处共用这一个节流器。
- **导入完发现 `mods/` 是空的，界面却只说「0 个文件要下载」**（对应待办第 8 条，新增 `core/modpack/ModpackContent.kt`）。查下来不是导入丢了文件：用户那个包（`1.20.1-Forge_47.4.28.zip`，4378 条目）里 `overrides/mods/` 只有一条目录条目、**全包零个 jar**，是导出时没把模组带进去。但界面上完全看不出来 —— MCBBS 格式的清单 `files` 恒为空，预览面板只能报「包内没有额外文件，只有 overrides」，用户只能靠装完再看 `mods/` 猜。现在预览时顺手统计一遍包内配置层：`ModpackContents.scan` 只读 zip 条目名（不解压），按顶层目录数出文件数与模组 jar 数，面板上直接写「配置层 4374 个文件：tacz 3324 个文件 · config 959 个文件 · saves 83 个文件 …」；MCBBS 包在 jar 数为 0 时再加一条警告「包里的 mods/ 是空的（0 个 jar）：导入后不会有任何模组。如果这份包是导出的，导出时请确认勾选了「模组」」，配置层一个文件都没有时说得更重。统计规则与 `ModpackOverrides` 共用同一套路径换算，`.jar` / `.jar.disabled` / `.jar.old` 都算模组；目录条目要先跳过，否则 `overrides/mods/` 会被当成一个文件（单测里踩过）。
- **装完之后同一屏上有三处在讲同一件事，而「去启动」在整页最下面**（`ui/DownloadsPage.kt`，对应待办第 3、4 条）。原来装完时：顶部状态卡的进度条停在中间不动、「装好了」的正文写一句、页面下方另有一张卡再写一遍「实例已就绪 / 游戏目录 / Java」并放按钮，页面下方那条灰字提示还重复第三遍。现在合成一处 —— 进度条走满 100%，停 5 秒让人看清「真的满了」，然后卡片平滑收矮成一行，右侧留着「去启动」；游戏目录与 Java 挪进那 5 秒里显示；页面下方那张卡整块删掉；装完时不再重复写灰字。5 秒是用户点名的时长（走满就消失来不及确认，一直停着又像没结束）。
- **同一个（游戏版本, 加载器）再导入一个整合包，会把先前那条实例覆盖掉**。以前第二次导入沿着同一套「游戏版本 + 加载器版本 → 版本目录名」的规则算路径，落点必然是第一次那个目录：两个包的 `mods/` 挤在一起，`instances.json` 里那条登记也被就地替换，用户看到的就是「导入完只剩一条」或「后导入的把前面的盖了」。现在一键装那一步开装前先记下 `versions/` 里已有的目录名，装完发现目标 id 原本就在时，复制出一份带 `_2` 后缀的新版本目录（只带版本壳：版本 json 与目录里那份客户端 jar —— Fabric/Quilt 这类 `inheritsFrom` 型版本的 jar 本来就在父版本目录里，不会跟着复制；`mods/` `saves/` `config/` 这些一律不跟过去，两个包的数据从一开始就是分开的），json 里的 `id` 改写成新目录名，再登记成第二条实例，名字带一个「 (2)」以便区分。后缀用下划线而不是连字符，因为四个加载器的版本 id 反解正则都不认 `_`、而 `InstanceScanner` 认目录名里的加载器版本时会先去后缀再匹配，所以复制品照样显示成「Fabric 0.15.11」而不是掉回原版。只有整合包导入走这条新路（`ModpackImporter` 传 `duplicateIfExists = true`）；下载页的一键装与「新建实例」表单保持原样 —— 那两处再点一次本来就是「我就要这一个目录」的意思。
- **装完带加载器的版本，列表里会多出一个纯原版**。这不是装了两遍：安装器只登记带加载器的那一条，原版目录是装加载器的前置（加载器靠 `inheritsFrom` 从它拿 client jar 与库），而实例列表是「登记的 + 扫 `versions/` 扫出来的」合并起来的，扫描器把那个原版目录也当成一个实例列了出来。现在把「纯原版、没有 `inheritsFrom`、又被别的版本继承」的目录判成库目录，不进列表；登记那边同样折叠：只挡扫描层不够用，因为用户很可能先单独下过原版、后来才在同一个目录上补装加载器，那条原版是被**登记**过的，`mergeInstances` 里它一直活着。条件三个必须同时成立：自己就是加载器版本、或没人继承它的原版，照常显示。
- **图标用错了：孵化版那只幼体被当成了通用图标**。根因不在版本号判断上，在资源本身：`app-desktop/src/main/resources/icon/platypus.png` 与 `platypus.ico` 这两份「通用兜底」里存的实为幼体，而窗口标题栏、任务栏读的正是 jar 内这个 `icon/platypus.png`（`Main.kt` 的 `loadWindowIcon()`），所以不管什么通道，窗口图标永远是幼体。现在资源目录里有四份（`platypus-baby.png/.ico`、`platypus-adult.png/.ico`），`Brand.isPreview` 挑一份，jpackage 的 fallback 也按通道挑（linux 只吃 png，之前那处把 `.ico` 传给 linux 也一并修了）。安卓那边把 11 个 mipmap 图标全部按成年图重新生成（自适应图标的前景层抠成透明底、主体按 0.62 缩放居中；传统图标深色底 + 主体 0.82 + 22% 圆角）。
- **下载默认改走国内镜像**（`DownloadSource.DEFAULT` 从 `AUTO` 改成 `MIRROR`）。用户反馈「下载比较慢」，查下来不是并发不够（`HttpDownloader` 本来就是 16 个文件并行），是默认源优先：国内连 Mojang 官方源基本是先等 30 秒连接超时再落回镜像，第一个文件就白等半分钟。镜像坏掉有 sha1 兜底、判失败会退回官方源，所以把默认调过来风险很低。设置页里仍可切回「官方源优先」。
- **loader 版本的下拉按钮太小点不着**（`DownloadsPage.kt` 的 `LoaderPickerRow`）。原来那个「选 loader 版本」是一行小字，点击区跟文字一样大。现在按钮最少 180dp 宽、44dp 高（不到 44dp 的点击区在触屏上很难命中），文案改成会显示当前选中的版本号，下拉列表从 120dp 放到 240dp、每行竖向留白从 6dp 加到 10dp；Minecraft 版本列表也从 132dp（只够露三四行）放到 200dp。
- **点「一键安装」但条件不满足时的提示没人看得见**。那句「先选一个游戏目录」原来在版本列表下方，而按钮在上方，点完没反应又滚不到提示。现在提示直接渲染在按钮正下方。
- **失败后点「重试这一步」，界面上没有任何变化**。这条重试按钮与主按钮调的是同一个 `startInstall()`，而提示文案只在非失败态渲染（`phase !is InstallPhase.Failed`），于是「上次装失败、这次点重试、前置校验又没过」时一个字都不出现，用户只看到那块旧的红字，判断按钮是死的。三处改：① 提示区的条件改成「有文案就显示，且不与失败原文重复」，失败态下的校验提示因此第一次能显示出来；② 两个按钮的点击统一先滚回页面顶部，状态摘要卡在那里 —— 真开始了会立刻看到蓝色进度卡，校验没过会立刻看到红字，不再依赖用户自己往上翻；③ `OneClickRunner.start` 在「上一次还在跑」时原来静默 `return`，现在留一句话说明，并提示可以点取消。
- **设置里选「跟随系统」，进游戏的语言其实没被写**。设置项空串表示跟随系统，`GameLanguage.resolve` 会把空串映射成本机语言，但两端写 options.txt 的地方都先拿 `isNotBlank()` 挡了一道：空串那一支整段跳过，文件里保持游戏上次记下的值，看上去就是「这个开关没生效」。桌面端（`DesktopGameRuntime.launch`）与安卓端（`LaunchPage.startGame`）都改成无条件走一次，新增 `GameOptions.ensureLang` 把结局分成三种：文件里本来就是它、这次真写进去了、写失败，两端照各自的方式播报（桌面进日志、安卓进启动后的提示行），不再把「值本来就对」当成写失败。设置页的选项与说明同步改成「跟随系统语言」并写明启动器界面只有中文，避免误以为跟的是启动器语言。
- **装到一半的版本会先一步出现在实例列表里**。原版与加载器是两次写 json（`VanillaInstaller.plan` 一进 PLANNING 就落盘 `<id>.json`，加载器随后再写自己那份），而实例列表是「登记的 + 扫 `versions/` 扫出来的」合并结果，扫描器只认「目录里有 json」这一件事，于是装加载器的过程中用户会先看到一个原版实例冒出来，接着再冒出一个只有半套库的加载器实例 —— 看着像装重复了，其实只是还没装完。现在安装链路给正在写的版本目录挂一个 `.platypus-installing` 标记（新增 `core/instance/InstallMark.kt`），`InstanceScanner.scan` 见到就跳过整个目录，四个加载器的 `installedLoaders`（界面上「已装版本」那几条）也照同一份判据过滤；原版与四个加载器（Fabric/Quilt/Forge/NeoForge）在写盘之前就挂上，成功、失败、取消都在 `finally` 里撤掉。标记超过 6 小时视为残留（装着装着被强杀的情况）自动忽略并删除，否则那个目录会一直不显示。选择标记而不是「先写到临时目录、装完再搬」：Forge/NeoForge 的官方 installer 硬性要求父版本 json 已经在该目录里，搬目录会正面冲突。
- **下载时看不出现在走的是镜像还是官方源，重试之后还越来越慢**（对应待办第 6 条）。界面上只有一句「正在下载游戏文件」，于是「是不是偷偷切回官方源了」只能靠猜。三处改：① `DownloadProgress` 与 `StepProgress` 各带一个 `activeUrl`（最近一次真正发出去的地址），状态行后面就写「镜像 bmclapi2.bangbang93.com」或「官方源 piston-data.mojang.com」—— 报的是实际在用的那条，不是设置里的偏好；② 点重试时先把源偏好重置回设置里的值，不再沿用上次失败后残留的候选序；③ 真正让「重试更慢」的那一环是失败地址没被记住：一个地址挂了，同批次里剩下的几百个文件还各去撞它一次，每次 15 秒连接超时，白等几十分钟。现在 `HttpDownloader` 里有个 `AddressMemo`，同一批下载里某地址累计失败 3 次后剩下的文件直接跳过它（定 3 不是 1，因为单次失败可能只是那个文件的问题；下个批次重新计数）。
- **断网之后进度还会往前拱一小段，让人以为在偷偷下**（对应待办第 5 条）。这多半是内核缓冲里已经收下的字节在断网那一刻被一次性读出来，属于正常现象；问题在于界面不说实话。现在下载中每 500 ms 刷一次「距上次收到字节过了多久」，超过 10 秒就在状态行后面接「已 N 秒没收到数据」，`activeUrl` 与它一起给，用户能立刻判断是卡在网络上还是自己断网了。门槛定 10 秒：镜像时不时卡三五秒再吐一批，太低会一直闪。
- **版本号退回 `0.8.0-preview.21`、安卓包名加回 `.preview`**。这是按用户判断来的：`1.0.0` 那一版问题不少，不够格占正式线的第一个号，所以正式线留空、从修好之后重新起算，期间的修复都按 `0.8.0-preview.N` 走。安卓的 `namespace` / `applicationId` / `versionCode`(80021) / `versionName` 与 JNI 那两个导出符号一起改回来：构建脚本里那条 `check(applicationId == expectedId)` 保证两边不会各改一半。

### 已知限制

- **2026-11-17 验收时又攒了一批待办，还剩这些没做**：下载速度与镜像源提速；安卓端仍旧起不了游戏（图形后端已经能自动下载了，起不来是 `dlopen` 那一层的问题，见下一条）。每一条的用户原话、已核实的代码位置与还没验证的猜测分开写在本机的 `docs/62-daiban-qingdan.md`（`docs/` 按仓库约定不进 Git，只有维护者能看到）；具体做哪条按那一篇的编号推进，做完就把状态与版本号回填进去。「整合包导入同版本同加载器会覆盖」「导入后 mods/ 为空」「成功卡和灰字重复、进度条该走满后收成一行」「启动提示被挡在页面下方」「多线程 / 连接数设置」「断网后进度还会走一小段」「重试后疑似切回官方源」「安卓的启动器产物散在手机存储根目录」「安卓缺一个首次打开的引导页」「安卓缺图形后端（用户要求改成自动下载）」「安装加载器时日志刷屏」这几条已经做掉了（见上面几节）。
- **用户提的 17 条里这一版修了十五条，图形后端那条补到了「能自己下载」**。还没做的两条：安卓端的 Forge / NeoForge（要起 java 子进程跑安装器，手机上做不到）、安卓端还是起不了游戏。后者现在不是「缺文件」了 —— 转译库会自己下、JRE 会自己下，卡住的是 Android 10（API 29）起对 `dlopen` 的限制：`targetSdk >= 29` 时只能打开系统库与 APK 里的 `lib/<abi>/`，打不开应用私有目录里的 `libjvm.so`，而应用内起 JVM 的 `libjvm.so` 必然在那里。这是运行层的问题，不是补几行代码的事。
- 安卓包仍是 debug 签名（`C=US, O=Android, CN=Android Debug`），要在真机上长期装得换 release 签名。
- `LICENSE` 与 `NOTICE` 现在在产物根目录（贴 exe 那层）与 `app/resources/` 各一份，但 `NOTICE` 里列的那些第三方库的**完整协议原文**仍然只在各自的 jar 里，没有随包附一份汇总文本。

### 校验
- 2026-11-22 滚动探针改成能直接当回归跑：不传 `-PscrollDir` 时自造负载（临时目录里 60 个 jar，每个带最小 `fabric.mod.json` 与一张 256×256 渐变噪声图），跑完自己删，所以 clone 下来直接 `:ui:scrollProbe` 就有数字，不再依赖某台机器上的 `dist/_scrollmc`。判据从「打印了就算」变成 `PASS/FAIL` 行加退出码，阈值比实测宽 3–8 倍，拦的是量级变化而不是几毫秒抖动；另加聚合任务 `:ui:verifyUi`（`jvmTest` + `scrollProbe`），故意不挂进 `check`。实测自造负载：冷态首帧 312.6–355.2、整列打开 393.6–454.0，滚动 median 1.7–2.0 / max 7.8–11.5；暖态首帧 102.0–133.4、打开 146.7–177.3，滚动 median 2.3–3.5 / max 4.5–7.2，`:ui:verifyUi` 五条断言全绿。
- 同一轮把这个探针**守不住什么**也量清楚了：把 `IconBitmap.kt` 里的 `withContext(Dispatchers.IO)` 去掉、改回同步解码再跑，四条断言**仍然全过**（首帧 351.2 vs 355.2，整列打开 535.7 vs 454.0，+18%）—— 首次组合那一帧本身有几百毫秒的类加载噪声，一屏十来个图标的同步解码淹在里面。所以这条退化靠 review 与探针里并排的 `[legacy] sync-decode` 参考数字（同步解 60 张 105.4 → 142.5 → 276.9–325.6 ms，随合成图变复杂而上升）守，不靠阈值。能守住的是「每次重组都重解」「整列滚动重新组合」这类量级变化。这段已写进代码注释，免得下一个人以为阈值能兜住一切。
- 「首屏骨架 + 延后组合」试过，**实测否决，不做**。三组对照各跑独立 JVM：现状一帧组合完 first = 177.9 / 184.2 / 191.2 / 190.0 / 192.4 / 196.2 / 199.1 / 212.4 ms；先画一帧骨架、第二帧才组合真页面，frame1 = 44.1–55.0 但 **frame2 = 523.4–550.8**，到内容 567.5–602.7；把骨架换成只剩一块纯色底（排除「骨架自己太贵」）反而更慢，frame1 = 46.1/49.0、frame2 = 575.0/593.2，到内容 621.1/642.2。也就是说贵的不是骨架，是「把真页面的组合推到第二帧」这件事本身 —— 少了首帧那条类加载预热路径，第二帧要 520–590 ms，比直接组合贵三倍。临时探针与任务跑完已删。
- 2026-11-22 这一批（滚动探针改成回归）跑 `:ui:verifyUi :core:test :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 23s`，0 条 `e: `；全量单测 **119 个类 1391 个用例，0 失败 0 错误 0 跳过**（core 105 类 1282 例 + ui 14 类 109 例，本轮没加用例）；`:ui:scrollProbe` 五条断言全绿（冷态首帧 321.6 ms、暖态首帧 108.0 ms、暖态滚动 median 3.0 ms、暖 0/40 帧超预算、冷 0/40 帧超预算），`[legacy] sync-decode 60 icons = 277.0 ms`。（`ui/src/jvmTest/kotlin/io/github/huang404yan/platypus/ui/ScrollProbe.kt`，开发期用，不进发行包），把上一条图标改动缺的证据补上了。做法是照已装列表的结构搭一屏（`Column` + `verticalScroll` + 60 个 `ComponentRow`），用 `ImageComposeScene` 无窗口渲染，每帧发一个真的 `PointerEventType.Scroll` 再 `render`，量「组合 + 布局 + 绘制」整段。负载目录 `dist/_scrollmc/versions/1.20.1-test/mods/` 里是 60 个真 jar（每个 1,320,675 B，都带根级 `icon.png`，合计 79,240,500 B），所以每个图标都真解得出来，不是走的「没图」那条降级路。测出来：冷态（图标没解过）滚动 40 帧 median 1.8 / mean 3.0 / max 25.8 ms，只有 1 帧超 16.7；热态（命中进程级缓存）median 3.0 / mean 2.9 / max 5.1 ms，0 帧超预算。**对照是同一份代码里并排放的另一段**：把 60 张图按改动前的写法在调用线程上同步解一遍，稳定 **346.8 / 360.0 / 360.4 ms**（用独立临时缓存目录，保证不是命中缓存）。也就是说十几个条目一屏，改前是 60–90 ms 全压在组合线程上，改后备成 2–3 ms 的帧。滚动真的滚到底了（`offset 0 -> 6850`），不是事件没生效造成的假快 —— 这一条是特意打印出来才敢写结论的。
- 2026-11-22 之前记录过「15 个实例时无头帧探针偶发 `LayoutNode N not found in RectList` 崩溃」，本轮用真窗口复验，结论是**无头环境的问题，不是产品的问题**。新增 `:app-desktop:windowProbe`（`app-desktop/src/test/kotlin/io/github/huang404yan/platypus/desktop/WindowProbe.kt`，开发期用）：真的开一个 `JFrame` + `ComposePanel` 跑整棵界面，按 Ctrl+2..5、Ctrl+1 循环切页 20 轮，每轮用 `Robot` 抓一张屏算 hash 证明画面确实换了。在 15 实例的目录（`dist/_mc15`）上：**EXIT 0，19/19 轮画面都变了，未捕获异常 0 条**。同一目录跑无头探针连跑 4 次也全是 EXIT 0、`not found in RectList` 命中 0 次（热态切页 download 30.1 / link 29.9 / settings 31.4 / more 15.2 / launch 18.4 ms，冷进页 148.9 / 152.9 / 215.7 / 52.9 / 38.7 ms）。所以那条崩溃是 `ImageComposeScene` 自推帧路径上的竞态，既不复现于真窗口，也不随实例数稳定触发；不打算为它改产品代码，探针留着，真再遇到就用 `windowProbe` 复核。
- 2026-11-22 这一批（服务端命令不再堵界面）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 19s`，0 条 `e: `；全量单测 **119 个类 1391 个用例，0 失败 0 错误 0 跳过**（core 105 类 1282 例 + ui 14 类 109 例；上一批 118 类 1390 例）。新增 1 个测试类 1 例 `ServerCommandThreadingTest`，它的有效性是反过来证过的：把 `send` 临时改回 `runBlocking` 再跑 → `BUILD FAILED`，断言原文 `java.lang.AssertionError: 界面线程被堵了 4706.9692 ms，命令的等待又跑回事件线程了`；改回 `withContext` 后 `BUILD SUCCESSFUL`。为让测试落在与产品相同的线程上，`ui/build.gradle.kts` 的 `jvmTest.dependencies` 加了一行 `implementation(libs.kotlinx.coroutines.swing)`（坐标 `gradle/libs.versions.toml:15` 早就有，`app-desktop` 一直在用）。修前的 4705 ms 是另用一段临时探针量出来的，探针跑完已删。
- 2026-11-22 这一批（图标解码移出组合线程）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 12s`，0 条 `e: `；全量单测 **118 个类 1390 个用例，0 失败 0 错误 0 跳过**（core 105 类 1282 例 + ui 13 类 108 例；上一批 117 类 1382 例）。本轮新增 1 个测试类 6 例：`IconBitmapsTest`（缺文件与空路径都给空、坏文件不抛异常、同一张图解一次、解失败不重试、文件改过键会变、超过上限挤掉最久没用的）。缓存那层特意做成泛型 `IconCache<T>` 再单测：真拿 `ImageBitmap` 当测试替身会去初始化 skiko 原生库，而单测类路径里没有它，实测直接 `NoClassDefFoundError: Could not initialize class org.jetbrains.skia.Image`。
- 上一批留的「预建值不值得」已经量出来了，结论是**不值得**：新增 `-PframePrebuild` 开关（先把每页走一遍再量冷进页），三次连跑预建本身要 **829.7 / 961.5 / 921.8 ms**，换来的只是冷进页从 131–234 ms 降到 65–84 ms（download 77.4/68.9/76.9、link 64.9/76.1/84.1、settings 70.5/65.4/75.8、more 43.7/44.4/38.1、launch 40.7/39.0/37.6）。也就是说在启动时白等近一秒，去省下用户可能永远不会点到的那几页各自一百毫秒 —— 净亏。冷进页那一百多毫秒本来也主要是一次性成本：`-PframePasses=2` 同进程第二遍冷启动就降到 70.1 ms、冷进页降到 22.7–43.6 ms。**所以启动期预建这条不做**，探针里的开关留着，以后改动了可以再量一次。
- 2026-11-21 这一批（简洁档兼作性能档 + 帧时间探针）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin` → `BUILD SUCCESSFUL in 11s`，0 条 `e: `；其中 `:ui:jvmTest` 再用 `--rerun-tasks` 强制重跑一次 → `BUILD SUCCESSFUL in 1m 16s`，12 个测试类 **102 个用例，0 失败 0 错误 0 跳过**（`UiModeTest` 16 例，上一批 14 例；新增两例是「简洁档下动效一律关掉，不看那个勾选框」与「完整档下动效只听那个勾选框」）。`:core:test` 本轮没有改动，105 类 1282 例沿用上一批的结果（合计 117 类 1384 例）。
- 新增无头帧时间探针 `:app-desktop:frameProbe`（`app-desktop/src/test/kotlin/io/github/huang404yan/platypus/desktop/FrameProbe.kt`）：用 `androidx.compose.ui.ImageComposeScene` 无窗口渲染整棵树，按 Ctrl+1..5 走真的 AWT 键盘派发切页（与用户按键同一条路径），量的是「组合 + 布局 + 绘制」这一整段。不起窗口、不需要交互桌面，开发期用，不进发行包。三个开关：`-PframePasses=N` 在同一进程里连跑 N 遍（第一遍是真冷、第二遍起类已加载完，两者之差就是一次性成本），`-PframeClassLog` 记一份 `-Xlog:class+load` 明细，`-PframeJfr` 采 JFR 采样。
- 实测数字（本机 Intel Iris Xe / 8 逻辑核 / OpenJDK 25.0.5.0.3，画面 1280×820，三次连跑）：冷启动首帧 **354.5 / 54.7 / 72.2 ms**；热态切页首帧 download **24.7 / 17.0 / 15.4**、link **15.8 / 12.9 / 11.8**、settings **22.8 / 23.9 / 20.3**、more **19.5 / 17.7 / 15.2**、launch **13.9 / 13.9 / 12.3** ms；冷进页 download **136.5 / 37.5 / 21.9**、link **152.5 / 32.2 / 32.8**、settings **214.0 / 45.6 / 43.4**、more **69.0 / 24.6 / 22.2**、launch **38.2 / 24.0 / 17.1** ms；紧接切页首帧之后的第二帧（布局不变、纯绘制）8–12 ms。
- 结论：**热态切页首帧 12–25 ms，约 0.7–1.5 帧，在 60Hz 预算内**；逐帧追踪也显示切页动画 16 帧里只有第 0 帧 24.8 ms 超预算，后面 15 帧都是 3–8 ms —— 也就是说「不流畅」的体感来自切过去那一次顿挫，不是动画逐帧掉帧。第一遍的冷启动 354 ms 与冷进页 136–214 ms 主要是一次性成本：同一进程第二遍起降到 54.7 ms 与 21.9–45.6 ms，`-Xlog:class+load` 统计整轮加载 7854 个类，其中本项目自己 518 个（6.6%），androidx.compose 2763、java.lang 918、sun.security 839。**未验证**：靠启动期预建或预热能救回多少、值不值得为此加一笔冷启动开销，没有做对照实验；另外 `AnimatedContent` 关掉尺寸变换（`.using(null)`）与把协程上下文从 `Unconfined` 换成 `Default` 两条都试过，热态数字变化在噪声内，所以这两条不是热点，改动已撤回。
- 2026-11-21 这一批（实例分组）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :app-desktop:createDistributable -PskipWix -PwixDir=D:/ruanjian/kaifa/wix314` → `BUILD SUCCESSFUL in 14s` / `in 17s`，0 条 `e: `；全量单测 **117 个类 1382 个用例，0 失败 0 错误 0 跳过**（core 105 类 1282 例 + ui 12 类 100 例；上一批 116 类 1371 例）。本轮新增 1 个测试类 11 例 `InstanceGroupsTest`（组名首尾空白与全角空格都收掉、连续空白折一个且超长截断、分组时顺手把实例登记下来、组名归一化后落到实例上、按组切段且组名排序且未分组在最后、段内顺序原样保留所以钉住的仍在最前、全都没分组时只有一段、全都有组时不留空段、空列表切出零段、组名列表去重排序不含空串、实例字段里手写的组名也先归一化再归段）。`Instance.kt` 只新增一个有默认值的字段 `group: String = ""`，老 `instances.json` 读进来不用迁移（默认空串 = 不分组），写回时因 `encodeDefaults=true` 每条会多一个 `"group": ""`，体积可忽略。出包产物 `app-desktop/build/compose/binaries/main/app/Platypus Preview/Platypus Preview.exe` 597,504 B（Nov 21 21:17）；`jar tf` 复核 core jar 有 `InstanceGroups.class`、`InstanceGroupsKt.class`、`InstanceGroupsKt$groupNames$$inlined$sortedBy$1.class`、`InstanceGroupsKt$sectionize$$inlined$sortedBy$1.class`，ui-jvm jar 有 `GroupDialogKt.class`、`ComposableSingletons$GroupDialogKt.class`、`InstancePageKt$InstancePage$saveGroup$1.class`。便携版冒烟：`echo portable > portable.txt` 后后台起 `Platypus Preview.exe`，16 秒后日志 1,252 B（GBK）关键行 `[portable] 便携模式，数据目录 = …\data`、`[dir] 默认游戏目录 = …\game`、`[scan] root=… gameDirectory=false instances=0`、`[tray] 已装上托盘图标`、`[ui] initial page=LAUNCH`、`[ui] title bar dark=false applied=true`，随后强停复核进程 0 条。**这一批同样没有真机走查**：按组摆、改组对话框、卡片上的「分组 / 改组」按钮、手机端的分段列表都要有至少两个分过组的实例才看得出来，而本机真实游戏目录只有一个版本（`D:/ruanjian/youxi/pcl2ziyong/.minecraft` 的 `versions/` 只有 `1.20.1-Forge_47.4.28`）。
- 2026-11-21 这一批（安卓动效 + 浮卡 + 收藏星 + 搜索与上次玩、实例目录判活）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin :app-desktop:createDistributable -PskipWix -PwixDir=D:/ruanjian/kaifa/wix314` → `BUILD SUCCESSFUL in 15s`，0 条 `e: `；全量单测 **116 个类 1371 个用例，0 失败 0 错误 0 跳过**（core 104 类 1271 例 + ui 12 类 100 例；上一批 115 类 1358 例）。本轮新增 1 个测试类 13 例 `VersionNamesTest`（还在的实例留下、没了的分到 missing、`null` 表示没扫到时不改动任何条目、`versions/` 为空时登记的全都摘掉、版本目录名比较不分大小写、目录名带尾斜杠或被引号括起来不影响判活、Windows 反斜杠路径取最后一段、`VersionNames.under` 在 `versions/` 不存在时给 `null` 而存在时只列目录并转小写、扫描结果自带的那份 `versionNames` 与磁盘一致、没摘掉任何东西时提示为空、摘掉时提示里点名每一个、扫描时顺手带出目录名）。**故意没做的一条**：判活只在展示层摘、不写盘 —— 磁盘暂时不在（移动硬盘拔了、网盘没挂载）与真的删了在扫描结果里长得一样，按「暂时不在」处理，代价只是插回来时要重扫一次，按「真的删了」处理则会把内存与 Java 配置一起丢掉。出包 `:app-desktop:createDistributable -PskipWix -PwixDir=D:/ruanjian/kaifa/wix314` 与测试一起跑 → 产物 `app-desktop/build/compose/binaries/main/app/Platypus Preview/Platypus Preview.exe` 597,504 B（Nov 21 20:53）；`jar tf` 复核 core jar 有 `core/instance/VersionNames.class`、`VersionNames$Companion.class`、`VersionNamesKt.class`、`PruneResult.class`、`LastPlayedTextKt.class`，ui-jvm jar 名 `ui-jvm-0.8.0-preview.23-8d5be859dfd9a3dc51c8ecacbb72f5.jar`、core jar 名 `core-0.8.0-preview.23-cb1acd6ab2b61313926bcb721eab375.jar`。便携版冒烟：`echo portable > portable.txt` 后后台起 `Platypus Preview.exe`，14 秒后日志 1,252 B（GBK）关键行 `[portable] 便携模式，数据目录 = …\data`、`[dir] 默认游戏目录 = …\game`、`[scan] root=… gameDirectory=false instances=0`、`[tray] 已装上托盘图标`、`[ui] initial page=LAUNCH`、`[ui] title bar dark=false applied=true`，随后进程自行退出（`Get-Process` 计数 0）。**这一批只有编译、单测与启动证据，没有真机走查**：安卓端的换页动效、浮卡、收藏星、搜索框、「少动一点」开关都要在手机上点一遍才知道手感；桌面的判活要真的拔一次盘才看得出提示对不对（可以临时把某个实例的 `directory` 指向一个不存在的路径来复现）。
- 2026-11-21 这一批（Java 推荐 + 下载源测速）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 20s`，0 条 `e: `；全量单测 **115 个类 1358 个用例，0 失败 0 错误 0 跳过**（core 103 类 1258 例 + ui 12 类 100 例；上一批 112 类 1333 例）。本轮新增 2 个测试类 19 例：`JavaRecommenderTest` 8 例（正好那个主版本优先于旁边几个、更高版本不顶替更低要求、同主版本里优先启动器托管的那份、清单说已装而探测没扫到时仍算可用、清单没加载时只说「可以下」不下「没有」的结论、清单加载了但没有那个主版本才算没有、需求未知时仍把本机已装主版本带出去给界面用、说明文案里始终点名要哪个主版本）与 `SourceProbeTest` 11 例（速度是字节每秒、失败与零字节都算没速度、最快那条跳过失败与空读、一条都没成时给 null、建议源跟着最快那条走、没有可用结果时不建议、失败原话照抄、连上但没数据时明说、说明里同时带体积与速度、超过一秒的耗时按秒读）；另 `ProbeHostLabelTest` 6 例（镜像主机叫「国内镜像」、mojang 主机叫「官方源」、认不出的主机原样显示、空地址退回「官网」、长得像镜像的域名不叫镜像、长得像 mojang 的域名不叫官方源）。`ProbeHostLabelTest` 第一次跑有 1 例 FAILED：断言写的是 `evil.example.com`，实际 `URI.host` 是整串 `bmclapi2.bangbang93.com.evil.example.com` —— 期望值是从别处抄的，改成实际值；同时把「是不是官方源」的判定从 `endsWith("mojang.com")` 收紧成 `host == "mojang.com" || host.endsWith(".mojang.com")`，否则 `evilmojang.com` 会被认成官方源，并补了一例盯住它。出包 `:app-desktop:createDistributable -PskipWix -PwixDir=D:/ruanjian/kaifa/wix314` → `BUILD SUCCESSFUL in 16s`，产物 `app-desktop/build/compose/binaries/main/app/Platypus Preview/Platypus Preview.exe` 597,504 B（Nov 21 20:12）；`jar tf` 复核 core jar 有 `core/download/SourceProbe.class`、`SourceProbe$probe$2.class`、`SourceProbe$probe$2$2$1.class`、`core/runtime/JavaRecommender.class`、`JavaRecommender$WhenMappings.class`，ui-jvm jar 名 `ui-jvm-0.8.0-preview.23-d28eaba48f19cf8bc71c64f292af64c.jar`、core jar 名 `core-0.8.0-preview.23-81f729f5455fc5fa552d65fbaf5e8af.jar`。便携版冒烟：`echo portable > portable.txt` 后后台起 `Platypus Preview.exe`，14 秒后进程已自行退出，日志 1,252 B（GBK）关键行 `[portable] 便携模式，数据目录 = …\data`、`[dir] 默认游戏目录 = …\game`、`[scan] root=… gameDirectory=false instances=0`、`[tray] 已装上托盘图标`、`[ui] initial page=LAUNCH`、`[ui] title bar dark=false applied=true`。**测速与推荐都没有真实鼠标走查**：设置 → 下载的测速卡要在有网络的机器上手动点一次才知道两条源的实际数字，设置 → Java 的「各版本要的 Java」卡也要有至少两个实例才看得出分组。
- 2026-11-21 这一批（多开 + 托盘 + 通知 + 快捷键 + 收藏 + 百宝箱）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 26s`，0 条 `e: `；全量单测 **112 个类 1333 个用例，0 失败 0 错误 0 跳过**（core 101 类 1239 例 + ui 11 类 94 例）。本轮新增 9 个测试类（core 5 个：`JavaDetectCacheTest` 6 例、`InstanceCatalogTest` 9 例、`RunningGamesTest` 9 例、`JunkCleanerTest` 8 例、`SpaceAnalyzerTest` 8 例；ui 4 个：`LogFollowTest` 7 例、`NoticesTest` 5 例、`ShortcutsTest` 7 例、`ToolboxDescribeTest` 5 例），另有两个老测试扩了例数。其中 `RunningGamesTest` 验的是「按实例键查回、同实例再起是替换、移除后查不到且重复移除不抛、`all` 保序、增删都通知而空删不通知、同名不同目录是两个实例、进程死了的记录会被摘掉、一条都没死就不通知界面、探测抛异常按还活着算」；`NoticesTest` 验 push 保序、dismiss 只删指定、未知 id 无操作、goto 透传、clear 清空；`ShortcutsTest` 验 Ctrl+1..5 顺序对、裸数字不抢、带 Shift/Alt 退出、0/6/Q 忽略、Esc 仅有副页面时吞、Esc 带修饰键不吞、提示表与按键行为一致；`JunkCleanerTest` 与 `SpaceAnalyzerTest` 验隔离与不隔离两种布局各算各的、同一批不重复算、清理只删文件保留顶层目录、零文件目录不列、散装文件单独一行、启动器数据目录在根外时单列；`ToolboxDescribeTest` 验清理结果四种分支的措辞。另有 `InstanceRepositoryTest` 从 12 例扩到 14 例（置顶排序压过其他规则、置顶字段能存能读）、`NavigationTest` 从 13 例到 14 例（更多下面多了百宝箱）。出包 `:app-desktop:createDistributable -PskipWix -PwixDir=D:/ruanjian/kaifa/wix314` → `BUILD SUCCESSFUL in 15s`，产物 `app-desktop/build/compose/binaries/main/app/Platypus Preview/Platypus Preview.exe` 597,504 B（Nov 21 19:54）；`jar tf` 复核包内 ui-jvm jar 有 `ToolboxPageKt.class` 与 18 个内部类、`PinMarkKt.class`、`NoticesKt.class`、`ShortcutsKt.class`、`AutoScrollLogListKt.class`，core jar 名 `core-0.8.0-preview.23-146a6c128eaafadcc6ce15ceb5adc9.jar`。便携版冒烟：`echo portable > portable.txt` 后后台起 `Platypus Preview.exe`，14 秒后两个进程在跑（18780 / 21240，249,860 K），日志 GBK 解码后关键行 `[portable] 便携模式，数据目录 = …\data`、`[dir] 默认游戏目录 = …\game`、`[scan] root=… gameDirectory=false instances=0`、`[tray] 已装上托盘图标`、`[ui] initial page=LAUNCH`、`[ui] title bar dark=false applied=true`；强停后 `Get-Process` 计数 0。**这一批没有真实鼠标走查**：顶栏胶囊、关窗询问、通知卡、快捷键表、悬停提示、收藏星、百宝箱两卡都只有编译 + 启动证据，按既有约定点击验证由用户手动做。
- 2026-11-21 这一批（攒到 `preview.23` 一起发）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 1m 6s`，0 条 `e: `；全量单测 **103 个类 1267 个用例，0 失败 0 错误 0 跳过**（core 96 类 1197 例 + ui 7 类 70 例）。三条冒烟一起跑全 `PASS`（40 条断言，0 条 `FAIL`）：`:app-desktop:instanceFlowSmoke -PinstanceDir=dist/_ifs-b15`（19 条 + `INSTANCE FLOW SMOKE OK`）、`:app-desktop:settingsSmoke -PsmokeDir=dist/_settings-smoke6`（12 条 + `SETTINGS SMOKE OK`）、`:app-desktop:portableSmoke -PportableDir=dist/_portable-smoke4`（9 条 + `PORTABLE SMOKE OK`），`BUILD SUCCESSFUL in 29s`。**三端产物按这一批的代码重出**，数字见下面「产物」那条。免装版冒烟：`Start-Process` 起 `Platypus Preview.exe`，14 秒后进程仍在（pid 20092），强停后残留进程 0 条。同一批里最后补的「更新不覆盖已填凭据」另跑一次 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 34s`，用例数从 1263 变 **1267**（+4 例全在 `SettingsRepositoryTest`：传空凭据写盘三格保留、`keepUserFilled = false` 真清空、文件损坏时从原文拣回三格并生成 `.broken-` 留档、正常覆盖写生成 `.bak` 且内容没变的重复落盘不刷新备份），原有 9 例一条没动、全绿；桌面三条冒烟同时重跑（`:app-desktop:instanceFlowSmoke -PinstanceDir=dist/_ifs-keep`、`:app-desktop:settingsSmoke -PsmokeDir=dist/_settings-smoke7`、`:app-desktop:portableSmoke -PportableDir=dist/_portable-smoke5`）→ 40 条断言全 `PASS`、0 条 `FAIL`，三个 `SMOKE OK`，`BUILD SUCCESSFUL in 23s`。版本号升到 `preview.23` 之后整跑一遍：`:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 58s`（27 个任务，14 执行 / 13 命中缓存），`git status` 里的用例数仍是 **103 个类 1267 个用例，0 失败 0 错误 0 跳过**；三条冒烟 `:app-desktop:instanceFlowSmoke -PinstanceDir=dist/_ifs-b23`、`:app-desktop:settingsSmoke -PsmokeDir=dist/_settings-smoke23`、`:app-desktop:portableSmoke -PportableDir=dist/_portable-smoke23` → `BUILD SUCCESSFUL in 26s`、40 条 `PASS`、0 条 `FAIL`、三个 `SMOKE OK`；出包 `:app-desktop:createDistributable :app-desktop:packageMsi -PskipWix -PwixDir=D:\ruanjian\kaifa\wix314` → `BUILD SUCCESSFUL in 29s`，`:androidApp:clean :androidApp:assembleDebug -PskipWix` → `BUILD SUCCESSFUL in 28s`；免装版冒烟 `Start-Process` 起 `Platypus Preview.exe`，14 秒后进程仍在（pid 1300），按预期在安装目录下建出 `game/`，强停后残留进程 0 条，`game/` 送回收站后 `Test-Path` 复核 False。


- 2026-11-21 安装器日志节流那一批（对应待办第 12 条）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 36s`，0 条 `e: `；单测合计 **103 个类 1263 个用例，0 失败 0 错误 0 跳过**（core 96 类 1193 例 + ui 7 类 70 例），其中 `InstallerRunTickerTest` 8 例，用假时钟把「同一秒只推第一条」「过了一秒才推，行数照样数到 900」这两件事各验一遍。产物这一轮没有重出，发包前要按新代码重打并确认 `InstallerRunTicker` 与 `InstallerRunTicker$Snapshot` 进了 core jar 与 apk 的 dex。
- 2026-11-21 这一批（安卓图形后端自动下载 + 首次引导页）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 52s`，0 条 `e: `；另跑桌面三条冒烟 `:app-desktop:instanceFlowSmoke -PinstanceDir=dist/_ifs-b13`、`:app-desktop:settingsSmoke -PsmokeDir=dist/_settings-smoke4`、`:app-desktop:portableSmoke -PportableDir=dist/_portable-smoke2` → 分别 19 / 12 / 9 条全 `PASS`，三个 `SMOKE OK`，退出码 0。全量单测 **101 个类 1243 个用例，0 失败 0 错误 0 跳过**（core 94 类 1173 例 + ui 7 类 70 例；上一批 100 类 1235 例），新增 8 + 12 例：`AndroidSetupTest` 8 例（没走过要提示、走过一次不再提、写回的时间戳不能是 0、一件都没好时说「第一次用」、三件齐了才给「开始使用」、差一件时点名差的是哪一件、重复报的就绪项不会算成四件、顺序固定是 Java/图形/更新）与 `AndroidGraphicsTest` 12 例（arm64 上 GL4ES 那套含渲染库与公共件、Zink 多带一个 Vulkan 时间线层、32 位 x86 上没有 Zink、LTW 任何时候都返回空、认不出的架构返回空而不是猜一个、Linux 惯用名 aarch64/amd64/arm 也能认、下载地址先镜像再退回原生域、已在盘上的文件不再下一次、必需件齐了才算装好、缺件清单只报必需的那几个、摘要里带后端名与体积、体积文案不带负数）。上游那 49 个 `.so` 的字节数逐个用 `curl -sIL` 与代码里的 `SIZES` 表核对过，全部一致。**APK 这一轮没有重出**，上面那些字节数与 sha256 仍是 2026-11-17 那一版，发包前要按新代码重打并复核包里有没有 `AndroidGraphicsCatalog` / `AndroidGraphicsInstaller` / `FirstRunGuideScreen` / `SetupProgress`；图形库本身不随包分发（四十来兆，按需下载），所以 apk 体积不会因为它变大。
- 2026-11-21 这一批（整合包预览报出配置层内容）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 33s`，0 条 `e: `。全量单测 **100 个类 1235 个用例，0 失败 0 错误 0 跳过**（core 93 类 1165 例 + ui 7 类 70 例；上一批 98 类 1223 例，本轮 +12 例正好是下面这两组），新增 12 例：`ModpackContentsTest` 9 例（统计文件数与模组 jar 数且目录条目不算、`.jar.disabled` 也算模组、顶层目录按文件数降序再按名字、套了顶层文件夹的包也能统计、mods 为空能看出来、配置层空、`describe` 标出 jar 数、超过上限截断、`isModJar` 只认 jar 后缀）与 `ModpackPreviewTest` 3 例（现场用 `ZipOutputStream` 造 MCBBS 包：mods 为空时预览就警告、带模组时不冒警告、配置层全空时警告更重）。另用用户本机那份真实包（`D:\xiazai\1.20.1-Forge_47.4.28.zip`，240,052,478 B）按同一规则复算：`totalFiles=4374 modJars=0`，与 Kotlin 侧一致。**产物这一轮没有重出**，上面那些字节数与 sha256 仍是 2026-11-17 那一版，发包前要按新代码重打并复核包里有没有 `ModpackContent` / `ModpackContents`。
- 2026-11-21 这一批（便携模式）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL`，0 条 `e: `；另跑新增的无头验收 `:app-desktop:portableSmoke -PportableDir=dist/_portable-smoke` → 9 条全 `PASS`、`PORTABLE SMOKE OK`、退出码 0。全量单测 **98 个类 1223 个用例，0 失败 0 错误 0 跳过**（core 91 类 1153 例 + ui 7 类 70 例；上一批 97 类 1215 例），新增 8 例全在 `core/instance/PortableModeTest.kt`（没有标记不算便携、有 `portable.txt` 就建出 `data/`、环境变量四种真值都认、`0`/`false`/`no`/`off` 与空值不算、只靠环境变量也能开、拿不到启动器目录一律不算、`data/` 建不出来时退回、常量与路径名固定）。那个无头验收补的是单测看不见的一段：装配点漏传 `homeDir` 时文件仍会写进游戏目录，纯函数单测完全发现不了，所以它真的走一遍 `DesktopServices.create`，断言设置路径在 `data/platypus/settings.json`、存盘后游戏目录下没有同名文件、重开后能读回、以及不传 `homeDir` 时仍回老位置。**产物这一轮没有重出**，上面那些字节数与 sha256 仍是 2026-11-17 那一版，发包前要按新代码重打并复核包里有没有 `PortableMode`。
- 2026-11-21 这一批（安卓游戏目录搬进 `/sdcard/Platypus/game`）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 28s`，0 条 `e: `。全量单测 **97 个类 1215 个用例，0 失败 0 错误 0 跳过**（core 90 类 1145 例 + ui 7 类 70 例；上一批 95 类 1201 例）；新增 2 个测试类 15 例：`GameRootsTest` 6 例（什么都没装过时落在 `/storage/emulated/0/Platypus/game`、老目录已有东西时沿用老目录、多个老目录都在时按离得近的顺序取第一个、认得出自己的目录与两种老位置、别的路径报自定义、尾部有无斜杠算同一个目录），`GameRootCopierTest` 8 例（整棵树复制后层级不变、目标已有同名文件时跳过不覆盖、源不是目录时报错、源与目标相同时拒绝、目标在源里面时拒绝、空目录也能复制、早就复制过的目标只算新增文件、第二次复制只算新增的文件不重复计数、源里的符号链接不会被跟过去 —— 这最后一条在本机跑不出效果：Windows 建符号链接要开发者模式或管理员，脚本里建失败就提前返回，所以防护逻辑本身在本机未实测，只在能建链接的机器上才有意义）。**产物这一轮没有重出**，上面那些字节数与 sha256 仍是 2026-11-17 那一版，发包前要按新代码重打并复核包里有没有 `GameRoots`、`GameRootCopier`。
- 2026-11-21 这一批（默认简洁 + 连接数设置 + 当前源与断网提示）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 26s`，0 条 `e: `。全量单测 **95 个类 1201 个用例，0 失败 0 错误 0 跳过**（core 88 类 1131 例 + ui 7 类 70 例）；本轮比上一批多 5 例，`HttpDownloaderTest` 3 例（进度里带着当前实际地址与最后一次收到字节的时刻、主地址挂了退到镜像时地址跟着换、同一批次里连着失败的地址会被跳过）与 `FormatHelpersTest` 2 例（镜像 / 官方源的措辞、认不出的地址只说类别不报主机名）。另外 `DownloadSourceTest` 的 4 例与 `SettingsRepositoryTest` 的 1 例是连接数那批带来的（默认值、越界收敛、上限比默认大、存盘不越界）。另跑 `:app-desktop:instanceFlowSmoke -PinstanceDir=dist/_ifs-b6` → 19 条全 `PASS`、`INSTANCE FLOW SMOKE OK`。**产物这一轮没有重出**，上面那些字节数与 sha256 仍是 2026-11-17 那一版，发包前要按新代码重打并复核包里有没有 `AddressMemo`、`downloadSourceLabel`、`DownloadPreference`。
- 2026-11-21 这一批（模组与三类包统一成一套行）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 17s`，0 条 `e: `；另跑 `:app-desktop:instanceFlowSmoke -PinstanceDir=dist/_ifs-b3` → 19 条全 `PASS`、`INSTANCE FLOW SMOKE OK`。全量单测 **93 个类 1170 个用例，0 失败 0 错误 0 跳过**（core 87 类 1111 例 + ui 6 类 59 例）；core 侧比上一批多 11 例，`ComponentInventoryTest` 10 例（标题取显示名不取文件名、停用改名后 id 不变、停用项写明「停用中」、读不出元数据时带出 problem 而不是丢掉、三种包各自折成三种类型、没有显示名时标题退回文件名、启用与停用分开且计数含两边、四类目录位置、zip 停用改的是 `.zip.disabled` 而不是 `.zip.jar`、删除按类型派发且删第二次返回假）。**产物这一轮没有重出**，上面那些字节数与 sha256 仍是 2026-11-17 那一版，发包前要按新代码重打并复核包里有没有 `ComponentRow` / `ComponentInventories`。
- 2026-11-21 这一批（完整/简洁模式 + 动效）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 21s`，0 条 `e: `。全量单测 **92 个类 1159 个用例，0 失败 0 错误 0 跳过**（core 86 类 1100 例 + ui 6 类 59 例）；ui 侧比上一批多 13 例，全在新文件 `ui/src/jvmTest/.../ui/UiModeTest.kt`：空串与认不出的值都退回完整模式、大小写与空白能读出简洁、简洁模式一个二级项都不少（比集合不比顺序）、两页分组的具体切分、`isNested` 判定、实例详情少哪两节、导出入口与目录/Java 两处在两档下的可见性。**产物这一轮没有重出**，上面那些字节数与 sha256 对应的是 2026-11-17 那一版，发包前要按新代码重打并复核包里有没有 `UiMode` 与 `Motion`。
- 2026-11-21 这一批（整合包重复导入新建实例）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 26s`，0 条 `e: `；另跑新加的无头验收 `:app-desktop:duplicateImportSmoke` → 26 条断言全 `PASS`、0 条 `FAIL`、`RESULT ok=true`、退出码 0（日志 `dist/_e2e-logs/dup-import-smoke-<时间戳>.log`）。**桌面与安卓产物这一轮没有重出**，上面那两组字节数与 sha256 对应的是 2026-11-17 那一版，发包前要按新代码重打并复核包里有没有 `InstanceDuplicator`。
- 2026-11-17 那一小批（重试无反馈 + 跟随系统语言 + 装完才显示 + 安卓关于页查更新）跑 `:core:test :ui:jvmTest :app-desktop:compileKotlin :androidApp:compileDebugKotlin` → `BUILD SUCCESSFUL in 19s`（增量），0 条 `e: `；另跑 `:app-desktop:instanceFlowSmoke` → 15 条全 `PASS`、`INSTANCE FLOW SMOKE OK`。桌面与安卓产物随后按新代码重出（msi / zip / apk / 免装目录全部换新），包内 class 已复核：`InstallMark` 与 `GameOptions$LangWrite` 在 core 的 jar 与 apk 的 dex 里都能搜到，`UpdateSectionKt` / `AndroidUpdateUiState` 在 ui 的 jar 与 apk 的 dex 里都能搜到。
- 全量 `gradlew :core:test :ui:jvmTest :app-desktop:compileKotlin :app-desktop:createDistributable :androidApp:clean :androidApp:assembleDebug -PskipWix` → `BUILD SUCCESSFUL in 34s`，0 条 `e: `；msi 单独跑 `:app-desktop:packageMsi -PskipWix -PwixDir=D:\ruanjian\kaifa\wix314` → `BUILD SUCCESSFUL in 24s`。安卓那条必须带 `:androidApp:clean`：增量构建会在 apk 里留下 zip 空洞（条目挪到文件尾、体积假性变大），本轮实测干净构建后 149 个条目的 `header_offset` 单调递增。
- 全量单测 **91 个类 1146 个用例，0 失败 0 错误 0 跳过**（core 86 类 1100 例 + ui 5 类 46 例；`:core:test` 与 `:ui:jvmTest` 两条均 `BUILD SUCCESSFUL`）。重复导入那条新增 10 例：`InstanceDuplicatorTest` 8 例（空位直接用原名、已占就从 `_2` 往上找、不会叠成 `_2_2`、后缀只认末尾数字、没有 json 不算可复制、只复制版本壳且 json 里的 id 被改写、目标已占用拒绝、源目录没有 json 拒绝），`InstanceScannerTest` 2 例（带 `_N` 后缀的 fabric/forge/neoforge/quilt 都能反解出加载器版本、扫描时复制品是独立一条实例）。本轮为「装完才显示」新增 5 例：标记会建目录并落文件、撤标记可重复调用、超过 6 小时的残留标记按不存在处理并顺手删、扫描器跳过带标记的目录且在标记撤掉后又把它列出来、`QuiltInstaller.installedLoaders` 不把带标记的目录当已安装（四个加载器的「已装版本」列表共用同一套判据）。另有 4 例在 `GameLanguageTest`：空串（跟随系统）必须真的写一次、值本来就对时报「已是该值」而不是失败、值变化时归一成 `zh_cn` 并真落盘、目标目录是个普通文件时报失败。完整性检查那批另多 9 例，都在 `core/instance/InstanceIntegrityTest.kt`（全离线、临时目录）：全对时判定健康、缺 client jar 只算一条、同样长度不同内容的库在算 sha1 时判坏而只比大小时放过、大小不对时不算 sha1 也判坏、资源索引缺失只给一条告警且不误报 objects、版本 json 读不了时退回「没有可对照的清单」、别的平台的库按 rules 被排除、`inheritsFrom` 的子版本用父版本 jar 并保持健康、要补的字节数只统计问题文件。
- 安卓 dex 实证（本轮新增的类确实进包）：`classes14.dex` 里能搜到 `AccountRevision`（账号名单版本号）与 `onDeleted`（安卓详情页删完实例回调），`classes14.dex` 与 `classes2.dex` 里都有 `InstanceIntegrity` / `DeletionPlan`（完整性检查与删实例的 core 实现是跨端共用的，本轮起安卓也有对应界面了）；`classes14.dex` 里还能搜到 `LoaderPick` / `LoaderPicker` / `FileAccessGate` / `rememberFileAccessState`，`classes2.dex` 与 `classes14.dex` 里有 `QuiltInstaller`；`classes7.dex` 里有 `trySegments` / `downloadSegment` / `SEGMENT_SLOTS_PER_BATCH`；安卓存档页那批新代码同样进包：`classes14.dex` 里能搜到 `SavesScreen`、`SavesAutoBackup`、`WorldBackup`、`RestoreResult`，`classes10.dex` 与 `classes14.dex` 里都有 `SavesAutoBackup`，`classes12.dex` 与 `classes14.dex` 里能搜到 `autoBackup`（退出后自动备份那段）。
- 产物（`releases/preview/`，只在本机暂存，没发 Release，2026-11-21 按本批代码重出）：`Platypus-Launcher-0.8.0-preview.23-win-x64.msi` **70,742,180 字节** sha256 `50c6d19d45f1929af445235f3de5558712b5fa00ee7cd3ee1b7020d74b84e2bf`；`Platypus-Launcher-0.8.0-preview.23-win-x64.zip` **69,086,682 字节**（206 条目，顶层 `Platypus Preview/`，`header_offset` 单调递增，与源目录 206 个文件一一对上）sha256 `46a175a244c5a9fce69d8771af2c0496e439d68adadf0c225ea3be9e52b477e4`；`Platypus-Launcher-0.8.0-preview.23-android.apk` **14,180,973 字节**（149 条目 / 17 个 dex，`header_offset` 单调递增）sha256 `8684d7583e86d68abb13099ea794931cd9d15bbdf70878ca22348e0bede93cb9`。免装目录 206 个文件 / 136,525,101 字节，`Platypus Preview.exe` 597,504 字节。`aapt2 dump badging` 读出 `versionCode='80023' versionName='0.8.0-preview.23'`；msi 里 `0.8.0-preview.23` 出现 3 次、`0.8.0-preview.22` 0 次（msi 的 Windows 版本号仍是 `0.8.0`，这是既有设计：preview.N 之间靠覆盖安装）。安卓那条构建必须带 `:androidApp:clean`：增量构建会在 apk 里留下 zip 空洞（条目挪到文件尾、体积假性变大），本轮干净构建后 149 个条目的 `header_offset` 单调递增。
- 包内实证（本版新写的类确实进了包）：`app/` 下的 jar 名已是 `core-0.8.0-preview.23-82d9242615de433884bf8b2b5d8403f.jar`（745 条目 / 1,925,426 字节）、`ui-jvm-0.8.0-preview.23-1270f4b68dede8d7aeac14b83a3a91b4.jar`（576 条目 / 2,315,989 字节）、`app-desktop-0.8.0-preview.23-5eb8292ac4b6f491a2af658cf5496d.jar`（53 条目 / 941,118 字节）。core jar 里搜到 `core/Brand.class`（2,948 字节，里面 `getRELEASES` 命中 1 次），`instance/InstallMark`、`instance/PortableMode`、`instance/InstanceDuplicator`、`component/ComponentInventory`、`modpack/ModpackContent`、`launch/AndroidGraphics`、`setup/AndroidSetup` 等此前那批类仍在；ui jar 里 `ui/AboutKt.class`（34,826 字节，`DownloadGuide` 命中 4 次、`openBrowser` 3 次）与 `ui/HelpPageKt.class`、`ui/UiMode`、`ui/Motion`、`ui/ComponentListKt` 都在；app-desktop jar 里 `desktop/DesktopServices`（3 个 class）。apk 的 17 个 dex 合并后（33,925,792 字节）搜到 `DownloadGuide` 10 次、`openGuideUrl` 2、`HelpPageKt` 21、`getRELEASES` 3、`Brand` 10、`UiMode` 8、`PortableMode` 8、`InstallMark` 9 —— 两端「关于」页的下载引导与版本口径这版都进去了。
- 许可文件进包实证：产物根目录（贴 `Platypus Preview.exe` 那层）与 `app/resources/` 两处都有 `LICENSE`（11,358 字节 sha256 `cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30`）与 `NOTICE`（7,782 字节 sha256 `798946bde467df0eea8f524455e67ac081cbfc218344c603515da14ecb9efb7c`），两份都与仓库根同名文件逐字节一致；zip 里同样有 `Platypus Preview/LICENSE` 与 `Platypus Preview/NOTICE`。
- 免装版冒烟：`Start-Process` 起 `Platypus Preview.exe`，12 秒后进程仍在（pid 25460），随后强停；它按预期在安装目录下建出 `game/`，冒烟完已把 `game/` 整个送回收站（`Test-Path` 复核为 False）。

## 1.0.0（2026-11-16，已作废）

> **这一节作废，代码已退回 `0.8.0-preview.21`。** 用户拿这一版试用后判了 17 条问题
> （图标用错、默认内存写死、下载提示看不见、安卓装不了加载器等等），结论是「有不少问题不算正式版」，
> 正式线从修好之后重新起算，期间的修复都按 `0.8.0-preview.N` 走。下面这些内容没有消失，
> 只是搬回了孵化线；正式线开张那天要做的还是同样三件事（切版本号、安卓包名去掉 `.preview`、空壳回归可选开关）。

第一个正式版。内容就是 `0.8.0-preview.20` 那一批（内存只留一条滑条、模组照 PCL 改点行启停、
Java 自动补与可删、托管 Java 挪到启动器目录、陶瓦跟官方最新版走、联机补公网 IPv4 直连、
正式版按账号验一次），另加这一版才做的三件事。

### 多了什么

- **版本号从 `0.8.0-preview.20` 进位到 `1.0.0`**，正式线开张。版本号是唯一的通道开关（[`Brand.kt`](core/src/main/kotlin/io/github/huang404yan/platypus/core/Brand.kt) 的 `isPreview` 认 `-preview` 后缀），所以切号这一下顺带改了三处默认行为：默认配色从 `PERRY`（蓝橙）变成 `NATURAL`（深色）、桌面产物目录名从 `Platypus Preview` 变成 `Platypus Launcher`、首次启动按正式版口径走。
- **安卓端包名去掉 `.preview`**：`io.github.huang404yan.platypus.launcher`，应用名「鸭嘴兽启动器」，`versionCode` 10000。这不是改一个字段就完事的：源码目录从 `.../launcher/preview/` 整棵搬到 `.../launcher/`（17 个 `.kt`），包声明与互相引用跟着改，JNI 那两个导出符号 `Java_io_github_huang404yan_platypus_launcher_preview_runtime_JvmBridge_nativeStart` / `..._nativeLastError` 也去掉中间的 `_preview`，名字对不上，`System.loadLibrary` 之后调方法会直接 `UnsatisfiedLinkError`。构建脚本里那条 `check(applicationId == expectedId)` 反过来给这件事上锁：版本号不含 `-preview` 却还用着预览包名，构建直接失败。
- **空壳回到它本来的位置：一个可选构建开关，不再等于「孵化版」**。之前把两件事绑在一起说（孵化版 = 空壳），实际是两回事：孵化版是**通道**（走 `0.x-preview.N`、不注入凭据、谁都能自己编），空壳是**构建选项**（`-Pplatypus.shell=true`，包里连服务地址都不带）。现在 `README.md` 与 `releases/README.md` 按「正式版 / 孵化版 / 空壳包（可选）」三档重写，出包命令也分开列。开关与代码一行没删：要发一个不替别人扛镜像流量的包，加上参数就能出。

### 修了什么

- **正式版没法登录时会把程序锁死，修掉了**。首次引导的拦住条件是「正式版 + 引导没走过 + 账号不合格」，而那时弹窗在正式版里 `dismissible = false`，只有一个「去登录」按钮、点外面也关不掉。这在前一版不成问题（包里带着 ID），可一旦包没注入 ID（谁从源码自己编一份就是这种情况），点「去登录」只会撞在「先去申请一个」上，绕不出去也用不了。现在 `blocked` 多一个 `clientIdReady` 前置、`dismissible` 补 `|| !clientIdReady` 兜底：缺 ID 时弹窗照弹（讲清缺什么、去哪儿填），但不再拦人，关掉就能用。**注意这不等于「没 ID 也能登录」**：微软登录那条路仍然缺什么报什么。
- **联机页里一句「PCL 那张卡的用途是…」删掉了 PCL 字样**（`ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/LinkPage.kt`）。这张卡讲的是「手上还有一个别的客户端，想和这边一起开」，提别人的产品名既没必要，也容易被读成「这功能是抄那家的」。
- **README 里那句「孵化版就是开源版，是个空壳」与代码不符，改掉了**。代码里 `-Pplatypus.shell` 与版本号没有任何联动：本机不加这个参数编出来的孵化版一直是完整包，只有主动加参数才是空壳。文档照旧会让拿到孵化版的人以为「下载页空白是正常的」。
- **`FirstRun.kt` 里那段「随安装包带出去的 ID 等于所有下载者共用一份别人的注册」删了**。它跟「正式版由发行方内置 ID、下载的人什么都不用填」这条口径正面冲突，而 1.0.0 起正式版就是这个做法。
- **两端帮助页的通道说明跟着改**（`ui/.../HelpPage.kt`、`androidApp/.../HelpPage.kt`）。安卓那句原来直接写「孵化版：也就是你现在用的这个」；现在装的是正式版包，这句话当场就是错的；改成按版本号认（带 `-preview` 是孵化版）。桌面那句「正式版由构建方注入」改成「由发行方注入」，与 `releases/README.md` 用词统一。

### 已知限制

- **这一版 `1.0.0` 的包里没有注入微软应用 ID**（`BuildInfo.MS_CLIENT_ID` 是空串），所以微软正版登录走不通，弹窗会说明，想用就自己申请一个填进「设置 → 账号」。正式发布前必须补上并在出包时传 `-Pplatypus.msClientId=`。
- 安卓端仍然只到「进游戏之前的全部准备」，真机起 JVM 那条路（Android 10 起不允许从可写目录 `dlopen`）与图形转译层都没接。与前一版相比没有变化。
- `NOTICE` 仍然没有被打进产物：jpackage 段里没有 `licenseFile` 配置，安装目录只有 `exe` / `app/` / `runtime/` 三项。许可全文现在只在仓库里。
- 空壳包的「服务地址」要按 BMCLAPI 布局填、公网直连只做到「把步骤说清楚」、批量更新只覆盖 Modrinth 查得到的那些，这三条与 `0.8.0-preview.20` 一节里的同名限制一致，没有变化。

### 校验

- `gradlew :core:test :ui:jvmTest :app-desktop:compileKotlin :app-desktop:createDistributable -PskipWix` → `BUILD SUCCESSFUL`，0 条 `e: `；`:app-desktop:packageMsi -PskipWix -PwixDir=D:\ruanjian\kaifa\wix314` → `BUILD SUCCESSFUL in 30s`；`:androidApp:assembleDebug` → `BUILD SUCCESSFUL in 31s`，0 条 `e: `。包名搬迁与 JNI 改名之后先单独跑过一次四端编译（`:core` / `:ui` / `:app-desktop` / `:androidApp:compileDebugKotlin`，53s 全绿）。
- 全量单测 **87 个类 1086 个用例，0 失败 0 错误 0 跳过**（core 82 类 1040 例 + ui 5 类 46 例）。比前一版多 5 例，都与这一版的行为修正有关：`FirstRunTest` 多了「正式版没内置ID时不能把人拦死」，并把这个夹具的默认 `clientId` 从空串改成形状合法的样本，改之前有三条老用例（「正式版没登录正版账号时要拦住」等）会红，因为它们断言的是「没 ID 也拦」，而这正是这一版要推翻的行为。
- 产物（`releases/stable/`，只在本机暂存，没发 Release）：`Platypus-Launcher-1.0.0-win-x64.msi` **69,947,544 字节** sha256 `1d2d35e989699b12ec85b85ef6b0c99b1b7a6d5f7c0a0ec90ca3d2385af9e7e5`；`Platypus-Launcher-1.0.0-win-x64.zip` **68,273,800 字节**（202 条目，顶层 `Platypus Launcher/Platypus Launcher.exe`）sha256 `af43712cd6acbfb636b575a703df8f59d6c8d42f0869720ab12580254da371dd`；`Platypus-Launcher-1.0.0-android.apk` **13,923,373 字节** sha256 `73b1e17b33d4de9dcb4f78a9284ee855ca78934e9b86d789838e58e8430d0b1f`。免装目录整 202 个文件 / 135,671,767 字节，`Platypus Launcher.exe` 605,184 字节。
- 包内实证：`BuildInfo.kt` 生成内容为 `VERSION = "1.0.0"` / `MS_CLIENT_ID = ""` / `SHELL = false`；从 `app/core-1.0.0-*.jar` 里读 `BuildInfo.class` 的常量池，同样只有 `1.0.0`，没有 `0.8.0-preview.20` 残留。apk 用 `aapt2 dump badging` 读出 `package: name='io.github.huang404yan.platypus.launcher' versionCode='10000' versionName='1.0.0'`，`lib/` 下四个 ABI 都有 `libplatypus-jvm.so`。
- 免装版冒烟：`Start-Process` 起 `Platypus Launcher.exe`，12 秒后进程仍在（pid 21268），随后强停。它按预期在安装目录下建出了 `game/`（默认游戏目录改成安装目录之后就是这样），冒烟完已把那个空目录删掉。

## 0.8.0-preview.20（未发布）

> 本节把几轮改动并在一起记：先是侧栏顺序与模组图标，接着是内存与模组的两摊重做，最后是正式版验证口径与开源版的空壳开关。

最后还有一摊是联机页：陶瓦从「三个国内转存 + 写死版本号」改成「直接问官方最新是哪个」，跨网直连从「只认公网 IPv6」补上「公网 IPv4 + 端口映射」。

preview.19 把配置项挪到侧栏底部之后，顺序反过来别扭了：上面先是身份，中间夹着启动参数，「启动游戏」这个大按钮却被推到了它们中间。这一版调顺序，顺带把「模组一行行小字」换成有图的样子。

紧接着又把「内存」和「模组」这两摊重做了一遍：内存从「自动 / 手动 + 输入框」换成一条滑条加一排档位（那个「自动分配」开关从未接入 -Xmx）；模组从「一行一个勾选框加删除」换成点一行就停用、勾几条批量更新、外加一个跳去下载页的入口。

### 多了什么

- **模组清单带图标了**（已装、可下载、版本设置的清单三处）。下载页走 Modrinth 的 `icon_url` 联网拉，已装的那些直接从 jar 里抽 `icon.png`（先看 `fabric.mod.json` 的 `icon` 字段，再按 `assets/<id>/icon.png` 等几个常见位置找，最后兜底扫任意 `*/icon.png`）。这个 Launcher 本来就能列出 75 个 jar 的文件名，但那串小字扫不出哪个是哪个，模组图标在社区里就是它的脸。取到的图缓存在系统临时目录（`platypus-mod-icons`），键是 URL 或 jar 内容的摘要；拿不到图（断网、作者没传）就画首字母方块，列表不会变成一排窟窿。
- **顶栏五个一级项各配一个自绘图标**（启动=播放三角、下载=箭头落托盘、联机=wifi 三段弧、设置=六边形齿轮、更多=四宫格）。照 PCL 那排 `MyRadioButton` 的样子；图标全用 Canvas 画，不引图标库，ui 模块没有 material-icons 依赖，为五个图形拉一整个库不划算。
- **顶栏右侧多一个「文字开关」**：点一下五个项只剩图标，把宽度让给内容；再点回来。图标本身就是区分用的，文字收起来也不会认错项。
- **内存改成一条真的能拖的滑条**（`MemorySlider.kt`，桌面端设置页与版本设置共用）。以前那排按钮是「滑条样式的档位」，看着能拖，实际只会在十个固定值之间跳。现在按 128 MB 连续取值（512 MB–32768 MB），整条轨道都能按下去拖，圆点跟手、拖动中不往回吸；松手才落值。下面仍保留 1G / 2G / 3G / 4G / 6G / 8G / 12G / 16G / 24G / 32G 十个常用档位，点一下就跳过去：1G 是 1.21 勉强能跑的下限，2G 是原版默认，4G 与 8G 是加了模组之后最常停的两格，再往上留给整合包与光影。滑条上限按**本机物理内存减 1 GB** 收窄，不再是一律到 32G：8G 的机器上把滑条拖到 24G，游戏一进去就一路换页。
- **启动页不再设内存，只在「设置 → 启动」里设一次**。这一页原来有一套滑条 + 档位按钮 + 「内存优化」勾选，和设置页、版本设置、版本卡片是同一件事的四个副本；改一处忘一处就会出现「卡片写 2G、左栏显示 4G」。现在内存只有一个入口：设置页的「默认内存」。实例默认跟着它走，某一版要单独设就去那张卡片的「版本设置」。启动页左栏连说明也不再留：那句「给这一版 N MB，改了去版本设置」只是把按钮上方的空地又占掉一行，能改的地方并没有因此多出来。
- **启动那一刻把生效内存对齐到实例**。`-Xmx` 只认实例上存的 `memoryMb`，所以「上次把这版设成 8192、后来在设置里把默认值改成 4096」如果只改设置不改实例，游戏还会拿到 8192。现在点启动时先把生效值（跟随默认的实例读设置里的数）写回实例再组装启动参数，跟随标记本身不动，落盘的只是缓存值，下次改设置它照样跟着变。
- **模组与光影/资源包改成「点一行就是启用 / 停用」**：以前每行左边一个 24dp 的勾选框，手指点不准；现在整行可点，停用时卡片半透明、右边那行字写「已停用 · 点这条可启用」。停用只是把文件改名成 `.jar.disabled` / `.zip.disabled`，文件还在原地。
- **模组多选批量更新**：工具栏多了「多选更新」：进入后每条可更新模组前面出现勾选框，另有「全选可更新 / 取消全选」，点「更新选中 N 个」一次装完。批量不是把逐条更新循环一遍：逐条那条路径每装完一个都要问一次 Modrinth，十个模组要发十次请求；批量只在最后查一次。
- **模组停用改成 PCL 那种左侧竖条**（已装清单）。启用时行首浮出一条 5dp 的竖条（32dp 高、圆角、主题色，展开 300ms 会轻微回弹），停用时收起、标题打删除线并转成次要色，鼠标划过整行浮出一圈描边。勾选框只在多选更新时才出现：平时「这个模组开没开」用一个常驻的竖条回答，比一行小字里的「停用中」更容易一眼扫到。另外操作行多了一个显式的「停用 / 启用」按钮：整行可点这个交互在 PCL 里是「选中」，混着用会误触。
- **新建实例跟随设置里的「默认内存」**。以前那张表单把初值写死成 2048，用户在设置页改过默认值也不算数，得建完再去改一次。
- **记住上次启动的版本**。扫完目录后优先选中上次真正点过「启动」的那一个（存的是目录键不是 uuid，目录才是实例的稳定身份），其次是刚操作过的、再次才是列表第一个。以前每次开都落回第一个，装着好几个整合包时要重新点一次。
- **实例可以「跟随默认内存」**。设过「跟随默认」的实例不再记自己那份数，设置页改一次默认值，它们跟着一起变（版本设置的「启动与 Java」里会写明这一版跟着默认值走）。在版本卡片或详情页里把滑条拖到别的数，就自动改成单独设，不需要额外去找一个开关。为什么默认不是跟随：老实例里存的那个数是用户亲手选的，加了这一版就集体跳到新默认值上是不能接受的，所以旧记录一律按「单独设」处理。
- **内存超过物理内存时给提示**。滑条上限收到「物理内存减 1 GB」（PCL 也是按机器算的）；真的开到物理内存八成以上时，滑条下面红字写明「系统会开始换页，进游戏后大概率卡顿」。
- **下载页与清单页之间有了双向通道**：版本设置的「Mod」「资源包与光影」两节各多一个「去下载 Mod / 去下载光影」按钮，跳过去时还会把当前实例带走（下载页自动选中它，不用再挑一遍）；模组清单那边同样有一个「去下载 Mod」回到搜索页（这一条后来搬进了「版本设置 → Mod」，见下）。
- **下载页只剩「搜一个装进来」**。以前同一页挂着「已装 / 浏览」两个分栏：搜索栏在右边，已装清单在左边，装完一个模组想确认它到了没有，得手动切回去。现在这一页只负责搜索与安装，装了什么的清单跟具体实例走：从某个版本的「版本设置 → Mod」进去，看到的天然就是这个实例的清单，不用再挑一遍实例。检查更新、多选更新、查冲突、搬隔离前的老模组也一起挪了过去，因为它们本来就是「这一版装了什么」的维护动作，不该和「去下载一个新的」混在一页。
- **已停用的模组单独一个分组，摆在启用列表上面**（版本设置 → Mod）。停用只是改个后缀，条目还留在同一个清单里，而这份清单是按「启用 + 停用」两段拼出来的，停用的天然沉到最底下，一百多个模组排下来，想重新启用刚关掉的那一个得滚到最后。现在停用的收进一张单独的卡：标题写「已停用 N 个」，默认摊开、点「收起」才折起来，底下仍然是一行说明「停用 = 文件名改成 .jar.disabled，游戏不会加载它」。为什么摆在上面而不是下面：停用的通常只有几个，而且正是用户回来要找的那几个：摆上面不用滚，摆下面等于没分组。全部停用（一个启用的都不剩）时还会多一句提示，免得看着像清单空了。
- **一份 Java 都没有时，启动器自己补一份 Java 17**。安装包和便携版都不带 JRE：便携版解压出来就一个文件夹，往里塞 150 MB 的运行时说不过去；安装版多出来的体积也没人愿意白付。所以这件事放在运行时做：探测完一次，本机一份 Java 都找不到就静默下 Java 17，进度走同一个提示位，装好自动出现在 Java 列表里。为什么是 17 而不是更新的：1.18–1.20.4 全要 17，整合包绝大多数也停在这条线上；1.21.9+ 才要 25，那些版本的用户列表里会有别的 Java。失败（断网、Mojang 清单拉不到）不把整页打成错误态，回头点「自动补 Java N」还能重试。
- **托管 Java 挪到启动器自己的目录下，并且能删了**（设置 → 启动 → 「本机已经找到的 Java」）。以前下在 `<游戏目录>/runtime/`：换一个游戏目录就找不到自己下过的 Java，卸载启动器时那份运行时反而留在用户盘上。现在落盘位置是 `<启动器目录>/java/<组件名>/`：安装版是 exe 所在的那层，便携版是解压出来的那个文件夹。叫 `java/` 而不是 `runtime/` 是有原因的：jpackage 打出来的包里，`<启动器目录>/runtime/` 本来就是启动器自己的那个 JRE，把用户下的运行时装进去会跟程序自带的混成一层，升级覆盖时互相牵连。旁边多一个「删除」按钮，只对「启动器下的、且路径确实在这几个 runtime 根里」的那些画出来：`DesktopJavaRuntimeService.detect` 会把 JAVA_HOME、PATH、注册表、别的启动器的 runtime 全扫进来，只信数据里那个 managed 标记的话，一次标记错误就会去删 `C:\Program Files\Java\jdk-17`。删除沿用实例删除那套「先改名成 `.deleting-<时间戳>` 再递归删、删一半失败改名回来」，文件被占用（游戏还开着）时给一句「关掉之后再试」，不进回收站。老版本下在游戏目录 `runtime/` 的那份也认，升级上来的用户两种都在盘上。
- **孵化版没填 Client ID 时「启动游戏」灰掉，旁边多一个「测试启动」**。仓库公开之后安装包里不带微软的 Client ID（那一份从来就不该进仓库），孵化版发出去的用户十有八九没填过，结果是点正版登录报错、点启动倒是能起来，两个入口的说法互相矛盾。现在孵化版检测不到 ID 就把启动按钮灰掉，并在按钮上方写明缺什么、去「设置 → 账号」哪一页填；想先跑起来看别的功能，就勾左栏的「测试启动」（跳过 ID 检查，只跳过这一道，登录该失败还是失败）。正式版不受影响：构建方注入 ID，这道门禁根本不出现。
- **正式版只验一次账号，但验得比原来实**。以前「要不要登录」只看 `firstRunAt` 这一个时间戳，写过一次就永远放行，换一个号、或者该账号并未购买游戏，也照样过。现在判定改成按**当前选中的那个账号**：`StoredAccount` 多一个 `entitledAt`，只有登录时向微软 `GET /entitlements/mcstore` 确认过持有记录才会写进去（那句请求本来就在 `MicrosoftAuthClient.authenticate` 里，只是以前没落盘）。所以「验过一次」这句话现在有据可查，而不是「弹过一次窗」。老账号文件里没有这个字段，用 `lastLoginAt` 兜底：那个年代登录同样走了同一条校验，不兜底等于让老用户白挨一次关门。为什么只验一次而不是每次启动：PCL-CE、HMCL 都是这个口径，启动器不该变成每天要掏一次的东西；加强的部分放在「验什么」上（真的查持有记录），不放在「验几次」上。
- **开源版就是空壳包：正式版 / 孵化版（开源版 = 空壳，由其他人制作）**（2026-11-16 定）。以后出包只有这两种：正式版功能完整、内置构建方自己的应用 ID、首次启动要求登录一次正版账号；孵化版**是空壳**，包里不带任何下载与搜索服务地址，谁都能自己编一份发出去。为什么这么定：孵化版的意义就是「谁能编，谁就能发」，它不该内置别人的应用 ID 或别人的镜像：那些资源一旦随包发出去，所有下载者就共用一份别人名下的配额。空壳把这件事交还给构建者。落地的开关与实现见下一条。
- **空壳包**（构建时加 `-Pplatypus.shell`，或环境变量 `PLATYPUS_SHELL=true`）。仓库公开之后，谁都能编出一个带全套下载地址的包，镜像与 maven 全指到别人的机器上；所以给发布方留一个开关：打开之后包里**根本不含可用的服务地址**，界面照旧，版本清单、加载器列表、在线安装、整合包、Modrinth 搜索与自动下载全部显示「这个包不带下载与搜索服务。去「设置 → 下载」填一个镜像地址」。设置 → 下载 里多一组「服务地址」，填一个镜像根（`https://你的镜像/`）就整页复活：约定是根替代所有官方主机、路径照抄 BMCLAPI 布局（`/mc/game/version_manifest_v2.json`、`/<sha1 前两位>/<sha1>`）。为什么用构建开关而不是运行期判断版本：运行期判断的话地址还躺在 jar 里，改一行常量就绕过去了；空壳包连常量都只有一份真值在 `Endpoints`，业务类全部从取值器拼。本机调试与自助构建不加这个开关，一切照旧。
- **陶瓦改成「问官方最新是哪一版」，不再吃写死的版本号**（联机页）。以前那一版把 `0.4.2` 连同下载地址与校验值一起写死在代码里，还挂了 cnb.cool / gitee / github 三个源；官方一发新版，用户点「安装 / 更新陶瓦」拿到的还是旧的，而且靠的是别人机器上的转存。现在安装前先问一句 GitHub 的 `/releases/latest`：取 tag 当版本号、取 `windows-x86_64-pkg.tar.gz` 那个资产、下载走官方 `browser_download_url`，校验值用 GitHub 直接给的 `digest`（`sha256:...`）；只有恰好等于内置的 0.4.2 时才用写死在代码里的 SHA-512（那一份是我们实测过的，比任何在线值都可信）。查不到（限流、断网、空壳包没填地址）就安静地退回内置版本，并在进度里说一句，不让「装陶瓦」整体失败。顺带把三个源砍成一个官方源：转存站固定的是旧版本号，留着只会把「已经有新版了」这件事盖住。已装的版本记在陶瓦目录的 `.installed-version` 里，界面上多一行版本说明，有新版时按钮自己变成「更新到 0.4.3」。为什么更新前先关一次陶瓦：Windows 上正在跑的 exe 是锁着的，不先停会在解压那一步报「拒绝访问」。
- **跨网直连补上「公网 IPv4 + 端口映射」这条路**（联机页）。原来那张卡只认公网 IPv6，家里没有 IPv6 的人打开就是一排字「这台机器没有公网 IPv6，要么找运营商要，要么用陶瓦」，而实际上不少宽带是给公网 IPv4 的：只要在路由器上把端口映射到本机就能连。现在卡片分两段说：有 IPv6 的直接给 `[IPv6]:端口`（不用动路由器）；有公网 IPv4 的先把本机的内网地址摆出来，写清「路由器后台找『端口转发 / 虚拟服务器』，外部端口与本机端口都填 N，内网地址填 192.168.x.x」，映射完再把 `公网IP:端口` 发过去。另外认一个坑：`100.64.0.0/10` 是 RFC 6598 给运营商级 NAT 留的段，这类地址就算在路由器上映射了也对不上外网，卡片里单独红字说明，免得用户拿它试半天。
- **许可声明补齐了四样以前没写的东西**（`NOTICE` 与「关于 → 开源致谢」两处同时改，两边同源）。`XZ for Java`（0BSD，只用来解 `.tar.xz`）与 `JNA`（LGPL-2.1-or-later 或 Apache-2.0 二选一，只用来调 Win32 API 画 Windows 标题栏的深色）一直是编译进包的依赖，声明里却漏了；桌面产物自带的那份 Oracle JDK 25 裁剪运行时（jpackage 打在 `runtime/` 里，只留七个模块，按 Oracle NFTC 分发、不是 GPL）也从来没交代过：它不是游戏用的 Java，是启动器自己跑起来用的，再分发时 `runtime/legal/` 那份许可全文不能删；陶瓦（AGPL-3.0）也补了说明，写清安装包里不含它的任何二进制、只有用户点「安装」时才下到自己盘上。致谢那一组的标题也跟着从「运行时依赖」改成「运行时依赖与资产」，因为它们已经不只是编译期的东西。

### 修了什么

- **`NOTICE` 里微软登录那段只说「安装包不内置 Client ID」，读起来像让玩家自己去申请**。代码里的实际顺序是「构建时注入的那份优先、其次是系统属性/环境变量、最后才是用户自己填」（[`ClientIds.kt`](core/src/main/kotlin/io/github/huang404yan/platypus/core/auth/ClientIds.kt)），正式版出包时就把 ID 带上了，玩家点一下「微软登录」就能授权，声明只写了「不内置」没写「正式版内置」，与「正式版强制登录一次」的口径自相矛盾。现在按版本分开写：正式版内置发行方申请并合规使用的 ID；孵化版/开源版不含任何 ID 也不含任何服务地址，想用正版就自己注册一个填进「设置 → 账号」。顺带把 `NOTICE` / `README.md` / `releases/README.md` 里指向 `docs/` 的六处链接换成仓库内能点的路径，帮助页那句「去看仓库里的 docs/」也改成「看源码里的注释」：`docs/` 从 2026-11-16 起就不进仓库，这些对拿到包的人和 GitHub 访客都是死链。
- **在设置页点任何一次「保存」，都会把「欢迎窗弹过没有」和「上次玩的是哪一版」冲掉**。设置页那 6 个「保存某一项」的入口（保存账号、改应用 ID、换配色、存 CurseForge 密钥、切下载源、存服务地址）原先都是 `LauncherSettings(...)` 现造一份新的再写盘，构造时只填这一页认识的字段，`firstRunAt` 与 `lastInstanceKey` 落到默认值 0 和空串，结果：改一次配色，下次启动欢迎窗又弹一次、启动页也不再记得上次那版。现在这 6 处一律改成 `base.copy(...)`，没动到的字段原样带回去。
- **启动按钮灰着、页面上不说为什么，修掉了**。「启动游戏」能不能点是 `canLaunch = selected != null && selectedJava != null`，也就是只认「选了版本」和「选中了 Java」两件事，跟有没有填微软那串 client ID 没关系（那个只拦正版登录，不拦启动）。可真缺 Java 的时候，界面上只有一个灰按钮：检测 Java 的入口藏在「游戏目录与 Java（点开改）」这个默认折起来的块里，用户第一反应是「是不是要买号 / 是不是要配 ID」。现在按钮上方会写明这一次缺的是什么：「还没选版本」「本机一个 Java 都没有」「需要一个 Java 21 才能启动」，并且指路到哪个折叠块里补。刚进页面还在探测 Java 的那几百毫秒不写，免得一闪而过地误报缺 Java。
- **「登记」完回到主页看不到那个版本，修掉了**。启动页的实例清单是在页面第一次显示时读一次 `instances.json`，「管理版本…」那边登记只写盘、不通知启动页，回来时页面还停在打开副页面之前的那份快照上，于是「明明登记成功了，版本卡片里没有」。现在副页面关闭会带一个计数回给启动页，加一就重扫。
- **启动游戏移到侧栏最下面，并且钉在栏底**。现在从上到下是：身份三格 → 身份标志 → 离线用户名 → 启动游戏。理由是「配好参数 → 一键开」符合手指往下落的顺序：先看用哪个身份、再确认这一版的参数，最后那个大按钮就在拇指够得到的最下面。这一版又把侧栏拆成两层：上面那截内容自己滚、`weight(1f)` 把剩余高度全吃掉，按钮固定在外层底部：以前整栏一个 `Column` 从头排到底，内容不满时按钮悬在离栏底一百多像素的地方，手指要往下找。
- **启动页那个「内存优化（会改 JVM 参数）」勾选删掉了，字段也一并删了**。它跟「自动分配」是同一种毛病：设置里存着 `memoryOptimize`，可 `LaunchPlanner` / `LaunchArguments` 从来没读过它，勾了不进 `-Xmx`、不改进程参数。留着只会让人以为勾上就变快了。这一轮连 `LauncherSettings` 里的字段一起去掉（`memoryAskSkipped` 同样没有任何读取方，一起删）；旧 settings.json 里有这两个键照样能读，Json 配了 `ignoreUnknownKeys`，只是下次保存就不再写出来。
- 启动按钮下面那句状态提示（启动中 / 停止游戏）跟着走，仍然贴着按钮。
- **离线用户名挪到启动按钮上面**。它原来夹在身份区与启动按钮之间的滚动区里，填名字要先滚一下、填完再往下找按钮；现在它在滚动区外、紧挨着「启动游戏」，填完抬手就能点。「这个版本的启动参数」那个小标题也删了：下面只剩这一个输入框，框本身已经写着「离线用户名」。
- **默认游戏目录改成安装目录下的 `game\`**。以前默认认 `%APPDATA%\.minecraft`，也就是 C 盘用户目录：便携版拷到别的机器、或者想把启动器连游戏一起搬到移动硬盘时，游戏数据还留在原地。现在优先级是「命令行参数 → `PLATYPUS_GAME_DIR` → 安装目录下的 `game\` → `%APPDATA%\.minecraft`」，安装目录从 jpackage 的 `jpackage.app-path` 取，直接跑 jar 时退回「jar 往上两级」。那条路径建不出来（比如装在 Program Files 下没有写权限）才退回 `%APPDATA%`，不会因为默认值选不出来就起不来。
- **副页面不再贴左边缘**。版本选择、版本设置、存档这些副页面以前是从窗口左边缘起排的，和主内容区那 24dp 留白不是一个观感；现在套了同一档留白，窄窗口同样收到 16dp。
- **模组条目的行距拉开**：列表内间距 6/8dp → 10dp，卡片内边距 10dp、行间 6dp；版本设置里那份 jar 清单从 `spacedBy(2.dp)` 的纯文件名换成 8dp 一行、带图标带体积。二十几行小字贴一起时，「哪个是哪个」只能靠逐行读文件名。
- **删掉了假的「自动分配」开关**。core 从来没读过 `LauncherSettings.memoryAuto`：`LaunchPlanner.kt:127` 直接取 `request.instance.memoryMb`，`LaunchArguments.kt:195` 拿它拼 `-Xmx`。界面上那个开关除了改文案之外什么都不影响，留着只会让人以为内存在自动算。字段本身留在数据类里（`@Serializable` 向后兼容），只是界面不再读写。
- **启动页侧栏的「版本选择 / 版本设置」两个按钮删掉了**：主页顶部「管理版本…」与每张卡片的「版本设置」是同样的入口，侧栏再来一份是重复，还占掉了启动按钮上方那点空地。
- **版本卡片尺寸统一为 336×340**（启动页与版本选择页同一套）。以前启动页是 252dp 定宽、高度随内容浮动，版本选择页是 336dp，两边一屏里的卡片高低不齐，看着像瀑布。
- **版本设置里的 Mod / 资源包 / 光影从「只读清点」变成能改**：以前那一节只列文件名，说「放进来就生效」，要停用还得去下载页；现在每行可点切换启用、右侧能删（删除走确认框，`ModFileOps.delete` 与 `PackFileOps.delete` 都是直接 `delete()`，不进回收站）。
- 版本设置「启动与 Java」那节的内存输入框也换成滑条，并且删掉了那句已经不成立的「内存默认按版本与已装内容自动算」。

### 已知限制

- 只改了桌面端；安卓端等桌面这套定稿再照 FCL 重搭。
- 版本卡片上仍然没有「上次游玩时间」：`Instance` 里没这个字段。
- 顶栏两端的折叠状态不落盘，每次开都是展开的。
- 内存滑条按 128 MB 一档（512 MB–物理内存减 1 GB）。填不了 1 MB 精度的数，也不是任意数都能停住：拖到 5000 会落在 4992。老实例里存着的非 128 倍数值**不会**被悄悄改掉，只有真的拖了才变。
- 启动页没有改内存的入口了（2026-11-16 用户定）。想给某一版换个值，要么在「设置 → 启动」里改默认内存（跟随默认的实例一起变），要么点那张卡片的「版本设置」单独改。
- 物理内存探不到时（安卓端、或运行时裁掉了 `jdk.management`）滑条上限退回 32768 MB，不再按机器实际内存收窄。
- 版本卡片里的滑条只画条与数值、不画档位按钮（十个按钮在 336dp 宽的卡上要折三四行，卡片高度就压不住了）；要跳档去「详情 → 启动与 Java」。
- 批量更新只覆盖「Modrinth 上查到有新版本」的那些；不在 Modrinth 上、或没有兼容版本的模组，多选时勾不上。
- 删托管 Java 是直接把目录删掉，不进回收站（和删实例、删模组一样：项目零第三方依赖，走回收站要 COM 或 JNA）。删除前有确认框，且只对启动器自己下的那些出现。
- 「测试启动」只跳过 Client ID 检查，正版登录该失败还是失败；它不会给微软登录凭空造一个 ID。
- 自动补 Java 只在本机**一份 Java 都探测不到**时触发。已经有别的 Java（哪怕版本对不上当前实例）不会自动再下一份，仍要手动点「自动补 Java N」。
- 正式版的那次验证只在引导没走过时发生。走完之后换一个没用过的号，不会再拦一次（这是刻意的：PCL-CE 与 HMCL 都是「说过一次就够」）。真换了没买过游戏的号，进服务器在下线时会被挡，不会在这里被挡。
- 空壳包（`-Pplatypus.shell`）里，微软正版登录、离线登录、外置登录（authlib-injector）照常能用：那几条链路走的是微软官方端点与用户自己填的地址，不属于「下载服务」。真正停用的只有版本清单、加载器列表、在线安装、整合包、Modrinth 搜索与自动下载。
- 空壳包的「服务地址」要按 BMCLAPI 的布局填（同一个根替代所有官方主机，路径保持原样）。填一个只镜像了版本清单的地址，能拉到版本列表，但装到一半会失败在 `libraries` 或 `assets` 那一步。
- 「已装版本的版本号」只有 2026-11-16 之后装的才有（记在陶瓦目录的 `.installed-version` 里）。早先装的那份显示「版本未知」，点一次「检查更新」就会补上。
- 陶瓦的在线版本检查会请求 `api.github.com`。空壳包（`-Pplatypus.shell`）里这个根会被换成镜像根，没填服务地址时不做在线检查、直接用内置版本。
- 公网直连只做到「把该填的地址与端口映射步骤说清楚」。路由器型号千差万别，启动器不替用户改路由器，也不做 UPnP / NAT-PMP 打洞（那要额外依赖，且多数家用路由器默认关着）。

### 校验

- `gradlew :core:test :ui:jvmTest :app-desktop:compileKotlin :app-desktop:createDistributable -PskipWix` → `BUILD SUCCESSFUL in 46s`，0 条 `e: `、0 条 FAILED。出包再跑 `:core:test :ui:jvmTest :app-desktop:packageMsi -PskipWix -PwixDir=D:\ruanjian\kaifa\wix314` → `BUILD SUCCESSFUL in 29s`，0 条 `e: `；`:androidApp:assembleDebug` → `BUILD SUCCESSFUL in 20s`，0 条 `e: `。空壳包 `:app-desktop:createDistributable -PskipWix -Pplatypus.shell=true` → `BUILD SUCCESSFUL in 23s`，0 条 `e: `。
- 全量单测 **87 个类 1083 个用例，0 失败 0 错误 0 跳过**（core 82 类 1037 例 + ui 5 类 46 例）。`CreditsTest` 从 7 例涨到 9 例，新加的两条钉住这轮补的声明：`XZ for Java` 与 `JNA` 必须在册、随包分发的 Oracle 运行时（许可里带 `NFTC`）与运行时下载的陶瓦（AGPL）各自有一条：下次改 `gradle/libs.versions.toml` 加依赖忘了同步致谢，这两条会红。再往前还有 4 例是 `FirstRunTest`（空壳包的提示要讲清自己缺的是服务地址、空壳包不再推销申请应用ID、空壳包仍然只弹一次并且能关掉、有完整服务端的孵化版不显示空壳文案）。上一批的 20 例仍在：`TerracottaReleaseTest` 16 例、`LocalAddressesTest` 新增 3 例（`100.64.0.0/10` 认作运营商级 NAT、段外不算且真公网 IPv4 不被误判、NAT 段仍归在 `OTHER` 不改枚举）、`TerracottaTest` 改口径那条加两例、`ManagedJavaTest` 14 例（托管根就是启动器目录下的 java、托管根不叫 runtime 免得和 jpackage 自带的 JRE 撞车、老位置是游戏目录下的 runtime、老位置那份也删得掉、认出组件目录里的 java、bin 名大小写、系统 JDK 推不出托管目录、可执行文件不在 bin 下不认、组件名不能是双点、多代托管根都能认、非托管不给删、托管且路径在根里才给删、目录没了画不出按钮、没有托管根不给删）。界面上的滑条手感、竖条动画、行点击没有可断言的口径，靠编译与手动验收。
- 图标、滑条、行点击、空壳包首次启动弹窗的**肉眼验收由用户手动做**：桌面端点击验证不由智能体代劳。空壳包这一轮只验到「常量池里 `SHELL = true`、界面文案已按空壳分叉」，弹窗实际长什么样要人手点一次。
- 桌面免安装目录按本轮代码重建过：`app-desktop/build/compose/binaries/main/app/Platypus Preview/` 整目录 135,663,000 字节（202 个文件），`Platypus Preview.exe` 597,504 字节（19:52 生成，与上一轮同尺寸，本体没动）。解包复核新代码进包：`ui-jvm-0.8.0-preview.20-3298cd5b79cadfbc2274e8f447daf7a.jar` 共 532 条目，`AboutKt.class` 常量池里有 `Endpoints` 引用（空壳包在「关于 → 通道」写明白的证据）；`core-0.8.0-preview.20-4c547f7a499e187172144cb7474e630.jar` 共 676 条目，`edition/FirstRunState.class` 里有 `shell` 字段（空壳弹窗分叉的实证），`settings/LauncherSettings.class` 里 **`memoryOptimize` 与 `memoryAskSkipped` 都已不存在**（只留 `memoryAuto`，那是读旧 settings.json 用的）；上一轮的 `LaunchPageKt.class` 里仍有 `testLaunch` / `showTestLaunch`、`JavaTabKt.class` 里仍有 `pendingDelete`、`core/runtime/ManagedJava.class` 里仍有 `legacyRootOf` / `homeIn`、`runtime/DesktopJavaRuntimeService.class` 里仍有 `remove` / `lastRemoveError` / `launcherDir`。
- **空壳包实跑过，并且是与完整包对照着验的**：`-Pplatypus.shell=true` 下 `:app-desktop:createDistributable -PskipWix` → EXIT=0、0 条 `e: `，`BuildInfo.kt` 里 `const val SHELL: Boolean = true`；两个 zip 各自解出内层 `app/core-0.8.0-preview.20-*.jar` 再 `javap -constants` 读常量池，空壳包 `SHELL = true`、完整包 `SHELL = false`，一一对上。扫两个包的 `.class` 字节串核对地址残留：`piston-meta.mojang.com`、`api.modrinth.com`、`maven.neoforged.net`、`api.curseforge.com` 只在 `Endpoints.class` 里出现；`bmclapi2.bangbang93.com` 在 `Endpoints.class` 与 `download/DownloadSources.class`（后者是「哪些主机算国内镜像」的白名单，不是下载出口）；`fill.papermc.io` 在 `Endpoints.class` 与 `install/ServerInstaller.class`（后者只出现在一句报错文本里）。业务类的下载出口全部走 `Endpoints` 取值器，不存在「改一行常量就复活」的第二处。**本轮顺手清掉两处界面里写死的域名**：设置 → 下载的「镜像到底是什么」原来直接印 `bmclapi2.bangbang93.com` 这个地址，现在空壳包只说「走上面填的那个根」；服务端页标题与 Paper 报错里写着的 `fill.papermc.io` 换成「它自己的构建站」/「构建站」。理由是空壳包本来就不该点名任何现成镜像，那是别人的机器。
- `EndpointsTest` 15 例（本轮之前就在了）：完整版原样返回、完整版 `serviceReady` 恒真、`normalizeBase` 去空格与尾斜杠、接受引号包裹、只认 http(s)、只写协议头不算地址、认不出的主机不改（外置登录地址）、官方主机换根保留路径、`launchermeta` 不会被 `launcher` 前缀先吃掉、资源与库也走镜像、没填根时官方地址变空串、**没填根也不该动用户自己填的地址**、`join` 根空返回空串、`join` 容忍两边斜杠、`dir` 给老代码留带尾斜杠的根。最后那条「不该动用户地址」在初版实现上是红的：`rewriteHost` 先判「没填根」再判「认不认得出主机」，把外置登录地址也清空了，实跑报 `expected:<[https://littleskin.cn/api/yggdrasil]> but was:<[]>`；顺序调过来才过。
- 三端已按本轮代码重出，只放进 `releases/preview/`（没发 Release）：`…-preview.20-win-x64.msi` **69,927,068 字节** sha256 `20e2596a7a8e4786f3702c808f45befc72a3fb7de28fa86bc01bda3dc5959bba`；`…-preview.20-win-x64.zip` **69,193,957 字节**（202 条目，顶层 `Platypus Preview/Platypus Preview.exe`）sha256 `68c32f176afea04513c2b5967bb81313bdb8a14d7b1b3eb37d16c72544b5607f`；`…-preview.20-android.apk` **14,126,756 字节** sha256 `fa67e0028eeab9895e514248a189e35e73868f16b2d5dbba913f4416294ae41c`。**空壳包另出**：`…-preview.20-win-x64-shell.zip` **69,193,961 字节**（202 条目，与完整包只差 jar 内容）sha256 `47df2dbb3fff5528838bbe9ba9e9bc453c259c4b486d2d6d79a1528a59fbcde3`。msi 内字节串扫过 `0.8.0-preview.20` 出现 3 次、`0.8.0-preview.19` 0 次，内嵌 jar 名 `core-0.8.0-preview.20-4c547f7a…` 与 `ui-jvm-0.8.0-preview.20-3298cd5b…` 各出现 1 次，与免装目录里的一致。
- 安卓端这一轮改了界面：`InstanceDetailScreen` 读设置里的默认内存、按「填回生效值即继续跟随」判断。只做了编译验证（`:androidApp:assembleDebug` → 0 条 `e: `），没有在真机上点过。
- 真实模组的图标覆盖率实测（本机 75 个 jar）：只有 56 个 jar 里带 `icon.png`，但按实现的候选顺序能出图 **73 / 75**；出不了图的只有 `bwncr` 与 `EMIProfessions` 两个。

## 0.8.0-preview.19（未发布）

preview.18 把启动页照预览图补齐了，但实际点起来还有两处不顺：侧栏那一片空白没交代「正版 / 离线 / 第三方」到底差在哪，顶栏五个词又小又挤在左边、右边空着一大片。这一版只动这两处。

### 多了什么

- **侧栏的身份标志**。三格下面多一块图示，跟着选中的格子换：正版是盾牌加勾（身份由微软担保），外置是机架（背后是一台认证服务器），离线是一个人形（没有账号，名字就是身份）。三个图形是 Canvas 自绘的，没有为这个引图标库。
- **顶栏五项放大并均分整条宽度**。原来五个项加起来还没顶栏一半宽，右边整片空着；现在每项各自吃掉五分之一，选中的那一项除了底色还多一条底部高亮：深色主题下 12% 的底色和背景差别太小，只靠底色看不出点在哪。
- **顶栏左右两端可折叠**，收起后各留一个代表标志：左边是蛋（孵化版，用 Canvas 画的），右边是一个圆点（版本号）。品牌名与版本号回答的是「这是哪个启动器」，看一次就够，折起来把宽度让给中间那排。

### 修了什么

- **启动页侧栏的配置项挪到最下面**。离线用户名、内存三态、内存优化原来夹在身份与启动按钮之间，把「选身份 → 点启动」这条主线挤断了；现在它们归到「这个版本的启动参数」一节，排在「版本选择 / 版本设置」之后。
- 侧栏内容变多之后加上了垂直滚动，窄窗口（高度不够）时不会再把底部的提示条截掉。

### 已知限制

- 只改了桌面端。安卓端仍是原来的布局，等桌面这套定稿再照 FCL 重搭。
- 版本卡片上仍然没有「上次游玩时间」：`Instance` 里没有这个字段，硬凑的话得从 `versions/<id>` 目录的修改时间去推，不准。要加得先给数据模型补一个字段。
- 折叠状态不落盘，每次开启动器都是展开的。

### 校验

- `gradlew :core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug` → `BUILD SUCCESSFUL`，0 条 `e: `、0 条 FAILED。
- 全量单测 **82 个类 1009 个用例，0 失败 0 错误 0 跳过**。
- 三端产物已出（msi / zip / apk），冒烟启动见本次提交说明。

## 0.8.0-preview.18（未发布）

preview.17 把信息架构重排了，但实际打开有两个问题：副页面与底下那一页的字叠在一起，启动页的身份选择也没做成预览里那三个格子。这一版就改这两件。

### 多了什么

#### 启动页左栏：身份三格横排

照预览里那一排做：**正版 / 离线 / 第三方** 三个格子平排，格子上只写三个词，点哪一格就在下面列出那一类身份的账号。三格只切面板，只有「离线」那一格点了就生效（它没有可选的号，名字就是身份）。

为什么不能点「正版」就自动挑第一个号：用户可能只是想看看自己有几个号，无脑挑第一个就把身份换掉了，下次启动才发现登录的是别人。

初始格跟着当前身份走：用着外置号就落在「第三方」、没登录就落在「离线」。写死在「正版」就会让一个外置账号用户打开启动页时看不见自己正在用的那个号。

底下加了一行「管理账号 →」（第三方那一格是「添加外置登录 →」），点它直接落到「设置 → 账号」。只切一级页的话用户会落在「设置 → 启动」上，找不到登录按钮。

#### 启动页主区：版本卡片网格

主区原来是一路往下的表单：目录、Java 运行时、直连地址、日志。现在拆成三层：

1. **版本卡片网格**：每张卡是版本号 + 加载器徽标 + 一行说明 + 「版本设置」，点一张就是选定它。
2. **目录与 Java 收成可折叠**（默认收起）：这两项属于一次配好就不再动，铺在卡片下面会把卡片挤下去。
3. **直连服务器与日志**留在最下面。

卡片用 FlowRow 而不是 LazyVerticalGrid：外层已经是整页滚动，嵌套一层滚动会出现两层滚轮。

### 修了什么

- **副页面与底下那一页的字叠在一起**。Compose 的 Box / Surface 把子项叠在一起，而副页面原来不带不透明底，底下那一页的「版本选择」与顶栏品牌名糊成一团。现在副页面包在一层不透明的 Surface 里。
- **启动页副标题**从「左栏选实例、点启动」改成与实际一致的说法（实例早就不在左栏了）。

### 已知限制

- **只改了桌面端**，安卓仍是 preview.15 那套七项侧栏。
- 版本卡片上没有「上次游玩时间」：Instance 没有这个字段，预览里那行是假数据。
- 界面只过了编译与单测，点按验收仍由使用者手动做。

### 校验

- `:core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug` BUILD SUCCESSFUL，零条 `e:`、零条 FAILED。
- **82 个测试类 / 1009 例 / 0 失败**。

## 0.8.0-preview.17（未发布）

这一版只动了桌面端的信息架构与启动页，没加下载、安装、服务端那些能力。安卓端整体不动，等桌面定了再照拄。

改的理由只有一条：功能不少，但每一个都藏得很深。上一版把两侧侧栏收成七项，收完发现“实例”还是一个顶层项、而它实际是启动页上的一个动作；身份切换在“设置 → 账号”里，而它直接决定这次启动拿到的是谁的令牌。

### 多了什么

#### 顶部五项，左栏一列二级（照 PCL 的架构）

顶部只剩 **启动 / 下载 / 联机 / 设置 / 更多**。原来的“实例”与“帮助”“关于”不再占顶部格子：

- **实例变成副页面**（启动页左下角的「版本选择」按钮进去，左上角返回）。玩家心里只有五件事，“我盘上有哪些版本”是启动前的一步，不是一类页面。卡片改成网格，一屏能看到全部版本。
- **版本设置也是副页面**，左栏七个分区：总览 / 启动与 Java / Mod / 资源包与光影 / 存档与备份 / 高级 / 导出整合包。以前这些全挤在一页里往下排，找“这个版本的 mods 在哪”要滚半天。
- **帮助与关于收进「更多」**，并多了一项「诊断」（桌面端以前没有，出问题只能自己去找日志）：系统与 Java、游戏目录、已登记版本数、账号文件、最近一次崩溃报告，底下一段可直接复制的全文，发给别人排查时不用一项项拄。

二级项变成「常驻左栏」而不是「点开才展开」：横向顶部已经占了一行，左栏再搬一个鼠标才能看到的二级菜单，等于多一次点击。

#### 启动页：身份三格摆在眼前，内存三态

左栏顺序是：当前版本名 → 身份三格（正版 / 离线 / 第三方）+ 该类型下的账号行 → 内存行 → 启动大按钮 → 「版本选择」「版本设置」。

- 三格上只写三个词，解释文字放到下面的账号行里（「微软账号 · 上次登录 …」）。三格回答的是「用哪一类身份」，不是「怎么登录」。
- 内存改成三态：**自动分配**（默认开，按版本与已装内容算）+ **内存优化**（默认关，开时弹一次说明，可选「就这一次」或「以后都这样」）+ **手动数值**（关掉自动才出现输入框）。以前是一个永远在的输入框，新用户不知道填多少合适，而填错了要到启动失败才发现。

#### 联机顿分两栏，同局域网那一套整体删掉

同一个局域网里开个房间，游戏自带的「对局域网开放」就够了，启动器再做一遍属于多此一举。现在这一页只管两件事：

- **本地联机**：陶瓦（Terracotta）房间置顶，之后是本地程序联机、跨网直连（**只列公网 IPv6**，内网 IPv4 那几条故意不列了）、手动填地址。
- **服务器**：自己开的服列表（开服 / 关服 / 配置 / 目录）+ 控制台 + 进别人的服。上一版新加的「配置页代发命令」也在这里，从联机页就能直接发。

#### 设置里不再单独有一页 Java

「这个版本要用哪个 Java」与「本机装了哪些 Java」是同一件事，拆成两个二级项反而要来回切。现在本机 Java 清单直接跟在「设置 → 启动」的内存卡下面。常量 `SETTINGS_TAB_JAVA` 保留，旧链接与帮助页还能指到它。

### 修了什么

- 帮助页的「去这里」可以指向副页面了（存档那一章指向「版本选择」），之前只能指向一级页，所以那一章根本没给按钮。
- 帮助页的章节切换从左侧栏改成页内横排（左栏已经被下载与设置的二级占用）。
- 设置页保存时会把新增的内存开关一起写回，不会被默认值冲掉。

### 已知限制

- 只改了桌面端。安卓仍是上一版的七项侧栏（实例还是一级项、内存还是输入框），等桌面这套稳定了再照拄。
- 版本设置里的「Mod」与「资源包与光影」只做清点与打开目录，没有启用 / 禁用 / 调顺序；装新模组仍走「下载 → Mod」。
- 内存优化只往 JVM 参数里加几条（堆与新生代初始占比、G1 停顿目标），不改实例文件。
- 跨网直连只列公网 IPv6，没有公网 IPv6 的网络还得靠陶瓦或端口转发。
- 界面改动只过了编译与单测，点按验收按既有约定由使用者手动做。

### 校验

- `:core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug` 全部 BUILD SUCCESSFUL，零条 `e:`、零条 FAILED。
- **82 个测试类 / 1009 例 / 0 失败 0 错误 0 跳过**（preview.16 是 82 类 1005 例，本版改写了导航与帮助页两组用例）。
- 导航与帮助页的单测重写了：顶部五项、实例与版本设置是副页面、设置里没有独立 Java 页、「更多」下三项的顺序、帮助页「去这里」能指向副页面。

## 0.8.0-preview.16（未发布）

这一版补的是三个「知道该有、一直没做」的缺口：加载器里唯独 Quilt 没有安装器，服务端配置页改完文件之后命令发不进控制台，安卓端有启动页却没有登录页。三件都在仓库里，攒着等下一次发版。

### 多了什么

#### Quilt 加载器能装了

四种加载器里 Fabric / Forge / NeoForge 早就能装，Quilt 只认得出来、装不上。现在安装流程与其他三个并排，下载页多一个「顺带装 Quilt」的勾选，整合包那条线也一起放开（mrpack 的 `dependencies.quilt-loader`、MCBBS 的 `addons[].id == quilt`、CurseForge 的 `modLoaders[].id` 三种写法都认，以前是三处「明确拒绝」）。

做的时候撞上两件 Quilt 自己的事，都写进代码注释了：

- **版本列表的顺序不是版本号的顺序。** `meta.quiltmc.org/v3/versions/loader/<游戏版本>` 的 310 项按构建时间排，第一项是 `0.20.0-beta.9`，最高正式版 `0.30.2` 夹在中段，而且响应里没有 `stable` 字段。所以不能取第一个：必须自己排一遍、跳过 beta/alpha/rc/pre 才算数。新游戏版本早期往往一个正式版都没有，这时候退回「整体最高」而不是报错，不然用户没得选。
- **profile 里的库只有名字和地址，没有 sha1，也没有大小。** 十四个库全靠 `RemoteChecksums` 现取校验值再下，实测十一个库全部取到（`checksumFilled=11 missing=0`）。

版本目录沿用「游戏版本-加载器-加载器版本」（`1.20.1-quilt-0.30.2`），而 Quilt 官方 profile 的 id 是 `quilt-loader-0.24.0-1.20.1`（加载器在前）。两个写法都要能从目录名反解出版本号，否则扫回来的实例显示不出 Quilt 版本。

#### 服务端配置页改完文件之后，命令顺手发进控制台

以前在配置页加白名单，文件写好了，但服务端进程还开着的话得自己切到控制台再敲一遍 `whitelist add`。现在两件一起做，顺序固定先写文件再发命令：反过来的最坏情况是「控制台认了、盘上没写」，一重启人就没了。

发的路上有四种结果，界面分四种说，不一律说「已生效」：真发进去了 / 退回去走标准输入（回执去控制台看）/ 进程已经不在了（下次开服生效）/ 发失败（带原因，让人手动补）。顺带修了一个真 bug：RCON 断掉时原来的代码直接 `return`，命令凭空消失，现在会切回标准输入再发一次。

还有个原版没有的能力限制要说清：对话框里能选管理员权限等级，但 `op` 命令给的是 `server.properties` 里的 `op-permission-level`，两处对不上时界面会提醒「选的那个等级只写在 ops.json 里，要按它来就得改配置再重启」。

#### 两侧的侧栏都收成七项，身份挪到启动页

安卓端侧栏原来是十二项：实例 / 下载 / 模组 / 光影资源包 / 服务端 / 联机 / 账号 / 启动 / 设置 / Java / 诊断 / 关于。每一项单独看都有理由（做模组页时加一项、做资源包页时加一项…），十二项摆在一起就分不出层级了：手机上要滚动才看得完，而「启动」和「实例」是「用」、「下载」和「模组」是「装」、「设置」和「Java」是「配」，三类平铺在一列里。

现在与桌面完全同构的七项：**启动 / 实例 / 下载 / 联机 / 帮助 / 设置 / 关于**。模组、光影资源包、服务端收进「下载」；Java、账号、诊断收进「设置」。二级项长在侧栏里，选中一级项时向下展开，平时就是七行。

- **实例没有并进下载。** 下载是「从网上拿」，实例是「盘上已经有的」，两者共用 `versions/` 但不共用动作。
- **「帮助」是安卓端新加的一级项**，不是搬桌面那份：桌面讲的是 WiX 出包、RCON 这些安卓上不存在的事。安卓这份八章只讲安卓这条线，并明确写了「现在还进不了游戏」的两条卡点。
- **二级项只在选中的一级项下展开**，为的是省手机上的高度。代价是从「下载 → 模组」切到「设置 → Java」要两次点击。

同时把「用谁的身份」从「设置 → 账号」挪到启动页：它不是一个偏好设置，它直接决定这次启动拿到的是正版令牌、外置令牌还是离线名。启动页现在直接列出「离线 + 每个已登录账号」，点一行就写盘，两端的写法都只 `copy` 一个字段、不新建对象（否则会冲掉别处改过的离线用户名、内存、配色）。**换身份之后必须清掉上次自检的结果**，否则界面还挂着上一个人的令牌，看着「换成功了」，启动时用的仍是旧号；桌面端这条本来就成立，安卓端是这次补的。

桌面端跟着改了三处，都是为了与安卓对齐：`Page` 枚举把「帮助」挪到「设置」之前（帮助不是配置动作，是遇到问题时的第一站）、默认页从「实例」改成「启动」、启动页加身份选择。

#### 安卓端有了账号页

安卓端从有启动页那天起就没有登录页，卡在「没有消费方」。现在启动页自检会真去换令牌（离线 / 外置 / 正版三条路都走 `AccountBootstrap`），账号页就是它的输入口。侧栏把「账号」放在「启动」旁边而不是并进设置：手机上登录是「用之前先做一次」的动作，藏进二级里找不到。

装配逻辑抽进 `core` 一份（桌面与安卓共用），界面各写各的。判据是：会出现两份不一致实现的东西才挪进 core，纯界面的不挪。

顺带修掉一个桌面端也有的 bug：账号列表一直在把**带横线的 UUID** 存进设置，而比对用的是去掉横线的 key，两边永不相等，表现是「账号选过了，列表里一条都不高亮，启动仍然是离线号」。现在三种写法都认（key / 带横线 UUID / 去横线 UUID），存进去的一律是 key。

### 修了什么

- Quilt 的版本号反解正则原来会把官方 id 尾巴上的游戏版本号一起吞进去（`quilt-loader-0.24.0-1.20.1` 解析出 `0.24.0-1.20.1`），改成只认 `-beta/-alpha/-rc/-pre/-snapshot` 这类预发布后缀。
- 实例扫描认不出本启动器自己写的 `1.20.1-quilt-0.30.2` 目录名（正则只匹配 `quilt-loader` 前缀），补了一条后缀规则。
- 整合包导出时 Quilt 被当成「不认识的加载器」报「没有标准写法」，三种格式原本都有对应字段，已改。

### 已知限制

- Quilt 的 remap 缓存（`.cache/quilt_loader/remappedJars/`）不清理，玩久了会占地方。
- Quilt 版本列表不缓存，每次换游戏版本都现拉一次，大约三秒。
- 没做「这个 Quilt 版本已经装过」的判断，重复点会重下一遍。
- 命令代发只在「跑着的就是当前这个目录」时生效。两个服务端共用一个运行时，不做这道闸的话甲服配置页的命令会进乙服控制台。
- 安卓端的账号页只过了编译与单测，**还没在真机上点过**。安卓仍然进不了游戏（卡 Android 10 起禁止可写目录 `dlopen` 与图形层）。
- 安卓侧栏当前选中的二级项只记在内存里，`Activity` 重建（比如切深色模式）之后会回到每个一级项的第一项。
- 安卓侧栏的二级项只在选中的一级项下面展开，所以跨一级项切换要两次点击；桌面端是常驻的，一次。
- 帮助页没有搜索，也没有「从报错跳到对应章」，桌面那份也一样。

### 校验

- `:core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug` 全部 BUILD SUCCESSFUL，零条 `e:`、零条 FAILED。
- **82 个测试类 / 1005 例 / 0 失败 0 错误 0 跳过**（preview.15 是 78 类 962 例，新增 4 类 43 例）。
- Quilt 走了一遍真的端到端：`1.20.1` + Quilt `0.30.2` 装完 11 个库 6,635,934 字节，游戏日志里明确是 `Loading Minecraft 1.20.1 with Quilt Loader 0.30.2`、`Service=Knot/Quilt`，20,459 ms 进主菜单。
- 安卓包扫过：Debug APK 里能找到账号页与 `AccountBootstrap` 的类。
- 侧栏改版后扫包核对：17 个 dex / 149 条目里 `HelpPage` 命中 60 处、`IdentityRow` 8 处、`DOWNLOAD_SUB_SERVER` 与 `SETTINGS_SUB_DIAGNOSTIC` 各 1 处。

## 0.8.0-preview.15（2026-11-15）

这一版没有加功能，改的是「这个项目怎么对外」：**分出了正式版与开源版两条通道、首次启动按通道挡或提示、正式版的应用 ID 改由构建方注入、开发记录整目录移出仓库、更新记录合并成一份**。改动都在仓库与构建这一层，用起来的手感与 preview.14 一样。

### 多了什么

#### 分出正式版与开源版两条通道，首次启动规矩不同

以前只有一条线。现在同一个代码库能出两种包，判定只有一条：版本号带不带 `-preview`。

- **正式版**（`1.0.0` 起）：第一次启动会挡住界面，要求先登录一个正版账号。这是发行方对渠道的交代：谁拿到正式包，谁就得先过微软那一关。只登录过离线账号不算。
- **开源版**（`0.x-preview.N`，也就是这个仓库里发出去的东西）：第一次启动弹一个说明，讲清 App 长什么样、账号从哪儿来、正版登录怎么走，有一个「先随便看看」可以直接关掉。

为什么用一个时间戳（`firstRunAt`）而不是一个布尔：「什么时候装的」这件事在排查「明明登录过为什么又弹窗」时是唯一线索，最常见的原因是游戏目录换了，而 `settings.json` 跟着游戏目录走。

判定复用已有的 `Brand.isPreview`，没有另设开关。多一个「我是正式版吗」的布尔字段迟早会出现「版本号是 preview 但把自己当正式版」的错配，而那种错配恰好会绕过首次启动限制。

#### 正式版的应用 ID 由构建方注入，不再让用户自己申请

preview.10 起，正版登录一律要用户自己去 Azure 申请一个应用 ID：因为随安装包发一个公共 ID，等于所有使用者共用一份别人的应用注册，被限流了拿到包的人无从处理。

这个理由对**开源版**成立，对正式版不成立：正式版第一次启动就要挡住登录，如果还要先花三分钟申请一个 ID，「第一次启动必须登录」就变成了「第一次启动先去申请应用」，最容易劝退。

现在三条路，优先级从高到低：

1. **构建期注入**：`-Pplatypus.msClientId=...` 或环境变量 `PLATYPUS_MS_CLIENT_ID`，构建时写进 `BuildInfo.MS_CLIENT_ID`。正式版这样出包。
2. **运行时覆盖**：系统属性 `platypus.msClientId` 或同名环境变量。
3. **用户在「设置 → 账号」里填**：仓库里那一份包走的就是这条。

包自带 ID 时，账号页第一张卡会换成一句「这个安装包已经自带一个应用 ID，正版登录不需要你填任何东西」，登录按钮也不会再去校验输入框。这不只是省一步：微软把 refresh_token 绑在应用上，换了 ID 一律要重登，留着输入框只会让人把已经存下来的凭据弄失效。

#### 更新记录合并成一份 CHANGELOG

以前一个版本在仓库根多一个 `RELEASE-NOTES-<版本>.md`，十四版就是十四个文件，翻历史要一个个点开，时间一长还分不清哪个最新。现在只有 `CHANGELOG.md` 一个文件：顶部是版本索引表，往下按新到旧排列，每节固定四段（多了什么 / 修了什么 / 已知限制 / 校验）。发版时在顶上追加一节，GitHub Release 的说明也从这里取。

#### 开发记录移出仓库

仓库里原来有 58 篇开发记录。它们写的是「当时为什么这么写」，读者是下一个改这段代码的人，不是使用者。放在仓库里会让第一次打开的人以为这是产品文档。

现在它们只留在维护者本机。仓库里只剩源码、构建必需的配置、README、CHANGELOG、LICENSE 与 NOTICE。README 也重写了一遍，只讲两件事：这是什么，以及要编它需要装什么。

### 修了什么

- **README 里的图片链接**跟着一起搬家（`docs/logo.png` → `assets/logo.png`），否则重写之后首页会挂一张裂图。
- **源码注释里十七处「详见某个本机文档」**全部改写成不依赖那份文档也能读懂的句子：注释指着仓库外的文件，等于对读代码的人说「你去问作者」。
- **GitHub Release 正文里七处同样的引用**也跟着改了（历史版本的说明不回改内容，只把那几句换成自然表述）。

### 已知限制

- **正式版这条线还没有真的出过包**。通道判定、首次启动拦截、应用 ID 注入都写了单测，但「注入 ID 之后登录能通」要真实的正式版应用注册才能验。
- **首次启动的弹窗没有点过**：界面的点按验证按既有约定由使用者手动做，这一版只做了编译与单测。
- 其余限制与 preview.14 相同（安卓进不了游戏、陶瓦没跨网跑通、外置登录没用真实账号进过游戏、RCON 没在真实服务端上试过等），都写在 preview.14 那一节里。

### 校验

- `gradlew.bat :core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug`：BUILD SUCCESSFUL，0 条 `e:`。
- 单测 **962 例全过 / 78 个测试类**（preview.14 是 937 例 / 76 类，这一版新增 25 例 / 2 类：首次启动判定 15 例、应用 ID 来源 10 例）。
- 出包前自检：仓库里那一份包的 `BuildInfo.MS_CLIENT_ID` 是空串，`MicrosoftEndpoints.DEFAULT_CLIENT_ID` 是空串，没有 `04b07795` / `1950a258` 这类随包发出的应用注册 ID，没有本机路径。
## 0.8.0-preview.14（2026-11-15）

这一版补了四处：**整合包导出能写 CurseForge 的 files 列表了、服务端控制台的命令能走 RCON 了、侧栏多了一页给玩家看的帮助、安卓端把「进游戏之前的每一步」都做完了（含 JNI 层，但真机没验）**。另外修了两个只有真连上去才会暴露的问题：陶瓦守护进程起不来、外置登录密码错时只看到一句空白。

### 多了什么

#### CurseForge 的包能写 files 列表了

以前导出的 CurseForge 包是「文件全带」的版本：能用、能离线装、就是包大，而且 CurseForge App 看不出这些模组原本是哪个项目。现在会先算每个文件在 CurseForge 那边的**指纹**，反查出 (projectID, fileID) 写进清单。

几件必须说清的事：

- **指纹算法是照抄来的，不是自己发明的**：先删掉制表、换行、回车、空格这四个字节（0x09 / 0x0A / 0x0D / 0x20），再用**删完之后**的长度做 MurmurHash2 的种子。所以 `a\tb` 与 `ab` 的指纹是一样的，这不是 bug，是 CurseForge 的规矩，不这么算一个都查不到。
- **要用 Key，而且必须你自己填**。CurseForge 的 API 需要 x-api-key。这个 Key 不能内置：内置进仓库等于公开，公开就会被限流甚至封掉。所以放在「设置 → 下载 → CurseForge API Key（可选）」，**不填也能导出**，只是清单里那份文件列表空着。
- **对上号的文件实体照样打进 overrides/**。正规 CF 包只留 ID 让导入方自己下，但那样导出的包自己都装不回来（本仓库的导入器与 PCL 一样，不按这个列表联网下载）。代价是 CurseForge App 会多下一次；这一点写在导出结果的提示里。

#### 服务端控制台的命令能走 RCON 了

以前控制台的命令是往进程的**标准输入**写的：只有「由这个启动器拉起来的服务端」收得到。用户自己双击 start.bat 起的服，在启动器里发 /op 会**什么反应都没有，也不报错**，这是最坏的一类问题。

现在启动后会去试 RCON（server.properties 里 enable-rcon 打开就算），连上就走它，25 秒连不上就退回标准输入，**界面上明写当前命令送到哪一条通道**。RCON 连不上不算启动失败：原版默认是关的。

顺带把三个配置键也加进了表单：enable-rcon / rcon.port / rcon.password。密码框是遮罩的（开会投屏、截图发群里时明文密码就是泄了），旁边有个「随机生成一个密码」。注意密码留空**不是**「不设密码」，而是「服务端会拒绝所有 RCON 连接」。

#### 侧栏多了一页「帮助」

docs 下五十多篇全是开发记录，写的是「为什么这样做」，读者是改代码的人。玩家遇到问题时需要的是「这件事怎么做」。所以加了一级页「帮助」，八章按**要做的事**切：第一次打开 / 装东西 / 登录 / 启动 / 联机 / 开服 / 存档 / 出问题了。

每章底下有一个「去「XX」」按钮，**会同时切到对应页面与对应的二级项**，只切一级页会让用户落在默认二级项上，还是找不到。

#### 安卓端：进游戏之前的每一步都做完了（但进不了游戏）

这一版把安卓侧的启动准备层与 JNI 层都写了出来：

- 十五个 -D 参数一条不少（-Dos.name=Linux、-Djdk.lang.Process.launchMechanism=FORK、按渲染后端切换的 -Dorg.lwjgl.opengl.libname 等），并会主动丢掉用户手写的 -Xmx 之类（内存由实例设置统一决定，两条同时存在时用哪个是未定义的）。
- 六条启动前自检：游戏目录、Java 运行时（分「没装 / 没 release / 有 release 没 libjvm.so」三种）、图形后端、渲染库文件、临时目录、原生库目录。
- JNI 层：dlopen 运行时目录下的 .so（RTLD_GLOBAL 是关键，libjvm.so 的 DT_NEEDED 写的是裸文件名），再 JNI_CreateJavaVM，最后反射调主类。
- OsFamily 里加了 ANDROID，但**规则匹配名是 linux**：version json 的 rules 里从来只有 windows/osx/linux，拿 android 去比会让每条 natives-linux 都不匹配，一份 natives 都凑不出来。

**但安卓仍然进不了游戏**，卡在两处，都是本机没法验的：

1. **Android 10 起禁止从可写目录 dlopen 原生库**，而应用内 JVM 的 libjvm.so 一定在 /data 下的可写目录里。绕法只有「把 JRE 拆进 lib/（包体积翻几倍）」「把 targetSdk 压到 28（商店拒收）」「等另一套做法（现在没有）」。
2. **图形转译层没接**。-Dglfwstub.initEgl=false 的意思是「别自己初始化 EGL」，真正的 surface 要启动器创建并交给转译层。

所以启动页上写明了结论，按钮点了会真去起 JVM，失败就把原因显示出来，不吹成「安卓能进游戏了」。

### 修了什么

- **陶瓦装好了却怎么都起不来**。原来拉起守护进程之后顺手 process.inputStream.close()（本意是「父进程立刻退出，别让管道堆满」），结果读端一关，子进程写日志收到 EPIPE 直接 panic，端口文件永远是空的。表现是「已安装」却点「创建房间」毫无反应。现在改成 redirectOutput(DISCARD)，不建管道也就没有要关的东西。
- **陶瓦「装了但起不来」也会说成「还没装」**：用户于是去点安装，重下一遍还是起不来，从头到尾看不出真原因。现在分两个文案，起不来时带上目录路径。
- **外置登录密码敲错时只看到一句空白的「外置登录失败：」**。原因是 LittleSkin 对「用户名或密码不对」回的是 **403**，而代码里 403 还有另一个含义（令牌失效），那条分支先抛了一个不带文案的异常。现在只有「校验令牌」那一个请求会走那条分支，别的请求一律把服务端原话翻成人话。
- **房间码里的斜杠必须转义成 %2F**：实测把斜杠原样塞进查询串，陶瓦回 400。现有实现恰好是对的，但没有任何东西拦着人改坏它，所以固化成单测。

### 已知限制

- **安卓端进不了游戏**（上面那两条）。启动准备层与 JNI 层**没有在任何真机上跑过**：本机 adb devices 是空的，NDK 是这一版才装的。
- **陶瓦联机没在真实的跨网络环境里跑通一次完整建房 → 加入**。2026-11-15 真跑通了「进程拉得起来、HTTP 打得通、房间码认得对、状态解析得对」，差的是最后一段打洞，本机没有第二个网络出口。
- **外置登录没有用真实账号登进去过**。元数据形状、令牌校验、登录失败分支、jar 下载与 sha256、三个启动参数都真连 LittleSkin 验过了，但「登录 → 挂 agent → 进游戏」这条要真实账号。
- **RCON 没有在真实 Minecraft 服务端上试过**，13 例单测用的是自写的假服务端。
- **安卓端仍然没有自动测试**（androidApp/src/test 与 androidTest 都不存在），启动准备这一层刻意全写进了 core（28 例）。
- **自动更新只检查不安装**。**存档备份不是定时的**，只在游戏正常退出后跑。**服务端配置只放 33 个键**，不是全部。
- **帮助页内容与 docs 没有一致性检查**：改了功能忘了改帮助，没有任何东西会报错。
- **界面上的点按操作仍是静态核对**（读代码、编译、单测、日志），没有逐个页面的真实鼠标验证，按既有约定，桌面 GUI 的点击验证由用户手动做。
- **第一次用正版登录仍要先自己去申请一个 Client ID**，申请步骤写在设置页的账号那一栏里。

### 校验

- gradlew.bat :core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug：BUILD SUCCESSFUL，0 条 e:。
- 单测 **937 例全过 / 76 个测试类**（preview.13 是 858 例 / 70 类，这一版新增 79 例 / 6 类）。
- 出包前自检：没有 04b07795 / 1950a258 这类随包发出的应用注册 ID，没有本机路径，DEFAULT_CLIENT_ID 仍是空串，CurseForge API Key 默认空串。

## 0.8.0-preview.13（2026-11-15）

这一版接着补 Windows 端：**整合包导出补了 CurseForge 格式（顺带修好了一个导入的老缺口）、存档会自己备份了、服务端配置从 18 个键扩到 33 个、跨网络的陶瓦联机接上了**。安卓仍在暂停中（理由见 preview.12 那一版说明）。

### 多了什么

#### 整合包能导出成 CurseForge 格式，纯 CurseForge 的包也能导入了

导出多了一个「CurseForge（.zip）」选项。它和 MCBBS 版的差别**只有「少写一份 `mcbbs.packmeta`」**，文件实体照样全打进 `overrides/`，包体积一模一样。为什么还要单独列出来：对 CurseForge App 来说 `mcbbs.packmeta` 是个陌生文件，能给干净的清单就不给混装的。默认仍然是 MCBBS，因为它的 `manifest.json` 本身就是标准 CurseForge 清单，两边都吃得开。

顺手修掉了一个更值钱的缺口：**从 CurseForge 站点下的包此前一律装不上**。那种包的 `manifest.json` 里没有 MCBBS 的 `addons` 数组，而导入侧第一步就查 `addons["game"]`，查不到直接判「未提供游戏版本信息」。现在会退一步读 `minecraft.version` 与 `minecraft.modLoaders[0].id`（优先 `primary: true` 那条），加载器 id 按**第一个**连字符切（加载器版本自己可能带连字符）。认出这类包之后 `kind` 仍是 `MCBBS_V2`，对上层就是「`manifest.json` + `overrides/`」这一族，没必要新开一种让所有调用方补分支。有两个例外仍然拒绝：只声明 quilt 的包（本仓库不支持 Quilt 安装），以及有 `modLoaders` 却没有 `minecraft.version` 的包（**不猜版本**，猜错的表现是装完启动崩在 `UnsupportedClassVersionError`，比当场报错难查得多）。

#### 存档会自己备份了

以前存档只能手动备份。现在**每次游戏正常退出之后**自动走一遍，开关在「设置 → 存档」，有三项：要不要备、隔多少小时、每个世界留几份（默认开 / 24 小时 / 5 份）。

几个刻意的取舍：

- **不用定时器**，用「退出后」。定时器会在游戏正写着 `region/*.mca` 的时候把半个世界打进 zip，那种备份看着能用，还原回去才发现区块是坏的。退出那一刻世界文件已经全部落盘。
- **按世界各自算**，不是全局算。今天只玩了 A 世界，就不该因为「昨天 B 备过」而跳过 A。
- **非 0 退出码不备**。崩在半路时世界文件未必写完，打出来的可能是半份；备份的意义是留一个能用的还原点，不是留一个文件。
- **只清理本轮成功备份过的那个世界的旧备份**。备份失败时不删旧的，那等于在失败的时候把唯一的退路也拿走。
- 时钟被调回过去（备份时间「晚于现在」）时照样备，判据是「没备过 / 时间不对 / 间隔够了」。

实例详情页的「存档与备份」里会显示每个世界上次备份是什么时候，或者「还没备份过，下次退出就会备」。

#### 服务端配置从 18 个键扩到 33 个，并按用途分了组

新加 15 个：挂机踢人时间、世界种子、世界类型、生成结构、世界大小上限、服务器列表可见性、隐藏在线玩家、挡代理连接、网络压缩阈值、tick 超时、实体广播范围、同步区块写入，以及它们各自的中文说明与校验。

**仍然不是全部几十个。** 原版 `server.properties` 里大多数键改了只会让服变慢或者起不来，给一堆看不懂的开关是负担不是功能。这一批进的都是「服主真的会去调、调错了也有明确后果」的。

界面上按下表分五组渲染（没有组名的第一组不加小标题，保持用户已经认熟的顺序）：基础 / 玩家 / 世界生成 / 谁能看见、能不能进 / 性能与超时。加字段时忘了登记分组不会让设置消失，只是排到后面去。

两处细节：

- **`level-seed` 允许留空**，因为空串在这里有明确语义（「随机一个种子」）；其它文本项留空仍然报错。这是给 `PropertyField` 加了一个 `allowEmpty` 标志而不是在 `problemOf` 里写 `if (key == "level-seed")`：特例写在字段表里，读字段表的人一眼能看到。
- **`level-type` 的冒号转义也认**。原版会把它写成 `minecraft\:normal`（冒号转义），手抄和教程里是 `minecraft:normal`，两种服务端都吃。直接字符串比较会把磁盘上那份判成「不在选项里」，所以加了 `sameChoice()` 做归一；界面在这种情况还会额外说一句「现在写的是「X」，不在上面的选项里（多半是老版本或模组写的）。不改它就不会被动」。
- 负数范围是刻意的：`network-compression-threshold` 与 `max-tick-time` 的 `-1` 都有确定含义（关闭），所以范围写的是 `-1..65535` / `-1..60000`，单测盯着这两条不被范围校验挡住。

#### 跨网络的陶瓦联机接上了

联机页最下面多一张「陶瓦联机」卡：一台机器建房，把房间码发给朋友，对方填进来就能进，**双方都不用动路由器**。这补上了联机页长期缺的那一半：以前只能在同一局域网里互相看得见。

三条设计决定：

- **不打包陶瓦的二进制**。Terracotta 是 AGPL-3.0，本项目是 Apache-2.0 且公开发布产物，把它的二进制塞进分发包会触发传染条款。所以只有「安装 / 更新陶瓦」一个由用户点的动作，下到 `<游戏目录>/platypus/terracotta/` 下。这条取舍是当初做功能细分时就定下的，这一版照着做了。
- **房间码自己先校验一遍**。21 位里最后一位是校验位（字母表 34 个，逐位 `mod = (mod * 34 + 下标) % 7`，算完必须为 0）。少抄一位、把 `0` 抄成 `O`、把 `1` 抄成 `I` 是最高频的手误，归一化能救回后两种、校验位挡下第一种。挡下时说「格式不对」远比让用户去连一个不存在的房间、等十几秒超时好。
- **房主态不显示「复制直连地址」**。陶瓦给房主的那个 `url` 是游客本机的回环地址（`127.0.0.1:端口`），房主复制给朋友，对方一定连不上。留着一个必定失败的按钮比没有更糟，用户会以为是网络问题反复试。房主要发出去的只有一个东西：房间码。

对端消失时界面会分辨是谁走了：房主关掉游戏 → 清掉房间码（这个码定义上已经死了，留着只会被复制走）+ 说「房间已结束」；游客侧看到 → **不清码** + 说「房主已断开，可以再点一次『加入』重试」（可能只是本机网络抖了一下，房主的房间还在，同一个码多半还能重连）。这条文案跨轮询保持，不会在下一秒被「失败」这种通用文案盖回去。

### 修了什么

- **纯 CurseForge 格式的整合包导入必失败**（见上）。这是导出补 CurseForge 时顺手发现的真缺口：之前只有「MCBBS 包里的 `manifest.json`」这条路径被测过，真正从 CurseForge 站点下的包一次都没进来过。
- **启动页改了内存却不点「存」也没提示**：启动页只有一个「存」字按钮，改了不点就直接启动也会存（`launchGame()` 第一行就是 `saveMemory()`），但界面一个字都没说，用户会以为没生效，或者反过来以为不点存就丢了。现在与实例详情页同一口径，不一致就显示「这个数还没写进实例：点「启动」会一起保存，或者点旁边的「存」」。
- **陶瓦的本地 HTTP 请求会走系统代理**：机器上开着代理时 `http://127.0.0.1:xxxxx` 也会被接管，返回 502，看起来像「陶瓦没起来」。所有回环请求都显式 `Proxy.NO_PROXY`。

### 已知限制

- **陶瓦联机没在真实的跨网络环境里跑通过一次完整建房 → 加入**，属未验证。本机没有第二个网络出口，能验的只有「进程拉得起来、HTTP 打得通、房间码认得对、状态解析得对」。
- **陶瓦没有「游戏关闭后提前 30 秒软提示」**：那需要拿游戏进程句柄，而启动页与联机页是两个页面，现在没有共享这个状态。陶瓦自己要等约半分钟才报 `exception`，这半分钟界面会一直是「房间已就绪」。也没有「删除陶瓦」按钮，只能手动删目录。
- **安卓端仍然进不了游戏**，运行端就此暂停，后续补齐。理由见 preview.12 那一版说明。
- **外置登录没有在真实外置服上跑通完整启动**，需要用户拿一个真实的服去试。
- **自动更新只检查不安装**，也没有后台定时检查，只在打开关于页时查。
- **服务端配置只放 33 个键**，不是全部。白名单文件改了但服务端正在跑时，仍需要用户回控制台发一次命令才生效。
- **存档备份不是定时的**，只在游戏正常退出后跑；也只支持一个世界一个世界地备，不能把整个 `saves/` 一次打包。
- **整合包导出仍不写 CurseForge 的 `files[]`**：正规 CF 包会写 `files[{projectID, fileID, required}]` 只留 ID 让导入方自己下，要那样得先有 CurseForge API Key 做 sha1 反查。所以现在导出的是「文件全带」的版本，能用、能离线装、就是包大。
- **界面上的点按操作仍是静态核对**（读代码、编译、单测、日志），没有逐个页面的真实鼠标验证，按既有约定，桌面 GUI 的点击验证由用户手动做。
- **第一次用正版登录仍要先自己去申请一个 Client ID**，申请步骤写在设置页的账号那一栏里。

### 校验

- `gradlew.bat :core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug`：BUILD SUCCESSFUL，0 条 `e:`。
- 单测 **858 例全过 / 70 个测试类**（preview.12 是 811 例 / 68 类，这一版新增 47 例 / 2 类）。新增的测试里有两条闭环：导出的 CurseForge 包能被自己的解析器读回来、纯 CurseForge 的包能越过 `addons` 缺失读出游戏版本与加载器。
- 出包前自检（命令写在 `releases/README.md`「测试版不带别人的凭据」一节）：没有 `04b07795` / `1950a258` 这类随包发出的应用注册 ID，没有本机路径，`DEFAULT_CLIENT_ID` 仍是空串。

## 0.8.0-preview.12（2026-11-15）

这一版是「把长板补平」的一版：**安卓运行端暂停，Windows 端的五个缺口一次性补完**。

#### 安卓开发暂停，Windows 端继续补齐

安卓那条线停在「认得清、跑不起来」的位置：`JavaRuntimeService` 的安卓实现、`release` 文件解析、比「解包完整」更严的「能不能起 JVM」判据、把启动翻译成命令行的 `LaunchPlanner` 都已经落在 core 里，桌面端也在用同一份代码。要再往前走一步，前提是 JNI 层（`JNI_CreateJavaVM`）与图形转译层（GL4ES / Zink）：两块都要 NDK 与真机，本机没有 NDK、也没有连着设备。**继续硬写的产物没法验证，等于把未验证的代码当成果交付**，所以这条线先停在这里，等有真机再说。

作为补偿，这一版把 Windows 端的五个缺口全部补上了（下面逐条）。

### 多了什么

#### 服务端：开服前先看端口，开起来后能接管控制台

以前点「启动」如果 25565 已经被别的程序占着，只能眼睁睁看它在日志里刷几行红字然后退出，用户还得自己猜是哪一步错了。现在分两处拦：

- **开服前**读 `server.properties` 的 `server-port`，先真去 bind 一次。被占就不起进程，直接说「<端口> 已经被别的程序占着」+ 占用者的进程名与 PID（Windows 上走 `netstat -ano`）+ 要改的是哪个文件的哪一行。**探测时显式关掉 SO_REUSEADDR**：Java 默认开着它，Windows 上别人正在监听也能 bind 成功，预检会永远通过，那这个预检就等于没写。
- **开服后**把日志里出现的 `FAILED TO BIND TO PORT` / `Address already in use` / `Perhaps a server is already running on that port?` 认出来（原版与 Paper 的写法不一样，四种都认），换成一句人话。这句提示**不会下一行日志冲掉**：普通提示是「来一行日志就清空」的，而端口冲突是在日志中间认出来的，后面还会刷好几行，按老逻辑刚好会被立刻擦掉。

服务端控制台本身也齐了：从界面启动与停止、实时读日志、发命令（`list` / `say` / `op` / `stop`）、脚本卡在 `pause` 时自动补一个回车放行、停止时先发 `stop` 等 15 秒再强杀整棵进程树。

#### 服务端配置页：改 properties、管白名单、发管理员

实例详情页那样的一张子页，从服务端列表每行的「配置」进去：

- **18 个键的表单**（不是全部几十个，大多数键改了只会让服变慢或者起不来，给一堆看不懂的开关是负担不是功能）。开关是勾选框、选项是一排按钮、数字带范围校验、世界文件夹名挡掉路径分隔符。
- **`server.properties` 按行保留**，不是「读成 Map 再写回」。这个文件是服务端自己写的，第一次开服后它会按自己的顺序重排几十个键，里面还夹着用户手写的注释与被 `#` 注释掉的旧值。读成 Map 再写回这些全会消失，用户改一个端口却发现整个文件被重排，就不敢点第二次了。
- **值里的换行压成空格**：properties 是逐行格式，motd 里带一个换行写进去就变成两个键，服务端当场读歪。
- **白名单与管理员**两个名单，每加一个人先查 Mojang 拿正版 UUID，查不到（204/404）按离线规则算，网络不通则**单列一种状态**并在界面上说清「UUID 是按离线规则算的，正版服这个人很可能进不来」。两个名单写出来是 `[]` 而不是空文件。
- **服务端正在跑时只读**：原版启动时把 properties 读进内存，之后自己写回，我们改盘上的文件会被它盖掉，用户以为「改了没生效」。这时候页面上直接标「改动要重启才生效」，名单的增删也会提示「回上一页在控制台里发一次`whitelist add X`才立刻生效」。

#### 关掉版本隔离时，把存档搬过去

版本隔离期间游戏读写的是 `versions/<id>/`，一关掉就换成游戏根目录。以前界面上只提示一句「现在读写 <gameRoot> 下那一份」，用户回到游戏发现「我两个月前建的世界没了」。现在「版本隔离」卡会先告诉你还有哪些目录有东西（`mods`、`saves`……），给一个「复制到游戏根目录」按钮。

**复制而不是移动**：用户可能只是关隔离试两天，原件留着才能无损失地开回去。**默认不覆盖同名文件**：根目录里可能已经有别的实例写的同名档，悄悄覆盖等于替用户做看不见的决定，跳过并计数，由用户挑留哪个。

#### Forge 的服务端 jar 藏在哪里

1.17 之后的 Forge 装完，jar 埋在 `libraries/net/minecraftforge/forge/...` 下面，目录根上只有一个 `run.bat`。原来的查找只看目录根，于是「装完了却认不出服务端 jar」。现在先查根目录，再在 `libraries/` 下递归找，并排除名字里带 `installer` 的那种 jar。

顺带核实了一个怀疑是问题的地方：Paper 的 `server:mojang` 构建。实测 `fill.papermc.io/v3` 里 1.8.8 / 1.16.5 / 1.17.1 / 1.21.1 都只有 `server:default`，1.18.2 与 1.19.4 两个版本同时有 `server:mojang` 与 `server:default`：前者是喂给别的工具的原始产物，不是能直接开的 jar。所以只认 `server:default` 是对的，**不用改**。

#### 整合包导出了

以前只有导入，想把配好的实例发给别人只能手动拖压缩包、再凭记忆写元数据。实例详情页的「这个实例在哪」卡里多一个「导出整合包」，两种格式二选一：

| | MCBBS v2（`.zip`） | Modrinth（`.mrpack`） |
| --- | --- | --- |
| 文件在哪 | 全打进 `overrides/` | 认得出的只写下载地址 |
| 要不要联网 | 不要 | 要（去 Modrinth 核对 sha1） |
| 包大小 | 大 | 小 |
| 什么时候用 | 默认 | 模组都在 Modrinth 上时 |

**默认是前者**：没人帮忙的时候它一定成功。**三种元数据一句都不能混写**：HMCL 见到 `modrinth.index.json` 就按 Modrinth 包解析，加载器版本对不上整个导入失败，真正对的 `mcbbs.packmeta` 反而读不到（PCL 2026-10-30 实测）。所以是二选一写，不是能写就都写。`addons` 里必须是短名（`forge` 不是 `net.minecraftforge`），而 `manifest.json` 的 `modLoaders` 又要是「短名 + 版本」。

**存档默认不打**：里面有别人的世界、服务器地址、聊天记录，要打必须自己勾。导出前先纯读盘数一遍，给出「N 个文件，共 X MB」和各目录各几个；写 `.part` 成功才改名，目标已存在先问一次。`sha512` 自己算，不信上游返回值。

#### 存档能管了

以前 `saves/` 只在三处被动出现过（删实例时保护、整合包导入时不覆盖、详情页统计大小），想看有哪些世界、想备份一个、想把删掉的捞回来，只能自己开资源管理器翻。现在实例详情页多了「存档与备份」：列出每个世界（名字取 `level.dat` 的 `LevelName`、上次游玩时间、大小、游戏模式、硬核标记，有 `icon.png` 就显示缩略图），一行一个「备份 / 删除」，下面一张卡列历史备份，每份能还原。

- **删除永远是先备份再删**，备份失败就一个字节都不删：存档是玩家唯一无法重新下载的东西（模组能重下、Java 能重装、连游戏本体都能一键装回来）。
- **备份是一个 zip 而不是一份目录**：复制几百兆要等十几秒，手滑点两次盘上就留两个同名目录，过两个月谁也分不清。zip 里路径相对世界目录，解出来就能直接塞回 `saves/`。
- **还原默认不覆盖同名世界，且名字可改**：同名时「还原」只有两种结局（覆盖玩家正玩着的那个、或静默失败），所以默认要求换个名字，要覆盖得显式勾上。
- `level.dat` 是 gzip 压的 NBT，这里自己写了三十来行 reader 而不是引依赖；**读不出来不算错误**（别人给的存档、复制一半的目录都可能是这样），标一句「读不出元数据」照样能备份能删。

#### 下载源可以选「优先国内镜像」

「设置 → 下载」两个选项：自动（官方源优先）/ 优先国内镜像。**刻意没有「只用官方源」**：那等于把兜底关掉，官方源抽风时就只能干等。

做成进程级全局量而不是一路透传：下载偏好不是「这一次下载的参数」，而是「这台机器所有下载的默认行为」，透传要穿过十几层调用，漏传一处就是「设置了没用」。两个接入点就够：文件下载（`HttpDownloader`）与所有文本拉取（`fetchText`，版本清单、加载器安装器、Maven 元数据全走它）。

镜像按主机名认（`bmclapi2.bangbang93.com` / `gh-proxy.com` / `ghfast.top`），**两个方向都要卡**：前面必须是 `://` 或 `/`、后面必须是路径分隔符或结尾，否则 `evilbmclapi2.bangbang93.com` 也会被当成镜像。排序必须是稳定的，否则同一份列表两次排出不同顺序，重试时永远打同一个坏源。

#### 能看到有没有新版了

关于页多了一块「更新」：进页面自动查一次 GitHub Releases，有新版就写「新版 X 已经发布（你现在是 Y）」+ 发布日 + 说明的前几行，三个按钮分别是 `.msi` / `.zip` / 打开发布页。

**只回答、不替你办**：自己替换正在运行的 exe 要处理文件占用、签名、半途失败回滚，失败就是一个打不开的启动器，而一个打不开的启动器没法靠它自己修回来。所以它只说有没有、是哪一版、说明写在哪，下载与安装交给用户。

**通道规则跟着版本号走**：版本号带 `-preview` 才看 Pre-release，正式版不看（否则稳定版用户天天收到实验包提醒）。草稿哪条通道都不算。

#### 外置登录（Yggdrasil）

有些服务器不用微软账号，自己有一套 Yggdrasil 认证（LittleSkin、自建 authlib 服务端都属于这一类）。「设置 → 账号」多了一张卡：填服务器地址 + 那个服给的账号密码，登录成功后启动游戏就自动带上身份。和微软账号混在同一张列表里，各自标着是哪个服的。

几处不那么显然的地方：

- **拿到令牌不算登录成功**。外置登录要靠 authlib-injector 这个 javaagent 挂在 JVM 上，给三条参数（`-javaagent:<jar>=<apiRoot>`、`-Dauthlibinjector.yggdrasil.prefetched=<base64>`、`-Dauthlibinjector.side=client`）。prefetched 里那段 JSON **必须一字不改**地 base64：重新序列化一次，服务端签名就对不上了。
- **服务器地址要归一但只能剥一层后缀**。教程里有人贴 `.../api/yggdrasil/authserver`，不剥会拼成 `.../authserver/authserver/authenticate`；但有的服务端根路径本身就叫 authserver，全剥会剥空。所以按 `/authserver` → `/sessionserver` → `/api/sessions` → `/minecraftservices` 的顺序**最多剥一次**。
- **jar 文件名不带版本号**（`authlib-injector.jar`），换版本不改启动参数；下载后按 `latest.json` 里的 sha256 校验，不对就删掉重来。
- **账号表的 key 变了**：外置账号的 key 是 `yggdrasil|<uuid>|<服务器地址>`。不同服的两个角色可能同 UUID，只按 UUID 合并会顶掉一个。移除账号也改成按 key 删，否则会顺手删掉同 UUID 的微软账号。
- **顺序必须是「先令牌、后 agent」**：先验证会话拿令牌，再去准备 jar 与参数。反过来的话，用户要白等 jar 下完才知道密码过期了。
- **外置账号没有「重新登录」按钮**：那个按钮走的是微软设备码，对自建服账号只会换来一个无关的微软账号。

#### 中文搜索词表扩到 208 条

常用对照从 153 条扩到 208 条，补的是科技与魔法（格雷科技、等价交换、星辉魔法…）、冒险地形（超多生物群系、更好的地牢…）、装备背包（旅行者背包、末影存储、附魔描述…）、音效氛围（声音物理、脚步声、环境音效）、服务器（语音聊天、权限管理）几类。

每一条的 slug 都拿 Modrinth 搜索接口并发核对过（141 个 slug、0 条空结果）。有三个 shader 的 slug 实测是空的（`continuum-shaders` / `euphoria-patroon` / `nostalgia-shaders`），不放：放进去只会让搜索结果稳定地空。

### 修了什么

- **「工业时代2」「匠魂3」这类带编号的中文名，搜索时一个候选都不给**：判据里把数字当成了英文。原实现是「遇到字母或数字就认为用户已经写了英文」，于是 `translate()` 直接返回空列表、Modrinth 收到中文照样空结果。带编号恰恰是社区最常见的叫法，标点同理。改成「有中日韩字符且一个拉丁字母都没有」才算需要翻译。有意思的是原来 153 条里恰好一条带数字的中文都没有，所以这个 bug 一直没被踩到，是新增词条把两条路径撞在一起才暴露的。
- **服务端控制台的单测在整跑时会挂、单跑能过**：`ServerRuntime.stop()` 是异步的（发 stop 后另一协程等进程退出），原来 `@AfterTest` 不等它落定就删目录，上一条的进程可能还活着，下一条 `start()` 见「正在运行」直接 return。修法是收尾时等进程真的退出，并在每条开始前再等一次。
- **`server.properties` 的端口解析原来有两份**（`ServerPorts` 一份、配置页一份）。同一个文件的两种解析方式迟早会分叉，比如一边认 `!` 注释另一边不认。现在只剩一份，另一处改成委托。
- `1.19` 及更早版本的直连不再直接报错：这些版本文件里没有 `--quickPlayMultiplayer`，改成退回 `--server/--port`，并在日志里写清降级了。
- 账号行加了「重新登录」：令牌失效以前只有「移除账号」一条路，等于让用户把账号删了重加。

### 已知限制

- **安卓端仍然进不了游戏**。这一版能做的是：把游戏文件下全、认出已有实例、装模组、装光影 / 资源包 / 数据包、下一个能开的服务端、找局域网世界、下载并**认出**盘上那份 JRE 是几版且是否完整。起 JVM 与图形转译（`runtime-android` 的 JNI 层与 GL 转译层）**没做**，原因是本机没有 NDK、没有真机，写出来无法验证。安卓运行端就此暂停，后续补齐。
- **外置登录没有在真实外置服上跑通完整启动**。登录、续期、拿元数据、拼参数、jar 下载与校验都有单测覆盖，但「挂上 authlib-injector 之后进了一个真实的 LittleSkin 服务器」这一步**未验证**：需要用户拿一个真实的服去试。
- **自动更新只检查不安装**，理由见上。也没有「每隔几天自动查一次」的后台检查，只在打开关于页时查。
- **服务端配置只放 18 个键**，不是全部。另外「白名单文件改了但服务端正在跑」这种情况需要用户回控制台发一次命令才生效，界面会提示，但不会替用户发。
- **整合包导出只做 MCBBS v2 与 Modrinth 两种**，没有 CurseForge 的 `manifest.json` 单独导出（它作为 MCBBS 包的一部分写进去了）。
- **存档备份没有定时或自动**，也不会把整个 `saves/` 一次性打包（只能一个世界一个世界地备）。缩略图点不开大图。
- **界面上的点按操作这一版仍是静态核对**（读代码、编译、单测、日志），没有逐个页面的真实鼠标验证，按既有约定，桌面 GUI 的点击验证由用户手动做。
- 弹窗、输入框获得焦点、危险操作的红底提示这些状态没逐一核对配色，只核对了主要页面。
- **第一次用正版登录仍要先自己去申请一个 Client ID**（preview.10 起就这样），申请步骤写在设置页的账号那一栏里。

### 校验

- `gradlew.bat :core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug`：BUILD SUCCESSFUL，0 条 `e:`。
- 单测 **811 例全过 / 68 个测试类**（preview.11 是 635 例 / 54 类，这一版新增 176 例 / 14 类）。新增的测试里有几条是闭环：导出的整合包能被自己的解析器读回来、备份出来的 zip 能还原回来、外置登录的账号表存两种登录方式后读回来还是两种。
- 出包前自检（命令写在 `releases/README.md`「测试版不带别人的凭据」一节）：没有 `04b07795` / `1950a258` 这类随包发出的应用注册 ID，没有本机路径，`DEFAULT_CLIENT_ID` 仍是空串。

## 0.8.0-preview.11（2026-11-14）

### 多了什么

#### 两套配色，孵化版与正式版默认看起来就不一样了

之前一直用 Material 3 默认的紫调浅色，那是「没设计过」的样子，不是选过的样子。这一版按「60% 背景 + 30% 模块 + 10% 强调」定了两套：

| | 自然原色（深色） | 特工蓝橙（浅色） |
| --- | --- | --- |
| 60% 背景 | 深潭青 `#1A2B2C` | 灰白 `#F4F7F6` |
| 30% 模块 | 泥土棕 `#3E2723` | 泰瑞蓝绿兑淡 `#DDEFEC` |
| 10% 强调 | 鸭嘴橙 `#FF8C00` | 亮橙 `#FF7F00` |
| 默认给谁 | 正式版 | 孵化版 |

几处不是照抄色卡的地方，都是算过对比度的：

- **正文不用纯白**：`#FFFFFF` 压在深潭青上盯久了发刺，换成奶油白 `#FDF5E6`。
- **强调色上的字用深色**：白字压 `#FF8C00` 只有 2.2:1，达不到 4.5:1 的可读线；换成深棕 `#2A1600` 有 7.4:1。
- **浅色那套的模块色兑淡了**：整条侧栏刷饱和的 `#00A896` 会盖过橙色，10% 的强调就不成立了；饱和蓝绿留在 `secondary`，侧栏与卡片用兑淡的 `#DDEFEC`。

「设置 → 界面」从「全是只读信息」变成真的能选：三行选项（跟随版本 / 自然原色 / 特工蓝橙），每行左边一块双色小样、中间名字与一句说明、右边选中打勾。**点一下立刻换皮并落盘，不用再点底部的「保存」**：换配色是即时反馈的事，点完还要再点一次保存，中间那一眼看到的新颜色就像没生效。

没选过时按版本号自动挑：孵化版走特工蓝橙，正式版走自然原色。选过就记住，**在孵化版里选了深色也不会因为版本号是 preview 又被掰回去**。存的是主题 id 字符串而不是枚举下标，以后加主题或改顺序，老设置文件不会读歪。

#### 深色标题栏

内容区换深色之后，窗口顶部还剩一条系统画的浅色标题栏，压在深潭青上很扎眼。Windows 上唯一的入口是 DWM 的 `DwmSetWindowAttribute`（`DWMWA_USE_IMMERSIVE_DARK_MODE`），JDK 没有对等 API，所以引入了 `net.java.dev.jna:jna:5.14.0`，**只在 app-desktop 里用**，core 与 ui 不该知道宿主是什么系统。标题栏跟着配色深浅自动切。

#### 安卓端同步

安卓的配色逻辑与桌面同一份 core 数据，设置页第一张卡就能选。安卓入口原来包了两层 `Surface`，外面那层取 `surface`（浅色那套是纯白），会把 `background` 的 `#F4F7F6` 盖掉，这一版去掉了。

### 修了什么

- **深色主题的「刺眼白 + 看不清字」**（preview.11 开发中出现、出包前修掉，没有进过任何已发布版本）：页面根容器没铺底色，深色下没被卡片盖住的空白露出的是 Swing 窗口的白 `#F0F0F0`；同时 `LocalContentColor` 没有 `Surface` 提供，退回黑色。结果是「显式指定成奶油白的说明文字」压在白底上，对比度 **1.0:1**，完全看不见。修法是 `PlatypusTheme` 在 `MaterialTheme` 里面包一层 `Surface(color = background)`，两端各一处；修完同一处像素从 `#F0F0F0` 变成 `#1A2B2C`，那段文字的对比度从 1.0:1 变成 **7.42:1**。
- **`LauncherSettings` 新增 `theme` 字段**：老设置文件没有这个字段时退到 `"auto"`，认不出来的值（手改的、来自以后版本已删掉的主题名）也一律当 `auto`，不会因为一个字段把整个设置读挂。
- **安卓设置页的 `save()` 不再凭空造一份设置**：原来是 `LauncherSettings(...)` 直接 new，会把桌面端写进来的 `activeAccountUuid` / `microsoftClientId` / `theme` 一起冲掉；改成基于读到的 `base.copy(...)`。

### 已知限制

- **深色标题栏只在 Windows 上做了**。macOS / Linux 上标题栏仍是系统配色：Compose Desktop 没有跨平台开关，别家平台的 API 这一版没接。
- **标题栏效果没法用自动截图验证**。`PrintWindow` 重画标题栏时不走 DWM 合成器，永远画出系统默认的浅色那条；属性设上是真的（`DwmGetWindowAttribute` 回读 = 1），但要确认肉眼效果只能人眼看。
- **只有两套配色**，没有自定义色，也没有单独的深/浅切换（每套自带一个明暗属性，绑在一起的）。
- **安卓端的系统状态栏 / 导航栏没跟着配色走**，同样是平台侧的事；安卓这一版仍未在真机跑过，验证止于「编译通过 + APK 的 dex 里有这些类」。
- 弹窗、输入框获得焦点、危险操作的红底提示这些状态没逐一核对配色，只核对了主要页面。
- **第一次用正版登录仍要先自己去申请一个 Client ID**（preview.10 起就这样），申请步骤写在设置页的账号那一栏里。
- 服务端不能从界面启动也看不到控制台输出；Yggdrasil（外置登录）仍是空壳；安卓端下好的 Java 暂时没有消费方。

### 校验

- `gradlew.bat :core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug`：BUILD SUCCESSFUL，0 条 `e:`。
- 单测 **635 例全过 / 54 个测试类**（preview.10 是 623 例 / 53 类）。新增的 `LauncherThemeTest` 12 例里有四条在**算 WCAG 对比度**，不是「看着差不多」：正文压在自己底色上 ≥ 4.5:1、强调色上的字 ≥ 4.5:1、卡片与底色的层次在 1.05–3 之间、所有色值都不透明（漏写一位 `0xFF` 会变成半透明，界面上看着像没生效）。
- 出包前自检（命令写在 `releases/README.md`「测试版不带别人的凭据」一节）：`grep -rn "04b07795\|1950a258" --include=*.kt --exclude-dir=test .` 无输出；`grep -n "DEFAULT_CLIENT_ID" core/.../MicrosoftAuth.kt` 仍是空串。

## 0.8.0-preview.10（2026-11-14）

### 多了什么

#### 安装包里不再内置 Client ID，正版登录改成自己申请

preview.9 的包内置了一个从公开文档里抄来的 Azure 应用 ID。它能用，但那是**别人名下的应用注册**：配额算在人家头上、用的人一多就被限流，注册者随时可以把公共客户端流一关让所有依赖它的包当场失效，而且仓库是公开的，内置就等于把别人的 ID 写进版本历史。

这一版把 `MicrosoftEndpoints.DEFAULT_CLIENT_ID` 改成空串，登录前必须先填一个自己注册的 ID：

1. 「设置 → 账号 → 第一步」那张卡里有四步说明，「打开 Azure 门户」按钮直达；
2. 在 Azure 里选「应用注册 → 新注册」，账户类型不能选「仅此组织目录」（设备码走的是 consumers 租户），重定向 URI 留空；
3. 「身份验证」里打开「允许公共客户端流」，否则登录会换回 `unauthorized_client`；
4. 从「概述」复制那串 36 位 ID，粘回界面，点「保存 ID」。

整个流程三分钟，一次填好之后一直用。填的时候边输边校验：不是 36 位带四个横线的形状会被当场拦下，不会发出去换一个看不懂的 `AADSTS700016`。

界面上这一串默认**遮成圆点**，要看明文按住「按住显示」，松手立刻恢复；这个框**不允许复制**
（拦在写剪贴板那一层，Ctrl+C、右键菜单、菜单栏 Copy 一起失效，框下会给一句提示），粘贴照常。
做法照 PCL 自用版：ID 本身不是密钥，
遮的是「共享屏幕或截图时白送一个能定位到谁的应用注册的指纹」。ID 仍然存在设置里，随时可改。

ID 存在 `<游戏目录>/platypus/settings.json` 的 `microsoftClientId` 字段里，**不进安装包、不进仓库**。改完立刻生效不用重启：Client ID 是每次登录和刷新时现读设置的。

#### 填了一半就点登录会被拦住

输入框里改了 ID 却没点「保存 ID」时，点「用微软账号登录」会提示「这个 ID 还没保存」而不是拿旧 ID 去登录。不拦这一下，用户会以为新 ID 已经生效，然后在微软那边看到用的是旧应用。

### 修了什么

- **`LauncherSettings` 新增 `microsoftClientId` 字段**：老设置文件没有这个字段时退到空串，不会因为缺字段把整个设置读挂。
- **「填回默认值」刻意不清空 Client ID**：那串 ID 是用户从 Azure 门户抄来的，手边没有备份就找不回来。「填回默认值」的语义是「把可重建的设置恢复」，这一项不属于。
- **刷新会话也会带上同一个 ID**：微软把 refresh_token 绑在应用注册上，换 ID 等于换应用，刷新一律 `invalid_grant`。所以 `MicrosoftAccountAuth` 接的是一个 `clientIdProvider: suspend () -> String` 而不是一个构造好的字符串，登录与刷新现读同一个值。
- **「保存 ID」的成功提示挪到了按钮旁边**：原来那句提示走页面底部那条 notice，它在两张卡片之后，点完「保存 ID」视线还停在输入框上，等于没有反馈（这一版出包前实点截图发现）。现在提示紧跟在「撤销改动」右边。

### 已知限制

- **第一次用正版登录要先自己去申请一个 Client ID**，这是这一版刻意的代价。申请步骤写在设置页的账号那一栏里。
- **真实账号的完整登录没有自动化验证过**。要走完得有人拿着手机去微软页面输码，脚本跑不了。协议链路每一步都有单测（`MicrosoftAuthTest` 29 例），但「一次真的登录成功」没有截图或日志。
- **安卓端没有登录页**：那边还不能启动游戏，登录了也没有消费方。
- **Yggdrasil（外置登录）仍然是空壳**：`core/auth/Account.kt` 里只有接口。
- **令牌彻底失效不会提前提醒**：refresh_token 废掉时，用户是在点「启动」那一刻才知道。
- **同一时刻只有一个「当前账号」**：没有多账号并行会话。
- 服务端不能从界面启动也看不到控制台输出（只能打开目录、自己双击脚本）。
- 安卓端下好的 Java 暂时没有消费方（`runtime-android` 还没开始，下完只能先存着）。
- 安卓端仍未在真机跑过，验证止于「编译通过 + APK 的 dex 里有这些类」。

### 校验

- `gradlew.bat :core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug`：BUILD SUCCESSFUL，0 条 `e:`。
- 单测 **623 例全过 / 53 个测试类**（preview.9 是 616 例）。
- 出包前自检（命令写在 `releases/README.md`「测试版不带别人的凭据」一节，实跑通过）：
  - `grep -rn "04b07795\|1950a258" --include=*.kt --exclude-dir=test .` → 无输出；
  - `grep -rn "C:\\Users\\|/home/[a-z]" --include=*.kt --include=*.json .` → 无输出；
  - `grep -n "DEFAULT_CLIENT_ID" core/src/main/kotlin/io/github/huang404yan/platypus/core/auth/MicrosoftAuth.kt` → `const val DEFAULT_CLIENT_ID = ""`。

## 0.8.0-preview.9（2026-11-14）

### 多了什么

#### 能登录正版了

设置页新增「账号」二级项（顺序是 启动 / 账号 / Java / 界面 / 其他）。点「用微软账号登录」：

1. 界面给出一个八位短码，大号等宽字；
2. 拿手机或浏览器打开 microsoft.com/link，输这串码；
3. 这边轮询到结果自动继续，**输完不用点任何东西**。

选设备码而不是本地回调端口，是因为后者要过防火墙弹窗、可能撞端口、还可能被判成不安全的 redirect_uri。代价只是多抄一次码。

登录成功后本地只留一枚 refresh_token，存在 `<游戏目录>/platypus/accounts.json`。**那个文件等价于账号密码，别发给别人**（界面上的提示也写了这一条）。

启动游戏时**每次现换一份会话**：MC 令牌两小时就过期，缓存下来十个里有九个是废的。换不到就停下来把原因说清楚，**不静默退回离线**，静默退回会让人以为自己登录着，等进了服务器才发现是个离线号，那时候说不清是谁的问题。

当前是正版账号时，启动页侧栏不再显示「离线用户名」输入框，换成一行「正版账号：X（要换去「设置 → 账号」）」。两个输入同时在场会让人以为填了用户名就用用户名。

#### 多账号可以并存

登录多个微软账号后各占一行，随时「用这个 / 移除」。移除只删本地令牌，账号本身没事。选中哪个立刻落盘，不用再滚回去点「保存」。

#### 离线模式仍然在，且更明确了

账号页第二张卡写着当前是不是离线模式；正版账号在场时给一个「改用离线模式」按钮。不登录也能玩，离线用户名照旧在「启动」页填。

### 修了什么

- **LauncherSettings 新增 activeAccountUuid 字段**：老设置文件没有这个字段时退到空串（离线模式），不会因为缺字段把整个设置读挂。
- **core/auth/Account.kt 里那套接口仍然没有实现**：这一版的登录没用 AuthService，而是走单独的 AccountAuth。前者留着给以后的 Yggdrasil 用。

### 已知限制

- **真实账号的完整登录没有自动化验证过**。要走完得有人拿着手机去微软页面输码，脚本跑不了。协议链路与每一步的请求体/响应解析都有单测（新增 36 例），但「一次真的登录成功」没有截图或日志。
- **内置的 Client ID 不归本项目所有**：它是公开文档里长期被各类命令行工具引用的公共客户端。微软随时可能收紧；真到不能用那天，改 MicrosoftEndpoints.DEFAULT_CLIENT_ID 一行、发一个新版本。没有做「让用户在设置里填自己的 Client ID」：它必须一路传到刷新会话那一步，多出来的状态比收益大。
- **安卓端没有登录页**：那边还不能启动游戏，登录了也没有消费方。
- **Yggdrasil（外置登录）仍然是空壳**：core/auth/Account.kt 里只有接口。
- **令牌彻底失效不会提前提醒**：refresh_token 废掉时，用户是在点「启动」那一刻才知道。
- **同一时刻只有一个「当前账号」**：没有多账号并行会话。
- 服务端不能从界面启动也看不到控制台输出（只能打开目录、自己双击脚本，见 preview.8 说明）。
- 安卓端下好的 Java 暂时没有消费方（runtime-android 还没开始，下完只能先存着）。
- 安卓端仍未在真机跑过，验证止于「编译通过 + APK 的 dex 里有这些类」。

### 校验

- `gradlew.bat :core:test :ui:jvmTest :ui:compileKotlinJvm :app-desktop:compileKotlin :androidApp:assembleDebug`：BUILD SUCCESSFUL，0 条 e:。
- 单测 **616 例全过 / 53 个测试类**（其中新增 MicrosoftAuthTest 24 例、AccountStoreTest 12 例）。
- 微软四个域名本机全部可达：login.microsoftonline.com 400 / 0.46 s、login.live.com 400 / 0.69 s、user.auth.xboxlive.com 405 / 0.53 s、api.minecraftservices.com 401 / 0.58 s。
- Client ID 可用性实测（往 devicecode 端点 POST）：Minecraft 官方启动器的 00000000402b5328 与另外三个常见 ID 全部 400 AADSTS700016；Azure CLI 的 04b07795-8ddb-461a-bbee-02f9e1bf7b46 返回 200 带真实短码，用的就是它。

## 0.8.0-preview.8（2026-11-14）

### 多了什么

#### 启动时有一层浮层了

- 照 PCL 的 `PanLaunching`：点了「启动」之后，左栏上盖一层半透明浮层，里面是「正在启动游戏 / 实例名 / 进度条 / 当前步骤 / 启动进度百分比」，底下还有一个「取消启动」。以前启动进度只在按钮下方留一行字，窗口一滚就看不见，用户会以为按钮没反应。
- **进度只准前进不后退**：解压原生库那一步会把进度从 0.3 退回 0.15，浮层里要是跟着退，看起来像卡住了重来。
- **取消不砍协程**：`DesktopGameRuntime.launch` 在 `withContext` 里同步起进程，中途取消会让已经起来的 java 进程再也拿不到句柄，变成一个杀不掉的后台进程。所以「取消启动」只是记下意愿，等 launch 返回句柄的那一刻立刻 `stop()`。

#### 服务端五种加载器都支持了

以前只能下 Mojang 的 `server.jar`，页面上写着「Forge / NeoForge / Fabric / Paper 这一版不做」。现在五种都在：

| 加载器 | 从哪拿 | 备注 |
|---|---|---|
| 原版 | Mojang `server.jar` | 与以前一样 |
| Paper | `fill.papermc.io/v3` | 老 `api.papermc.io/v2` 已 **410 Gone**，`/v3` 也只剩 403；只有 sha256，没有 sha1，下完自己算一遍比对 |
| Fabric | `meta.fabricmc.net` 的 server jar | 地址**必须带 installer 版本**（`/v2/versions/loader/<gv>/<lv>/<iv>/server/jar`），少一段就是 404 |
| Forge | 官方 installer | 子进程跑 `--installServer`，要几分钟；生成的 `run.bat` 不覆盖 |
| NeoForge | 官方 installer | 同上 |

- **Forge / NeoForge 要用户自己挑一个 Java**。安装器是子进程跑 `java -jar installer.jar`，版本不对会 `UnsupportedClassVersionError`，报错埋在日志里，界面上只看到「失败」。所以加了一行 Java 选择器，默认挑主版本 >= 17 里最新的那个。
- **内存写在哪儿说清楚了**：原版 / Paper / Fabric 改 `start.bat` 就行；Forge / NeoForge 要改 `user_jvm_args.txt`，因为安装器生成的 `run.bat` 读的是它：改 `run.bat` 本身不会生效。
- `ServerInstaller` 的 `ServerInstallResult.jar` 改成可空：Forge / NeoForge 没有单一 jar，只有一个 `run.bat` 加一堆 `libraries/`。

#### 装过的服务端会被记住

- 新增 `core/install/ServerRepository.kt` 与 `<游戏目录>/platypus/servers.json`。装完自动登记一条（加载器、版本、目录、内存、创建时间），服务端页底部列出「装过的服务端」，每条能「打开目录」或「从列表里去掉」。
- **同一个目录只留一条**：重装同一个服务端不该长出第二条记录。比较目录时忽略大小写和斜杠方向。
- **刻意不复用 `Instance`**：服务端没有 `versions/` 布局，不进启动页，也不需要 Java 探测那套；硬塞进去只会让实例列表混进一堆点「启动」会报错的东西。
- **也刻意没有「启动服务端」按钮**：开服是长驻进程，要接控制台输入输出，这一版只到「把目录和脚本准备好」。

#### 安卓端跟上了桌面端这一轮

- **数据包**：光影 / 资源包两个按钮变成三个，落 `datapacks/`。示例关键词给的是 `terralith`、`veinminer`、`tectonic`。
- **服务端**：侧栏新增「服务端」一项。手机上只有原版 / Paper / Fabric 三种：Forge 与 NeoForge 要起 java 子进程跑安装器，手机做不到，页面上直接说了。
- **没有「打开目录」**：`file://` 的 Intent 从 Android 7.0 起抛 `FileUriExposedException`，要配 `FileProvider`，这一版改成「复制路径」。
- **关于页有开源致谢了**，与桌面端同一份数据（`core/Credits.kt`）。

#### ui 模块终于有单测了

- `ui` 是 KMP 且一直只有 `jvmMain`，没有测试源集：保活、导航、格式化函数全靠人工点。现在建了 `jvmTest`，56 例里有 15 例在这儿：`FormatHelpersTest`（8 例，字节数换档、速度计采样间隔、时长写法）与 `NavigationTest`（7 例，二级项顺序、id 不重复、默认项、整合包页故意不带刷新）。

### 修了什么

- **取消 Fabric 安装不再报红**。`FabricInstaller` 的 `catch (e: Exception)` 会把 `CancellationException` 包成 `FabricInstallException`，用户点「取消」看到的是「安装失败」。现在取消前置拦截、原样抛出去。
- **取消整合包导入不再报「下载中断」**。`ModpackImporter` 在 `DOWNLOADING_FILES` 段同样问题，同样修法。
- **Forge / NeoForge 安装器的取消与超时真正生效**。以前「起进程 + 循环读日志」，取消只是取消协程、java 还在写 `libraries/`；超时检查装在读循环里，对不出声的进程等于没有。现在抽成 `core/install/InstallerProcess.kt`：协程结束就 `destroyForcibly`（连派生子进程一起杀），日志由独立协程读，主循环 `waitFor(100ms)` 盯超时与取消。
- **安卓 PacksPage 的类型文案不再写死两支**。原来 `if (kind == RESOURCE_PACK) "资源包" else "光影包"`，加了数据包之后会显示成「光影包」；现在换成 `packPageTitle(kind)` 三分支。

### 已知限制

- **没有正版登录**。目前只有离线用户名。
- **Android 端还不能跑游戏**。手机端只有界面、下载与装包，进游戏要的 runtime-android 模块还不存在。
- **服务端不能从界面启动，也看不到控制台输出**。只能打开目录、自己双击脚本。
- **关掉版本隔离不会自动搬文件**。原来在版本目录里的存档、模组留在原处。
- **启动浮层没有「你知道吗」提示块**。PCL 那份有一个显示小知识的区块，这里没有内容源，先不放。
- **不读光影包内部信息**，只靠文件名与 Modrinth 返回的 `versionNumber`。
- **不做 NAT 穿透与公网中转**。
- **崩溃卡片只认 crash-report**；归因仍是字符串匹配。
- **NeoForge 只测过 1.21.1 + 21.1.265**。

### 校验

- 单测 **551 例全过**（49 个测试类：`:core:test` 46 类 525 例 + `:ui:jvmTest` 2 类 15 例；failures=0 errors=0 skipped=0）。比 preview.7 的 512 例多 39 例。
- 三端编译：`:ui:compileKotlinJvm` / `:app-desktop:compileKotlin` / `:androidApp:assembleDebug` 均 exit 0（57 actionable tasks）。
- 无头冒烟任务 12 个未变：`e2eInstall` / `settingsSmoke` / `instanceFlowSmoke` / `resumeSmoke` / `deleteSmoke` / `isolationSmoke` / `fabricE2e` / `forgeE2e` / `modsE2e` / `neoForgeE2e` / `modUpdateE2e` / `modpackE2e`。
- 真网实测（2026-11-14）：`fill.papermc.io/v3/projects/paper/versions/1.20.1/builds` 返回 178 个 STABLE 构建，首个 id=196 / sha256 `234a9b32…5eaea` / 43,230,582 B；`api.papermc.io/v2/...` 全部 **410**，`api.papermc.io/v3/...` **403**；Fabric 少一段 installer 版本的 server jar 地址返回 **404**。

## 0.8.0-preview.7（2026-11-14）

### 多了什么

#### 下载栏按 PCL 的分法重排，多了数据包与服务端

- **左栏从六项扩成「下载」下的七项**（`a2ef0df`）：原版游戏 / Mod / 整合包 / 数据包 / 资源包 / 光影包 / 服务端。整合包从下载页底部独立成页：它和一键装原版是并列的两件事，塞在版本列表和进度条下面时用户要滚过一整屏才看得见，这正是「藏得深」。
- **刷新按钮挂到了左栏菜单项上**（`a2ef0df`）：照 PCL 的 `PageDownloadLeft.xaml`，刷新是导航项的属性（`MyIconButton ToolTip="刷新"`），不是内容区控件。二级项右侧一个 ↻，内容区不再放第二个入口。整合包页故意不挂：它不缓存清单，放一个点了没反应的按钮只会让人怀疑坏了。
- **数据包能装了**：复用资源包那一套扫描/安装代码，落 `datapacks/`，靠 `pack.mcmeta` 认，查询用 `loaders=["datapack"]`。这个值不能跟资源包共用 `["minecraft"]`：实测 Terralith 2.5.4 同时发两条文件，只有 `loaders=["datapack"]` 那条才是数据包本体。中文词典跟着加了 11 条（泰拉瑞斯、地牢酒馆、连锁挖矿…）。
- **服务端能下了**：Mojang 原版 `server.jar`，顺手写好 `eula.txt`（`eula=true`，写的是同意不是空文件）和双击就能开的 `start.bat`（Windows，CRLF + `chcp 65001` + `cd /d %~dp0` + `pause`）/ `start.sh`（LF）。目录里已有能用的 jar 时不重复下载，并明说「没重复下载」。**只有原版**：Forge / NeoForge / Fabric / Paper 的服务端各要另跑安装器，页面上写明了。
- **插件这一项不做，理由是实测的**：Modrinth 的 `project_type:plugin` facet 会把全站模组搜出来（返回项的 `project_type` 全是 `mod`），插件实际靠 `loaders=["bukkit","paper","spigot"]` 这类值区分；而且插件要落进服务端的 `plugins/`，这一版还没有「服务端实例」这个概念，硬塞入口只会让人装进客户端 `mods/`。

#### 启动页也变成左栏了

- 照 PCL 的 `PageLaunchLeft.xaml`：**左栏**放实例列表（吃掉剩余高度、自己滚）+ 离线用户名 + 内存 + **54 高的大号启动按钮**（它是这一页唯一的主要动作，不该和旁边的次要按钮一样大）；**右栏**放游戏目录、Java、直连、崩溃报告与日志。以前是一列往下滚的表单，实例一多，想点「启动」得先划过 Java 列表和直连输入框。
- 目录行留在右栏而不是左栏：一处目录决定左栏能选到哪些实例，它属于「范围」而不是「动作」。

#### 版本隔离能关了

- `Instance` 新增 `isolated: Boolean = true`。**默认值就是旧行为**，旧 `instances.json` 不用迁移。
- 实例详情页多一张「版本隔离」卡：开着 = 这个实例自己一份存档/模组/配置；关掉 = 与同目录下的其他版本共用一份，`--gameDir` 指回游戏根目录。适用场景是「整合包把 `mods/` 平铺在游戏根目录」那种包：隔离开着等于一个模组都看不见。
- 不是 `versions/<id>` 形状的目录不给这个开关（关不关都落在同一处），详情页会直说，不装作能切。
- 界面层的游戏目录推导统一走 `InstanceLayouts.of(...).gameDir`，模组页、光影页、详情统计跟着一起变。这一条**推翻了当初「不做隔离开关」的旧论证**：改主意的理由是与模组页共享目录时存档会互相污染。

#### 取消安装不再留一个后台 java

- Forge / NeoForge 的官方安装器以前是「起进程 + 循环读日志」：点「取消」只是取消协程，那个 java 还在往 `libraries/` 里写；超时检查因为装在读循环里，对不出声的进程等于没有。
- 现在抽成 `core/install/InstallerProcess.kt`：协程一结束就 `destroyForcibly`（连派生的子进程一起杀），日志由独立协程读、主循环用 `waitFor(100ms)` 盯超时与取消，取消以 `CancellationException` 的形式冒出去而不是被包成「安装失败」报红。
- 下次再点安装，installer 自己会跳过 `libraries/` 里已存在且 sha1 相符的库：断点续跑不需要额外状态。

#### 关于页有开源致谢了（`a2ef0df`）

- 四组分类：使用了代码 / 设计参考（未使用代码） / 格式与协议 / 运行时依赖。「**使用了代码**」这一组目前是空的，而且单测盯着它：数据在 `core/Credits.kt`，关于页与仓库根的 `NOTICE` 同源，不会出现「界面说没抄、NOTICE 里写着抄了」。
- 设计参考里明确写了 PCL2（含它那份 3 万余行的中文名数据库 `WikiEntries.txt` 未使用，该项目的源码树没有 LICENSE 文件）、HMCL、Prism Launcher。

#### 界面可用性（`507dfca`）

- 窗口默认 1280x820、最小 1024x640，窄窗口下侧栏自动 220→180dp、留白 24→16dp。以前 `Window` 没给尺寸，Compose 按内容开窗，一开就偏窄、右侧按钮被裁在框外。
- 实例页整页可滚（原来「固定头 + 权重列表」，窗口不高时列表只剩几十像素）。
- 启动 / 下载 / 设置 / 模组 / 光影五个页面的目录都能「选择…」了，不用手打路径。
- 下载页多一条状态条贴在顶部：正在哪一步、进度、速度、已用时间，或「卡在「步名」：原因」：详细分步列表还在下面，但 1280x800 的窗口一滚就出屏，用户会以为按钮没反应。

### 修了什么

- **中文搜索不再直接回一句「没搜到」**。Modrinth 只认英文名与 slug，输入「钠」什么都搜不到：现在界面明说「搜不到是因为 Modrinth 不认中文」，并给一组可点的英文候选 chip；输入框为空时给这一类热门词。词典 140 余条，每条 slug 都用 Modrinth 的 `/search` 实测过「搜出来非空」。
- **实例页多个实例选不中**：列表原来靠 `weight(1f)` 吃剩余高度，窗口一窄就看不全且不能滚。
- **`ServerInstallResult` 是 `ServerInstaller` 的嵌套类**，import 必须写全限定，写 `...core.install.ServerInstallResult` 会连带 `summary` / `dir` / `startScript` 全部解析不出来：这一条值得记一笔，免得下次再踩。
- **整合包页不再显示一个点了没反应的 ↻**。

### 已知限制

- **没有正版登录**。目前只有离线用户名，能改名但不验账号。微软登录延后做。
- **Android 端还不能跑游戏**。手机端只有界面与下载。
- **服务端只有原版**，且没有「服务端实例」的概念：每个服务端是独立目录，不登记进实例列表，不参与启动链路。
- **关掉版本隔离不会自动搬文件**。原来在版本目录里的存档、模组留在原处，游戏看不到它们，得自己搬。
- **启动中的浮层没做**。PCL 的 `PanLaunching` 是盖在左栏上的进度浮层，这里把状态写在按钮下方与右栏。
- **不读光影包内部信息**（作者、版本号），只靠文件名与 Modrinth 返回的 `versionNumber`；`pack_format` 只显示不比对本机版本。
- **不做 NAT 穿透与公网中转**。联机页能列出本机地址、能拼对「地址:端口」，但网络本身得通。
- **崩溃卡片只认 crash-report**；归因仍是字符串匹配，没有混淆栈反解。
- **NeoForge 只测过 1.21.1 + 21.1.265**；20.2.x 之前没测。
- **跨页保活与界面改动没有单测**。`ui` 是 KMP 且只有 `jvmMain`，没有测试源集，正确性目前靠编译 + 人工点击。

### 校验

- 单测 **512 例全过**（45 个测试类，`:core:test`，failures=0 errors=0 skipped=0）。比 preview.6 的 473 例多 39 例，来自 `InstallerProcessTest`（4）、`ServerInstallerTest`（10）、`CreditsTest`（7）、`SearchKeywordsTest`（11）、`LocalAddressesTest` 之外的隔离三例与界面侧若干。
- 三端编译：`:ui:compileKotlinJvm` / `:app-desktop:compileKotlin` / `:androidApp:assembleDebug` 均 exit 0（52 actionable tasks）。
- 无头冒烟任务 12 个未变：`e2eInstall` / `settingsSmoke` / `instanceFlowSmoke` / `resumeSmoke` / `deleteSmoke` / `isolationSmoke` / `fabricE2e` / `forgeE2e` / `modsE2e` / `neoForgeE2e` / `modUpdateE2e` / `modpackE2e`。
- 真网实测（2026-11-14）：数据包搜索 `terralith` 31 条、`dungeons-and-taverns` 18 条、`veinminer` 15 条；插件 facet 实测 `essentialsx` 62 / `luckperms` 157 / `vault` 332 / 空查询 20396，返回项 `project_type` 全是 `mod`。

## 0.8.0-preview.6（2026-11-14）

### 多了什么

- **切页不再打断长任务**（`f352090`）。下载页的一键安装、整合包导入原来都跑在页面级协程里：`when (page)` 直接调用各页 Composable，页面一离开组合树协程就被取消，下载到 80% 手滑点一下实例页就白下了。现在状态搬进进程级的 `OneClickRunner` / `ModpackRunner`（`ui/.../InstallRunners.kt`，两个 `MutableStateFlow` + `CoroutineScope(SupervisorJob() + Dispatchers.Default)`），切页回来进度条接着走、步骤勾选状态还在，只有点「取消」或关掉应用才停。
- **安卓端同样补齐**（`237724f`）。下载页早就没问题，但模组页与光影/资源包页的安装还在 `rememberCoroutineScope()` 里，切 tab 一样被砍。新建 `InstallJobs.kt`（`ModInstallRunner` / `PackInstallRunner`），带一个 `doneAt` 时间戳给页面做重扫触发：runner 不知道界面在不在，装完只能靠时间戳变化通知。
- **联机页能「点一下就进」**（`f352090`）。每个扫到的世界和手填地址旁边多一个「直接进」按钮，用官方的 `--quickPlayMultiplayer` 参数启动游戏，跳过主菜单直接落到那个世界。关键是**只填占位符不够**：这条参数被 `rules.features` 挡着，`is_quick_play_multiplayer` 不开整段不会进命令行，所以特性开关与占位符必须同时给。1.19 及更早的版本文件没有这条规则，界面上提前标红说明换实例，而不是点下去停在主菜单装作没事。
- **联机页多一段「让朋友连到你」**（`cbd8dea`）。填游戏里「对局域网开放」时聊天栏给出的端口，下面按地址种类列出本机的「地址:端口」：局域网、公网 IPv6、其它各一条，带复制按钮和一句「这条能用在什么场合」。新增 `core/lan/LocalAddresses.kt`：过滤回环、链路本地（169.254./fe80::）、没启用的网卡，去掉 IPv6 的 zone id，同一地址只留一条，排序固定 LAN → IPV6 → OTHER。跨网络真正能连的两条路（双方都有公网 IPv6、路由器端口转发）界面写清楚了；**UDP 打洞与公网中转服务器仍然不做**，那需要一台常驻服务器。
- **模组的 `optional` 依赖会被列出来但不替你装**（`7aaef72`）。Modrinth 的 `dependency_type` 有 required / optional / incompatible / embedded 四类，本来只认 required。现在 optional 解析出来单独进依赖树卡片的一段「作者建议一起装」，写明是谁提的；不装照样能启动，也不会混进「前置都装齐了」的判断里。

### 修了什么

- **依赖树卡片在「只有可选依赖」时标题写「前置依赖 · 0 个」**。装一个没有必需前置、只有可选建议的模组时，卡片标题与按钮会自相矛盾。现在标题与「一次装齐」按钮都只在真有必需前置时出现，只剩「先不管」。
- **装完一个只有 optional 的模组，可选提示会丢**。`install()` 原来只在 `requiredDependencies` 非空时展开依赖树，可选依赖就永远看不到。新增 `ModDependencyResolver.suggestOptional()` 走单独一条路，`ModInstallResult` 也透出 `optionalDependencies`。
- **联机页内容超过一屏会把底部说明裁掉**。加上「让朋友连到你」之后页面变长，桌面端整页从固定高度改成 `verticalScroll`。
- **Forge 幂等复跑补测**：本机已装好的版本走的是「跳过安装、只补 client jar」那条分支，实测 7 秒收工（空目录全装要 7 分 55 秒），这一条原来只有代码没有实测证据。

### 已知限制

- **没有正版登录**。目前只有离线用户名，能改名但不验账号。微软登录延后做。
- **Android 端还不能跑游戏**。手机端只有界面与下载，应用内起 JVM + 图形转译仍是纸面推算，没有真机验证。
- **不做 NAT 穿透与公网中转**。联机页能列出本机地址、能拼对「地址:端口」，但网络本身得通。
- **崩溃卡片只认 crash-report**。Java 根本没起来、natives 解压失败这类不会写报告的失败，仍只走关键词归因。
- **归因仍是字符串匹配**，没有混淆栈反解。
- **依赖求解只查 Modrinth**。CurseForge 上的前置查不到；只按 project_id 递归，模组自己声明的「版本区间」只做粗匹配。
- **NeoForge 只测过 1.21.1 + 21.1.265**；20.2.x 之前没测。
- **跨页保活没有单测**。`ui` 是 KMP 且只有 `jvmMain`，没有测试源集，runner 的正确性目前靠编译 + 人工点击。

### 校验

- 单测 **473 例全过**（41 个测试类，`:core:test`，failures=0 errors=0 skipped=0）。比 preview.5 的 410 例多 63 例，来自 `LocalAddressesTest`（10）、`ModDependencyResolverTest` 可选依赖分支（8）、`ModrinthMetaTest` 可选依赖解析（3）、`LaunchArgumentsTest` quickPlay（4）与依赖树相关若干。
- 无头冒烟任务 12 个：`e2eInstall` / `settingsSmoke` / `instanceFlowSmoke` / `resumeSmoke` / `deleteSmoke` / `isolationSmoke` / `fabricE2e` / `forgeE2e` / `modsE2e` / `neoForgeE2e` / `modUpdateE2e` / `modpackE2e`。
- 真网实测（2026-11-14）：`modsE2e` 搜 `reeses-sodium-options` 装完解析出 2 个可选依赖（Sodium Extra `mc1.20.1-0.5.9`、Iris `1.7.6+1.20.1`），日志 `OPTIONAL resolved=2`；`forgeE2e` 在 `dist/_forge-e2e` 空目录全装 1.20.1 + Forge 47.4.28 后进主菜单。
- 三端编译：`:ui:compileKotlinJvm` / `:app-desktop:compileKotlin` / `:androidApp:assembleDebug` 均 exit 0。

## 源码与许可

<https://github.com/huang404yan/Platypus-Launcher>

Apache-2.0。与 Mojang Studios / Microsoft 无关联，不含任何官方游戏文件。
