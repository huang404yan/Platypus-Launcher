package io.github.huang404yan.platypus.core.engine.instance

/**
 * 备注的长度上限。
 *
 * 卡片上是一行小字、详情页是一个多行框。定 200 是因为它够写「试 TACZ 的，崩了就删，
 * 存档在 D 盘那份」这种完整句子，又不至于让人把整篇文档贴进来 —— 真要写长文，
 * 用户该去写 txt，而不是塞进 instances.json 里跟着索引一起读写。
 */
const val MAX_NOTE_LENGTH = 200

/** 卡片上那一行的默认长度。40 个汉字在 336dp 宽的卡上正好一行以内。 */
const val DEFAULT_NOTE_PREVIEW = 40

/**
 * 收一下用户输入的备注：统一换行、去首尾空白、超长截断。
 *
 * 换行统一成 '\n' 是因为同一个 `instances.json` 可能被两端（桌面 / 安卓）与手改三路写，
 * Windows 记事本存的是 '\r\n'，原样存进去以后在 Compose 的 Text 里会多出空行。
 * 只截断不折叠：备注里的换行是用户排的版，折成一整行等于替他改文章。
 */
fun normalizeNote(raw: String): String = raw
    .replace("\r\n", "\n")
    .replace('\r', '\n')
    .trim()
    .take(MAX_NOTE_LENGTH)
    .trimEnd()

/**
 * 给一条实例写备注（[note] 传空串就是清掉）。
 *
 * 顺手 `registered = true`：和 [withGroup] 同一个理由 —— 用户既然主动给这一版写了东西，
 * 这条就该被我们记住；只扫描到的外部实例原先不在 `instances.json` 里，
 * 不登记的话下次启动备注就没了。
 */
fun withNote(instance: Instance, note: String): Instance =
    instance.copy(note = normalizeNote(note), registered = true)

/**
 * 备注压成一行、限长，给卡片那种「只有一行小字」的地方用。
 *
 * 为什么不在 Compose 里靠 maxLines + Ellipsis 了事：多行备注在卡片上只显示第一行，
 * 用户写的往往是「试枪械的，崩了就删」这种整句，截在中间比不显示还误导。
 * 这里先把换行折成空格、把连续空白压成一个，再按 [limit] 截断并补省略号 ——
 * 判定规则放 core 里，安卓那张卡以后照抄同一个函数就行。
 *
 * @param limit 最多留几个字（省略号另算，不占这个数）
 */
fun notePreview(note: String, limit: Int = DEFAULT_NOTE_PREVIEW): String {
    val flat = note
        .replace("\r\n", " ")
        .replace('\n', ' ')
        .replace('\r', ' ')
        .split(' ')
        .filter { it.isNotEmpty() }
        .joinToString(" ")
    if (flat.length <= limit) return flat
    return flat.take(limit).trimEnd() + "…"
}
