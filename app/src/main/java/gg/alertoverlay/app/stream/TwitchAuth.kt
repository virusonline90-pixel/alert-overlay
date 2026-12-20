package gg.alertoverlay.app.stream

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Vinculacao com a Twitch via OAuth 2.0 Device Code Grant Flow (cliente
 * publico, sem client secret). Depois de vinculada, a stream key e' buscada
 * pela API Helix usando o escopo channel:read:stream_key, sem o usuario
 * precisar colar a chave.
 *
 * Tokens ficam em SharedPreferences privadas (arquivo "twitch_auth"), fora do
 * SettingsJson/backup, e nunca sao impressos em log ou mensagens de erro.
 */
enum class TwitchAuthErrorKind {
    DENIED, EXPIRED, NETWORK, INVALID_CLIENT, SESSION, SERVER, UNKNOWN
}

class TwitchAuthException(
    message: String,
    val kind: TwitchAuthErrorKind = TwitchAuthErrorKind.UNKNOWN
) : Exception(message)

data class TwitchDeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresIn: Int,
    val interval: Int
)

data class TwitchAccount(
    val userId: String,
    val login: String,
    val displayName: String
)

internal data class OAuthToken(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long
)

object TwitchAuthStore {
    private const val PREFS = "twitch_auth"
    private const val K_CLIENT_ID = "client_id"
    private const val K_ACCESS = "access_token"
    private const val K_REFRESH = "refresh_token"
    private const val K_EXPIRES = "expires_at"
    private const val K_USER_ID = "user_id"
    private const val K_LOGIN = "login"
    private const val K_DISPLAY = "display_name"

    data class Session(
        val clientId: String = "",
        val accessToken: String = "",
        val refreshToken: String = "",
        val expiresAt: Long = 0L,
        val userId: String = "",
        val login: String = "",
        val displayName: String = ""
    ) {
        val isLinked: Boolean
            get() = accessToken.isNotBlank() && userId.isNotBlank()
    }

    fun load(context: Context): Session {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Session(
            clientId = p.getString(K_CLIENT_ID, "").orEmpty(),
            accessToken = p.getString(K_ACCESS, "").orEmpty(),
            refreshToken = p.getString(K_REFRESH, "").orEmpty(),
            expiresAt = p.getLong(K_EXPIRES, 0L),
            userId = p.getString(K_USER_ID, "").orEmpty(),
            login = p.getString(K_LOGIN, "").orEmpty(),
            displayName = p.getString(K_DISPLAY, "").orEmpty()
        )
    }

    fun saveClientId(context: Context, clientId: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(K_CLIENT_ID, clientId.trim())
            .apply()
    }

    internal fun saveSession(
        context: Context,
        clientId: String,
        token: OAuthToken,
        account: TwitchAccount
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(K_CLIENT_ID, clientId.trim())
            .putString(K_ACCESS, token.accessToken)
            .putString(K_REFRESH, token.refreshToken)
            .putLong(K_EXPIRES, token.expiresAt)
            .putString(K_USER_ID, account.userId)
            .putString(K_LOGIN, account.login)
            .putString(K_DISPLAY, account.displayName)
            .apply()
    }

    internal fun saveToken(context: Context, session: Session, token: OAuthToken) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(K_ACCESS, token.accessToken)
            .putString(K_REFRESH, token.refreshToken)
            .putLong(K_EXPIRES, token.expiresAt)
            .apply()
    }

    /** Remove tokens/conta, mantendo o Client ID para a proxima vinculacao. */
    fun clearSession(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        p.edit()
            .remove(K_ACCESS)
            .remove(K_REFRESH)
            .remove(K_EXPIRES)
            .remove(K_USER_ID)
            .remove(K_LOGIN)
            .remove(K_DISPLAY)
            .apply()
    }
}

object TwitchAuth {
    private const val HOST_ID = "https://id.twitch.tv"
    private const val HOST_API = "https://api.twitch.tv"
    private const val SCOPES = "channel:read:stream_key"
    private const val TIMEOUT_MS = 15_000
    private const val DEVICE_GRANT = "urn:ietf:params:oauth:grant-type:device_code"

    private data class HttpResult(val code: Int, val body: String)

    /** Inicia o Device Code Flow e devolve o codigo para o usuario autorizar. */
    suspend fun requestDeviceCode(clientId: String): TwitchDeviceCode =
        withContext(Dispatchers.IO) {
            val res = postForm(
                "$HOST_ID/oauth2/device",
                mapOf(
                    "client_id" to clientId,
                    "scopes" to SCOPES,
                    "scope" to SCOPES
                )
            )
            if (res.code !in 200..299) throw errorFrom(res, TwitchAuthErrorKind.INVALID_CLIENT)
            val o = runCatching { JSONObject(res.body) }.getOrNull()
                ?: throw TwitchAuthException("device code invalido", TwitchAuthErrorKind.SERVER)
            val device = o.optString("device_code")
            val userCode = o.optString("user_code")
            if (device.isBlank() || userCode.isBlank()) {
                throw TwitchAuthException("device code ausente", TwitchAuthErrorKind.SERVER)
            }
            TwitchDeviceCode(
                deviceCode = device,
                userCode = userCode,
                verificationUri = o.optString("verification_uri")
                    .ifBlank { "https://www.twitch.tv/activate" },
                expiresIn = o.optInt("expires_in", 1800).coerceAtLeast(60),
                interval = o.optInt("interval", 5).coerceAtLeast(2)
            )
        }

