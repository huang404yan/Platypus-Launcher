package io.github.huang404yan.platypus.core.platform.i18n

import io.github.huang404yan.platypus.core.contract.crypto.CryptoText
import io.github.huang404yan.platypus.core.contract.fs.LocalFilesText
import io.github.huang404yan.platypus.core.contract.http.HttpText
import io.github.huang404yan.platypus.core.contract.net.NetworkProbeText
import io.github.huang404yan.platypus.core.contract.net.ServerPingText
import io.github.huang404yan.platypus.core.contract.process.ProcessText
import io.github.huang404yan.platypus.core.contract.system.ShellText
import io.github.huang404yan.platypus.core.platform.crypto.ZhCnCryptoText
import io.github.huang404yan.platypus.core.platform.fs.ZhCnLocalFilesText
import io.github.huang404yan.platypus.core.platform.http.ZhCnHttpText
import io.github.huang404yan.platypus.core.platform.net.ZhCnNetworkProbeText
import io.github.huang404yan.platypus.core.platform.net.ZhCnServerPingText
import io.github.huang404yan.platypus.core.platform.process.ZhCnProcessText
import io.github.huang404yan.platypus.core.platform.system.ZhCnShellText

/**
 * 平台层文案的唯一可写处。七个读取入口共用同一个不可变快照引用；单次读取某个入口，
 * 只可能看到 install 前或 install 后的完整快照，不会看到构造到一半的对象。
 * 但先后读多个入口不保证同一代：两次读取之间可能发生一次 install。需要同一代语言的
 * 调用方不要跨入口连续取值（当前入口不提供跨代快照）。
 * 写入只经 engine 的 LocalizedPlatformTexts.install；这里不能 import engine，故入口为公开。
 */
object PlatformTextRegistry {

    class Snapshot(
        val files: LocalFilesText,
        val serverPing: ServerPingText,
        val http: HttpText,
        val process: ProcessText,
        val networkProbe: NetworkProbeText,
        val crypto: CryptoText,
        val shell: ShellText,
    )

    @Volatile
    private var current: Snapshot? = null

    val files: LocalFilesText
        get() = current?.files ?: ZhCnLocalFilesText

    val serverPing: ServerPingText
        get() = current?.serverPing ?: ZhCnServerPingText

    val http: HttpText
        get() = current?.http ?: ZhCnHttpText

    val process: ProcessText
        get() = current?.process ?: ZhCnProcessText

    val networkProbe: NetworkProbeText
        get() = current?.networkProbe ?: ZhCnNetworkProbeText

    val crypto: CryptoText
        get() = current?.crypto ?: ZhCnCryptoText

    val shell: ShellText
        get() = current?.shell ?: ZhCnShellText

    fun install(snapshot: Snapshot) {
        current = snapshot
    }
}
