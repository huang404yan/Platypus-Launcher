package io.github.huang404yan.platypus.core.engine.settings

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.download.DownloadPreference
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** 导入设置失败时用的步骤名。 */
fun stageImportSettings(strings: UiStrings = UiStringsZhCn): String = strings.settingsStageImport

/**
 * 一份可以带走、也可以在另一台机器上还原的设置。
 *
 * **为什么不是直接把 [LauncherSettings] 序列化出去。** 那一份里有三格凭据（应用 ID、
 * 服务地址、CurseForge Key）和五格本机状态（游戏目录、上次启动的实例、首次启动时间、
 * 安卓引导时间、上次保存时间）。整份导出去等于把用户的 Key 写进一个他准备发到群里、
 * 传网盘、或者塞进 U 盘的文件里；而本机那几格换个机器就是错的值 —— 导进去会让新机器
 * 指向旧机器的目录，比不导还糟。所以导出只带「换台机器也该一样」的那批。
 *
 * 字段全是可空的：手改过的文件、别的版本写的文件都可能少几格。少的就不动，
 * 而不是当空值覆盖 —— 覆盖会让「只想改一项」的人把其余设置全丢回默认值。
 */
@Serializable
data class SettingsExport(
    /** 文件格式标记；认不出就当不是我们的文件，别硬猜。 */
    val format: String = FORMAT,
    /** 格式版本；以后加字段或改语义时靠它分辨。 */
    val version: Int = VERSION,
    /** 导出时刻（毫秒）。只用来在界面上说明「这份是哪天导的」。 */
    val exportedAt: Long = 0L,
    val offlineUsername: String? = null,
    val offlineUuid: String? = null,
    val defaultMemoryMb: Int? = null,
    val defaultMemoryAuto: Boolean? = null,
    val defaultIsolation: Boolean? = null,
    val gameLanguage: String? = null,
    val theme: String? = null,
    val uiMode: String? = null,
    val launcherLanguage: String? = null,
    val reduceMotion: Boolean? = null,
    val trayEnabled: Boolean? = null,
    val uiScalePercent: Int? = null,
    val uiFont: String? = null,
    val downloadSource: String? = null,
    val downloadConnections: Int? = null,
    val parallelTasks: Int? = null,
    val autoBackupEnabled: Boolean? = null,
    val autoBackupHours: Int? = null,
    val autoBackupKeep: Int? = null,
) {
    companion object {
        /** 文件里的格式标记。改这个名字等于换一种文件，导入方据此拒绝别人的 JSON。 */
        const val FORMAT: String = "platypus-settings"

        /** 格式版本。加字段不用动它；改字段含义才动。 */
        const val VERSION: Int = 1
    }
}

/** 一次导入的结果：合并后的设置、真导进去的项、文件里有但刻意没导的项。 */
data class SettingsImport(
    /** 合并后的设置，已经过 [LauncherSettings.normalize]。界面拿它写盘。 */
    val settings: LauncherSettings,
    /** 真导进去的项，给人看的名字。 */
    val applied: List<String>,
    /** 文件里有、但属于本机状态或凭据所以没导的项，给人看的名字。 */
    val skipped: List<String>,
    /** 导出时刻（毫秒）；0 表示文件里没写。 */
    val exportedAt: Long,
) {
    /** 这个文件导进来了几项。 */
    val appliedCount: Int get() = applied.size

    /** 是不是一项都没导（文件里只有本机状态那几格时会出现）。 */
    val empty: Boolean get() = applied.isEmpty()
}

/**
 * 设置的导出与导入。
 *
 * 只有一件事值得做：换台机器（或者重装系统）之后，把调过的那些偏好原样带过去。
 * 所以这里不碰盘、不碰网络，只做「设置 ↔ 文本」这一段 —— 挑文件、写文件是界面的事，
 * 与存档导入导出同一套分工（见 [io.github.huang404yan.platypus.core.engine.saves.Saves.importZip]）。
 */
