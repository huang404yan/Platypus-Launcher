package io.github.huang404yan.platypus.core.engine.auth

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.contract.settings.ConfigFiles
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.crypto.LocalSecrets
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 一条正版账号记录。
 *
 * 只存 [refreshToken]，**绝不存 access_token** —— MC 令牌两小时就过期，存下来除了
 * 泄露风险没有任何用处；refresh_token 才是长期凭据，丢了就得重新登录。
 *
 * [uuid] 存带横线的标准写法，方便显示；启动时用 [MicrosoftAuth.compactUuid] 去掉横线。
 */
@Serializable
data class StoredAccount(
    val uuid: String,
    val name: String,
    val refreshToken: String,
    val createdAt: Long = 0L,
    val lastLoginAt: Long = 0L,
    /**
     * 最近一次**确证这个账号真的拥有 Minecraft** 的时刻（毫秒）；0 表示没有记录。
     *
     * 只有一条路径会写它：微软登录走完 XSTS 之后那句
     * `GET /entitlements/mcstore`（见 [MicrosoftAuthClient.authenticate]）。那一步返回空列表，
     * 登录当场就会抛「这个账号没有 Minecraft 的持有记录」—— 也就是说，**能存进这个文件的
     * 微软账号，都已经过了所有权校验**。
     *
     * 记下来的用途只有一个：正式版的首次验证只要一次。没这一格的话，判定只能退回
     * 「这台机器走过首次引导没有」，换个账号再开程序就悄悄放行了 —— 那等于没验证。
     */
    val entitledAt: Long = 0L,
    /**
     * 这条记录是哪种登录：[KIND_MICROSOFT] 或 [KIND_YGGDRASIL]。
     *
     * 默认值是 microsoft —— 这个字段是后加的，老文件里没有它，读出来必须还是微软账号，
     * 否则升级一次所有人的正版账号都变成「不知道是什么」。
     */
    val kind: String = KIND_MICROSOFT,
    /** 外置登录的认证服务器根地址；微软账号这里是空串。 */
    val serverUrl: String = "",
    /**
     * 外置登录的 clientToken（启动器自己生成的随机串，没有过期时间）。
     *
     * 微软那边没有这个概念，所以留空。它必须和 accessToken 一起存：refresh 时服务端
     * 拿它判断「是不是同一个启动器」，对不上会把旧会话踢掉。
     */
    val clientToken: String = "",
) {
    /**
     * 同一个账号不该在列表里多出一条。
     *
     * 微软按 UUID 认。外置登录要多带服务器地址 —— 不同服的两个同名 UUID 是完全不同的
     * 两个账号，只按 UUID 合并会把其中一个顶掉。
     */
    val key: String
        get() = if (isYggdrasil) {
            "yggdrasil|" + MicrosoftAuth.compactUuid(uuid).lowercase() + "|" +
                serverUrl.trim().trimEnd('/').lowercase()
        } else {
            MicrosoftAuth.compactUuid(uuid).lowercase()
        }

    val isYggdrasil: Boolean get() = kind == KIND_YGGDRASIL

    /**
     * 这个账号算不算「验过拥有游戏」。
     *
     * [entitledAt] 是这一版新加的，老文件里没有；而老版本的登录**同样**走了那句
     * entitlements 校验，只是没把时间记下来。所以 `lastLoginAt > 0` 也要算数 ——
     * 否则升级一次，所有老用户都会被当成「没验证过」再拦一道。
     */
    val ownsGame: Boolean get() = entitledAt > 0L || lastLoginAt > 0L

    companion object {
        const val KIND_MICROSOFT = "microsoft"
        const val KIND_YGGDRASIL = "yggdrasil"
    }
}

/**
 * 账号的存取。和实例、服务端一样走单文件 JSON。
 *
 * 写操作返回 [Outcome]：这个文件里是 refresh_token，写不进去的时候哪怕只是
 * 「新存的一个没落地」也得让用户知道 —— 否则下次启动会突然要重新登录，
 * 而用户以为自己早就存过了。
 */
