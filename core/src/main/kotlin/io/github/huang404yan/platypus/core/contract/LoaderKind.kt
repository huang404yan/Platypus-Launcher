package io.github.huang404yan.platypus.core.contract

/**
 * 实例用哪种模组加载器。
 *
 * 这个枚举要在契约之间传（搜模组按它筛、安装按它挑文件、启动按它拼参数），
 * 所以它属于契约。原来的位置 `core/instance/Instance.kt` 留了 typealias，
 * 五十多个引用它的文件一行都不用动。
 *
 * [VANILLA] 是「原版」—— 搜 Modrinth 时不加加载器条件，因为原版没有加载器。
 *
 * [LEGACY_FABRIC] 是 1.13.2 及更老版本上的 Fabric 分家线，与 [FABRIC] 是两条独立的上游；
 * 两者的版本目录名、maven、元数据根都不同，不能合成一个。
 *
 * [LITELOADER] 只用于识别磁盘上已有的实例，本启动器不提供它的安装链路：它的启动方式是
 * tweakClass（叠在 Forge 之上）而不是 mainClass，需要另一套启动参数拼装。界面会认出来并说清缘由，
 * 而不是把它悄悄当成原版。
 */
enum class LoaderKind { VANILLA, FORGE, NEOFORGE, FABRIC, QUILT, LEGACY_FABRIC, LITELOADER, OPTIFINE, OTHER }
