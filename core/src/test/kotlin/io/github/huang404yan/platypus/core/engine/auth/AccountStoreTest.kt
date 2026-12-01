package io.github.huang404yan.platypus.core.engine.auth

import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath

class AccountStoreTest {

    private val dir: FsPath = Files.createTempDirectory("platypus-accounts").toFile().toFsPath()

    @AfterTest
    fun cleanUp() {
        LocalFiles.deleteTree(dir)
    }

    private fun repo() = JsonAccountRepository(dir.child("accounts.json"))

    /** 断言这一步确实写成了 —— 返 Unit 的 Outcome 只看它是不是 Ok。 */
    private fun Outcome<*>.mustOk() {
        assertTrue(this is Outcome.Ok, "应当成功，实际是 " + this)
    }

    private fun failure(done: Outcome<*>): FailureReason {
        assertTrue(done is Outcome.Failed, "应当返失败，实际是 " + done)
        return (done as Outcome.Failed).reason
    }

    private fun account(uuid: String, name: String, token: String = "rt-" + name) = StoredAccount(
        uuid = uuid,
        name = name,
        refreshToken = token,
    )

    @Test
    fun 存一条能原样读回来() = runBlocking {
        val repo = repo()
        repo.save(account("069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch")).mustOk()
        val list = repo.list()
        assertEquals(1, list.size)
        assertEquals("Notch", list[0].name)
        assertEquals("069a79f4-44e9-4726-a5be-fca90e38aaf5", list[0].uuid)
        assertEquals("rt-Notch", list[0].refreshToken)
        assertTrue(list[0].createdAt > 0)
    }

    @Test
    fun 同一个账号再登录一次不会长出两条() = runBlocking {
        val repo = repo()
        repo.save(account("069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch", "old")).mustOk()
        repo.save(account("069a79f444e94726a5befca90e38aaf5", "Notch", "new")).mustOk()
        val list = repo.list()
        assertEquals(1, list.size)
        assertEquals("new", list[0].refreshToken)
    }

    @Test
    fun 不同账号各存一份() = runBlocking {
        val repo = repo()
        repo.save(account("069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch")).mustOk()
        repo.save(account("853c80ef3c3749fdaa49938b674adae6", "jeb_")).mustOk()
        assertEquals(listOf("Notch", "jeb_"), repo.list().map { it.name })
    }

    @Test
    fun 删除只影响指定的那条() = runBlocking {
        val repo = repo()
        repo.save(account("069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch")).mustOk()
        repo.save(account("853c80ef3c3749fdaa49938b674adae6", "jeb_")).mustOk()
        repo.remove("069a79f444e94726a5befca90e38aaf5").mustOk()
        assertEquals(listOf("jeb_"), repo.list().map { it.name })
    }

    @Test
    fun 删不存在的账号不报错也不动别的() = runBlocking {
        val repo = repo()
        repo.save(account("069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch")).mustOk()
        repo.remove("00000000000000000000000000000000").mustOk()
        assertEquals(1, repo.list().size)
    }

    @Test
    fun 空的刷新令牌挡在写盘之前() = runBlocking {
        val repo = repo()
        val done = repo.save(StoredAccount(uuid = "069a79f4-44e9-4726-a5be-fca90e38aaf5", name = "x", refreshToken = " "))
        val reason = failure(done)
        assertEquals("保存账号", reason.stage)
        assertTrue(reason.message.contains("刷新令牌"), "应当说清缺的是刷新令牌，实际是 " + reason.message)
        assertTrue(reason.hint != null && reason.hint!!.isNotBlank(), "应当给一句怎么办")
        assertFalse(LocalFiles.isFile(dir.child("accounts.json")))
    }

    @Test
    fun 空的UUID挡在写盘之前() = runBlocking {
        val repo = repo()
        val reason = failure(repo.save(StoredAccount(uuid = "", name = "x", refreshToken = "rt")))
        assertEquals("保存账号", reason.stage)
        assertTrue(reason.message.contains("UUID"), "应当说清缺的是 UUID，实际是 " + reason.message)
        assertFalse(LocalFiles.isFile(dir.child("accounts.json")))
    }

    @Test
    fun 写不进盘时如实说而不是假装存上了() = runBlocking {
        val repo = repo()
        // 把 platypus 这个目录名先占成一个文件，makeDirs 就建不出目录，写必然失败。
        LocalFiles.writeText(dir.child("platypus"), "挡住")
        val blocked = JsonAccountRepository(dir.child("platypus").child("accounts.json"))
        val reason = failure(blocked.save(account("069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch")))
        assertTrue(reason.message.isNotBlank(), "必须带一句人话原因")
        assertTrue(reason.hint != null && reason.hint!!.isNotBlank(), "应当给一句怎么办")
        assertEquals(emptyList(), blocked.list())
    }

    @Test
    fun 索引文件坏了当没有而不是崩掉() = runBlocking {
        LocalFiles.writeText(dir.child("accounts.json"), "{这不是 JSON")
        assertEquals(emptyList(), repo().list())
    }

    @Test
    fun 空文件也当没有() = runBlocking {
        LocalFiles.writeText(dir.child("accounts.json"), "   ")
        assertEquals(emptyList(), repo().list())
    }

