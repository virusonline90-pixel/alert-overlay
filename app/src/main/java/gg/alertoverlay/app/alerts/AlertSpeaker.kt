package gg.alertoverlay.app.alerts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.text.Normalizer
import java.util.Locale

/**
 * Leitura da mensagem da doacao com o TextToSpeech do proprio Android.
 * Um alerta por vez: o AlertPresenter so chama speak() depois de exibir o
 * cartao e usa QUEUE_FLUSH para nao acumular falas.
 */
class AlertSpeaker(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(appContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                val locale = appContext.resources.configuration.locales[0]
                runCatching { tts?.setLanguage(locale) }
            }
        }
    }

    fun speak(message: String, volume: Float, maxChars: Int, blockedWords: String) {
        val engine = tts ?: return
        if (!ready || message.isBlank() || isBlocked(message, blockedWords)) return
        val text = message.trim().take(maxChars.coerceIn(1, 1000))
        if (text.isBlank()) return
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
        }
        runCatching { engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "alert-overlay-tts") }
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        ready = false
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
    }

    companion object {
        fun isBlocked(message: String, blockedWords: String): Boolean {
            val text = normalize(message)
            if (text.isBlank()) return false
            return parseBlockedWords(blockedWords).any { text.contains(it) }
        }

        fun parseBlockedWords(raw: String): List<String> =
            raw.split(Regex("[,;\\n]+"))
                .map { normalize(it.trim()) }
                .filter { it.length >= 2 }
                .distinct()

        private fun normalize(value: String): String =
            Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .trim()
    }
}
