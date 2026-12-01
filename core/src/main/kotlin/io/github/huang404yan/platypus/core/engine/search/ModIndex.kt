package io.github.huang404yan.platypus.core.engine.search

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import io.github.huang404yan.platypus.core.engine.mods.ModEntry
import io.github.huang404yan.platypus.core.engine.mods.ModScanner
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 全局搜索要的那份模组清单：只列文件名，不读 jar 里的元数据。
 *
 * 为什么不用 [ModScanner.scan]：那个要逐个 jar 打开读 fabric.mod.json / mods.toml，
 * 一个实例几十个模组、一屏十个实例，就是几百次解压 —— 用户敲一个字等两三秒，
 * 搜索框就成了摆设。而搜索要的只是「这个名字里有没有那个词」，文件名里全都有
 * （sodium-fabric-0.5.13.jar 里既有 sodium 也有 0.5.13）。
 *
 * 代价是显示名是文件名而不是模组自己声明的名字。这一点可以接受：
 * 用户找模组时脑子里记的往往就是文件名里那个词，而真正的模组页在详情页里，
 * 那里用的是 [ModScanner] 的完整结果。
 */
object ModIndex {

    /** 一个实例的 mods/ 下能搜到的条目；目录不在就是空表，不是错误。 */
    fun of(instance: Instance): List<ModEntry> {
        val layout = InstanceLayouts.of(instance)
        val dir = layout.gameDir.child(ModScanner.MODS_DIR_NAME)
        if (!LocalFiles.isDirectory(dir)) return emptyList()
        return LocalFiles.childrenOrEmpty(dir)
            .filter { LocalFiles.isFile(it) }
            .mapNotNull { file ->
                val name = file.name
                when {
                    name.endsWith(".jar", ignoreCase = true) -> entry(file, enabled = true)
                    name.endsWith(".jar.disabled", ignoreCase = true) -> entry(file, enabled = false)
                    name.endsWith(".jar.bak", ignoreCase = true) -> entry(file, enabled = false)
                    else -> null
                }
            }
            .sortedBy { it.fileName.lowercase() }
    }

    /** 整个实例表的一次快照，键是 [instanceKey]。 */
    fun snapshot(instances: List<Instance>): Map<String, List<ModEntry>> {
        val out = LinkedHashMap<String, List<ModEntry>>(instances.size)
        for (instance in instances) {
            val key = instanceKey(instance)
            // 同一个 key 只扫一次：登记表与扫描表合并后可能出现指向同一目录的两条。
            if (out.containsKey(key)) continue
            out[key] = of(instance)
        }
        return out
    }

    private fun entry(file: FsPath, enabled: Boolean): ModEntry = ModEntry(
        fileName = file.name,
        path = file.text,
        sizeBytes = LocalFiles.lengthOrZero(file),
        enabled = enabled,
    )
}