interface AccountRepository {
    suspend fun list(): List<StoredAccount>
    suspend fun save(account: StoredAccount): Outcome<Unit>
    suspend fun remove(uuid: String): Outcome<Unit>

    /**
     * 按 [StoredAccount.key] 精确删除一条。
     *
     * 外置登录让「按 UUID 删」变得不安全：同一个 UUID 在两个不同的外置服上是两个账号，
     * 按 UUID 删会把不相干的那条也删掉。默认实现退化成 [remove]（对微软账号两者等价），
     * 已有的实现不写这个方法也不会坏。
     */
    suspend fun removeKey(key: String): Outcome<Unit> = remove(key)
}

/**
 * 以单个 JSON 文件保存正版账号。
 *
 * 与 [io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository] 同一套做法：
 * 人眼能看、写坏了不至于连游戏都开不了；写入走临时文件再改名。
 *
 * **这个文件里有 refresh_token，等价于账号密码**。界面上要提醒用户别把它发给别人；
 * 真正要防的是同步盘（OneDrive 之类）把游戏目录整个传上去，那不在本类能管的范围内。
 */
class JsonAccountRepository(
    private val indexFile: FsPath,
    private val strings: UiStrings = UiStringsZhCn,
) : AccountRepository {

    private val mutex = Mutex()

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
    }

    /** 索引文件路径（界面上告诉用户「账号存在哪」用）。 */
    val path: String get() = indexFile.text

    /**
     * 密钥文件，就放在账号文件旁边：`<gameRoot>/platypus/accounts.key`。
     *
     * 与账号文件同目录是有意的：挪动游戏目录时两个一起走，不会出现「密文在这里、
     * 密钥留在原处」那种全员解不开的状态。
     */
    private val keyFile: FsPath get() = indexFile.parent?.child("accounts.key") ?: indexFile

    override suspend fun list(): List<StoredAccount> = mutex.withLock { read() }

    override suspend fun save(account: StoredAccount): Outcome<Unit> = mutex.withLock {
        // 盘上那份若来自更高的格式版本，先拒绝：见 readOnlyGuard 的注释。
        readOnlyGuard()?.let { return@withLock it }
        if (account.uuid.isBlank()) return@withLock missingField("UUID")
        if (account.refreshToken.isBlank()) return@withLock missingField(strings.accountFieldRefreshToken)
        val current = read().toMutableList()
        val stored = account.copy(
            uuid = MicrosoftAuth.normalizeUuid(account.uuid),
            createdAt = if (account.createdAt > 0) account.createdAt else System.currentTimeMillis(),
            lastLoginAt = if (account.lastLoginAt > 0) account.lastLoginAt else System.currentTimeMillis(),
        )
        val index = current.indexOfFirst { it.key == stored.key }
        if (index >= 0) current[index] = stored else current += stored
        write(current.sortedBy { it.createdAt })
    }

    /** 要删的那条本来就不在时也算成功：这时候的目的已经达到了。 */
    override suspend fun remove(uuid: String): Outcome<Unit> = mutex.withLock {
        readOnlyGuard()?.let { return@withLock it }
        val key = MicrosoftAuth.compactUuid(uuid).lowercase()
        val current = read()
        // 只删微软那条：同一个 UUID 还可能对应某个外置服上的账号，那不是同一个人。
        val kept = current.filterNot { !it.isYggdrasil && it.key == key }
        if (kept.size == current.size) Outcome.Ok(Unit) else write(kept)
    }

    override suspend fun removeKey(key: String): Outcome<Unit> = mutex.withLock {
        readOnlyGuard()?.let { return@withLock it }
        val current = read()
        val kept = current.filterNot { it.key == key }
        if (kept.size == current.size) Outcome.Ok(Unit) else write(kept)
    }

