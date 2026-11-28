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
}
