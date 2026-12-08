package io.github.huang404yan.platypus.core.engine.search

/**
 * 一条「中文叫法 → Modrinth 上真能搜到的关键词」的对照。
 *
 * [en] 一律写 Modrinth 搜索框里能直接出结果的词（slug 或通用英文名），不写项目全名：
 * 用户点一下就是要能搜到东西，搜不到等于没帮上忙。
 */
data class SearchTerm(
    val zh: String,
    val en: String,
    val kind: Kind = Kind.ANY,
) {

    /** 这个中文叫法属于哪一类内容，用来按当前页面过滤。 */
    enum class Kind(val label: String) {
        MOD("模组"),
        SHADER("光影"),
        RESOURCE_PACK("资源包"),
        DATAPACK("数据包"),
        MODPACK("整合包"),
        ANY("通用"),
    }
}

/**
 * 中文关键词 → 英文搜索词。
 *
 * 为什么需要它：Modrinth 的 `/search?query=` 只做拉丁字母的全文匹配，
 * 传中文过去不会报错，只会安静地返回空列表 —— 用户看到的现象是「搜什么都搜不到」，
 * 而不是「不支持中文」。这里的办法是让中文查询在**发出请求之前**就换成英文：
 *
 * 1. [searchWord] 是三个搜索入口唯一该调用的那个：中文进来，英文出去，用户一步就看到结果；
 * 2. [translate] 是 [searchWord] 背后的匹配规则，也可以单独用来查「这个词能翻成什么」；
 * 3. [popular] 在用户还没想好搜什么时，直接给几个当下热门的英文词。
 *
 * 不做「先列一堆英文候选、让用户点一下再搜」的中间态：那一步用户不点就没有结果，
 * 等于把词库该干的活又推回给人。词典只收「中文社区常用的叫法」，不追求全覆盖 ——
 * 覆盖不到时 [searchWord] 返回 null，调用方据此不发请求，界面提示换英文或反馈补词，
 * 那句说明写在 [modrinthNote] 里。
 */
object SearchKeywords {

    /**
     * 中文查询搜不到东西时的那句说明，三处搜索入口共用，避免各写各的。
     *
     * 措辞的前提是「词库里没有这个词」：词库有的已经自动翻成英文搜过了，
     * 还来这一句就只剩两种可能 —— 库里没这个名字，或者这个英文词本身在 Modrinth 上没有。
     */
    const val modrinthNote: String =
        "Modrinth 只认英文名或 slug。词库里没有这个中文叫法，" +
            "换成英文名再搜，或者去仓库提一条，我们把它加进词库。"

