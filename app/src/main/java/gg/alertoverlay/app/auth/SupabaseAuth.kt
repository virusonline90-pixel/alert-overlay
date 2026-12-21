package gg.alertoverlay.app.auth

import android.content.Context
import android.net.Uri
import android.util.Base64
import gg.alertoverlay.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom

object SupabaseAuth {
    private const val VERIFIER_KEY = "oauth_verifier"
    private const val PREFS = "oauth_pending"

    data class Profile(val id: String, val username: String, val displayName: String, val avatar: String?)

    fun createAuthorizationUrl(context: Context): String {
        check(AuthConfig.isConfigured) { context.getString(R.string.auth_error_not_configured) }
        val verifier = randomUrlSafe(64)
        val challenge = Base64.encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(VERIFIER_KEY, verifier).apply()
        return Uri.parse("${AuthConfig.supabaseUrl}/auth/v1/authorize").buildUpon()
            .appendQueryParameter("provider", "twitch")
            .appendQueryParameter("scopes", "channel:read:stream_key")
            .appendQueryParameter("redirect_to", AuthConfig.REDIRECT_URI)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "s256")
            .build().toString()
    }

    suspend fun completeLogin(context: Context, callback: Uri): Profile = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val oauthError = callback.getQueryParameter("error_description") ?: callback.getQueryParameter("error")
        require(oauthError == null) { context.getString(R.string.auth_error_denied, oauthError) }
        val code = callback.getQueryParameter("code") ?: error(context.getString(R.string.auth_error_no_code))
        val verifier = prefs.getString(VERIFIER_KEY, null) ?: error(context.getString(R.string.auth_error_no_verifier))
        prefs.edit().clear().apply()

        val body = JSONObject().put("auth_code", code).put("code_verifier", verifier)
        val token = requestJson(
            context,
            "${AuthConfig.supabaseUrl}/auth/v1/token?grant_type=pkce", "POST", body,
            mapOf("apikey" to AuthConfig.anonKey)
        )
        val access = token.getString("access_token")
        val user = requestJson(
            context,
            "${AuthConfig.supabaseUrl}/auth/v1/user", "GET", null,
            mapOf("apikey" to AuthConfig.anonKey, "Authorization" to "Bearer $access")
        )
        val metadata = user.optJSONObject("user_metadata") ?: JSONObject()
        val profile = Profile(
            id = user.getString("id"),
            username = metadata.optString("preferred_username", metadata.optString("name", "Twitch user")),
            displayName = metadata.optString("full_name", metadata.optString("name", metadata.optString("preferred_username", "Twitch user"))),
            avatar = metadata.optString("avatar_url").ifBlank { metadata.optString("picture") }.takeIf { it.startsWith("http") }
        )
        val now = System.currentTimeMillis() / 1000L
        val session = JSONObject()
            .put("user_id", profile.id)
            .put("username", profile.username)
            .put("display_name", profile.displayName)
            .put("avatar", profile.avatar ?: JSONObject.NULL)
        applyTokenResponse(session, token, now)
        SecureAuthStorage.save(context, session)
        profile
    }

    suspend fun restoreSession(context: Context): Profile? = withContext(Dispatchers.IO) {
        val session = SecureAuthStorage.load(context) ?: return@withContext null
        try {
            var access = session.optString("access_token")
            val refresh = session.optString("refresh_token")
            val expiresAt = session.optLong("expires_at", 0L)
            if (expiresAt <= System.currentTimeMillis() / 1000L + 90L) {
                if (refresh.isBlank()) throw IllegalStateException(context.getString(R.string.auth_error_session_expired))
                val refreshed = requestJson(
                    context,
                    "${AuthConfig.supabaseUrl}/auth/v1/token?grant_type=refresh_token", "POST",
                    JSONObject().put("refresh_token", refresh), mapOf("apikey" to AuthConfig.anonKey)
                )
                applyTokenResponse(session, refreshed, System.currentTimeMillis() / 1000L)
                access = session.getString("access_token")
                SecureAuthStorage.save(context, session)
            }
            requestJson(context, "${AuthConfig.supabaseUrl}/auth/v1/user", "GET", null,
                mapOf("apikey" to AuthConfig.anonKey, "Authorization" to "Bearer $access"))
            Profile(
                session.getString("user_id"), session.optString("username"),
                session.optString("display_name"), session.optString("avatar").takeIf { it.startsWith("http") }
            )
        } catch (_: Exception) {
            SecureAuthStorage.clear(context)
            null
        }
    }

    suspend fun logout(context: Context) = withContext(Dispatchers.IO) {
        val session = SecureAuthStorage.load(context)
        try {
            val access = session?.optString("access_token").orEmpty()
            if (access.isNotBlank() && AuthConfig.isConfigured) {
                val connection = (URL("${AuthConfig.supabaseUrl}/auth/v1/logout").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10000
                    readTimeout = 10000
                    setRequestProperty("apikey", AuthConfig.anonKey)
                    setRequestProperty("Authorization", "Bearer $access")
                }
                runCatching { connection.responseCode }
                connection.disconnect()
            }
        } finally {
            SecureAuthStorage.clear(context)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        }
    }

    /** Applies a Supabase token response to the encrypted session, including Twitch provider tokens. */
    private fun applyTokenResponse(session: JSONObject, token: JSONObject, now: Long) {
        session.put("access_token", token.getString("access_token"))
        val refresh = token.optString("refresh_token")
        if (refresh.isNotBlank()) session.put("refresh_token", refresh)
        session.put("expires_at", now + token.optLong("expires_in", 3600L))
        val providerToken = token.optString("provider_token")
        if (providerToken.isNotBlank()) {
            session.put("provider_token", providerToken)
            // Twitch access tokens last about 4 h; renew with a safety margin.
            session.put("provider_expires_at", now + 3 * 3600L)
        }
        val providerRefresh = token.optString("provider_refresh_token")
        if (providerRefresh.isNotBlank()) session.put("provider_refresh_token", providerRefresh)
    }

    private class ProviderTokenExpired : Exception()

    /**
     * Fetches the channel stream key from the Twitch Helix API using the Twitch provider token
     * stored by Supabase Auth. Requires the channel:read:stream_key scope and TWITCH_CLIENT_ID.
     */
    suspend fun fetchStreamKey(context: Context): String = withContext(Dispatchers.IO) {
        check(AuthConfig.canFetchStreamKey) { context.getString(R.string.auth_error_twitch_client_id) }
        val session = SecureAuthStorage.load(context)
            ?: error(context.getString(R.string.auth_error_not_logged_in))
        var token = providerToken(context, session, forceRefresh = false)
        try {
            requestStreamKey(context, token)
        } catch (_: ProviderTokenExpired) {
            token = providerToken(context, session, forceRefresh = true)
            requestStreamKey(context, token)
        }
    }

    private fun providerToken(context: Context, session: JSONObject, forceRefresh: Boolean): String {
        val now = System.currentTimeMillis() / 1000L
        val token = session.optString("provider_token")
        val expiresAt = session.optLong("provider_expires_at", 0L)
        if (!forceRefresh && token.isNotBlank() && expiresAt > now + 120L) return token
        val refresh = session.optString("refresh_token")
        if (refresh.isBlank()) throw IllegalStateException(context.getString(R.string.auth_error_provider_expired))
        val refreshed = requestJson(
            context,
            "${AuthConfig.supabaseUrl}/auth/v1/token?grant_type=refresh_token", "POST",
            JSONObject().put("refresh_token", refresh), mapOf("apikey" to AuthConfig.anonKey)
        )
        applyTokenResponse(session, refreshed, now)
        SecureAuthStorage.save(context, session)
        val fresh = refreshed.optString("provider_token")
        if (fresh.isBlank()) throw IllegalStateException(context.getString(R.string.auth_error_provider_expired))
        return fresh
    }

    data class TwitchLiveInfo(val live: Boolean, val viewers: Int)

    /** Consulta /helix/streams para saber se a Twitch ja detecta a live e quantos espectadores ha. */
    suspend fun fetchLiveInfo(context: Context): TwitchLiveInfo = withContext(Dispatchers.IO) {
        check(AuthConfig.canFetchStreamKey) { context.getString(R.string.auth_error_twitch_client_id) }
        val session = SecureAuthStorage.load(context)
            ?: error(context.getString(R.string.auth_error_not_logged_in))
        var token = providerToken(context, session, forceRefresh = false)
        try {
            requestLiveInfo(context, token)
        } catch (_: ProviderTokenExpired) {
            token = providerToken(context, session, forceRefresh = true)
            requestLiveInfo(context, token)
        }
    }

    private fun requestLiveInfo(context: Context, providerToken: String): TwitchLiveInfo {
        val headers = mapOf(
            "Client-Id" to AuthConfig.twitchClientId,
            "Authorization" to "Bearer $providerToken"
        )
        val users = helixGet(context, "https://api.twitch.tv/helix/users", headers)
        val broadcasterId = users.optJSONArray("data")?.optJSONObject(0)?.optString("id").orEmpty()
        if (broadcasterId.isBlank()) {
            throw IllegalStateException(context.getString(R.string.auth_error_stream_key_no_user))
        }
        val streams = helixGet(
            context,
            "https://api.twitch.tv/helix/streams?user_id=${Uri.encode(broadcasterId)}",
            headers
        )
        val first = streams.optJSONArray("data")?.optJSONObject(0)
        return TwitchLiveInfo(
            live = first != null && first.optString("type") == "live",
            viewers = first?.optInt("viewer_count", 0) ?: 0
        )
    }

    private fun requestStreamKey(context: Context, providerToken: String): String {
        val headers = mapOf(
            "Client-Id" to AuthConfig.twitchClientId,
            "Authorization" to "Bearer $providerToken"
        )
        val users = helixGet(context, "https://api.twitch.tv/helix/users", headers)
        val broadcasterId = users.optJSONArray("data")?.optJSONObject(0)?.optString("id").orEmpty()
        if (broadcasterId.isBlank()) {
            throw IllegalStateException(context.getString(R.string.auth_error_stream_key_no_user))
        }
        val keyResponse = helixGet(
            context,
            "https://api.twitch.tv/helix/streams/key?broadcaster_id=${Uri.encode(broadcasterId)}",
            headers
        )
        return keyResponse.optJSONArray("data")?.optJSONObject(0)?.optString("stream_key").orEmpty().ifBlank {
            throw IllegalStateException(context.getString(R.string.auth_error_stream_key_empty))
        }
    }

    private fun helixGet(context: Context, url: String, headers: Map<String, String>): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            setRequestProperty("Accept", "application/json")
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        connection.disconnect()
        if (code == HttpURLConnection.HTTP_UNAUTHORIZED) throw ProviderTokenExpired()
        if (code !in 200..299) {
            val message = runCatching {
                val json = JSONObject(response)
                json.optString("message", json.optString("error", response))
            }.getOrDefault(response)
            throw IllegalStateException(context.getString(R.string.auth_error_stream_key_http, code, message))
        }
        return JSONObject(response)
    }

    private fun requestJson(context: Context, url: String, method: String, body: JSONObject?, headers: Map<String, String>): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        connection.disconnect()
        if (code !in 200..299) {
            val message = runCatching { JSONObject(response).optString("msg", JSONObject(response).optString("message", response)) }.getOrDefault(response)
            throw IllegalStateException(context.getString(R.string.auth_error_http, code, message))
        }
        return JSONObject(response)
    }

    private fun randomUrlSafe(size: Int): String {
        val bytes = ByteArray(size).also { SecureRandom().nextBytes(it) }
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