/**
     * 盘上那份账号文件是不是比本程序能理解的格式更新；是的话返回该给用户看的原因。
     *
     * 为什么要这一层：账号文件是**跨版本共享**的 —— 用户可能同时装着预览版与正式版，
     * 也可能从朋友那里拷了一份配置。新版本往里加了字段之后，旧版本读的时候
     * `ignoreUnknownKeys = true` 会把那些字段默默丢掉，再存一次就把它们永久删了。
     * 对账号来说这不是「少个设置」，是「升级过的那份被降级程序写坏了」。
     *
     * 判据只用一条：文件里若写了 `formatVersion` 且大于本程序支持的 [FORMAT_VERSION]，
     * 就拒绝一切写操作。读仍然照常 —— 让人看见列表、能登录、能进游戏，只是不许存。
     *
     * 为什么不判「有没有未知字段」：字段名经常是同一个意思换个写法（比如以后把
     * `refreshToken` 拆成 `tokens.refresh`），按未知字段判会把完全正常的文件也锁上。
     * 显式的版本号才是作者**声明过**的契约。
     */
    private fun readOnlyGuard(): Outcome<Unit>? {
        val found = fileFormatVersion()
        if (found <= FORMAT_VERSION) return null
        return Outcome.Failed(
            FailureReason(
                stage = strings.authStageStore,
                message = strings.accountFileFormatNewer(found, FORMAT_VERSION),
                hint = strings.accountFileFormatNewerHint,
            ),
        )
    }

    /** 从盘上那份文件里读 `formatVersion`；没有这个字段、读不出来、解析不动都当 0。 */
    private fun fileFormatVersion(): Int {
        if (!LocalFiles.isFile(indexFile)) return 0
        val text = (LocalFiles.readText(indexFile) as? Outcome.Ok)?.value.orEmpty()
        if (text.isBlank()) return 0
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull() ?: return 0
        val obj = root as? kotlinx.serialization.json.JsonObject ?: return 0
        val raw = obj["formatVersion"] ?: return 0
        return (raw as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: 0
    }

    private fun read(): List<StoredAccount> {
        if (!LocalFiles.isFile(indexFile)) return emptyList()
        val text = (LocalFiles.readText(indexFile) as? Outcome.Ok)?.value.orEmpty()
        if (text.isBlank()) return emptyList()
        // 两种形状都认：新的是 {formatVersion, accounts}，老的是裸数组。
        // 不认老的等于让所有老用户第一次升级就看到空列表。
        val parsed = runCatching { decodeAccounts(text) }.getOrElse { return emptyList() }
        // 密钥不存在时文件里不可能有密文（第一次写盘才生成密钥），直接当明文用。
        val key = LocalSecrets.readKey(keyFile) ?: return parsed
        return parsed.map { it.unsealed(key) }
    }

    /**
     * 整表一次换上，令牌两格加密。
     *
     * 写失败原样透传 [LocalFiles] 的原因：它已经带上了路径与权限提示。
     *
     * 走 [LocalFiles.writeAtomically] 而不是 writeText：这个文件现在装着解密后等同于
     * 账号密码的东西，写到一半断电留下半截 JSON，等于把所有账号弄丢一次。
     */
    private fun write(accounts: List<StoredAccount>): Outcome<Unit> {
        val key = when (val loaded = LocalSecrets.loadOrCreateKey(keyFile)) {
            is Outcome.Ok -> loaded.value
            is Outcome.Failed -> return Outcome.Failed(loaded.reason)
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        val sealed = ArrayList<StoredAccount>(accounts.size)
        for (account in accounts) {
            when (val done = account.sealed(key)) {
                is Outcome.Ok -> sealed += done.value
                is Outcome.Failed -> return Outcome.Failed(done.reason)
                Outcome.Cancelled -> return Outcome.Cancelled
            }
        }
        val text = encodeAccounts(sealed)
        return LocalFiles.writeAtomically(indexFile, text.toByteArray(Charsets.UTF_8))
    }

/**
     * 把账号表写成带版本号的形状：`{ "formatVersion": 2, "accounts": [...] }`。
     *
     * 为什么从裸数组改成对象：只有对象才能塞一个**作者声明过的**版本号，而只读保护
     * 靠的就是它（见 [readOnlyGuard]）。裸数组想加版本只能往每条记录里塞一个字段，
     * 那会让每条记录都为「文件的格式」背一个与它自己无关的数。
     */
    private fun encodeAccounts(accounts: List<StoredAccount>): String {
        val array = json.encodeToJsonElement(ListSerializer(StoredAccount.serializer()), accounts)
        val root = kotlinx.serialization.json.buildJsonObject {
            put("formatVersion", kotlinx.serialization.json.JsonPrimitive(FORMAT_VERSION))
            put("accounts", array)
        }
        return json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), root)
    }

    /** 读两种形状：新的是 `{formatVersion, accounts}`，老的是裸数组。 */
    private fun decodeAccounts(text: String): List<StoredAccount> {
        val root = json.parseToJsonElement(text)
        val array = when (root) {
            is kotlinx.serialization.json.JsonArray -> root
            is kotlinx.serialization.json.JsonObject -> {
                root["accounts"] ?: return emptyList()
            }
            else -> return emptyList()
        }
        return json.decodeFromJsonElement(ListSerializer(StoredAccount.serializer()), array)
    }

    private fun missingField(field: String): Outcome<Unit> = Outcome.Failed(
        FailureReason(
            stage = strings.authStageStore,
            message = strings.accountMissingField(field),
            hint = strings.accountMissingFieldHint,
        ),
    )

    companion object {
        /**
         * 本程序会写的账号文件格式版本。
         *
         * 1 = 老形状（裸数组，没有版本号；读的时候当 1 看）。
         * 2 = `{formatVersion, accounts}`。
         *
         * 加字段不改它；只有**改了形状或改了字段含义**才加一 —— 这个数是给「旧程序
         * 该不该写」用的，不是给人看变更记录用的。
         */
        const val FORMAT_VERSION: Int = 2

        /** 默认位置：<gameRoot>/platypus/accounts.json，与实例、服务端索引平级。 */
        fun defaultIndexFile(gameRoot: FsPath): FsPath = ConfigFiles.under(gameRoot).accounts
    }
}

