package gg.alertoverlay.app.util

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate

/**
 * Contexto com o idioma escolhido pelo usuario no app.
 *
 * Activities e fragments ja recebem o idioma via AppCompatDelegate, mas
 * servicos em primeiro plano (overlay e captura) e seus contextos auxiliares
 * podem manter o idioma anterior ate serem recriados. Este helper garante que
 * notificacoes, erros do widget e relatorios usem sempre o idioma atual.
 */
fun Context.localizedContext(): Context {
    val locales = AppCompatDelegate.getApplicationLocales()
    if (locales.isEmpty) return this
    val config = Configuration(resources.configuration)
    config.setLocales(LocaleList.forLanguageTags(locales.toLanguageTags()))
    return createConfigurationContext(config)
}

/** Atalho para obter uma string localizada em contextos fora de Activities. */
fun Context.locString(@StringRes id: Int, vararg args: Any): String =
    localizedContext().getString(id, *args)

private val defaultWindowNamePattern = Regex("^(?:Janela|Window|Ventana)\\s+(\\d+)$")

/**
 * Nome de exibicao da janela. Nomes padrao gerados pelo app ("Janela 1",
 * "Window 1", ...) sao traduzidos conforme o idioma atual; nomes
 * personalizados sao preservados.
 */
fun gg.alertoverlay.app.storage.WindowProfile.displayName(context: Context): String {
    val m = defaultWindowNamePattern.matchEntire(name.trim())
    return if (m != null) {
        context.getString(gg.alertoverlay.app.R.string.window_name_fmt, m.groupValues[1].toInt())
    } else {
        name.ifBlank { context.getString(gg.alertoverlay.app.R.string.window_default_name) }
    }
}