object SettingsTransfer {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        // 空的字段直接不写进文件：导出的文件是给人看、给人改的，
        // 十几行 "defaultIsolation": null 只会让人不敢动。
        // 但 format 与 version 是**有默认值也必须写出去**的（导入方靠它们认文件），
        // 所以 encodeDefaults 保持 true —— 非空默认值会写、null 被 explicitNulls 挡掉，
        // 两件事互不干扰。
        explicitNulls = false
        encodeDefaults = true
    }

    /** 能被导出的字段名。顺序就是文件里的顺序，也是提示里的顺序；名字由 [UiStrings] 按语种给。 */
    private val PORTABLE: List<String> = listOf(
        "offlineUsername",
        "offlineUuid",
        "defaultMemoryMb",
        "defaultMemoryAuto",
        "defaultIsolation",
        "gameLanguage",
        "theme",
        "uiMode",
        "launcherLanguage",
        "reduceMotion",
        "trayEnabled",
        "uiScalePercent",
        "uiFont",
        "downloadSource",
        "downloadConnections",
        "parallelTasks",
        "autoBackupEnabled",
        "autoBackupHours",
        "autoBackupKeep",
    )

    /**
     * 文件里出现、但**刻意不导**的字段名。
     *
     * 这张表不只是文档：导入时拿它去数「文件里有几项没跟过来」，
     * 让用户看见「不是漏了，是这几项本来就不该跨机器搬」。理由由 [UiStrings] 按语种给。
     */
    private val EXCLUDED: Set<String> = setOf(
        "defaultGameRoot",
        "activeAccountUuid",
        "microsoftClientId",
        "curseForgeApiKey",
        "serverBase",
        "lastInstanceKey",
        "firstRunAt",
        "androidGuideAt",
        "updatedAt",
        "memoryAuto",
    )

    /**
     * 把设置导成一段 JSON 文本。
     *
     * 不写文件、不问路径：落盘由界面决定（用户挑位置、或者复制到剪贴板）。
     * [now] 只影响文件里的 exportedAt，测试里传固定值才断言得动。
     */
    fun export(settings: LauncherSettings, now: Long = System.currentTimeMillis()): String {
        val snapshot = SettingsExport(
            exportedAt = now,
            offlineUsername = settings.offlineUsername,
            offlineUuid = settings.offlineUuid,
            defaultMemoryMb = settings.defaultMemoryMb,
            defaultMemoryAuto = settings.defaultMemoryAuto,
            defaultIsolation = settings.defaultIsolation,
            gameLanguage = settings.gameLanguage,
            theme = settings.theme,
            uiMode = settings.uiMode,
            launcherLanguage = settings.launcherLanguage,
            reduceMotion = settings.reduceMotion,
            trayEnabled = settings.trayEnabled,
            uiScalePercent = settings.uiScalePercent,
            uiFont = settings.uiFont,
            downloadSource = settings.downloadSource,
            downloadConnections = settings.downloadConnections,
            parallelTasks = settings.parallelTasks,
            autoBackupEnabled = settings.autoBackupEnabled,
            autoBackupHours = settings.autoBackupHours,
            autoBackupKeep = settings.autoBackupKeep,
        )
        return json.encodeToString(SettingsExport.serializer(), snapshot)
    }

    /**
     * 解析一段 JSON 文本，合到 [base] 上。
     *
     * [base] 是「盘上现在这一份」：文件里没写的字段保持原样，不会被默认值冲掉。
     * 这正是「只想改一项」的人期待的行为 —— 拿一份只写了 memoryMb 的文件导进去，
     * 别的设置不该跟着回到出厂状态。
     *
     * 解析失败、或者 format 不是我们的，返 [Outcome.Failed]，绝不半途写盘。
     */
    fun import(
        text: String,
        base: LauncherSettings,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<SettingsImport> {
        val stage = strings.settingsStageImport
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = strings.settingsFailEmpty,
                    hint = strings.settingsFailEmptyHint,
                ),
            )
        }
        val raw = try {
            json.parseToJsonElement(trimmed)
        } catch (e: Exception) {
            return Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = strings.settingsFailBadJson(e.message ?: e.javaClass.simpleName),
                    hint = strings.settingsFailBadJsonHint,
                    cause = e,
                ),
            )
        }
        val obj = raw as? JsonObject
            ?: return Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = strings.settingsFailNotObject,
                    hint = strings.settingsFailNotObjectHint,
                ),
            )
        val export = try {
            json.decodeFromJsonElement(SettingsExport.serializer(), obj)
        } catch (e: Exception) {
            return Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = strings.settingsFailUnreadable(e.message ?: e.javaClass.simpleName),
                    hint = strings.settingsFailUnreadableHint,
                    cause = e,
                ),
            )
        }
        if (export.format != SettingsExport.FORMAT) {
            return Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = strings.settingsFailForeignFormat(export.format),
                    hint = strings.settingsFailForeignFormatHint(SettingsExport.FORMAT),
                ),
            )
        }
        val merged = merge(base, export)
        val keys = obj.keys
        val applied = PORTABLE.filter { it in keys }.map { strings.settingsPortableName(it) }
        val skipped = EXCLUDED.filter { it in keys }.map { strings.settingsExcludedReason(it) }
        return Outcome.Ok(
            SettingsImport(
                settings = LauncherSettings.normalize(merged),
                applied = applied,
                skipped = skipped,
                exportedAt = export.exportedAt,
            ),
        )
    }

    /**
     * 把文件里写了的那几格盖到 [base] 上，其余原样。
     *
     * 每个字段都判空：`?:` 那一支就是「文件里没这一格」。
     */
    private fun merge(base: LauncherSettings, export: SettingsExport): LauncherSettings = base.copy(
        offlineUsername = export.offlineUsername ?: base.offlineUsername,
        offlineUuid = export.offlineUuid ?: base.offlineUuid,
        defaultMemoryMb = export.defaultMemoryMb?.let { Instance.clampMemoryMb(it) } ?: base.defaultMemoryMb,
        defaultMemoryAuto = export.defaultMemoryAuto ?: base.defaultMemoryAuto,
        defaultIsolation = export.defaultIsolation ?: base.defaultIsolation,
        gameLanguage = export.gameLanguage ?: base.gameLanguage,
        theme = export.theme ?: base.theme,
        uiMode = export.uiMode ?: base.uiMode,
        launcherLanguage = export.launcherLanguage ?: base.launcherLanguage,
        reduceMotion = export.reduceMotion ?: base.reduceMotion,
        trayEnabled = export.trayEnabled ?: base.trayEnabled,
        uiScalePercent = export.uiScalePercent?.let { UiScale.normalize(it) } ?: base.uiScalePercent,
        uiFont = export.uiFont?.let { UiFont.normalize(it) } ?: base.uiFont,
        downloadSource = export.downloadSource ?: base.downloadSource,
        downloadConnections = export.downloadConnections
            ?.let { DownloadPreference.normalizeConnections(it) }
            ?: base.downloadConnections,
        parallelTasks = export.parallelTasks
            ?.let { LauncherSettings.normalizeParallelTasks(it) }
            ?: base.parallelTasks,
        autoBackupEnabled = export.autoBackupEnabled ?: base.autoBackupEnabled,
        autoBackupHours = export.autoBackupHours ?: base.autoBackupHours,
        autoBackupKeep = export.autoBackupKeep ?: base.autoBackupKeep,
    )

    /**
     * 把设置写到 [target] 这个文件。
     *
     * 为什么写盘这一步在 core 而不在界面：界面层不许直接碰平台层（build.gradle.kts 的
     * checkPlatformAccess 机器化拦着），而写文件是 LocalFiles 的活。界面只负责挑路径。
     *
     * 父目录不存在会先建出来：用户挑到「新建文件夹」里再命名是常事，
     * 那时目录已经有了；但手打一个还不存在的子目录也说得通，建一下比报错友好。
     */
    fun exportTo(
        target: FsPath,
        settings: LauncherSettings,
        now: Long = System.currentTimeMillis(),
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<FsPath> {
        val dir = target.parent
        if (dir != null && !LocalFiles.isDirectory(dir)) {
            val made = LocalFiles.makeDirs(dir)
            if (made is Outcome.Failed) {
                return Outcome.Failed(
                    FailureReason(
                        stage = strings.settingsStageExport,
                        message = strings.settingsFailNoDir(dir.text),
                        hint = strings.settingsFailNoDirHint,
                        cause = made.reason.cause,
                    ),
                )
            }
        }
        val text = export(settings, now)
        return when (val written = LocalFiles.writeText(target, text)) {
            is Outcome.Ok -> Outcome.Ok(target)
            is Outcome.Failed -> Outcome.Failed(
                FailureReason(
                    stage = strings.settingsStageExport,
                    message = strings.settingsFailWrite(target.text, written.reason.message),
                    hint = strings.settingsFailWriteHint,
                    cause = written.reason.cause,
                ),
            )
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }

    /**
     * 从 [source] 这个文件读设置并合到 [base] 上。
     *
     * 读不出来（文件没了、没权限）与内容不对（不是 JSON、format 不是我们的）
     * 分成两句说：前者是「选错了文件」，后者是「文件坏了」，用户要做的事不一样。
     */
    fun importFrom(
        source: FsPath,
        base: LauncherSettings,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<SettingsImport> {
        val stage = strings.settingsStageImport
        if (!LocalFiles.isFile(source)) {
            return Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = strings.settingsFailMissing(source.text),
                    hint = strings.settingsFailMissingHint,
                ),
            )
        }
        return when (val read = LocalFiles.readText(source)) {
            is Outcome.Ok -> import(read.value, base, strings)
            is Outcome.Failed -> Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = strings.settingsFailRead(source.text, read.reason.message),
                    hint = strings.settingsFailReadHint,
                    cause = read.reason.cause,
                ),
            )
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }
}
