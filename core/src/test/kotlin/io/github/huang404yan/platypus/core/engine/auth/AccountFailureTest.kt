package io.github.huang404yan.platypus.core.engine.auth

import java.io.IOException
import java.net.ConnectException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * 换会话失败之后，界面凭什么说「所以现在该做什么」。
 *
 * 这些断言守的是一条线：重登能修的和重登没用的不许说成同一句。
 * 在此之前界面给所有失败都追加「去重新登录，或者改用离线模式」。
 */
class AccountFailureTest {

    @Test
    fun 抛异常时自带的分类优先于按原因猜() {
        val e = MicrosoftAuthException("凭据失效了", IOException("socket"), AccountProblem.CREDENTIAL_EXPIRED)
        assertEquals(AccountProblem.CREDENTIAL_EXPIRED, AccountFailure.classify(e))
    }

    @Test
    fun 没标分类的异常沿原因链认出断网() {
        val e = MicrosoftAuthException("换令牌失败", ConnectException("Connection refused"))
        assertEquals(AccountProblem.NETWORK, AccountFailure.classify(e))
    }

    @Test
    fun 包了两层的IO异常也能认出断网() {
        val inner = IOException("no route to host")
        val middle = RuntimeException("重试三次都失败", inner)
        assertEquals(AccountProblem.NETWORK, AccountFailure.classify(middle))
    }

    @Test
    fun 认不出的异常不硬说成断网() {
        assertEquals(AccountProblem.UNKNOWN, AccountFailure.classify(IllegalStateException("随便什么")))
    }

    @Test
    fun 凭据作废与这次没走完不是一类() {
        assertEquals(AccountProblem.CREDENTIAL_EXPIRED, AccountFailure.fromOAuthCode("invalid_grant"))
        assertEquals(AccountProblem.LOGIN_TIMEOUT, AccountFailure.fromOAuthCode("expired_token"))
        assertEquals(AccountProblem.LOGIN_TIMEOUT, AccountFailure.fromOAuthCode("bad_verification_code"))
    }

    @Test
    fun 应用ID填错归到配置而不是账号() {
        assertEquals(AccountProblem.CLIENT_CONFIG, AccountFailure.fromOAuthCode("unauthorized_client"))
        assertEquals(AccountProblem.CLIENT_CONFIG, AccountFailure.fromOAuthCode("invalid_client"))
    }

    @Test
    fun 限流单独一类因为重试只会更糟() {
        assertEquals(AccountProblem.TOO_FREQUENT, AccountFailure.fromOAuthCode("slow_down"))
        assertEquals(AccountProblem.TOO_FREQUENT, AccountFailure.fromMcStatus(429, ""))
    }

    @Test
    fun 四种XSTS错误各归各的类() {
        assertEquals(AccountProblem.BANNED, AccountFailure.fromXsts(2148916227L))
        assertEquals(AccountProblem.NO_XBOX, AccountFailure.fromXsts(2148916233L))
        assertEquals(AccountProblem.REGION, AccountFailure.fromXsts(2148916235L))
        assertEquals(AccountProblem.MINOR, AccountFailure.fromXsts(2148916238L))
        assertEquals(AccountProblem.UNKNOWN, AccountFailure.fromXsts(1L))
    }

    @Test
    fun 封禁优先于状态码() {
        // 封禁账号回的状态码可能是 401 也可能是 403，只有 body 里的 ACCOUNT_SUSPENDED 能说准。
        assertEquals(AccountProblem.BANNED, AccountFailure.fromMcStatus(403, "ACCOUNT_SUSPENDED"))
        assertEquals(AccountProblem.BANNED, AccountFailure.fromMcStatus(401, "AN_ACCOUNT_SUSPENDED_ERROR"))
    }

    @Test
    fun 每一类都给得出一句能照做的话() {
        for (problem in AccountProblem.entries) {
            val text = AccountFailure.advise(problem)
            assertTrue(text.isNotBlank(), problem.name)
        }
    }

    @Test
    fun 断网那条不劝人重新登录() {
        val text = AccountFailure.advise(AccountProblem.NETWORK)
        assertTrue(text.contains("不用重新登录"), text)
        // 这一条最要紧：断网时点「重新登录」只会失败得更彻底。
        assertFalse(text.contains("点那一行的「重新登录」"), text)
    }

    @Test
    fun 重登修不好的那几类要直说换账号() {
        assertTrue(AccountFailure.advise(AccountProblem.BANNED).contains("换账号"))
        assertTrue(AccountFailure.advise(AccountProblem.NOT_OWNED).contains("得换账号"))
        assertTrue(AccountFailure.advise(AccountProblem.REGION).contains("换账号也一样"))
        // 它们都不该顺带说「不用删账号」—— 那是给凭据失效那类的话。
        for (problem in listOf(AccountProblem.BANNED, AccountProblem.NOT_OWNED, AccountProblem.REGION)) {
            assertFalse(AccountFailure.advise(problem).contains("不用删账号"), problem.name)
        }
    }

    @Test
    fun 凭据失效与不知道原因的处置不一样() {
        assertNotEquals(
            AccountFailure.advise(AccountProblem.CREDENTIAL_EXPIRED),
            AccountFailure.advise(AccountProblem.UNKNOWN),
        )
        assertTrue(AccountFailure.advise(AccountProblem.CREDENTIAL_EXPIRED).contains("重新登录"))
    }
}
