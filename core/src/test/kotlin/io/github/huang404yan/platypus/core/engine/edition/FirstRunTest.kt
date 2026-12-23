package io.github.huang404yan.platypus.core.engine.edition

import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FirstRunTest {

    private fun settings(firstRunAt: Long = 0L, clientId: String = "", active: String = "") =
        LauncherSettings(
            firstRunAt = firstRunAt,
            microsoftClientId = clientId,
            activeAccountUuid = active,
        )

    /** 形状合法的样本 ID，只用来表示「这一份包内置了 ID」；不是任何真实凭据。 */
    private val SAMPLE_ID = "00000000-0000-0000-0000-000000000000"

    /**
     * 正式版夹具。默认**带 ID**：正常发出去的正式版由构建方把 ID 编进包里，
     * 不带 ID 的那一份（谁从源码自己编的）是特例，测的时候显式传 `clientId = ""`。
     */
    private fun formal(
        firstRunAt: Long = 0L,
        signedIn: Boolean = false,
        accountsLoaded: Boolean = true,
        clientId: String = SAMPLE_ID,
        ownsGame: Boolean = true,
    ) = FirstRun.state(
        settings(firstRunAt = firstRunAt, clientId = clientId),
        edition = Edition.FORMAL,
        signedIn = signedIn,
        accountsLoaded = accountsLoaded,
        accountOwnsGame = ownsGame,
    )

    /** 有完整服务端的孵化版（本地就是这样构建的）。shell 显式传 false，别让构建开关左右断言。 */
    private fun preview(firstRunAt: Long = 0L) = FirstRun.state(
        settings(firstRunAt = firstRunAt),
        edition = Edition.PREVIEW,
        shell = false,
    )

    /** 空壳包：-Pplatypus.shell 构建，包里没有任何下载与搜索服务地址。 */
    private fun previewShell(firstRunAt: Long = 0L) = FirstRun.state(
        settings(firstRunAt = firstRunAt),
        edition = Edition.PREVIEW,
        shell = true,
    )

    @Test
    fun `没走过引导时算首次启动`() {
        assertTrue(FirstRun.needed(settings()))
    }

    @Test
    fun `走过之后不再算首次启动`() {
        assertFalse(FirstRun.needed(settings(firstRunAt = 1L)))
        assertFalse(FirstRun.needed(settings(firstRunAt = 1_760_000_000_000L)))
    }

    @Test
    fun `孵化版可以关掉，正式版不行`() {
        assertTrue(preview().dismissible)
        assertFalse(formal().dismissible)
        assertEquals("先随便看看", preview().secondaryLabel())
        assertEquals(null, formal().secondaryLabel())
    }

    @Test
    fun `正式版没登录正版账号时要拦住`() {
        val state = formal(signedIn = false, accountsLoaded = true)
        assertTrue(state.blocked)
        assertEquals("先登录一个正版账号", state.title())
        assertEquals("去登录", state.primaryLabel())
    }

    @Test
    fun `登录了但那个账号没拥有游戏也要拦住`() {
        val state = formal(signedIn = true, accountsLoaded = true, ownsGame = false)
        assertTrue(state.blocked)
        assertEquals("这个账号不能进正式版", state.title())
        assertTrue(state.body().contains("持有记录"), state.body())
    }

    @Test
    fun `换了账号但新账号没有游戏时也拦`() {
        // 「一次即够」指的是一次引导，不是「这台机器验过一次就再也不看账号」。
        // 引导还没走过时，选着一个没拥有游戏的号仍然不合格。
        assertTrue(formal(firstRunAt = 0L, signedIn = true, ownsGame = false).blocked)
    }

    @Test
    fun `引导走过之后换号不再拦`() {
        // 用户定的口径：验证一次就够，照 PCL-CE、HMCL 的做法。
        val state = formal(firstRunAt = 1L, signedIn = true, ownsGame = false)
        assertFalse(state.blocked)
        assertFalse(state.show)
        assertFalse(state.needed)
    }

    @Test
    fun `引导走过之后没登录也不再拦`() {
        val state = formal(firstRunAt = 1L, signedIn = false, accountsLoaded = true)
        assertFalse(state.blocked)
        assertFalse(state.show)
    }

    @Test
    fun `账号已经合格时主按钮是开始使用而不是去登录`() {
        // 老版本升上来的用户：firstRunAt 还是 0，但账号早登录过、早就验过了。
        // 这时不该再把人往登录页赶一次。
        val state = formal(signedIn = true, accountsLoaded = true, ownsGame = true)
        assertTrue(state.needed)
        assertTrue(state.canProceed)
        assertEquals("开始使用", state.primaryLabel())
    }

    @Test
    fun `账号还没读出来时先不拦`() {
        // 第一帧按「没有账号」处理的话，每个正式版用户都会先看到一堵墙再半秒消失。
        val state = formal(signedIn = false, accountsLoaded = false)
        assertFalse(state.blocked)
        assertTrue(state.needed)
    }

    @Test
    fun `正式版登录过之后放行`() {
        val state = formal(signedIn = true, accountsLoaded = true)
        assertFalse(state.blocked)
        assertEquals("欢迎使用鸭嘴兽启动器", state.title())
        assertTrue(state.canProceed)
    }

    @Test
    fun `孵化版从来不拦，只是提示一次`() {
        val state = preview()
        assertTrue(state.needed)
        assertFalse(state.blocked)
        assertFalse(state.requiresSignIn)
        assertEquals("欢迎使用鸭嘴兽·孵化版", state.title())
        assertEquals("知道了", state.primaryLabel())
    }

    @Test
    fun `孵化版的提示要讲清怎么申请应用ID`() {
        val body = preview().body()
        assertTrue(body.contains("应用 ID"), body)
        assertTrue(body.contains("设置 → 账号"), body)
    }

    @Test
    fun `正式版被拦住时正文说明为什么要登录`() {
        val body = formal(signedIn = false, accountsLoaded = true).body()
        assertTrue(body.contains("正版账号"), body)
    }

    @Test
    fun `包里带了应用ID就不再让人去填`() {
        // 正式版由构建方把 ID 编进 BuildInfo.MS_CLIENT_ID，下载的人什么都不用填。
        // 对着这样一份包再讲「去填一个 ID」，只会让人以为坏了。
        val body = formal(
            signedIn = false,
            accountsLoaded = true,
            clientId = SAMPLE_ID,
        ).body()
        assertFalse(body.contains("没内置应用 ID"), body)
        assertFalse(body.contains("应用 ID"), body)
    }

    @Test
    fun `正式版没内置ID时不能把人拦死`() {
        // 拦住他去登录，他也没有能用的 ID：点「去登录」只会撞在「先去申请一个」上，
        // 而这个窗在正式版里又关不掉 —— 那就成了装完就用不了。
        val state = formal(signedIn = false, accountsLoaded = true, clientId = "")
        assertFalse(state.blocked)
        assertTrue(state.dismissible)
        assertTrue(state.show)   // 首次引导本身照弹，只是不拦
    }

    @Test
    fun `从源码自己编的正式版没ID时要说清缺什么`() {
        // 仓库里那一份永远是空串，谁从源码编一份正式版就会缺 ID。
        val body = formal(signedIn = false, accountsLoaded = true, clientId = "").body()
        assertTrue(body.contains("没内置应用 ID"), body)
        assertTrue(body.contains("设置 → 账号"), body)
    }

    @Test
    fun `走完引导写成的时间戳不会是零`() {
        // 写成 0 的话下次启动又会弹一次，而且用户看不出为什么。
        assertEquals(1L, FirstRun.doneAt(0L))
        assertEquals(5L, FirstRun.doneAt(5L))
    }

    @Test
    fun `当前通道跟着版本号走`() {
        val expected = if (Brand.isPreview) Edition.PREVIEW else Edition.FORMAL
        assertEquals(expected, Edition.current())
    }

    @Test
    fun `认不出的通道 id 退回当前构建`() {
        assertEquals(Edition.current(), Edition.of("nonsense"))
        assertEquals(Edition.current(), Edition.of(""))
    }

    @Test
    fun `通道 id 认得出两种写法`() {
        assertEquals(Edition.FORMAL, Edition.of("formal"))
        assertEquals(Edition.PREVIEW, Edition.of(" PREVIEW "))
    }

    @Test
    fun `没填应用ID时正式版也提示还没有ID`() {
        val state = formal(clientId = "")
        assertFalse(state.clientIdReady)
        assertTrue(state.clientProblem.orEmpty().contains("Client ID"), state.clientProblem.orEmpty())
    }

    @Test
    fun `填了合法的应用ID就算准备好了`() {
        val state = formal(clientId = SAMPLE_ID)
        assertTrue(state.clientIdReady)
        assertEquals(null, state.clientProblem)
    }

    @Test
    fun `空壳包的提示要讲清自己缺的是服务地址`() {
        // 空壳包里没有下载与搜索服务，照抄孵化版那句「不强制正版、离线也能玩」是误导：
        // 用户照着做完打开下载页还是一片空白，会当成坏了。
        val state = previewShell()
        assertEquals("欢迎使用鸭嘴兽·孵化版", state.title())
        val body = state.body()
        assertTrue(body.contains("空壳"), body)
        assertTrue(body.contains("服务地址"), body)
        assertTrue(body.contains("设置 → 下载设置 → 服务地址"), body)
    }

    @Test
    fun `空壳包不再推销申请应用ID`() {
        val body = previewShell().body()
        assertFalse(body.contains("应用 ID"), body)
        assertFalse(body.contains("离线也能进游戏"), body)
    }

    @Test
    fun `空壳包仍然只弹一次并且能关掉`() {
        val state = previewShell()
        assertTrue(state.needed)
        assertFalse(state.blocked)
        assertTrue(state.dismissible)
        assertEquals("知道了", state.primaryLabel())
        assertEquals("稍后去填", state.secondaryLabel())
    }

    @Test
    fun `有完整服务端的孵化版不显示空壳文案`() {
        val body = preview().body()
        assertFalse(body.contains("空壳"), body)
        assertEquals("先随便看看", preview().secondaryLabel())
    }
}
