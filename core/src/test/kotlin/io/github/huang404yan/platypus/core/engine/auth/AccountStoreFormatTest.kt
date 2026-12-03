package io.github.huang404yan.platypus.core.engine.auth

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 账号文件的格式版本与只读保护。
 *
 * 这一层要防的不是「读到坏文件」，而是「**旧版本把新版本写的字段写没了**」：
 * 账号文件跨版本共享，旧程序读的时候 ignoreUnknownKeys 会把不认识的字段默默丢掉，
 * 再存一次就永久删了。对账号来说这不是少个设置，是升级过的那份被降级程序写坏。
 */
class AccountStoreFormatTest {

    private fun tempDir(): FsPath =
        Files.createTempDirectory("platypus-account-format").toFile().toFsPath()

    private fun account(uuid: String = "11111111-2222-3333-4444-555555555555") = StoredAccount(
        uuid = uuid,
        name = "Dev",
        refreshToken = "rt-token-value",
    )

    @Test
    fun writingProducesTheVersionedShape() = runBlocking {
        val base = tempDir()
        try {
            val repo = JsonAccountRepository(base.child("accounts.json"))
            assertTrue(repo.save(account()) is Outcome.Ok)
            val text = (LocalFiles.readText(base.child("accounts.json")) as Outcome.Ok).value
            assertTrue(text.contains("formatVersion"), text.take(120))
            assertTrue(text.contains("\"accounts\""), text.take(120))
            // 令牌是密文，不出现明文。
            assertTrue(!text.contains("rt-token-value"), "令牌不该以明文落盘")
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun legacyBareArrayIsStillReadable() = runBlocking {
        val base = tempDir()
        try {
            // 老形状：裸数组、令牌明文（那时还没加密）。读得动才谈得上迁移。
            val legacy = """[{"uuid":"11111111-2222-3333-4444-555555555555","name":"Dev","refreshToken":"plain-rt"}]"""
            LocalFiles.writeText(base.child("accounts.json"), legacy)
            val repo = JsonAccountRepository(base.child("accounts.json"))
            val list = repo.list()
            assertEquals(1, list.size)
            assertEquals("Dev", list[0].name)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun newerFormatVersionBlocksWrites() = runBlocking {
        val base = tempDir()
        try {
            val file = base.child("accounts.json")
            // 模拟「被更新的版本写过」：版本号比本程序认识的大。
            val text = "{\"formatVersion\": " + (JsonAccountRepository.FORMAT_VERSION + 1) + ", \"accounts\": []}"
            LocalFiles.writeText(file, text)
            val repo = JsonAccountRepository(file)
            val saved = repo.save(account())
            val failed = saved as Outcome.Failed
            assertEquals("保存账号", failed.reason.stage)
            assertTrue(failed.reason.message.contains("格式版本"), failed.reason.message)
            assertTrue(failed.reason.hint.orEmpty().contains("只读不写"), failed.reason.hint.orEmpty())
            // 文件一个字都没被改。
            assertEquals(text, (LocalFiles.readText(file) as Outcome.Ok).value)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun newerFormatVersionBlocksRemove() = runBlocking {
        val base = tempDir()
        try {
            val file = base.child("accounts.json")
            LocalFiles.writeText(file, "{\"formatVersion\": " + (JsonAccountRepository.FORMAT_VERSION + 1) + ", \"accounts\": []}")
            val repo = JsonAccountRepository(file)
            assertTrue(repo.remove("11111111-2222-3333-4444-555555555555") is Outcome.Failed)
            assertTrue(repo.removeKey("anything") is Outcome.Failed)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun readingStaysAllowedEvenWhenWritesAreBlocked() = runBlocking {
        val base = tempDir()
        try {
            val file = base.child("accounts.json")
            // 更高版本的文件里确实有一条账号；读要能看到它。
            val text = "{\"formatVersion\": " + (JsonAccountRepository.FORMAT_VERSION + 1) +
                ", \"accounts\": [{\"uuid\":\"11111111-2222-3333-4444-555555555555\",\"name\":\"Newer\",\"refreshToken\":\"x\"}]}"
            LocalFiles.writeText(file, text)
            val repo = JsonAccountRepository(file)
            val list = repo.list()
            assertEquals(1, list.size)
            assertEquals("Newer", list[0].name)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun sameVersionIsWritable() = runBlocking {
        val base = tempDir()
        try {
            val file = base.child("accounts.json")
            LocalFiles.writeText(file, "{\"formatVersion\": " + JsonAccountRepository.FORMAT_VERSION + ", \"accounts\": []}")
            val repo = JsonAccountRepository(file)
            assertTrue(repo.save(account()) is Outcome.Ok)
            assertEquals(1, repo.list().size)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun missingVersionCountsAsOld() = runBlocking {
        val base = tempDir()
        try {
            val file = base.child("accounts.json")
            // 有 accounts 但没写版本号：当老文件看，允许写。
            LocalFiles.writeText(file, "{\"accounts\": []}")
            val repo = JsonAccountRepository(file)
            assertTrue(repo.save(account()) is Outcome.Ok)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }
}
