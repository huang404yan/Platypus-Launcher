package io.github.huang404yan.platypus.core.engine.i18n

/**
 * 帮助页的手册正文。
 *
 * 手册页面上那 8 章、25 节、82 行字，是这个应用里最长的一段文案，而且它讲的是
 * 「这件事该点哪里」——改界面就会跟着改。所以它整体放在 i18n 层，跟界面结构分开：
 * 界面只认 [HelpChapterText.id] 决定「去这里」按钮跳到哪，标题、说明、正文全部从这里取。
 *
 * 加一种语言时，在 [UiStrings] 的实现里给出自己的一份即可；章节 id 与节数可以不同，
 * 界面不会因为少一节就画错，但顺序按这里的顺序走。
 */

/** 手册的一节：一个小标题加上若干条正文。 */
data class HelpSectionText(
    val heading: String,
    val lines: List<String>,
)

/** 手册的一章。id 只用来对导航，其余字段都是给人看的。 */
data class HelpChapterText(
    val id: String,
    val label: String,
    val title: String,
    val intro: String,
    val sections: List<HelpSectionText>,
)

/** 简体中文手册：8 章，讲的是这一版界面里每一步点在哪。 */
internal fun helpChaptersZhCn(): List<HelpChapterText> = listOf(
    HelpChapterText(
        id = "start",
        label = "第一次打开",
        title = "第一次打开该做什么",
        intro = "从这里到进游戏，一共三步。中间任何一步失败都会在界面上写原因，不用去翻日志。",
        sections = listOf(
            HelpSectionText(
                heading = "第一步：告诉它游戏装在哪",
                lines = listOf(
                    "启动页右栏有一行「游戏目录」。如果这台机器装过官方启动器，它会自己填上 %APPDATA%\\.minecraft；没有就点旁边的「选择」挑一个空文件夹。",
                    "空文件夹完全可以 —— 后面的下载会自己建出 versions / libraries / assets 三层。",
                    "一个目录就是一份独立的游戏。想让不同整合包互不干扰，就给它们各自一个目录。",
                ),
            ),
            HelpSectionText(
                heading = "第二步：装一个游戏版本",
                lines = listOf(
                    "去「下载 → 原版游戏」，挑一个版本点安装。它会按顺序做四件事：下版本清单 → 下核心 jar → 下依赖库 → 下素材文件。",
                    "进度条下面会写当前在做什么。断了可以直接再点一次，已经下好的部分不会重下。",
                    "要装模组就先看「装东西」那一章 —— 装完加载器再装模组，顺序反了游戏起不来。",
                ),
            ),
            HelpSectionText(
                heading = "第三步：点启动",
                lines = listOf(
                    "回到「启动」，左栏选中刚装的实例，点大按钮「启动」。",
                    "第一次启动会先检测 Java：没装会提示你去把下面的「Java 运行时」改掉，或者点「装一个」。",
                    "内存这一条滑条，下面那排是常停的档位，点「4G」「8G」就跳过去。带光影的整合包给到 4096 以上，原版 2048 就够。",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "install",
        label = "装东西",
        title = "装模组、整合包、资源包、光影、数据包",
        intro = "「下载」下面七项看着像一回事，其实产物落到不同地方，装错位置的现象也不一样。",
        sections = listOf(
            HelpSectionText(
                heading = "五类东西分别落在哪",
                lines = listOf(
                    "Mod → 实例的 mods/：要配合加载器。原版游戏直接放进去不会有任何效果，游戏甚至不会报错。",
                    "整合包 → 新建一个实例，里面自带 mods / config / 资源包。它不是一个文件，是一整套。",
                    "资源包 → 实例的 resourcepacks/：改材质与音效，原版也能用。",
                    "光影包 → 实例的 shaderpacks/：必须先装 Iris 或 OptiFine 这类光影加载器，否则放进去游戏里也看不到这一项。",
                    "数据包 → 某个世界的 datapacks/：改玩法（合成表、结构、进度），只对那个世界生效。",
                ),
            ),
            HelpSectionText(
                heading = "装模组的正确顺序",
                lines = listOf(
                    "先装加载器，再装模组。加载器在「下载 → 原版游戏」里选版本时一并选（Fabric / Forge / NeoForge / Quilt 四种）。",
                    "然后去「下载 → Mod」，搜索并安装。页面上会标出「适用于哪个版本」，装到不匹配的实例上它会拦下来。",
                    "同一个模组装了新旧两个版本，现象是游戏一启动就崩在加载阶段。遇到这种先去「版本设置 → Mod」点一下「查冲突」，那里会列出作者声明过不兼容的组合。",
                ),
            ),
            HelpSectionText(
                heading = "整合包怎么来、怎么走",
                lines = listOf(
                    "从 Modrinth 搜、或者拿一个本地的 .zip / .mrpack 导入。也支持从 CurseForge 站点下的包（它的 manifest.json 没有 MCBBS 那套字段，这里做了回退读取）。",
                    "导入时会问你「新建实例还是装进已有实例」。装进已有实例会覆盖同名文件，想保平安就新建。",
                    "自己做的整合包也能导出去分享：启动页选中实例 → 「版本设置」→「导出整合包」。三种格式任选，包体积与文件完整性各有取舍，页面上每个选项下面都写了一句。",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "account",
        label = "登录",
        title = "怎么登录、三种方式有什么区别",
        intro = "启动页左栏上面那三个按钮（正版 / 离线 / 第三方）决定这一次用谁的身份，下面列的是已经登录过的账号。",
        sections = listOf(
            HelpSectionText(
                heading = "三种登录方式",
                lines = listOf(
                    "正版（微软）：点「用微软账号登录」，会给你一个网址和一串设备码，在浏览器里输入即可。需要自己的 Client ID（见下）。",
                    "离线：只填一个名字，不验证。只能进离线服，进正版服会被踢。名字会被拿来算一个固定 UUID，改名等于换了一个人。",
                    "外置登录（Yggdrasil）：填认证服务器地址 + 那个服的账号密码。适用于自建服与 LittleSkin 这类第三方认证。",
                ),
            ),
            HelpSectionText(
                heading = "为什么正版登录要自己填 Client ID",
                lines = listOf(
                    "微软的设备码登录要求每个应用有自己的 Client ID，而这个 ID 不能随安装包分发（公开二进制里带一个等于让所有人共用一个应用）。",
                    "所以孵化版（开源版）里这一格是空的，需要你自己去 Azure 注册一个免费应用，把它填进「设置 → 账号 → 应用 ID」。正式版由发行方注入，下载的人不用填。",
                    "填完一次就一直记住，存在本机配置文件里，不会上传到任何地方。",
                ),
            ),
            HelpSectionText(
                heading = "外置登录额外做的一件事",
                lines = listOf(
                    "它除了拿令牌，还会往游戏进程挂一个 authlib-injector（第一次用会自动下载，约 200 KB 到游戏目录下的 platypus 里）。",
                    "所以外置账号启动会比正版账号慢一点点，那是在准备这个。",
                    "认证服务器地址填成 .../authserver 这种带后缀的也能认，它会自己归一成根地址。",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "launch",
        label = "启动",
        title = "启动、内存、额外参数",
        intro = "启动页左栏那几格是「这次启动以谁的身份」。内存统一在「设置 → 启动」里定，某一版要单独设就去它的「版本设置」。",
        sections = listOf(
            HelpSectionText(
                heading = "内存给多少合适",
                lines = listOf(
                    "默认是「自动」：启动器按版本和加载器估一个值，改实例的其它设置不会把它弄丢。",
                    "原版 2048 MB 够用；带十几个模组 4096 起；带光影的整合包 6144 到 8192。",
                    "给太多反而更卡：Java 回收垃圾时要扫整块堆，堆越大那一下停顿越明显。",
                    "填的数会被夹到允许范围内，夹了会在下面写一行说明，不是悄悄改。",
                ),
            ),
            HelpSectionText(
                heading = "版本隔离是什么",
                lines = listOf(
                    "开启后不同实例的 mods / config / 存档 各自独立；关掉则所有实例共用游戏目录下那一份。",
                    "官方启动器是不隔离的（所有版本共用一份 mods）。如果你习惯了那种行为，可以在版本设置里把它关掉。",
                    "切换隔离方式时，启动器会把已有的文件搬到对应位置，不会让你「改完设置模组就没了」。",
                ),
            ),
            HelpSectionText(
                heading = "崩了怎么办",
                lines = listOf(
                    "启动失败会给你一份崩溃报告：错误类型、可能的原因、建议的动作。常见的那几种（内存不足、模组缺失、Java 版本不对）都翻成了中文。",
                    "报告里有一行「日志末尾」，那才是真正有用的细节。要贴给别人的话，用报告里的复制按钮整份复制。",
                    "游戏是在进主菜单之后才崩的，启动器拦不到那一段 —— 去实例目录的 logs/latest.log 里看。",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "link",
        label = "联机",
        title = "和朋友一起玩",
        intro = "同一台路由器下面不用来这一页 —— 游戏里「对局域网开放」就够了。这里管的是「不在一个网里也能一起玩」。",
        sections = listOf(
            HelpSectionText(
                heading = "不在同一个局域网：用陶瓦",
                lines = listOf(
                    "「联机 → 本地联机」最上面那张卡：房主建房拿到一个房间码，把码发给朋友，朋友填进来点加入。双方都不用动路由器。",
                    "陶瓦的程序不随启动器分发（它是 AGPL-3.0，本项目是 Apache-2.0），第一次点「安装 / 更新陶瓦」会下约 8 MB。",
                    "房主那一侧没有可以直接发出去的直连地址，所以房主态只显示房间码 —— 陶瓦给房主的地址是游客本机的回环地址，发出去对方一定连不上。",
                    "房主关掉游戏之后，那个房间码就作废了，要重新建房拿新码。",
                ),
            ),
            HelpSectionText(
                heading = "有公网 IPv6 的话可以直连",
                lines = listOf(
                    "「本地联机」里还有一张卡列出本机的公网 IPv6 地址，复制给朋友、他在游戏里「直接连接」里填就行。",
                    "前提是双方都有公网 IPv6（很多手机流量有、家里宽带没有），而且没有防火墙挡着。",
                    "列表里的内网 IPv4 故意没列出来：它只在同一个路由器下有用，而那种情况根本不用来这一页。",
                ),
            ),
            HelpSectionText(
                heading = "连上了但是进不去世界",
                lines = listOf(
                    "房主那边必须先在游戏里「对局域网开放」，陶瓦才有东西可以转发。没开放时状态会停在「正在等待游戏开启局域网」。",
                    "双方的游戏版本要一致，差一个小版本也可能进不去，但陶瓦那层看着是「已连上」。这种情况报错来自游戏自己。",
                    "进了世界却看不到对方：房主的世界是不是开了「仅限邀请」或者把对方拉黑了，这些游戏内的设置启动器看不到。",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "server",
        label = "开服",
        title = "开一个自己的服务器",
        intro = "「下载 → 服务端」装本体，「联机 → 服务器」那一栏开局、接管、看日志。",
        sections = listOf(
            HelpSectionText(
                heading = "装与开",
                lines = listOf(
                    "装的时候会问你端口和内存，然后下载 server.jar、写 eula.txt、生成启动脚本。",
                    "没同意 EULA 时服务端会直接退出，看起来像「闪一下就没了」。启动器会先挡住并告诉你去看哪份协议。",
                    "开服前会预检端口：被占了就直说被谁占了，而不是让服务端起不来再让你去翻一屏英文。",
                ),
            ),
            HelpSectionText(
                heading = "配置页改什么",
                lines = listOf(
                    "配置页只列了三十多个常用的键，每个下面一行中文说明。剩下的键原版有几十个，改了多半只会变慢或起不来，所以没全列。",
                    "文件本身是「按行保留」的：你手写的注释、被 # 注释掉的旧值、服务端自己排的顺序，都不会因为改一个端口就被重排。",
                    "服务端正在跑的时候配置页是只读的。原版启动时把配置读进内存、之后自己写回，我们改盘上的文件会被它盖掉。",
                ),
            ),
            HelpSectionText(
                heading = "白名单、管理员、命令",
                lines = listOf(
                    "白名单和 OP 都可以在配置页里加人，名字会去查正版 UUID；查不到（或者断网）就按离线规则算，界面上会明确标出来。",
                    "服务端正在跑时，它只认控制台里发的那条 whitelist add —— 因为它会拿内存里的名单定期覆盖磁盘上的文件。",
                    "配置页里加完人会顺手把命令发进控制台，并且明确告诉你「当场生效」还是「下次开服生效」。",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "saves",
        label = "存档",
        title = "存档、备份、别把世界弄丢",
        intro = "存档是唯一没法重新下载的东西 —— 模组能重下、Java 能重装、整合包能重导，世界没了就是没了。",
        sections = listOf(
            HelpSectionText(
                heading = "备份在哪、怎么看",
                lines = listOf(
                    "启动页选中实例 → 「版本设置」→「存档」：上面列世界（带图标、最后游玩时间、大小），下面列备份。",
                    "备份是一个 zip，落在游戏目录下的 platypus/saves-backup/。备份里存的是世界目录本身，不套一层世界名。",
                    "还原默认不覆盖同名世界：会问你换个名字，或者明确勾上「覆盖它」。删世界也是先备份再删。",
                ),
            ),
            HelpSectionText(
                heading = "自动备份",
                lines = listOf(
                    "默认是开的：每次游戏正常退出之后，按每个世界各自上次备份的时间判断要不要备，默认 24 小时一份、保留 5 份。",
                    "只在退出码是 0 时才备。崩在半路的时候世界文件未必写完，这时候打出来的 zip 可能是个半份。",
                    "间隔与保留份数在「设置 → 存档」里改。那一页要按底部的「保存」才生效。",
                ),
            ),
            HelpSectionText(
                heading = "换电脑、发给朋友",
                lines = listOf(
                    "单个世界：版本设置里对着那个世界点「备份」，再去备份列表里找到那个 zip，拷走就行。",
                    "整个实例：版本设置的「导出整合包」会把模组、配置、资源包一起打包。默认不含存档。",
                    "换机器之后：把 zip 放进目标机器的存档目录再导入；或者直接把整个实例目录拷过去。",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "problem",
        label = "出问题了",
        title = "起不来、连不上、看着不对",
        intro = "先看界面上写了什么。这个启动器的原则是「失败要说出原因」，绝大多数问题界面上已经给了解释。",
        sections = listOf(
            HelpSectionText(
                heading = "按现象找",
                lines = listOf(
                    "点了启动没反应：多半是没选实例，或者游戏目录那一行是空的。",
                    "闪一下就退出：看崩溃报告里的第一行。常见是 Java 版本不对（1.17 之后要 17 以上）或内存给小了。",
                    "卡在「正在下载」很久：去「设置 → 下载」把下载源改成「优先国内镜像」再试。",
                    "中文显示成方块或乱码：日志已经强制用 UTF-8 读写了；游戏里的字要装中文字体资源包。",
                    "服务端起不来：先看端口预检的提示，多半是被上一个没关干净的服务端占着。",
                ),
            ),
            HelpSectionText(
                heading = "怎么反馈问题",
                lines = listOf(
                    "崩溃报告里有「复制」按钮，复制出来的是完整的一份，比截图强很多。",
                    "说清楚三件事就够了：做了什么、期望发生什么、实际发生了什么。",
                    "「更多 → 诊断」里有一键导出：环境、Java、实例、最近日志，都打成一个 zip。",
                ),
            ),
            HelpSectionText(
                heading = "这一版还没有的",
                lines = listOf(
                    "Android 端还不能真的进游戏（图形转译那一层要在真机上做，开发暂停了）。",
                    "没有云同步存档、没有定时备份（只有退出后那份）、不能整目录打包。",
                    "自动更新不会自动安装，只会给你下载链接。",
                ),
            ),
            HelpSectionText(
                heading = "想自己确认「它记的东西在哪」",
                lines = listOf(
                    "所有配置都在游戏目录下的 platypus/ 里：账号表、实例清单、设置都在这一层，删掉等于重置。",
                    "认证相关的 jar（authlib-injector）与陶瓦的程序也在这一层，都是「装了才出现」的。",
                    "不想要哪个功能留下的东西，删对应的子目录即可 —— 启动器下次用到时会自己再建。",
                ),
            ),
        ),
    ),
)

/** English manual. Same eight chapters, same section order as the Chinese one. */
internal fun helpChaptersEnUs(): List<HelpChapterText> = listOf(
    HelpChapterText(
        id = "start",
        label = "First run",
        title = "What to do the first time you open it",
        intro = "Three steps from here to the game. If any step fails, the screen says why — you never have to dig through logs.",
        sections = listOf(
            HelpSectionText(
                heading = "Step one: tell it where the game lives",
                lines = listOf(
                    "The right column of the Launch page has a “Game folder” row. If this machine has the official launcher, it fills in %APPDATA%\\.minecraft by itself; if not, click “Choose” next to it and pick an empty folder.",
                    "An empty folder is perfectly fine — the downloads ahead create versions / libraries / assets for you.",
                    "One folder is one independent game. To keep different modpacks from stepping on each other, give each of them its own folder.",
                ),
            ),
            HelpSectionText(
                heading = "Step two: install a game version",
                lines = listOf(
                    "Go to “Download → Vanilla” and install a version. It does four things in order: fetch the version manifest → fetch the core jar → fetch the libraries → fetch the assets.",
                    "The line under the progress bar says what it is doing right now. If the connection drops, just press install again; what is already downloaded is not fetched twice.",
                    "If you plan to use mods, read the “Installing things” chapter first — loader first, mods second. Reverse the order and the game will not start.",
                ),
            ),
            HelpSectionText(
                heading = "Step three: press Launch",
                lines = listOf(
                    "Back on “Launch”, select the instance you just installed in the left column and press the big “Launch” button.",
                    "The first launch checks Java: if none is found it tells you to change the “Java runtime” row below, or to press “Install one”.",
                    "On the memory slider, the row underneath holds the usual stops — pressing “4G” or “8G” jumps there. Give shader modpacks 4096 or more; vanilla is fine with 2048.",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "install",
        label = "Installing things",
        title = "Mods, modpacks, resource packs, shaders, datapacks",
        intro = "The seven items under “Download” look alike, but their output lands in different places — and installing to the wrong one fails in different ways.",
        sections = listOf(
            HelpSectionText(
                heading = "Where each of the five kinds goes",
                lines = listOf(
                    "Mod → the instance's mods/: needs a loader. Drop one into vanilla and nothing happens at all; the game will not even complain.",
                    "Modpack → a new instance that brings its own mods / config / resource packs. It is not one file, it is a whole set.",
                    "Resource pack → the instance's resourcepacks/: changes textures and sounds, works on vanilla too.",
                    "Shader pack → the instance's shaderpacks/: requires a shader loader such as Iris or OptiFine first, otherwise the option will not even show up in game.",
                    "Datapack → a world's datapacks/: changes gameplay (recipes, structures, advancements) for that world only.",
                ),
            ),
            HelpSectionText(
                heading = "The right order for mods",
                lines = listOf(
                    "Loader first, mods second. The loader is picked together with the version under “Download → Vanilla” (Fabric / Forge / NeoForge / Quilt).",
                    "Then go to “Download → Mods”, search and install. The page lists which version each mod targets, and installing onto a mismatched instance is blocked.",
                    "Two versions of the same mod side by side shows up as a crash during loading. Run “Check conflicts” under “Version settings → Mods” — it lists the combinations their authors declared incompatible.",
                ),
            ),
            HelpSectionText(
                heading = "Where modpacks come from and where they go",
                lines = listOf(
                    "Search Modrinth, or import a local .zip / .mrpack. Packages downloaded from the CurseForge site work too (their manifest.json lacks the MCBBS fields, so there is a fallback reader).",
                    "Importing asks whether to create a new instance or install into an existing one. Installing into an existing one overwrites files of the same name — create a new instance if you want to be safe.",
                    "Your own modpack can be exported and shared: select the instance on the Launch page → “Version settings” → “Export modpack”. Three formats, each trading archive size against completeness; every option on that page carries a one-line note.",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "account",
        label = "Signing in",
        title = "How to sign in, and how the three methods differ",
        intro = "The three buttons at the top of the Launch page's left column (Microsoft / offline / third-party) decide whose identity this launch uses; below them is the list of accounts already signed in.",
        sections = listOf(
            HelpSectionText(
                heading = "The three ways",
                lines = listOf(
                    "Microsoft: press “Sign in with a Microsoft account” and you get a URL plus a device code to type in your browser. Needs your own Client ID (see below).",
                    "Offline: just a name, nothing is verified. You can only join offline servers; an online server kicks you. The name is hashed into a fixed UUID, so renaming makes you a different player.",
                    "Third-party (Yggdrasil): the auth server address plus the account and password for that server. For self-hosted servers and providers like LittleSkin.",
                ),
            ),
            HelpSectionText(
                heading = "Why Microsoft sign-in needs your own Client ID",
                lines = listOf(
                    "Microsoft's device-code flow requires each application to have its own Client ID, and that ID cannot ship inside an installer (a public binary carrying one means everybody shares a single application).",
                    "So the preview (open-source) build leaves the field empty: register a free application in Azure yourself and paste its ID into “Settings → Account → Application ID”. Official builds inject it at build time, so people who download them never see this.",
                    "Fill it in once and it is remembered in a local config file; it is never uploaded anywhere.",
                ),
            ),
            HelpSectionText(
                heading = "The extra thing third-party sign-in does",
                lines = listOf(
                    "Besides fetching a token, it attaches authlib-injector to the game process (downloaded automatically on first use, about 200 KB, into platypus inside the game folder).",
                    "That is why a third-party account starts a little slower than a Microsoft one — it is getting this ready.",
                    "An auth server address with a suffix such as .../authserver is accepted and normalised back to the root address.",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "launch",
        label = "Launching",
        title = "Launching, memory, extra arguments",
        intro = "The fields in the Launch page's left column say whose identity this launch uses. Memory is set once under “Settings → Launch”; override it for a single instance in that instance's “Version settings”.",
        sections = listOf(
            HelpSectionText(
                heading = "How much memory to give",
                lines = listOf(
                    "“Automatic” by default: the launcher estimates a value from the version and loader, and changing other instance settings will not lose it.",
                    "Vanilla is fine with 2048 MB; a dozen mods wants 4096 and up; a shader modpack 6144 to 8192.",
                    "More is often slower: collecting garbage means walking the whole heap, and the bigger the heap the longer that pause.",
                    "The number you enter is clamped to the allowed range, and a line underneath says so — it is never changed silently.",
                ),
            ),
            HelpSectionText(
                heading = "What version isolation means",
                lines = listOf(
                    "On, each instance keeps its own mods / config / saves; off, every instance shares the one copy inside the game folder.",
                    "The official launcher is not isolated (all versions share a single mods folder). If you are used to that, turn it off per instance in version settings.",
                    "When you switch modes the launcher moves the existing files to where they now belong, so you will not find your mods gone after flipping the setting.",
                ),
            ),
            HelpSectionText(
                heading = "When it crashes",
                lines = listOf(
                    "A failed launch hands you a crash report: the error kind, the likely cause, the suggested action. The common ones (out of memory, missing mod, wrong Java) are all translated.",
                    "The report has an “End of the log” line, and that is where the useful detail is. To show someone, copy the whole report with its copy button.",
                    "A crash after the main menu is out of the launcher's reach — look in logs/latest.log inside the instance folder.",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "link",
        label = "Playing together",
        title = "Playing with friends",
        intro = "On the same router you do not need this page — “Open to LAN” in the game is enough. This page is about playing together from different networks.",
        sections = listOf(
            HelpSectionText(
                heading = "Different networks: use Terracotta",
                lines = listOf(
                    "The top card under “Multiplayer → Local network”: the host creates a room, gets a room code, sends it to a friend, who types it in and joins. Neither side touches the router.",
                    "Terracotta is not distributed with the launcher (it is AGPL-3.0, this project is Apache-2.0); pressing “Install / update Terracotta” the first time downloads about 8 MB.",
                    "The host side has no direct address worth sending, so host mode shows only the room code — the address Terracotta hands the host is the loopback address of the guest's own machine, which nobody else can reach.",
                    "Once the host quits the game the room code is dead; create a new room for a new code.",
                ),
            ),
            HelpSectionText(
                heading = "Direct connection with a public IPv6",
                lines = listOf(
                    "Another card under “Local network” lists this machine's public IPv6 address: copy it and your friend pastes it into “Direct connect” in the game.",
                    "Both sides need a public IPv6 (many mobile plans have one, most home lines do not) and no firewall in the way.",
                    "Private IPv4 addresses are deliberately not listed: they only work behind the same router, and that case never needs this page.",
                ),
            ),
            HelpSectionText(
                heading = "Connected but cannot get into the world",
                lines = listOf(
                    "The host must first use “Open to LAN” in game — only then does Terracotta have something to forward. Without it the status sits at “Waiting for the game to open to LAN”.",
                    "Both games must be the same version; even a minor version apart can fail, while Terracotta still looks “connected”. That error comes from the game itself.",
                    "In the world but cannot see each other: check whether the host's world is invite-only or the other player is blocked. Those in-game settings are invisible to the launcher.",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "server",
        label = "Running a server",
        title = "Running your own server",
        intro = "Install the jar under “Download → Server”; the “Multiplayer → Server” section starts it, adopts an existing one and shows the log.",
        sections = listOf(
            HelpSectionText(
                heading = "Installing and starting",
                lines = listOf(
                    "Installation asks for a port and memory, then downloads server.jar, writes eula.txt and generates a start script.",
                    "Without accepting the EULA the server exits immediately, which looks like “it flashes and dies”. The launcher stops you first and tells you which agreement to read.",
                    "The port is pre-checked before starting: if it is taken the launcher says so, instead of letting the server fail and leaving you to read a screen of English.",
                ),
            ),
            HelpSectionText(
                heading = "What the config page changes",
                lines = listOf(
                    "The config page lists thirty-odd common keys, each with a one-line note. Vanilla has dozens more; most of them only make the server slower or stop it dead, so they are not listed.",
                    "The file itself is kept line by line: your own comments, old values commented out with # and even the ordering the server wrote stay put — changing one port does not reshuffle anything.",
                    "The config page is read-only while the server runs. Vanilla reads the config into memory at start and writes it back later, so changes made on disk would be overwritten.",
                ),
            ),
            HelpSectionText(
                heading = "Whitelist, operators, commands",
                lines = listOf(
                    "Both the whitelist and ops can be edited on the config page; names are looked up for a real UUID, and when that fails (or the network is down) offline rules apply — the page says so explicitly.",
                    "While the server is running it only honours whitelist add sent through the console, because it periodically overwrites the file on disk with the list in memory.",
                    "Adding a name on the config page also sends the command to the console and tells you whether it takes effect now or on the next start.",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "saves",
        label = "Saves",
        title = "Saves, backups, and not losing your world",
        intro = "A save is the one thing that cannot be downloaded again — mods can, Java can, a modpack can, but a world that is gone is gone.",
        sections = listOf(
            HelpSectionText(
                heading = "Where backups live",
                lines = listOf(
                    "Select the instance on the Launch page → “Version settings” → “Saves”: worlds are listed above (icon, last played, size) and backups below.",
                    "A backup is a zip under platypus/saves-backup/ in the game folder. It stores the world folder itself, with no extra layer named after the world.",
                    "Restoring does not overwrite a world of the same name by default: it offers a new name, or you tick “Overwrite it” explicitly. Deleting a world backs it up first.",
                ),
            ),
            HelpSectionText(
                heading = "Automatic backups",
                lines = listOf(
                    "On by default: after every clean exit the launcher decides per world whether to back it up, defaulting to one every 24 hours with 5 kept.",
                    "Only exit code 0 counts. A crash may leave the world files half written, and a zip made then could be half a world.",
                    "Interval and count live under “Settings → Saves” and only take effect after pressing “Save” at the bottom of that page.",
                ),
            ),
            HelpSectionText(
                heading = "Moving to another machine, sending to a friend",
                lines = listOf(
                    "One world: press “Back up” next to it in version settings, then find that zip in the backup list and copy it away.",
                    "A whole instance: “Export modpack” in version settings bundles mods, config and resource packs. By default it does not include saves.",
                    "On the new machine: drop the zip into the saves folder and import it, or copy the whole instance folder across.",
                ),
            ),
        ),
    ),
    HelpChapterText(
        id = "problem",
        label = "Something is wrong",
        title = "It will not start, it will not connect, it looks off",
        intro = "Read what the screen says first. This launcher's rule is that failures state their reason, and the vast majority of problems are already explained there.",
        sections = listOf(
            HelpSectionText(
                heading = "Find it by symptom",
                lines = listOf(
                    "Pressed Launch and nothing happened: most likely no instance selected, or the game folder row is empty.",
                    "It flashes and quits: read the first line of the crash report. Usually the Java version (17 or newer from 1.17 on) or too little memory.",
                    "Stuck on “Downloading” for ages: switch the download source to “Prefer domestic mirrors” under “Settings → Download” and retry.",
                    "Chinese text shows as boxes or mojibake: the launcher already forces UTF-8 for logs; in game you need a Chinese font resource pack.",
                    "The server will not start: check the port pre-check message first — usually an earlier server that was not shut down still holds it.",
                ),
            ),
            HelpSectionText(
                heading = "How to report a problem",
                lines = listOf(
                    "The crash report has a copy button, and what it copies is the complete report — far better than a screenshot.",
                    "Three things are enough: what you did, what you expected, what actually happened.",
                    "“More → Diagnostics” has a one-click export: environment, Java, instances and recent logs, packed into a zip.",
                ),
            ),
            HelpSectionText(
                heading = "What this version does not have",
                lines = listOf(
                    "The Android app cannot actually launch the game yet (the graphics translation layer needs real devices, and that work is paused).",
                    "No cloud save sync, no scheduled backups (only the one after exit), no whole-folder archiving.",
                    "Auto-update never installs by itself; it only gives you the download link.",
                ),
            ),
            HelpSectionText(
                heading = "Checking where it keeps things",
                lines = listOf(
                    "Every setting lives under platypus/ in the game folder: the account list, the instance list and the settings all sit there — deleting it resets everything.",
                    "The auth jar (authlib-injector) and the Terracotta program live there too, and only appear once installed.",
                    "To get rid of what a feature left behind, delete its subfolder — the launcher recreates it the next time it is needed.",
                ),
            ),
        ),
    ),
)
