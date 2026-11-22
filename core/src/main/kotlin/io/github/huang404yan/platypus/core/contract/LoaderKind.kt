package io.github.huang404yan.platypus.core.contract

/**
 * 实例用哪种模组加载器。
 *
 * 这个枚举要在契约之间传（搜模组按它筛、安装按它挑文件、启动按它拼参数），
 * 所以它属于契约。原来的位置 `core/instance/Instance.kt` 留了 typealias，
 * 五十多个引用它的文件一行都不用动。
 *
 * [VANILLA] 是「原版」—— 搜 Modrinth 时不加加载器条件，因为原版没有加载器。
 */
enum class LoaderKind { VANILLA, FORGE, NEOFORGE, FABRIC, QUILT, OPTIFINE, OTHER }
