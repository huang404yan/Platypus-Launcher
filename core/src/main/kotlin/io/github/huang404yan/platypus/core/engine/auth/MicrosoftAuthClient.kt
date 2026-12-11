package io.github.huang404yan.platypus.core.engine.auth

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpMethod
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import java.net.URLEncoder

/**
 * 微软登录的网络层。
 *
 * 只做三件事：发请求、把 HTTP 状态翻成 [MicrosoftAuthException]、把「用户还没输完码」
 * 这种非错误状态自己消化掉。协议细节全在 [MicrosoftAuth] 里（那边不联网，好测）。
 *
 * 整条链路要走四次 Xbox 往返，实测 1–3 秒；设备码轮询那一步可能要等用户几十秒，
 * 所以全程 suspend，并且每一轮都 ensureActive()，用户点「取消」能立刻停。
 */
class MicrosoftAuthClient(
    private val userAgent: String = DEFAULT_USER_AGENT,
    private val connectTimeoutMillis: Int = 15_000,
    private val readTimeoutMillis: Int = 30_000,
    private val strings: UiStrings = UiStringsZhCn,
) {

    /** 发请求走统一的那一层，UA 与超时按构造参数传下去。 */
    private val http: Http = JvmHttp(
        userAgent = userAgent,
        defaultConnectTimeoutMillis = connectTimeoutMillis,
        defaultReadTimeoutMillis = readTimeoutMillis,
    )

    /**
     * 拿设备码。这一步不需要任何凭据，调用完就该把 [DeviceCodeGrant.userCode] 显示给用户。
     */
    suspend fun requestDeviceCode(clientId: String = MicrosoftEndpoints.DEFAULT_CLIENT_ID): DeviceCodeGrant {
        // 空 ID 在本地就挡掉：发出去只会换回一个 AADSTS700016，用户看不懂。
        val resolved = MicrosoftAuth.requireClientId(clientId, strings)
        // HttpFailure 是本类的私有异常：漏出去界面只能显示一段原始 JSON。
        val body = try {
            postForm(MicrosoftEndpoints.DEVICE_CODE_URL, MicrosoftAuth.deviceCodeForm(resolved))
        } catch (e: HttpFailure) {
            throw e.asAuthException()
        }
        return MicrosoftAuth.parseDeviceCode(body, strings)
    }

    /**
     * 轮询等待用户在浏览器里输完码。
     *
     * 轮询间隔取微软返回的 interval（通常 5 秒），并且**严格遵守** —— 打快了会拿到
     * slow_down，反而更慢。总时长按 expires_in 算，超了就抛。
     *
     * [onTick] 每轮调一次，界面可以用它显示「还剩 N 秒」，也可以什么都不做。
     */
    suspend fun awaitTokens(
        grant: DeviceCodeGrant,
        clientId: String = MicrosoftEndpoints.DEFAULT_CLIENT_ID,
        onTick: (remainingSeconds: Int) -> Unit = {},
    ): OAuthTokens {
        // 轮询用的 ID 必须与拿设备码那一步是同一个，否则微软会说码对不上。
        val resolved = MicrosoftAuth.requireClientId(clientId, strings)
        val deadline = System.currentTimeMillis() + grant.expiresInSeconds * 1000L
        var interval = grant.intervalSeconds.coerceAtLeast(1).toLong()
        while (true) {
            currentCoroutineContext().ensureActive()
            val remaining = ((deadline - System.currentTimeMillis()) / 1000L).toInt()
            if (remaining <= 0) {
                throw MicrosoftAuthException(
                    strings.authDeviceCodeTimeout(grant.expiresInSeconds),
                    problem = AccountProblem.LOGIN_TIMEOUT,
                )
            }
            onTick(remaining)
            delay(interval * 1000L)

            val outcome = try {
                val body = postForm(MicrosoftEndpoints.TOKEN_URL, MicrosoftAuth.pollForm(resolved, grant.deviceCode))
                PollOutcome.Success(MicrosoftAuth.parseTokens(body, strings))
            } catch (e: HttpFailure) {
                val code = e.oauthError
                when (code) {
                    // 用户还没输完，继续等。
                    "authorization_pending" -> PollOutcome.Pending
                    "slow_down" -> {
                        interval += 5
                        PollOutcome.Pending
                    }
                    null -> throw MicrosoftAuthException(
                        strings.authTokenHttpError(e.status),
                        e,
                        AccountProblem.UNKNOWN,
                    )
                    else -> throw MicrosoftAuthException(
                        MicrosoftAuth.describeOAuthError(code, e.oauthDescription, strings),
                        e,
                        AccountFailure.fromOAuthCode(code),
                    )
                }
            }
            when (outcome) {
                is PollOutcome.Success -> return outcome.tokens
                PollOutcome.Pending -> Unit
            }
        }
    }

    /**
     * 用 refresh_token 换一份新的 access_token。
     *
     * 刷新时微软可能不发新的 refresh_token（那说明旧的还能继续用），所以返回结果里
     * 空的 refresh_token 要由调用方保留旧值 —— 这里不替它做主。
     */
    suspend fun refresh(refreshToken: String, clientId: String = MicrosoftEndpoints.DEFAULT_CLIENT_ID): OAuthTokens {
        // 刷新必须用登录时那个 ID：微软把 refresh_token 与应用绑定，换了 ID 一律 invalid_grant。
        val resolved = MicrosoftAuth.requireClientId(clientId, strings)
        // 这一步是启动路径上最常失败的一处（凭据被作废就是它），原来会把 HttpFailure
        // 直接漏到界面，用户看到的是「HTTP 400：{"error":"invalid_grant"...}」。
        val body = try {
            postForm(MicrosoftEndpoints.TOKEN_URL, MicrosoftAuth.refreshForm(resolved, refreshToken))
        } catch (e: HttpFailure) {
            throw e.asAuthException()
        }
        return MicrosoftAuth.parseTokens(body, strings)
    }

    /**
     * 从 OAuth 令牌一路走到 MC 档案。返回档案 + 一份能长期用的 refresh_token。
     *
     * 中间任何一步失败都抛，文案已经翻成人话。
     */
    suspend fun authenticate(accessToken: String, refreshToken: String): MinecraftLogin {
        val xbl = try {
            postJson(MicrosoftEndpoints.XBL_URL, MicrosoftAuth.xblBody(accessToken))
        } catch (e: HttpFailure) {
            throw e.asAuthException()
        }
        val xblToken = MicrosoftAuth.parseXbl(xbl, strings)

        val xsts = try {
            postJson(MicrosoftEndpoints.XSTS_URL, MicrosoftAuth.xstsBody(xblToken))
        } catch (e: HttpFailure) {
            throw MicrosoftAuthException(
                MicrosoftAuth.describeXstsError(e.xerrOrThrow(), strings),
                e,
                AccountFailure.fromXsts(e.xerrOrThrow()),
            )
        }
        val xbox = MicrosoftAuth.parseXsts(xsts, strings)

        // MC 这几步原来直接漏 HttpFailure 出去：界面拿到的是「HTTP 401：{...一段 JSON}」，
        // 而 describeMcLoginStatus 早就写好了 401/403/429/503/封禁各自的说法，一直没被调用。
        val mcBody = try {
            postJson(
                MicrosoftEndpoints.MC_LOGIN_URL,
                MicrosoftAuth.mcLoginBody(xbox.token, xbox.userHash),
            )
        } catch (e: HttpFailure) {
            throw e.asAuthException()
        }
        val mcToken = MicrosoftAuth.parseMcLogin(mcBody, strings)

        val entitlements = try {
            get(MicrosoftEndpoints.MC_ENTITLEMENTS_URL, mcToken)
        } catch (e: HttpFailure) {
            throw e.asAuthException()
        }
        if (!MicrosoftAuth.hasGameEntitlement(entitlements, strings)) {
            throw MicrosoftAuthException(
                strings.authNotOwned,
                problem = AccountProblem.NOT_OWNED,
            )
        }

        val profileBody = try {
            get(MicrosoftEndpoints.MC_PROFILE_URL, mcToken)
        } catch (e: HttpFailure) {
            throw e.asAuthException()
        }
        val profile = MicrosoftAuth.parseProfile(profileBody, strings)
        val session = Session(
            username = profile.name,
            uuid = MicrosoftAuth.compactUuid(profile.id),
            accessToken = mcToken,
            userType = "msa",
        )
        return MinecraftLogin(profile = profile, session = session, refreshToken = refreshToken)
    }

    // ---- 内部 ----

    private sealed interface PollOutcome {
        data class Success(val tokens: OAuthTokens) : PollOutcome
        data object Pending : PollOutcome
    }

    private suspend fun postForm(url: String, fields: Map<String, String>): String {
        val encoded = fields.entries.joinToString("&") { (k, v) -> encode(k) + "=" + encode(v) }
        return request(HttpMethod.POST, url, encoded, "application/x-www-form-urlencoded")
    }

    private suspend fun postJson(url: String, json: String): String {
        return request(HttpMethod.POST, url, json, "application/json")
    }

    private suspend fun get(url: String, bearer: String): String {
        return request(HttpMethod.GET, url, null, null, bearer)
    }

    /**
     * 统一的一次请求。非 2xx 一律抛 [HttpFailure]，由调用方决定怎么翻 —— 因为同样
     * 一个 400，OAuth 那边是「码不对」、XSTS 那边是「没注册 Xbox 账号」。
     */
    private suspend fun request(
        method: HttpMethod,
        url: String,
        body: String?,
        contentType: String?,
        bearer: String? = null,
    ): String {
        val headers = buildMap {
            put("Accept", "application/json")
            put("Accept-Language", "en-US,en;q=0.5")
            if (contentType != null) put("Content-Type", contentType)
            if (bearer != null) put("Authorization", "Bearer " + bearer)
        }
        val outcome = http.execute(
            HttpRequest(
                url = url,
                method = method,
                body = body,
                headers = headers,
                connectTimeoutMillis = connectTimeoutMillis,
                readTimeoutMillis = readTimeoutMillis,
            ),
        )
        return when (outcome) {
            is Outcome.Ok -> {
                val response = outcome.value
                if (!response.ok) throw HttpFailure(response.status, response.text)
                response.text
            }
            // 走到这里一定是网络层：这条文案原来就写着「检查网络或代理」，只是没标分类，
            // 界面把它和「凭据作废」归成同一句「去重新登录」。
            is Outcome.Failed -> throw MicrosoftAuthException(
                strings.authNetwork(outcome.reason.message),
                outcome.reason.cause,
                AccountProblem.NETWORK,
            )
            Outcome.Cancelled -> throw CancellationException(strings.authCancelled)
        }
    }

    /** 非 2xx 的响应。[oauthError] 与 [xerr] 都是「这次失败该怎么解释」的线索。 */
    private inner class HttpFailure(val status: Int, val body: String) :
        RuntimeException("HTTP " + status + "：" + body.take(200)) {

        val oauthError: String? = runCatching {
            LENIENT.parseToJsonElement(body).jsonObject["error"]?.jsonPrimitive?.content
        }.getOrNull()

        val oauthDescription: String = runCatching {
            LENIENT.parseToJsonElement(body)
                .jsonObject["error_description"]?.jsonPrimitive?.content
        }.getOrNull().orEmpty()

        /**
         * 翻成带分类的公开异常。
         *
         * 分类按「这一步拿状态码能说出什么」来定：OAuth 端点看 error 字段，MC 端点看
         * 状态码与 ACCOUNT_SUSPENDED。说不出具体原因时归 UNKNOWN，交给界面那句兜底。
         */
        fun asAuthException(): MicrosoftAuthException {
            val code = oauthError
            // OAuth 端点会带 error 字段，MC 端点不会 —— 靠这个区分是哪一种回话。
            if (code != null) {
                return MicrosoftAuthException(
                    MicrosoftAuth.describeOAuthError(code, oauthDescription, strings),
                    this,
                    AccountFailure.fromOAuthCode(code),
                )
            }
            val problem = AccountFailure.fromMcStatus(status, body)
            // MC 端点认得出原因时用那句写好的文案；认不出就老实说回了什么，别编。
            val text = if (problem != AccountProblem.UNKNOWN) {
                MicrosoftAuth.describeMcLoginStatus(status, body, strings)
            } else {
                strings.authServerHttpError(status, body.take(120).replace("\n", " "))
            }
            return MicrosoftAuthException(text, this, problem)
        }

        /** XSTS 失败时把错误码放在 XErr 字段里；没有就是 0（对应「未知」那条文案）。 */
        fun xerrOrThrow(): Long = runCatching {
            LENIENT.parseToJsonElement(body).jsonObject["XErr"]?.jsonPrimitive?.content?.toLongOrNull()
        }.getOrNull() ?: 0L

    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    companion object {
        const val DEFAULT_USER_AGENT =
            "PlatypusLauncher/0.1 (+https://github.com/huang404yan/Platypus-Launcher)"

        private val LENIENT = Json { ignoreUnknownKeys = true; isLenient = true }
    }
}

/** 一整条链路走完的结果。refresh_token 要存起来，下次启动直接刷新，不用再输码。 */
data class MinecraftLogin(
    val profile: MinecraftProfile,
    val session: Session,
    val refreshToken: String,
) {
    /** 启动参数直接吃这个：MC 令牌 + 正版名字 + 去横线的 UUID，userType 固定 msa。 */
    fun toSession(): Session = session
}
