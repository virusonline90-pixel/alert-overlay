package gg.alertoverlay.app.auth

import gg.alertoverlay.app.BuildConfig

object AuthConfig {
    val supabaseUrl: String get() = BuildConfig.SUPABASE_URL.trimEnd('/')
    val anonKey: String get() = BuildConfig.SUPABASE_ANON_KEY
    const val REDIRECT_URI = "gg.alertoverlay.app://auth/callback"
    val isConfigured: Boolean get() = supabaseUrl.startsWith("https://") && anonKey.isNotBlank()
    val twitchClientId: String get() = BuildConfig.TWITCH_CLIENT_ID.trim()
    val canFetchStreamKey: Boolean get() = isConfigured && twitchClientId.isNotBlank()
}
