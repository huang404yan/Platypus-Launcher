package io.github.huang404yan.platypus.core.engine.auth

import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * 离线（未登录）会话。
 *
 * UUID 规则与官方启动器一致：`UUID.nameUUIDFromBytes("OfflinePlayer:<名字>")` 的 32 位无横线十六进制。
 * 名字必须参与计算，否则两个离线玩家会因为 UUID 相同而在服务器上互相顶号。
 *
 * [Session.accessToken] 刻意不给空串：1.20+ 的 authlib 在 accessToken 为空时会抛
 * AuthenticationUnavailableException，给 "0" 这类非空占位才能进主菜单（LaunchDiagnosis 里也有这条归因）。
 */
object OfflineProfile {

    /** 离线 UUID：32 位小写十六进制，无横线。 */
    fun uuidFor(username: String): String =
        UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).toByteArray(StandardCharsets.UTF_8))
            .toString()
            .replace("-", "")

    /** 接受 32 位十六进制或标准 36 位带横线 UUID，统一成无横线小写；其余返回 null。 */
    fun normalizeUuid(raw: String): String? {
        val text = raw.trim()
        val compact = when {
            text.length == 32 -> text
            text.length == 36 && text[8] == '-' && text[13] == '-' && text[18] == '-' && text[23] == '-' ->
                text.replace("-", "")
            else -> return null
        }
        if (!compact.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return compact.lowercase()
    }

    /** 拼一个可用的离线会话；自定义 UUID 只接受合法值，留空仍按用户名生成。 */
    fun session(
        username: String,
        accessToken: String = "0",
        userType: String = "legacy",
        customUuid: String? = null,
    ): Session {
        val selected = customUuid?.trim()?.takeIf { it.isNotEmpty() }
        val uuid = if (selected == null) {
            uuidFor(username)
        } else {
            requireNotNull(normalizeUuid(selected)) { "Invalid offline UUID" }
        }
        return Session(
            username = username,
            uuid = uuid,
            accessToken = accessToken,
            userType = userType,
        )
    }
}