/**
 * 把一条记录里真正算秘密的两格换成密文。
 *
 * 只有 [StoredAccount.refreshToken] 与 [StoredAccount.clientToken] 加密：其余字段要拿来看
 * 账号列表、算「有没有这个游戏」，整条加密的话密钥一坏连列表都是空的。
 */
private fun StoredAccount.sealed(key: ByteArray): Outcome<StoredAccount> {
    val token = when (val done = LocalSecrets.seal(key, refreshToken)) {
        is Outcome.Ok -> done.value
        is Outcome.Failed -> return Outcome.Failed(done.reason)
        Outcome.Cancelled -> return Outcome.Cancelled
    }
    val client = when (val done = LocalSecrets.seal(key, clientToken)) {
        is Outcome.Ok -> done.value
        is Outcome.Failed -> return Outcome.Failed(done.reason)
        Outcome.Cancelled -> return Outcome.Cancelled
    }
    return Outcome.Ok(copy(refreshToken = token, clientToken = client))
}

/**
 * 把密文两格换回明文；解不开的格保留原样。
 *
 * 保留原样而不是清空：密钥坏掉时宁可留一串解不开的密文，也不能在一次无关的写入里
 * 把用户的令牌真删掉 —— 那份密钥要是还能找回来，记录就还是完整的。
 */
private fun StoredAccount.unsealed(key: ByteArray): StoredAccount {
    val token = LocalSecrets.open(key, refreshToken)
    val client = LocalSecrets.open(key, clientToken)
    if (token == null && client == null) return this
    return copy(refreshToken = token ?: refreshToken, clientToken = client ?: clientToken)
}