    @Test
    fun 默认索引跟实例与服务端放在一起() {
        val file = JsonAccountRepository.defaultIndexFile(FsPath("C:/mc"))
        assertEquals("C:/mc/platypus/accounts.json", file.text)
    }

    @Test
    fun 列表按创建时间排() = runBlocking {
        val repo = repo()
        repo.save(account("069a79f4-44e9-4726-a5be-fca90e38aaf5", "first").copy(createdAt = 100L)).mustOk()
        repo.save(account("853c80ef3c3749fdaa49938b674adae6", "second").copy(createdAt = 50L)).mustOk()
        assertEquals(listOf("second", "first"), repo.list().map { it.name })
    }

    @Test
    fun 存进去的UUID统一成带横线的写法() = runBlocking {
        val repo = repo()
        repo.save(account("069a79f444e94726a5befca90e38aaf5", "Notch")).mustOk()
        assertEquals("069a79f4-44e9-4726-a5be-fca90e38aaf5", repo.list()[0].uuid)
    }

    @Test
    fun 磁盘上的令牌是密文() = runBlocking {
        val repo = repo()
        repo.save(account("069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch", "rt-plain-secret")).mustOk()
        val raw = (LocalFiles.readText(dir.child("accounts.json")) as Outcome.Ok).value
        assertFalse(raw.contains("rt-plain-secret"), "刷新令牌不能以明文躺在文件里：" + raw)
        assertTrue(raw.contains("sealed:"), "应当写成密文，实际：" + raw)
        // 名字与 UUID 要留着明文：账号列表要靠它们画。
        assertTrue(raw.contains("Notch"))
        assertEquals("rt-plain-secret", repo.list()[0].refreshToken)
    }

    @Test
    fun 外置登录的clientToken也一起加密() = runBlocking {
        val repo = repo()
        val ygg = account("069a79f4-44e9-4726-a5be-fca90e38aaf5", "Steve", "access-secret").copy(
            kind = StoredAccount.KIND_YGGDRASIL,
            serverUrl = "https://littleskin.cn/api/yggdrasil",
            clientToken = "client-secret",
        )
        repo.save(ygg).mustOk()
        val raw = (LocalFiles.readText(dir.child("accounts.json")) as Outcome.Ok).value
        assertFalse(raw.contains("access-secret"))
        assertFalse(raw.contains("client-secret"))
        val back = repo.list().single()
        assertEquals("access-secret", back.refreshToken)
        assertEquals("client-secret", back.clientToken)
    }

    @Test
    fun 老版本写的明文文件照样读得动() = runBlocking {
        // 加密上线前写下的文件：两格都是明文，盘上没有 .key。
        LocalFiles.writeText(
            dir.child("accounts.json"),
            "[{\"uuid\":\"069a79f4-44e9-4726-a5be-fca90e38aaf5\",\"name\":\"Notch\",\"refreshToken\":\"old-plain\",\"createdAt\":1,\"lastLoginAt\":1}]",
        )
        val repo = repo()
        assertEquals("old-plain", repo.list().single().refreshToken)
        // 下一次写盘就整体迁到密文，不需要用户做什么。
        repo.save(account("853c80ef3c3749fdaa49938b674adae6", "Alex", "new-token")).mustOk()
        val raw = (LocalFiles.readText(dir.child("accounts.json")) as Outcome.Ok).value
        assertFalse(raw.contains("old-plain"), "老明文要在下一次写盘时一并迁成密文：" + raw)
        assertFalse(raw.contains("new-token"))
        assertEquals(setOf("old-plain", "new-token"), repo.list().map { it.refreshToken }.toSet())
    }

    @Test
    fun 密钥丢了账号列表还在只是解不开() = runBlocking {
        val repo = repo()
        repo.save(account("069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch", "rt-secret")).mustOk()
        // 密钥文件被删（同步盘漏传、用户手滑），密文还在。
        LocalFiles.delete(dir.child("accounts.key"))
        val list = repo.list()
        assertEquals(1, list.size, "密钥丢了也得把列表画出来，不能让用户以为账号没了")
        assertEquals("Notch", list[0].name)
        assertTrue(list[0].refreshToken.startsWith("sealed:"), "解不开的格子保留密文，绝不当成空串清掉")
    }

    @Test
    fun 密钥文件就放在账号文件旁边() = runBlocking {
        val repo = repo()
        repo.save(account("069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch")).mustOk()
        assertTrue(LocalFiles.isFile(dir.child("accounts.key")), "密钥要与账号文件同目录，挪目录时两个一起走")
        // 只是看一眼列表不该凭空造出密钥文件。
        val other = Files.createTempDirectory("platypus-accounts-peek").toFile().toFsPath()
        try {
            LocalFiles.writeText(
                other.child("accounts.json"),
                "[{\"uuid\":\"069a79f4-44e9-4726-a5be-fca90e38aaf5\",\"name\":\"Notch\",\"refreshToken\":\"plain\"}]",
            )
            JsonAccountRepository(other.child("accounts.json")).list()
            assertFalse(LocalFiles.isFile(other.child("accounts.key")), "只读列表不该生成密钥文件")
        } finally {
            LocalFiles.deleteTree(other)
        }
    }
}
