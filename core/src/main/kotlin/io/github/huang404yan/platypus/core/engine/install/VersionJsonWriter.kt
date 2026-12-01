package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.launch.VersionResolver
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 把版本 json 落到 `versions/<id>/<id>.json`。
 *
 * 只有这一步是写盘，所以单独拆出来：原件（下载来的、加载器生成的、用户从别处拷来的）
 * 由各自的调用方准备，落盘规矩只有一份 —— 路径要对上 [VersionResolver.jsonFile]，
 * 不然扫描器扫不到这个版本，用户看到的是「下完了但列表里没有」。
 */
object VersionJsonWriter {

    private const val STAGE = "写版本 json"

    /**
     * 写 [text] 到 [gameDir] 下的 versions/<[versionId]>/<[versionId]>.json。
     *
     * 目录不存在时一起建出来；同名的旧文件直接覆盖（重装同一版本就是这种情况）。
     */
    fun write(gameDir: FsPath, versionId: String, text: String): Outcome<FsPath> {
        val id = versionId.trim()
        if (id.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE,
                    message = "版本号是空的，没法决定写到哪个目录。",
                    hint = "检查一下版本清单里这一项是不是缺了 id。",
                ),
            )
        }
        val file = VersionResolver.jsonFile(gameDir, id)
        return when (val written = LocalFiles.writeText(file, text)) {
            is Outcome.Ok -> Outcome.Ok(file)
            is Outcome.Failed -> Outcome.Failed(
                FailureReason(
                    stage = STAGE,
                    message = "写不进 " + file.text + "：" + written.reason.message,
                    cause = written.reason.cause,
                    hint = "确认这个目录还写得进去（存储权限、剩余空间），再试一次。",
                ),
            )
            is Outcome.Cancelled -> Outcome.Cancelled
        }
    }
}