    /**
     * Fluxo completo: pede o codigo, avisa a UI (onDeviceCode), aguarda a
     * autorizacao e salva a sessao. Roda no dispatcher do chamador.
     */
    suspend fun link(
        context: Context,
        clientId: String,
        onDeviceCode: (TwitchDeviceCode) -> Unit
    ): TwitchAccount {
        val device = requestDeviceCode(clientId)
        onDeviceCode(device)
        val token = pollForToken(clientId, device)
        val account = fetchUser(clientId, token.accessToken)
        TwitchAuthStore.saveSession(context, clientId, token, account)
        return account
    }

    private suspend fun pollForToken(
        clientId: String,
        device: TwitchDeviceCode
    ): OAuthToken {
        val deadline = System.currentTimeMillis() + device.expiresIn * 1000L
        var intervalMs = device.interval * 1000L
        var networkFailures = 0
        while (System.currentTimeMillis() < deadline) {
            delay(intervalMs)
            val res = try {
                withContext(Dispatchers.IO) {
                    postForm(
                        "$HOST_ID/oauth2/token",
                        mapOf(
                            "client_id" to clientId,
                            "scopes" to SCOPES,
                            "scope" to SCOPES,
                            "device_code" to device.deviceCode,
                            "grant_type" to DEVICE_GRANT
                        )
                    )
                }
            } catch (_: Throwable) {
                networkFailures++
                if (networkFailures >= 4) {
                    throw TwitchAuthException("network", TwitchAuthErrorKind.NETWORK)
                }
                continue
            }
            networkFailures = 0
            if (res.code in 200..299) return parseToken(res.body, previousRefresh = "")
            val msg = errorMessage(res)
            val low = msg.lowercase()
            when {
                low.contains("authorization_pending") || low.contains("pending") -> Unit
                low.contains("slow_down") || low.contains("slow down") -> {
                    intervalMs = (intervalMs + 5_000L).coerceAtMost(30_000L)
                }
                low.contains("access_denied") || low.contains("denied") ->
                    throw TwitchAuthException(msg, TwitchAuthErrorKind.DENIED)
                low.contains("expired") ->
                    throw TwitchAuthException(msg, TwitchAuthErrorKind.EXPIRED)
                low.contains("invalid client") || low.contains("invalid_client") ||
                    low.contains("client id") ->
                    throw TwitchAuthException(msg, TwitchAuthErrorKind.INVALID_CLIENT)
                else -> throw TwitchAuthException(msg, TwitchAuthErrorKind.SERVER)
            }
        }
        throw TwitchAuthException("expired", TwitchAuthErrorKind.EXPIRED)
    }

    private suspend fun fetchUser(clientId: String, accessToken: String): TwitchAccount =
        withContext(Dispatchers.IO) {
            val res = helixGet(clientId, accessToken, "/helix/users")
            if (res.code !in 200..299) throw errorFrom(res, TwitchAuthErrorKind.SESSION)
            val o = JSONObject(res.body)
            val data = o.optJSONArray("data")
            val user = if (data != null && data.length() > 0) data.optJSONObject(0) else null
                ?: throw TwitchAuthException("usuario ausente", TwitchAuthErrorKind.SERVER)
            val id = user.optString("id")
            val login = user.optString("login")
            if (id.isBlank() || login.isBlank()) {
                throw TwitchAuthException("usuario invalido", TwitchAuthErrorKind.SERVER)
            }
            TwitchAccount(
                userId = id,
                login = login,
                displayName = user.optString("display_name").ifBlank { login }
            )
        }

    /**
     * Busca a stream key do canal vinculado. Renova o token se estiver perto
     * de expirar ou se a API responder 401.
     */
    suspend fun fetchStreamKey(context: Context): String {
        var session = TwitchAuthStore.load(context)
        val clientId = session.clientId
        if (!session.isLinked || clientId.isBlank()) {
            throw TwitchAuthException("nao vinculado", TwitchAuthErrorKind.SESSION)
        }
        if (session.expiresAt <= System.currentTimeMillis() + 60_000L) {
            session = refreshToken(context, session)
        }
        var res = helixGet(
            clientId,
            session.accessToken,
            "/helix/streams/key?broadcaster_id=${enc(session.userId)}"
        )
        if (res.code == 401) {
            session = refreshToken(context, session)
            res = helixGet(
                clientId,
                session.accessToken,
                "/helix/streams/key?broadcaster_id=${enc(session.userId)}"
            )
        }
        if (res.code !in 200..299) {
            val kind = if (res.code == 401 || res.code == 403) {
                TwitchAuthErrorKind.SESSION
            } else {
                TwitchAuthErrorKind.SERVER
            }
            throw errorFrom(res, kind)
        }
        val data = JSONObject(res.body).optJSONArray("data")
        val item = if (data != null && data.length() > 0) data.optJSONObject(0) else null
        val key = item?.optString("stream_key").orEmpty().trim()
        if (key.isBlank()) {
            throw TwitchAuthException("stream key vazia", TwitchAuthErrorKind.SERVER)
        }
        return key
    }