    /**
     * 词典。
     *
     * 排序无意义（[translate] 会按匹配长度重排）；同一中文叫法可以有多条英文候选，
     * 命中时按出现顺序给出，第一条最可能搜到东西。
     */
    val all: List<SearchTerm> = listOf(
        // —— 优化与性能（问得最多的一类）——
        SearchTerm("钠", "sodium", SearchTerm.Kind.MOD),
        SearchTerm("钠扩展", "sodium-extra", SearchTerm.Kind.MOD),
        SearchTerm("钠附属", "sodium-extra", SearchTerm.Kind.MOD),
        SearchTerm("锂", "lithium", SearchTerm.Kind.MOD),
        SearchTerm("星光", "starlight", SearchTerm.Kind.MOD),
        SearchTerm("磷", "phosphor", SearchTerm.Kind.MOD),
        SearchTerm("实体剔除", "entityculling", SearchTerm.Kind.MOD),
        SearchTerm("实体渲染优化", "entityculling", SearchTerm.Kind.MOD),
        SearchTerm("内存优化", "ferrite-core", SearchTerm.Kind.MOD),
        SearchTerm("区块优化", "c2me-fabric", SearchTerm.Kind.MOD),
        SearchTerm("网络优化", "krypton", SearchTerm.Kind.MOD),
        SearchTerm("启动优化", "modernfix", SearchTerm.Kind.MOD),
        SearchTerm("动态光源", "lambdynamiclights", SearchTerm.Kind.MOD),
        SearchTerm("光影加载器", "iris", SearchTerm.Kind.MOD),
        SearchTerm("铱", "iris", SearchTerm.Kind.MOD),
        SearchTerm("高清修复", "optifine", SearchTerm.Kind.MOD),
        SearchTerm("内嵌副手", "embeddium", SearchTerm.Kind.MOD),
        SearchTerm("遥远地平线", "distanthorizons", SearchTerm.Kind.MOD),
        SearchTerm("内存泄漏修复", "memoryleakfix", SearchTerm.Kind.MOD),
        SearchTerm("经验球合并", "clumps", SearchTerm.Kind.MOD),
        SearchTerm("快速加载", "fastload", SearchTerm.Kind.MOD),
        SearchTerm("加速启动", "lazydfu", SearchTerm.Kind.MOD),
        SearchTerm("区块预生成", "chunky", SearchTerm.Kind.MOD),
        SearchTerm("连接纹理", "continuity", SearchTerm.Kind.MOD),
        SearchTerm("着色器兼容", "indium", SearchTerm.Kind.MOD),
        SearchTerm("钠选项", "reeses-sodium-options", SearchTerm.Kind.MOD),

        SearchTerm("铁氧体核心", "ferrite-core", SearchTerm.Kind.MOD),
        SearchTerm("铁氧体", "ferrite-core", SearchTerm.Kind.MOD),
        SearchTerm("实体纹理特性", "entitytexturefeatures", SearchTerm.Kind.MOD),
        SearchTerm("实体模型特性", "entity-model-features", SearchTerm.Kind.MOD),
        SearchTerm("动画不够", "not-enough-animations", SearchTerm.Kind.MOD),
        SearchTerm("3d皮肤层", "3dskinlayers", SearchTerm.Kind.MOD),
        SearchTerm("壁虎库", "geckolib", SearchTerm.Kind.MOD),
        SearchTerm("更多剔除", "moreculling", SearchTerm.Kind.MOD),
        SearchTerm("变焦", "zoomify", SearchTerm.Kind.MOD),
        SearchTerm("动态帧率", "dynamic-fps", SearchTerm.Kind.MOD),
        SearchTerm("并发区块", "c2me-fabric", SearchTerm.Kind.MOD),
        SearchTerm("模型修复", "modelfix", SearchTerm.Kind.MOD),
        SearchTerm("又一个配置库", "yacl", SearchTerm.Kind.MOD),
        SearchTerm("语言重载", "language-reload", SearchTerm.Kind.MOD),
        SearchTerm("月光库", "moonlight", SearchTerm.Kind.MOD),
        SearchTerm("地形混合", "terrablender", SearchTerm.Kind.MOD),
        SearchTerm("调试修复", "debugify", SearchTerm.Kind.MOD),
        SearchTerm("方块实体增强", "ebe", SearchTerm.Kind.MOD),
        SearchTerm("更好的方块实体", "better-block-entities", SearchTerm.Kind.MOD),
        SearchTerm("连接纹理融合", "fusion-connected-textures", SearchTerm.Kind.MOD),

        // —— 界面与体验 ——
        SearchTerm("小地图", "xaeros-minimap", SearchTerm.Kind.MOD),
        SearchTerm("旅行地图", "journeymap", SearchTerm.Kind.MOD),
        SearchTerm("模组菜单", "modmenu", SearchTerm.Kind.MOD),
        SearchTerm("模组列表", "modmenu", SearchTerm.Kind.MOD),
        SearchTerm("物品管理器", "jei", SearchTerm.Kind.MOD),
        SearchTerm("配方查看", "jei", SearchTerm.Kind.MOD),
        SearchTerm("配方管理", "rei", SearchTerm.Kind.MOD),
        SearchTerm("第一人称模型", "first-person-model", SearchTerm.Kind.MOD),
        SearchTerm("血量显示", "torohealth-damage-indicators-updated", SearchTerm.Kind.MOD),
        SearchTerm("护甲显示", "armor-hud", SearchTerm.Kind.MOD),
        SearchTerm("物品信息显示", "jade", SearchTerm.Kind.MOD),
        SearchTerm("提示框", "jade", SearchTerm.Kind.MOD),
        SearchTerm("苹果皮", "appleskin", SearchTerm.Kind.MOD),
        SearchTerm("饥饿显示", "appleskin", SearchTerm.Kind.MOD),
        SearchTerm("苹果皮显示", "appleskin", SearchTerm.Kind.MOD),
        SearchTerm("物品管理器2", "emi", SearchTerm.Kind.MOD),
        SearchTerm("方块信息", "wthit", SearchTerm.Kind.MOD),
        SearchTerm("小地图世界地图", "xaeros-world-map", SearchTerm.Kind.MOD),
        SearchTerm("世界地图", "xaeros-world-map", SearchTerm.Kind.MOD),
        SearchTerm("迷你hud", "minihud", SearchTerm.Kind.MOD),
        SearchTerm("f3 信息", "betterf3", SearchTerm.Kind.MOD),
        SearchTerm("按键冲突", "controlling", SearchTerm.Kind.MOD),
        SearchTerm("鼠标优化", "mouse-tweaks", SearchTerm.Kind.MOD),
        SearchTerm("平滑滚动", "smooth-scroll", SearchTerm.Kind.MOD),

        SearchTerm("禁止聊天举报", "no-chat-reports", SearchTerm.Kind.MOD),
        SearchTerm("聊天头像", "chat-heads", SearchTerm.Kind.MOD),
        SearchTerm("聊天补丁", "chatpatches", SearchTerm.Kind.MOD),
        SearchTerm("更多聊天记录", "morechathistory", SearchTerm.Kind.MOD),
        SearchTerm("潜影盒提示", "shulkerboxtooltip", SearchTerm.Kind.MOD),
        SearchTerm("血条", "neat", SearchTerm.Kind.MOD),
        SearchTerm("简洁血条", "neat", SearchTerm.Kind.MOD),
        SearchTerm("伤害指示器", "torohealth-damage-indicators-updated", SearchTerm.Kind.MOD),
        SearchTerm("伤害显示", "torohealth-damage-indicators-updated", SearchTerm.Kind.MOD),
        SearchTerm("物品栏hud", "inventoryhudplus", SearchTerm.Kind.MOD),
        SearchTerm("物品高亮", "item-highlighter", SearchTerm.Kind.MOD),
        SearchTerm("状态效果栏", "status-effect-bars", SearchTerm.Kind.MOD),
        SearchTerm("进度奖章", "advancement-plaques", SearchTerm.Kind.MOD),
        SearchTerm("快速退出", "fastquit", SearchTerm.Kind.MOD),
        SearchTerm("传奇提示", "legendary-tooltips", SearchTerm.Kind.MOD),
        SearchTerm("更好的坐骑hud", "better-mount-hud", SearchTerm.Kind.MOD),
        SearchTerm("更好的f3", "betterf3", SearchTerm.Kind.MOD),
        SearchTerm("花哨菜单", "fancymenu", SearchTerm.Kind.MOD),
        SearchTerm("精致菜单", "fancymenu", SearchTerm.Kind.MOD),
        SearchTerm("资源包警告", "no-resource-pack-warnings", SearchTerm.Kind.MOD),
        SearchTerm("移除重载画面", "rrls", SearchTerm.Kind.MOD),
        SearchTerm("垃圾桶槽位", "trashslot", SearchTerm.Kind.MOD),
        SearchTerm("快速滚动", "fast-scrolling", SearchTerm.Kind.MOD),
        SearchTerm("客户端整理", "clientsort", SearchTerm.Kind.MOD),

        // —— 内容向大型模组 ——
        SearchTerm("机械动力", "create", SearchTerm.Kind.MOD),
        SearchTerm("应用能源", "ae2", SearchTerm.Kind.MOD),
        SearchTerm("应用能源2", "ae2", SearchTerm.Kind.MOD),
        SearchTerm("植物魔法", "botania", SearchTerm.Kind.MOD),
        SearchTerm("暮色森林", "twilight-forest", SearchTerm.Kind.MOD),
        SearchTerm("冰与火", "ice-and-fire-dragons", SearchTerm.Kind.MOD),
        SearchTerm("通用机械", "mekanism", SearchTerm.Kind.MOD),
        SearchTerm("沉浸工程", "immersiveengineering", SearchTerm.Kind.MOD),
        SearchTerm("匠魂", "tinkers-construct", SearchTerm.Kind.MOD),
        SearchTerm("匠魂3", "tinkers-construct", SearchTerm.Kind.MOD),
        SearchTerm("农夫乐事", "farmers-delight", SearchTerm.Kind.MOD),
        SearchTerm("夸克", "quark", SearchTerm.Kind.MOD),
        SearchTerm("更好战斗", "better-combat", SearchTerm.Kind.MOD),
        SearchTerm("史诗战斗", "epic-fight", SearchTerm.Kind.MOD),
        SearchTerm("动作战斗", "epic-fight", SearchTerm.Kind.MOD),
        SearchTerm("链锯剑", "epic-fight", SearchTerm.Kind.MOD),
        SearchTerm("饰品", "curios", SearchTerm.Kind.MOD),
        SearchTerm("饰品栏", "curios", SearchTerm.Kind.MOD),
        SearchTerm("帕秋莉手册", "patchouli", SearchTerm.Kind.MOD),
        SearchTerm("手册", "patchouli", SearchTerm.Kind.MOD),
        SearchTerm("村民繁殖", "guard-villagers", SearchTerm.Kind.MOD),
        SearchTerm("末地扩展", "enderscape", SearchTerm.Kind.MOD),

        SearchTerm("灾变", "l_enders-cataclysm", SearchTerm.Kind.MOD),
        SearchTerm("莫兹的生物", "mowzies-mobs", SearchTerm.Kind.MOD),
        SearchTerm("友与敌", "friends-and-foes", SearchTerm.Kind.MOD),

        // —— 存储与物流 ——
        SearchTerm("精致存储", "refined-storage", SearchTerm.Kind.MOD),
        SearchTerm("存储抽屉", "storagedrawers", SearchTerm.Kind.MOD),
        SearchTerm("抽屉", "storagedrawers", SearchTerm.Kind.MOD),
        SearchTerm("精致背包", "sophisticated-backpacks", SearchTerm.Kind.MOD),
        SearchTerm("背包", "sophisticated-backpacks", SearchTerm.Kind.MOD),
        SearchTerm("精致存储箱", "sophisticated-storage", SearchTerm.Kind.MOD),
        SearchTerm("铁箱子", "ironchests", SearchTerm.Kind.MOD),
        SearchTerm("功能存储", "functional-storage", SearchTerm.Kind.MOD),
        SearchTerm("终端", "refined-storage", SearchTerm.Kind.MOD),

        // —— 科技与魔法 ——
        SearchTerm("热力膨胀", "thermal-expansion", SearchTerm.Kind.MOD),
        SearchTerm("工业先锋", "industrial-foregoing", SearchTerm.Kind.MOD),
        SearchTerm("末影接口", "enderio", SearchTerm.Kind.MOD),
        SearchTerm("新星魔法", "ars-nouveau", SearchTerm.Kind.MOD),
        SearchTerm("血魔法", "blood-magic", SearchTerm.Kind.MOD),
        SearchTerm("秘术", "occultism", SearchTerm.Kind.MOD),
        SearchTerm("机械动力附属", "createaddition", SearchTerm.Kind.MOD),

        SearchTerm("格雷科技现代", "gregtechceu-modern", SearchTerm.Kind.MOD),
        SearchTerm("工业经典", "ic2classic", SearchTerm.Kind.MOD),
        SearchTerm("机械动力大炮", "create-big-cannons", SearchTerm.Kind.MOD),
        SearchTerm("机械动力连通", "create-connected", SearchTerm.Kind.MOD),
        SearchTerm("柴油发电机", "create-diesel-generators", SearchTerm.Kind.MOD),
        SearchTerm("附魔工业", "create-enchantment-industry", SearchTerm.Kind.MOD),
        SearchTerm("机械动力装饰", "create-deco", SearchTerm.Kind.MOD),

        // —— 冒险与生物 ——
        SearchTerm("更多生物", "alexs-mobs", SearchTerm.Kind.MOD),
        SearchTerm("亚历克斯生物", "alexs-mobs", SearchTerm.Kind.MOD),
        SearchTerm("深层世界", "the-undergarden", SearchTerm.Kind.MOD),
        SearchTerm("地形生成", "terralith", SearchTerm.Kind.MOD),
        SearchTerm("起源", "origins", SearchTerm.Kind.MOD),
        SearchTerm("简单剑", "simply-swords", SearchTerm.Kind.MOD),

        SearchTerm("亚历克斯的洞穴", "alexs-caves", SearchTerm.Kind.MOD),
        SearchTerm("博物学家", "naturalist", SearchTerm.Kind.MOD),
        SearchTerm("更多生物变种", "more-mob-variants", SearchTerm.Kind.MOD),
        SearchTerm("苦力怕改版", "creeper-overhaul", SearchTerm.Kind.MOD),
        SearchTerm("末影人改版", "enderman-overhaul", SearchTerm.Kind.MOD),
        SearchTerm("更深更暗", "deeperdarker", SearchTerm.Kind.MOD),

        // —— 生活质量 ——
        SearchTerm("创世神", "worldedit", SearchTerm.Kind.MOD),
        SearchTerm("世界编辑", "worldedit", SearchTerm.Kind.MOD),
        SearchTerm("投影", "litematica", SearchTerm.Kind.MOD),
        SearchTerm("建筑小工具", "effortless-building-gadgets", SearchTerm.Kind.MOD),
        SearchTerm("轻松建造", "effortless-building", SearchTerm.Kind.MOD),
        SearchTerm("砍树", "fallingtree", SearchTerm.Kind.MOD),
        SearchTerm("一键砍树", "fallingtree", SearchTerm.Kind.MOD),

        SearchTerm("读书架", "bookshelf-lib", SearchTerm.Kind.MOD),
        SearchTerm("简单帽子", "simple-hats", SearchTerm.Kind.MOD),
        SearchTerm("坐", "bl4cks-sit", SearchTerm.Kind.MOD),
        SearchTerm("坐下", "bl4cks-sit", SearchTerm.Kind.MOD),
        SearchTerm("爬行", "crawl", SearchTerm.Kind.MOD),
        SearchTerm("爬", "crawl", SearchTerm.Kind.MOD),
        SearchTerm("双开门", "double-doors", SearchTerm.Kind.MOD),
        SearchTerm("快速搭桥", "bridging-mod", SearchTerm.Kind.MOD),
        SearchTerm("跳过栅栏", "jump-over-fences", SearchTerm.Kind.MOD),
        SearchTerm("平滑交换", "smooth-swapping", SearchTerm.Kind.MOD),
        SearchTerm("物品边框", "item-borders", SearchTerm.Kind.MOD),
        SearchTerm("附魔灌注器", "enchanting-infuser", SearchTerm.Kind.MOD),
        SearchTerm("攻击指示器", "enhanced-attack-indicator", SearchTerm.Kind.MOD),
        SearchTerm("战斗翻滚", "combat-roll", SearchTerm.Kind.MOD),
        SearchTerm("巨型火把", "magnum-torch", SearchTerm.Kind.MOD),
        SearchTerm("鞘翅栏位", "elytra-slot", SearchTerm.Kind.MOD),
        SearchTerm("连锁挖掘", "vein-mining", SearchTerm.Kind.MOD),
        SearchTerm("工具属性", "tool-stats", SearchTerm.Kind.MOD),
        SearchTerm("再雕琢", "rechiseled", SearchTerm.Kind.MOD),
        SearchTerm("更好的床", "better-beds", SearchTerm.Kind.MOD),
        SearchTerm("铁熔炉", "iron-furnaces", SearchTerm.Kind.MOD),
        SearchTerm("墓碑", "gravestone-mod", SearchTerm.Kind.MOD),
        SearchTerm("拾取提示", "pick-up-notifier", SearchTerm.Kind.MOD),
        SearchTerm("更好的考古", "better-archeology", SearchTerm.Kind.MOD),

        // —— 科技与魔法（老牌大模组，中文叫法对不上英文名）——
        SearchTerm("工业时代2", "industrial-craft", SearchTerm.Kind.MOD),
        SearchTerm("工业2", "industrial-craft", SearchTerm.Kind.MOD),
        SearchTerm("工业模组", "industrial-craft", SearchTerm.Kind.MOD),
        SearchTerm("格雷科技", "gregtechceu-modern", SearchTerm.Kind.MOD),
        SearchTerm("等价交换", "projecte", SearchTerm.Kind.MOD),
        SearchTerm("转换桌", "projecte", SearchTerm.Kind.MOD),
        SearchTerm("龙之研究", "draconic-evolution", SearchTerm.Kind.MOD),
        SearchTerm("龙研", "draconic-evolution", SearchTerm.Kind.MOD),
        SearchTerm("星辉魔法", "astral-sorcery", SearchTerm.Kind.MOD),
        SearchTerm("星空", "ad-astra", SearchTerm.Kind.MOD),
        SearchTerm("宇航", "ad-astra", SearchTerm.Kind.MOD),

        // —— 冒险、地牢与地形 ——
        SearchTerm("超多生物群系", "biomes-o-plenty", SearchTerm.Kind.MOD),
        SearchTerm("更多生物群系", "biomes-o-plenty", SearchTerm.Kind.MOD),
        SearchTerm("你将要去的地方", "biomesyougo", SearchTerm.Kind.MOD),
        SearchTerm("byg", "biomesyougo", SearchTerm.Kind.MOD),
        SearchTerm("更好的地牢", "yungs-better-dungeons", SearchTerm.Kind.MOD),
        SearchTerm("地牢生成", "when-dungeons-arise", SearchTerm.Kind.MOD),
        SearchTerm("结构生成", "structory", SearchTerm.Kind.MOD),
        SearchTerm("遗迹", "structory", SearchTerm.Kind.MOD),

        SearchTerm("村民名字", "villager-names-serilum", SearchTerm.Kind.MOD),
        SearchTerm("更好村庄", "ct-overhaul-village", SearchTerm.Kind.MOD),
        SearchTerm("探险家罗盘", "explorers-compass", SearchTerm.Kind.MOD),
        SearchTerm("村庄与掠夺", "villages-and-pillages", SearchTerm.Kind.MOD),
        SearchTerm("灾厄入侵", "illager-invasion", SearchTerm.Kind.MOD),
        SearchTerm("交易站", "trading-post", SearchTerm.Kind.MOD),
        SearchTerm("塔楼", "structory-towers", SearchTerm.Kind.MOD),
        SearchTerm("地理生成", "geophilic", SearchTerm.Kind.MOD),
        SearchTerm("失落城市", "the-lost-cities", SearchTerm.Kind.MOD),
        SearchTerm("更好的末地", "betterend", SearchTerm.Kind.MOD),
        SearchTerm("更好的下界", "betternether", SearchTerm.Kind.MOD),
        SearchTerm("未探索之地", "regions-unexplored", SearchTerm.Kind.MOD),

        // —— 装备、背包与生活 ——
        SearchTerm("传送石碑", "waystones", SearchTerm.Kind.MOD),
        SearchTerm("传送点", "waystones", SearchTerm.Kind.MOD),
        SearchTerm("自然罗盘", "natures-compass", SearchTerm.Kind.MOD),
        SearchTerm("生物罗盘", "natures-compass", SearchTerm.Kind.MOD),
        SearchTerm("时间之瓶", "time-in-a-bottle", SearchTerm.Kind.MOD),
        SearchTerm("旅行者背包", "travelersbackpack", SearchTerm.Kind.MOD),
        SearchTerm("末影存储", "enderstorage", SearchTerm.Kind.MOD),
        SearchTerm("末影箱升级", "enderstorage", SearchTerm.Kind.MOD),
        SearchTerm("附魔描述", "enchantment-descriptions", SearchTerm.Kind.MOD),
        SearchTerm("附魔说明", "enchantment-descriptions", SearchTerm.Kind.MOD),
        SearchTerm("更多附魔", "apotheosis", SearchTerm.Kind.MOD),
        SearchTerm("神秘农业", "mystical-agriculture", SearchTerm.Kind.MOD),
        SearchTerm("潘马斯", "pams-harvestcraft", SearchTerm.Kind.MOD),
        SearchTerm("农场物语", "pams-harvestcraft", SearchTerm.Kind.MOD),
        SearchTerm("烹饪", "cooking-for-blockheads", SearchTerm.Kind.MOD),
        SearchTerm("自动农场", "smart-farming", SearchTerm.Kind.MOD),
        SearchTerm("耐久显示", "durability-viewer-updated", SearchTerm.Kind.MOD),
        SearchTerm("全亮度", "gamma-utils", SearchTerm.Kind.MOD),
        SearchTerm("自动钓鱼", "x-plus-autofish", SearchTerm.Kind.MOD),
        SearchTerm("砍树辅助", "fallingtree", SearchTerm.Kind.MOD),
        SearchTerm("进度扩展", "better-advancements", SearchTerm.Kind.MOD),
        SearchTerm("任务书", "ftb-quests", SearchTerm.Kind.MOD),
        SearchTerm("背包整理", "inventory-sorter-configurable", SearchTerm.Kind.MOD),
        SearchTerm("自动整理", "inventory-profiles-next", SearchTerm.Kind.MOD),
        SearchTerm("漏斗过滤", "hopper-filter", SearchTerm.Kind.MOD),
        SearchTerm("机械动力航空", "create-aeronautics", SearchTerm.Kind.MOD),
        SearchTerm("机械动力火车", "create-steam-n-rails", SearchTerm.Kind.MOD),

        SearchTerm("宁静季节", "serene-seasons", SearchTerm.Kind.MOD),
        SearchTerm("动物食槽", "animal_feeding_trough", SearchTerm.Kind.MOD),
        SearchTerm("自动钓鱼升级", "x-plus-autofish", SearchTerm.Kind.MOD),
        SearchTerm("背包整理可配置", "inventory-sorter-configurable", SearchTerm.Kind.MOD),

        // —— 音效与氛围 ——
        SearchTerm("声音物理", "sound-physics-remastered", SearchTerm.Kind.MOD),
        SearchTerm("脚步声", "presence-footsteps", SearchTerm.Kind.MOD),
        SearchTerm("环境音效", "ambientsounds", SearchTerm.Kind.MOD),
        SearchTerm("洞穴音效", "ambientsounds", SearchTerm.Kind.MOD),
        SearchTerm("披风", "capes", SearchTerm.Kind.MOD),
        SearchTerm("聊天改善", "chattweaks", SearchTerm.Kind.MOD),

        SearchTerm("披风提供者", "cape-provider", SearchTerm.Kind.MOD),
        SearchTerm("表情工艺", "emotecraft", SearchTerm.Kind.MOD),
        SearchTerm("玩家动作", "playeranimator", SearchTerm.Kind.MOD),
        SearchTerm("相机大修", "cameraoverhaul", SearchTerm.Kind.MOD),
        SearchTerm("滴水声", "dripsounds", SearchTerm.Kind.MOD),
        SearchTerm("洞穴尘埃", "cave-dust", SearchTerm.Kind.MOD),
        SearchTerm("动态环境", "dynamicsurroundingsfabric", SearchTerm.Kind.MOD),

        // —— 服务器与多人 ——
        SearchTerm("语音聊天", "simple-voice-chat", SearchTerm.Kind.MOD),
        SearchTerm("权限管理", "luckperms", SearchTerm.Kind.MOD),

        SearchTerm("局域网开放", "mcwifipnp", SearchTerm.Kind.MOD),
        SearchTerm("公开队伍与领地", "open-parties-and-claims", SearchTerm.Kind.MOD),
        // —— 前置与开发 ——
        SearchTerm("前置", "fabric-api", SearchTerm.Kind.MOD),
        SearchTerm("模组前置", "fabric-api", SearchTerm.Kind.MOD),
        SearchTerm("皮肤", "skinshuffle", SearchTerm.Kind.MOD),
        SearchTerm("宝可梦", "cobblemon", SearchTerm.Kind.MOD),
        SearchTerm("依赖库", "fabric-api", SearchTerm.Kind.MOD),
        SearchTerm("客户端api", "fabric-api", SearchTerm.Kind.MOD),
        SearchTerm("配置库", "cloth-config", SearchTerm.Kind.MOD),

        // —— 光影 ——
        SearchTerm("互补", "complementary-reimagined", SearchTerm.Kind.SHADER),
        SearchTerm("互补光影", "complementary-reimagined", SearchTerm.Kind.SHADER),
        SearchTerm("重想体素", "rethinking-voxels", SearchTerm.Kind.SHADER),
        SearchTerm("体素光影", "rethinking-voxels", SearchTerm.Kind.SHADER),
        SearchTerm("光子", "photon-shader", SearchTerm.Kind.SHADER),
        SearchTerm("光子光影", "photon-shader", SearchTerm.Kind.SHADER),
        SearchTerm("极速光影", "makeup-ultra-fast-shaders", SearchTerm.Kind.SHADER),
        SearchTerm("轻量光影", "makeup-ultra-fast-shaders", SearchTerm.Kind.SHADER),
        SearchTerm("香草增强", "vanilla-plus-shader", SearchTerm.Kind.SHADER),
        SearchTerm("原版增强", "vanilla-plus-shader", SearchTerm.Kind.SHADER),
        // SEUS 系列在 Modrinth 上没有可检索的工程：seus / seus-shaders / seus-renewed /
        // seus-renewed-shaders 四个都实测过，hits 全空。不放一个点了什么都搜不到的候选。
        SearchTerm("光影", "shaders", SearchTerm.Kind.SHADER),
        SearchTerm("互补重想", "complementary-reimagined", SearchTerm.Kind.SHADER),
        SearchTerm("bsl", "bsl-shaders", SearchTerm.Kind.SHADER),
        SearchTerm("bsl光影", "bsl-shaders", SearchTerm.Kind.SHADER),
        SearchTerm("卡帕光影", "kappa-shader", SearchTerm.Kind.SHADER),
        SearchTerm("sildur光影", "sildurs-vibrant-shaders", SearchTerm.Kind.SHADER),
        SearchTerm("鲜艳光影", "sildurs-vibrant-shaders", SearchTerm.Kind.SHADER),

        SearchTerm("互补无界", "complementary-unbound", SearchTerm.Kind.SHADER),
        SearchTerm("无界光影", "complementary-unbound", SearchTerm.Kind.SHADER),
        SearchTerm("索拉斯", "solas-shader", SearchTerm.Kind.SHADER),
        SearchTerm("极乐光影", "bliss-shader", SearchTerm.Kind.SHADER),
        SearchTerm("疯狂光影", "insanity-shader", SearchTerm.Kind.SHADER),
        SearchTerm("迷你光影", "miniature-shader", SearchTerm.Kind.SHADER),
        SearchTerm("粉彩光影", "pastel-shaders", SearchTerm.Kind.SHADER),
        SearchTerm("怀旧光影", "nostalgia-shader", SearchTerm.Kind.SHADER),
        SearchTerm("土豆光影", "potato-shaders", SearchTerm.Kind.SHADER),
        SearchTerm("超级原版", "super-duper-vanilla", SearchTerm.Kind.SHADER),

        // —— 资源包 ——
        SearchTerm("忠实", "faithful-64x", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("原味素材", "faithful-64x", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("动画材质", "fresh-animations", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("动态材质", "fresh-animations", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("更好的树叶", "better-leaves", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("树叶", "better-leaves", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("低配材质", "stay-true-x-better-ores-3d", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("极简材质", "bare-bones", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("十六倍材质", "modern-mizunos", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("水野材质", "modern-mizunos", SearchTerm.Kind.RESOURCE_PACK),

        SearchTerm("低火焰", "low-on-fire", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("更快的草", "fast-better-grass", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("全亮材质", "fullbright-ub", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("动画扩展", "fresh-animations-extensions", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("绚丽天空", "dramatic-skys", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("发光矿石", "new-glowing-ores", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("原版修复", "programmer-art-fix", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("忠实32", "faithful-32x", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("忠实64", "faithful-64x", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("默认深色", "default-dark-mode", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("附魔描边", "glowing-glints", SearchTerm.Kind.RESOURCE_PACK),
        SearchTerm("附魔图标", "enchant-icons-countxd", SearchTerm.Kind.RESOURCE_PACK),

        // —— 数据包 ——
        // 数据包的中文叫法比资源包更集中：说「泰拉」基本就指 Terralith。
        // 这几条的 slug 都用 /search?facets=project_type:datapack 实测过能出结果。
        SearchTerm("泰拉瑞斯", "terralith", SearchTerm.Kind.DATAPACK),
        SearchTerm("地形重做", "terralith", SearchTerm.Kind.DATAPACK),
        SearchTerm("地下城酒馆", "dungeons-and-taverns", SearchTerm.Kind.DATAPACK),
        SearchTerm("地牢酒馆", "dungeons-and-taverns", SearchTerm.Kind.DATAPACK),
        SearchTerm("连锁挖矿", "veinminer", SearchTerm.Kind.DATAPACK),
        SearchTerm("连锁采集", "veinminer", SearchTerm.Kind.DATAPACK),
        SearchTerm("地壳", "tectonic", SearchTerm.Kind.DATAPACK),
        SearchTerm("放大世界", "amplified-nether", SearchTerm.Kind.DATAPACK),
        SearchTerm("下界放大", "amplified-nether", SearchTerm.Kind.DATAPACK),
        SearchTerm("虚无之地", "nullscape", SearchTerm.Kind.DATAPACK),
        SearchTerm("城镇与塔楼", "towns-and-towers", SearchTerm.Kind.DATAPACK),
        SearchTerm("探索", "explorify", SearchTerm.Kind.DATAPACK),
        SearchTerm("生成动画", "spawn-animations", SearchTerm.Kind.DATAPACK),
        SearchTerm("真结局", "true-ending", SearchTerm.Kind.DATAPACK),
        SearchTerm("炉火", "hearths", SearchTerm.Kind.DATAPACK),
        SearchTerm("结构塔楼", "structory-towers", SearchTerm.Kind.DATAPACK),
        SearchTerm("数据包", "datapack", SearchTerm.Kind.DATAPACK),

        // —— 整合包 ——
        SearchTerm("空岛", "skyblock", SearchTerm.Kind.MODPACK),
        SearchTerm("科技整合包", "tech", SearchTerm.Kind.MODPACK),
        SearchTerm("冒险整合包", "adventure", SearchTerm.Kind.MODPACK),
        SearchTerm("空岛整合包", "skyblock", SearchTerm.Kind.MODPACK),
        SearchTerm("整合包", "modpack", SearchTerm.Kind.MODPACK),
        SearchTerm("rpg整合包", "rpg", SearchTerm.Kind.MODPACK),
        SearchTerm("角色扮演整合包", "rpg", SearchTerm.Kind.MODPACK),

        SearchTerm("极致优化", "fabulously-optimized", SearchTerm.Kind.MODPACK),
        SearchTerm("宝可梦整合", "cobblemon-fabric", SearchTerm.Kind.MODPACK),
        SearchTerm("更好的mc", "better-mc-fabric-bmc2", SearchTerm.Kind.MODPACK),
        SearchTerm("原版完美", "vanilla-perfected", SearchTerm.Kind.MODPACK),
        SearchTerm("像素宝可梦", "the-pixelmon-modpack", SearchTerm.Kind.MODPACK),
        SearchTerm("空岛增强", "skyblock-enhanced", SearchTerm.Kind.MODPACK),
        SearchTerm("后室", "backroomsff", SearchTerm.Kind.MODPACK),
        SearchTerm("恐怖洞穴", "cave-horror-project-modpack", SearchTerm.Kind.MODPACK),
    )

    /**
     * 这条查询是不是「中文里可能夹着数字」而不是「已经写了英文」。
     *
     * 判据是「有 CJK 且一个拉丁字母都没有」。数字刻意不算拉丁字母：社区里最常见的叫法
     * 本身就带编号 ——「工业2」「匠魂3」「应用能源2」，这类查询原样发出去必定为空，很冤。
     * 标点同理（「钠？！」应当当纯中文）。反过来「sodium 钠」算已经写了英文：
     * 那一串里有人类给的拉丁字母，原样发出去 Modrinth 自己会挑，不必替它翻。
     */
    fun looksCjk(query: String): Boolean {
        var hasCjk = false
        for (ch in query) {
            when {
                ch in 'a'..'z' || ch in 'A'..'Z' -> return false
                isCjk(ch) -> hasCjk = true
            }
        }
        return hasCjk
    }

    /**
     * 用户敲的这一串，实际该拿什么去发请求。
     *
     * 三个搜索入口（模组、光影/资源包/数据包、整合包）都只调这一个函数，规则只有三条：
     * 1. 空串 → null，调用方本来就会先拦掉；
     * 2. 不是纯中文（已经写了英文 / 中英混写）→ 原样返回，用户给的词本身就发得出去；
     * 3. 纯中文 → 词库里最像的那条的英文词；词库里没有 → null。
     *
     * 返回 null 与返回空串是两件事：null 的意思是「这个查询发出去必定无人应答」，
     * 调用方**不要发请求**，直接进「换英文名 / 反馈补词」那条提示 —— 让一个注定为空的
     * 请求跑一趟，用户看到的是转圈之后的「没搜到」，还要再猜一次为什么。
     */
    fun searchWord(query: String, kind: SearchTerm.Kind = SearchTerm.Kind.ANY): String? {
        val text = query.trim()
        if (text.isEmpty()) return null
        if (!looksCjk(text)) return text
        return translate(text, kind, limit = 1).firstOrNull()
    }

    /**
     * 把中文查询翻成英文候选，按「越像越靠前」排。
     *
     * [searchWord] 只取第一条，所以这里的排序直接决定「用户打中文搜出来是什么」；
     * 另一个用法是界面上「这个词还能换成什么」的候选列表。
     *
     * 规则只有三条，不做分词：
     * 1. 整串与某条 [SearchTerm.zh] 相等 → 那条最靠前；
     * 2. 查询里包含了某条中文叫法（「我想装机械动力」）→ 按叫法长度降序（长的更具体）；
     * 3. 某条中文叫法包含了整个查询（用户只打了「机械」）→ 排在最后。
     *
     * [kind] 用于按页面过滤：[SearchTerm.Kind.ANY] 的条目任何页面都收，
     * 其余只在同类型页面出现 —— 在光影页建议 sodium 只会浪费一次点击。
     */
    fun translate(
        query: String,
        kind: SearchTerm.Kind = SearchTerm.Kind.ANY,
        limit: Int = 6,
    ): List<String> {
        val text = normalize(query)
        if (text.isEmpty() || !looksCjk(query)) return emptyList()
        val pool = all.filter { it.kind == SearchTerm.Kind.ANY || kind == SearchTerm.Kind.ANY || it.kind == kind }
        val exact = mutableListOf<SearchTerm>()
        val contains = mutableListOf<SearchTerm>()
        val partial = mutableListOf<SearchTerm>()
        for (term in pool) {
            val zh = normalize(term.zh)
            if (zh.isEmpty()) continue
            when {
                zh == text -> exact += term
                text.contains(zh) -> contains += term
                zh.contains(text) -> partial += term
            }
        }
        return (exact + contains.sortedByDescending { normalize(it.zh).length } + partial)
            .map { it.en }
            .distinct()
            .take(limit.coerceAtLeast(1))
    }

    /**
     * 这一类内容的常用英文词，给「还没想好搜什么」的人一个起点。
     *
     * 只取带明确 [SearchTerm.kind] 的条目：[SearchTerm.Kind.ANY] 是兜底词条（比如「前置」），
     * 当成热门推荐会把 sodium 和 fabric-api 混在一起，反而更难选。
     */
    fun popular(kind: SearchTerm.Kind, limit: Int = 8): List<SearchTerm> {
        if (kind == SearchTerm.Kind.ANY) return emptyList()
        return all.filter { it.kind == kind }.distinctBy { it.en }.take(limit.coerceAtLeast(1))
    }

    private fun normalize(text: String): String =
        text.filter { !it.isWhitespace() && !it.isPunctuation() }.lowercase()

    private fun Char.isPunctuation(): Boolean = this in "，。！？、；：（）【】《》「」『』…—,.!?;:()[]<>\"'\u3001"

    private fun isCjk(ch: Char): Boolean {
        val code = ch.code
        return code in 0x4E00..0x9FFF || // 中日韩统一表意文字
            code in 0x3400..0x4DBF || // 扩展 A
            code in 0x3040..0x30FF || // 日文假名
            code in 0xAC00..0xD7AF // 韩文音节
    }
}