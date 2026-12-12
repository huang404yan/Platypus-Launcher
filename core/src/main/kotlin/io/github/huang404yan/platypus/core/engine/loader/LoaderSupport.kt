package io.github.huang404yan.platypus.core.engine.loader

import io.github.huang404yan.platypus.core.contract.LoaderKind
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn

/**
 * 认出来了却装不了的加载器，该怎么跟用户交代。
 *
 * [LoaderKind.LITELOADER] 只有识别、没有安装链路（缘由见枚举那一段 KDoc）。识别了却不说，
 * 用户看到的是「这个版本没有加载器」——比说清楚更糟：他会以为启动器看错了盘，
 * 或者照着一个不存在的按钮找半天。所以这里把要说的话收在一处，界面只负责画。
 *
 * 这一层是纯判断：不读盘、不联网，文案由 strings 按界面语言给，桌面端与安卓端说同一句。
 * 以后真要做 LiteLoader 的安装链路，删掉这里的返回、补上安装器即可，别处不用动。
 *
 * **只写站得住的事实。** 这里不提「能不能启动」：全仓没有 tweakClass 的拼装代码，
 * 装了之后起不起得来是没验证过的事，文案不替它担保也不替它下结论。
 */
object LoaderSupport {

    /**
     * 这个加载器要不要在界面上多解释一句；能正常安装的返回 null。
     *
     * 目前只有 [LoaderKind.LITELOADER] 有话说。[LoaderKind.OPTIFINE] 与 [LoaderKind.OTHER]
     * 同样是识别不安装，但它们各自的提醒在安装链路里已经说过了（整合包导入时逐条给警告），
     * 实例已经躺在盘上的那种情况没有对应的安装入口，不需要再劝一次。
     */
    fun noteOf(kind: LoaderKind, strings: UiStrings = UiStringsZhCn): LoaderNote? = when (kind) {
        LoaderKind.LITELOADER -> LoaderNote(
            title = strings.loaderLiteLoaderTitle,
            reason = strings.loaderLiteLoaderReason,
            advice = strings.loaderLiteLoaderAdvice,
        )
        LoaderKind.VANILLA, LoaderKind.FORGE, LoaderKind.NEOFORGE, LoaderKind.FABRIC,
        LoaderKind.QUILT, LoaderKind.LEGACY_FABRIC, LoaderKind.OPTIFINE, LoaderKind.OTHER -> null
    }

    /**
     * 启动页侧栏那一行：选中装了这种加载器的实例时，压在版本号下面。
     *
     * 比详情页那张卡短一档——侧栏只有一行的位置，说清「为什么这里没有它的安装按钮」就够，
     * 具体怎么装留给详情页。
     */
    fun sideHintOf(kind: LoaderKind, strings: UiStrings = UiStringsZhCn): String? = when (kind) {
        LoaderKind.LITELOADER -> strings.loaderLiteLoaderSideHint
        LoaderKind.VANILLA, LoaderKind.FORGE, LoaderKind.NEOFORGE, LoaderKind.FABRIC,
        LoaderKind.QUILT, LoaderKind.LEGACY_FABRIC, LoaderKind.OPTIFINE, LoaderKind.OTHER -> null
    }
}

/**
 * 一段「装不了」的说明，拆成标题 / 缘由 / 怎么办三段。
 *
 * 拆开是因为详情页那张卡要分段排：标题一行、缘由一行、怎么办一行。启动页侧栏只有一行的位置，
 * 用另一句更短的 [LoaderSupport.sideHintOf]，不从这里切。
 */
data class LoaderNote(
    /** 一句话点明是什么加载器，比如「这个实例用的是 LiteLoader」。 */
    val title: String,
    /** 为什么本启动器里没有它的安装入口。 */
    val reason: String,
    /** 想装的话该怎么办。 */
    val advice: String,
)