    private suspend fun refreshToken(
        context: Context,
        session: TwitchAuthStore.Session
    ): TwitchAuthStore.Session {
        val clientId = session.clientId
        if (session.refreshToken.isBlank()) {
            throw TwitchAuthException("refresh token ausente", TwitchAuthErrorKind.SESSION)
        }
        val res = withContext(Dispatchers.IO) {
            postForm(
                "$HOST_ID/oauth2/token",
                mapOf(
                    "client_id" to clientId,
                    "grant_type" to "refresh_token",
                    "refresh_token" to session.refreshToken
                )
            )
        }
        if (res.code !in 200..299) {
            throw TwitchAuthException(
                errorMessage(res),
                TwitchAuthErrorKind.SESSION
            )
        }
        val token = parseToken(res.body, previousRefresh = session.refreshToken)
        TwitchAuthStore.saveToken(context, session, token)
        return session.copy(
            accessToken = token.accessToken,
            refreshToken = token.refreshToken,
            expiresAt = token.expiresAt
        )
    }

    /** Revoga (melhor esforco) e apaga os tokens locais. */
    suspend fun unlink(context: Context) {
        val session = TwitchAuthStore.load(context)
        if (session.accessToken.isNotBlank() && session.clientId.isNotBlank()) {
            runCatching {
                withContext(Dispatchers.IO) {
                    postForm(
                        "$HOST_ID/oauth2/revoke",
                        mapOf(
                            "client_id" to session.clientId,
                            "token" to session.accessToken
                        )
                    )
                }
            }
        }
        TwitchAuthStore.clearSession(context)
    }

    // ------------------------------------------------------------ HTTP util

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun parseToken(body: String, previousRefresh: String): OAuthToken {
        val o = runCatching { JSONObject(body) }.getOrNull()
            ?: throw TwitchAuthException("resposta invalida", TwitchAuthErrorKind.SERVER)
        val access = o.optString("access_token")
        if (access.isBlank()) {
            throw TwitchAuthException("access token ausente", TwitchAuthErrorKind.SERVER)
        }
        val expiresIn = o.optLong("expires_in", 14_400L).coerceAtLeast(60L)
        val refresh = o.optString("refresh_token").ifBlank { previousRefresh }
        return OAuthToken(
            accessToken = access,
            refreshToken = refresh,
            expiresAt = System.currentTimeMillis() + expiresIn * 1000L
        )
    }

    private fun errorMessage(res: HttpResult): String {
        val parsed = runCatching { JSONObject(res.body) }.getOrNull()
        val fromJson = parsed?.optString("message").orEmpty().ifBlank {
            parsed?.optString("error").orEmpty()
        }
        return fromJson.ifBlank { "HTTP ${res.code}" }
    }

    private fun errorFrom(res: HttpResult, kind: TwitchAuthErrorKind): TwitchAuthException {
        val msg = errorMessage(res)
        val low = msg.lowercase()
        val mapped = when {
            low.contains("invalid client") || low.contains("client id") ->
                TwitchAuthErrorKind.INVALID_CLIENT
            low.contains("invalid token") || low.contains("invalid oauth") ||
                low.contains("missing") || res.code == 401 -> TwitchAuthErrorKind.SESSION
            else -> kind
        }
        return TwitchAuthException(msg, mapped)
    }

    private fun helixGet(clientId: String, accessToken: String, path: String): HttpResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("$HOST_API$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Client-Id", clientId)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "AlertOverlay-Android")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            HttpResult(code, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } catch (t: Throwable) {
            throw TwitchAuthException(t.message ?: "network", TwitchAuthErrorKind.NETWORK)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun postForm(url: String, params: Map<String, String>): HttpResult {
        var conn: HttpURLConnection? = null
        return try {
            val body = params.entries.joinToString("&") { (k, v) -> "${enc(k)}=${enc(v)}" }
                .toByteArray(Charsets.UTF_8)
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "AlertOverlay-Android")
                setFixedLengthStreamingMode(body.size)
            }
            conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            HttpResult(code, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } catch (t: Throwable) {
            throw TwitchAuthException(t.message ?: "network", TwitchAuthErrorKind.NETWORK)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}
