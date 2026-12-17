package gg.alertoverlay.app.storage

import org.json.JSONArray
import org.json.JSONObject

/**
 * Nao ha URL padrao embutida: cada janela comeca sem URL e o usuario define
 * livremente qualquer endereco http/https que gere alertas em HTML.
 */
const val WIDGET_URL = ""

/** Limite de janelas simultaneas (cada uma cria uma WebView). */
const val MAX_WINDOWS = 3

enum class AlertAnim { NONE, FADE, SLIDE_UP, SLIDE_SIDE, SCALE }

enum class GamingCorner {
    TOP_START, TOP_END, BOTTOM_START, BOTTOM_END;

    companion object {
        fun fromName(name: String?): GamingCorner =
            entries.firstOrNull { it.name == name } ?: TOP_END
    }
}

data class OverlayConfig(
    // O template oficial do widget ao vivo (notification/code) tem um cartao
    // fixo de 600x130 CSS px. O padrao 600x172dp mostra o cartao inteiro; o
    // observador injetado reduz (zoom) quando a janela e' menor que 600dp.
    val widthDp: Int = 600,
    val heightDp: Int = 172,
    val x: Int = -1,
    val y: Int = -1,
    val opacity: Float = 1f,
    val cornerRadiusDp: Int = 18,
    val borderWidthDp: Int = 2,
    val borderColor: Int = 0xFF8B5CF6.toInt(),
    val backgroundColor: Int = 0x00000000,
    val locked: Boolean = false,
    val showControls: Boolean = true,
    val visible: Boolean = true,
    val marginDp: Int = 8,
    // Janelas de conteudo estatico (ex.: QR code de doacao) nao recebem
    // alertas. Com isto ligado, a janela continua visivel mesmo com o Modo
    // Jogo em "mostrar overlay somente durante alertas".
    val keepVisibleInGame: Boolean = false
) {
    /** Tamanho efetivo, ja limitado por MIN/MAX. */
    fun effectiveWidthDp(): Int = widthDp.coerceIn(MIN_SIZE_DP, MAX_SIZE_DP)
    fun effectiveHeightDp(): Int = heightDp.coerceIn(MIN_SIZE_DP, MAX_SIZE_DP)

    companion object {
        const val MIN_SIZE_DP = 120
        const val MAX_SIZE_DP = 1200
    }
}

/**
 * Faixas por valor de doacao. Os limites sao valores em reais (R$).
 * Duracao em ms e escala do cartao nativo (10%..200%).
 */
data class DonationTierSettings(
    val smallMax: Float = 5f,
    val mediumMax: Float = 20f,
    val smallDurationMs: Int = 4000,
    val mediumDurationMs: Int = 6000,
    val largeDurationMs: Int = 8000,
    val smallAlertScale: Float = 1f,
    val mediumAlertScale: Float = 1f,
    val largeAlertScale: Float = 1f,
    val smallSound: Boolean = true,
    val mediumSound: Boolean = true,
    val largeSound: Boolean = true
)

data class AlertSettings(
    val fontScale: Float = 1f,
    /** Escala somente do texto da mensagem (nao muda nome, valor nem a janela). */
    val messageScale: Float = 1f,
    /** Escala do alerta inteiro (cartao), de 10% a 200%. Nao muda a janela. */
    val alertScale: Float = 1f,
    val textColor: Int = 0xFFF5F3FF.toInt(),
    val backgroundColor: Int = 0xF21B1430.toInt(),
    val accentColor: Int = 0xFF38BDF8.toInt(),
    val cornerRadiusDp: Int = 16,
    val paddingDp: Int = 12,
    val spacingDp: Int = 6,
    val showName: Boolean = true,
    val showAmount: Boolean = true,
    val showMessage: Boolean = true,
    /** Quando ligado, doacoes reais usam o cartao nativo e o widget fica oculto. */
    val nativeForReal: Boolean = false,
    /** Leitura em voz alta (TTS) da mensagem da doacao. */
    val ttsEnabled: Boolean = false,
    val ttsVolume: Float = 0.8f,
    val ttsMaxChars: Int = 120,
    /** Palavras separadas por virgula; mensagem com uma delas nao e' lida. */
    val ttsBlockedWords: String = "",
    val tiers: DonationTierSettings = DonationTierSettings(),
    val durationMs: Int = 6000,
    val enterAnim: AlertAnim = AlertAnim.SLIDE_UP,
    val exitAnim: AlertAnim = AlertAnim.FADE,
    val sound: Boolean = true,
    val volume: Float = 0.8f,
    val queueLimit: Int = 15,
    val historyLimit: Int = 100
)

data class ForbiddenArea(
    val id: String,
    val label: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun intersects(x: Int, y: Int, w: Int, h: Int, screenW: Int, screenH: Int): Boolean {
        val al = (left * screenW).toInt()
        val at = (top * screenH).toInt()
        val ar = (right * screenW).toInt()
        val ab = (bottom * screenH).toInt()
        return x < ar && x + w > al && y < ab && y + h > at
    }
}

/**
 * Opcoes do Modo Jogo (global), todas independentes. Funciona com qualquer
 * jogo, sem depender de um titulo especifico. Ativar uma opcao nao ativa as
 * outras; o usuario combina apenas o que quiser.
 */
data class GamingSettings(
    val safePlacement: Boolean = false,
    val showOnlyOnAlert: Boolean = false,
    val corner: GamingCorner = GamingCorner.TOP_END,
    val alertDurationMs: Int = 5000,
    val minDurationEnabled: Boolean = false,
    val reduceMotion: Boolean = false,
    val passive: Boolean = false,
    val hideControls: Boolean = false,
    val forbidden: List<ForbiddenArea> = defaultForbidden()
) {
    /** True quando pelo menos uma opcao do Modo Jogo esta ativa. */
    val anyActive: Boolean
        get() = safePlacement || showOnlyOnAlert || minDurationEnabled ||
            reduceMotion || passive || hideControls

    companion object {
        // Regioes genricas de layout de controles em tela de jogo (paisagem).
        // O usuario pode ativar/desativar cada area na aba Modo Jogo.
        fun defaultForbidden() = listOf(
            ForbiddenArea("minimap", "Minimapa / canto superior esquerdo", 0f, 0f, 0.24f, 0.26f),
            ForbiddenArea("skills", "Botões de ação / canto inferior direito", 0.58f, 0.58f, 1f, 1f),
            ForbiddenArea("joystick", "Joystick / canto inferior esquerdo", 0f, 0.52f, 0.32f, 1f),
            ForbiddenArea("top_hud", "HUD / faixa superior", 0f, 0f, 1f, 0.09f)
        )
    }
}

data class SystemSettings(
    val autoStart: Boolean = false
)

/** Uma janela flutuante: URL propria, configuracao de janela e estilo de alerta. */
data class WindowProfile(
    val id: String = "w1",
    val name: String = "Janela 1",
    val url: String = WIDGET_URL,
    val config: OverlayConfig = OverlayConfig(),
    val alerts: AlertSettings = AlertSettings()
)

data class AppSettings(
    val windows: List<WindowProfile> = listOf(WindowProfile()),
    val gamingSettings: GamingSettings = GamingSettings(),
    val system: SystemSettings = SystemSettings()
)

/** Retorna a URL se for http/https valida; caso contrario null. */
fun normalizeUrl(raw: String): String? {
    val s = raw.trim()
    if (s.isEmpty()) return null
    val uri = runCatching { java.net.URI(s) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "http" && scheme != "https") return null
    if (uri.host.isNullOrBlank()) return null
    return s
}

/** Serializacao manual em JSON (org.json, sem dependencias externas). */
object SettingsJson {

    private const val CURRENT_VERSION = 7

    fun encode(s: AppSettings): String = JSONObject().apply {
        put("version", CURRENT_VERSION)
        put("windows", JSONArray().apply {
            s.windows.take(MAX_WINDOWS).forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
                    put("name", w.name)
                    put("url", w.url)
                    put("config", overlayToJson(w.config))
                    put("alerts", alertToJson(w.alerts))
                })
            }
        })
        put("gamingSettings", gamingModeToJson(s.gamingSettings))
        put("system", JSONObject().apply {
            put("autoStart", s.system.autoStart)
        })
    }.toString()

    fun decode(raw: String?): AppSettings {
        if (raw.isNullOrBlank()) return AppSettings()
        return try {
            val o = JSONObject(raw)
            val version = o.optInt("version", 1)
            val gamingSettings = gamingModeFromJson(o.optJSONObject("gamingSettings"), version)
            val system = SystemSettings(
                autoStart = o.optJSONObject("system")?.optBoolean("autoStart", false) ?: false
            )
            val arr = o.optJSONArray("windows")
            if (arr != null && arr.length() > 0) {
                val list = ArrayList<WindowProfile>()
                val usedIds = HashSet<String>()
                for (i in 0 until arr.length()) {
                    if (list.size >= MAX_WINDOWS) break
                    val w = arr.optJSONObject(i) ?: continue
                    var id = w.optString("id", "").ifBlank { "w${i + 1}" }
                    if (!usedIds.add(id)) {
                        id = "w${i + 1}_${list.size}"
                        usedIds.add(id)
                    }
                    var url = normalizeUrl(w.optString("url", "")) ?: ""
                    // Migracao: builds antigas gravavam uma URL pessoal do LivePix
                    // como padrao. A partir da v5 nenhum link vem embutido e URLs
                    // antigas de widget do LivePix sao limpas para o usuario definir.
                    if (version < 5 && url.contains("widget.livepix.gg/embed/")) {
                        url = ""
                    }
                    list.add(
                        WindowProfile(
                            id = id,
                            name = w.optString("name", "Janela ${list.size + 1}").ifBlank { "Janela ${list.size + 1}" },
                            url = url,
                            config = overlayFromJson(w.optJSONObject("config"), OverlayConfig()),
                            alerts = alertFromJson(w.optJSONObject("alerts"))
                        )
                    )
                }
                if (list.isNotEmpty()) {
                    return AppSettings(list, gamingSettings, system)
                }
            }
            // Migracao v1/v2: um unico overlay (normal) + alertas globais.
            var normal = overlayFromJson(o.optJSONObject("normal"), OverlayConfig())
            if (version < 2) {
                normal = normal.copy(
                    widthDp = 600,
                    heightDp = 172
                )
            }
            AppSettings(
                windows = listOf(
                    WindowProfile(
                        id = "w1",
                        name = "Janela 1",
                        url = "",
                        config = normal,
                        alerts = alertFromJson(o.optJSONObject("alerts"))
                    )
                ),
                gamingSettings = gamingSettings,
                system = system
            )
        } catch (t: Throwable) {
            AppSettings()
        }
    }

    /**
     * Validacao estrita para importacao de backup. Retorna null quando o
     * documento nao e' um JSON com a lista de janelas esperada.
     */
    fun decodeStrict(raw: String?): AppSettings? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val arr = o.optJSONArray("windows") ?: return@runCatching null
            if (arr.length() <= 0) return@runCatching null
            for (i in 0 until arr.length()) {
                if (arr.optJSONObject(i) == null) return@runCatching null
            }
            decode(raw)
        }.getOrNull()
    }

    private fun overlayToJson(c: OverlayConfig) = JSONObject().apply {
        put("widthDp", c.widthDp)
        put("heightDp", c.heightDp)
        put("x", c.x)
        put("y", c.y)
        put("opacity", c.opacity.toDouble())
        put("cornerRadiusDp", c.cornerRadiusDp)
        put("borderWidthDp", c.borderWidthDp)
        put("borderColor", c.borderColor)
        put("backgroundColor", c.backgroundColor)
        put("locked", c.locked)
        put("showControls", c.showControls)
        put("visible", c.visible)
        put("marginDp", c.marginDp)
        put("keepVisibleInGame", c.keepVisibleInGame)
    }

    private fun overlayFromJson(o: JSONObject?, def: OverlayConfig): OverlayConfig {
        if (o == null) return def
        return def.copy(
            widthDp = o.optInt("widthDp", def.widthDp),
            heightDp = o.optInt("heightDp", def.heightDp),
            x = o.optInt("x", def.x),
            y = o.optInt("y", def.y),
            opacity = o.optFloat("opacity", def.opacity),
            cornerRadiusDp = o.optInt("cornerRadiusDp", def.cornerRadiusDp),
            borderWidthDp = o.optInt("borderWidthDp", def.borderWidthDp),
            borderColor = o.optInt("borderColor", def.borderColor),
            backgroundColor = o.optInt("backgroundColor", def.backgroundColor),
            locked = o.optBoolean("locked", def.locked),
            showControls = o.optBoolean("showControls", def.showControls),
            visible = o.optBoolean("visible", def.visible),
            marginDp = o.optInt("marginDp", def.marginDp),
            keepVisibleInGame = o.optBoolean("keepVisibleInGame", def.keepVisibleInGame)
        )
    }

    private fun alertToJson(a: AlertSettings) = JSONObject().apply {
        put("fontScale", a.fontScale.toDouble())
        put("messageScale", a.messageScale.toDouble())
        put("alertScale", a.alertScale.toDouble())
        put("textColor", a.textColor)
        put("backgroundColor", a.backgroundColor)
        put("accentColor", a.accentColor)
        put("cornerRadiusDp", a.cornerRadiusDp)
        put("paddingDp", a.paddingDp)
        put("spacingDp", a.spacingDp)
        put("showName", a.showName)
        put("showAmount", a.showAmount)
        put("showMessage", a.showMessage)
        put("nativeForReal", a.nativeForReal)
        put("ttsEnabled", a.ttsEnabled)
        put("ttsVolume", a.ttsVolume.toDouble())
        put("ttsMaxChars", a.ttsMaxChars)
        put("ttsBlockedWords", a.ttsBlockedWords)
        put("tiers", JSONObject().apply {
            put("smallMax", a.tiers.smallMax.toDouble())
            put("mediumMax", a.tiers.mediumMax.toDouble())
            put("smallDurationMs", a.tiers.smallDurationMs)
            put("mediumDurationMs", a.tiers.mediumDurationMs)
            put("largeDurationMs", a.tiers.largeDurationMs)
            put("smallAlertScale", a.tiers.smallAlertScale.toDouble())
            put("mediumAlertScale", a.tiers.mediumAlertScale.toDouble())
            put("largeAlertScale", a.tiers.largeAlertScale.toDouble())
            put("smallSound", a.tiers.smallSound)
            put("mediumSound", a.tiers.mediumSound)
            put("largeSound", a.tiers.largeSound)
        })
        put("durationMs", a.durationMs)
        put("enterAnim", a.enterAnim.name)
        put("exitAnim", a.exitAnim.name)
        put("sound", a.sound)
        put("volume", a.volume.toDouble())
        put("queueLimit", a.queueLimit)
        put("historyLimit", a.historyLimit)
    }

    private fun alertFromJson(o: JSONObject?): AlertSettings {
        val def = AlertSettings()
        if (o == null) return def
        return def.copy(
            fontScale = o.optFloat("fontScale", def.fontScale),
            messageScale = o.optFloat("messageScale", def.messageScale),
            alertScale = o.optFloat("alertScale", def.alertScale),
            textColor = o.optInt("textColor", def.textColor),
            backgroundColor = o.optInt("backgroundColor", def.backgroundColor),
            accentColor = o.optInt("accentColor", def.accentColor),
            cornerRadiusDp = o.optInt("cornerRadiusDp", def.cornerRadiusDp),
            paddingDp = o.optInt("paddingDp", def.paddingDp),
            spacingDp = o.optInt("spacingDp", def.spacingDp),
            showName = o.optBoolean("showName", def.showName),
            showAmount = o.optBoolean("showAmount", def.showAmount),
            showMessage = o.optBoolean("showMessage", def.showMessage),
            nativeForReal = o.optBoolean("nativeForReal", def.nativeForReal),
            ttsEnabled = o.optBoolean("ttsEnabled", def.ttsEnabled),
            ttsVolume = o.optFloat("ttsVolume", def.ttsVolume),
            ttsMaxChars = o.optInt("ttsMaxChars", def.ttsMaxChars),
            ttsBlockedWords = o.optString("ttsBlockedWords", def.ttsBlockedWords),
            tiers = donationTiersFromJson(o.optJSONObject("tiers"), def.tiers),
            durationMs = o.optInt("durationMs", def.durationMs),
            enterAnim = runCatching {
                AlertAnim.valueOf(o.optString("enterAnim", def.enterAnim.name))
            }.getOrDefault(def.enterAnim),
            exitAnim = runCatching {
                AlertAnim.valueOf(o.optString("exitAnim", def.exitAnim.name))
            }.getOrDefault(def.exitAnim),
            sound = o.optBoolean("sound", def.sound),
            volume = o.optFloat("volume", def.volume),
            queueLimit = o.optInt("queueLimit", def.queueLimit),
            historyLimit = o.optInt("historyLimit", def.historyLimit)
        )
    }

    private fun donationTiersFromJson(o: JSONObject?, def: DonationTierSettings): DonationTierSettings {
        if (o == null) return def
        return def.copy(
            smallMax = o.optFloat("smallMax", def.smallMax),
            mediumMax = o.optFloat("mediumMax", def.mediumMax),
            smallDurationMs = o.optInt("smallDurationMs", def.smallDurationMs),
            mediumDurationMs = o.optInt("mediumDurationMs", def.mediumDurationMs),
            largeDurationMs = o.optInt("largeDurationMs", def.largeDurationMs),
            smallAlertScale = o.optFloat("smallAlertScale", def.smallAlertScale),
            mediumAlertScale = o.optFloat("mediumAlertScale", def.mediumAlertScale),
            largeAlertScale = o.optFloat("largeAlertScale", def.largeAlertScale),
            smallSound = o.optBoolean("smallSound", def.smallSound),
            mediumSound = o.optBoolean("mediumSound", def.mediumSound),
            largeSound = o.optBoolean("largeSound", def.largeSound)
        )
    }

    private fun gamingModeToJson(g: GamingSettings) = JSONObject().apply {
        put("safePlacement", g.safePlacement)
        put("showOnlyOnAlert", g.showOnlyOnAlert)
        put("corner", g.corner.name)
        put("alertDurationMs", g.alertDurationMs)
        put("minDurationEnabled", g.minDurationEnabled)
        put("reduceMotion", g.reduceMotion)
        put("passive", g.passive)
        put("hideControls", g.hideControls)
        put("forbidden", JSONArray().apply {
            g.forbidden.forEach { area ->
                put(JSONObject().apply {
                    put("id", area.id)
                    put("label", area.label)
                    put("left", area.left.toDouble())
                    put("top", area.top.toDouble())
                    put("right", area.right.toDouble())
                    put("bottom", area.bottom.toDouble())
                })
            }
        })
    }

    private fun gamingModeFromJson(o: JSONObject?, version: Int): GamingSettings {
        val def = GamingSettings()
        if (o == null) return def
        val areas = o.optJSONArray("forbidden")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val a = arr.optJSONObject(i) ?: continue
                    add(
                        ForbiddenArea(
                            id = a.optString("id", "area_$i"),
                            label = a.optString("label", "Area $i"),
                            left = a.optFloat("left", 0f),
                            top = a.optFloat("top", 0f),
                            right = a.optFloat("right", 1f),
                            bottom = a.optFloat("bottom", 1f)
                        )
                    )
                }
            }
        } ?: def.forbidden

        // v7: o antigo interruptor mestre "enabled" foi removido. Para quem
        // usava o Modo Jogo ligado, preserva o comportamento ativando as opcoes
        // correspondentes; para quem usava desligado, nada e' ativado sozinho.
        // Versoes 5 e 6 (builds antigas) ainda podem trazer a chave "enabled".
        val legacy = version < 7
        val legacyEnabled = o.optBoolean("enabled", false)
        return def.copy(
            safePlacement = if (legacy) legacyEnabled else
                o.optBoolean("safePlacement", def.safePlacement),
            showOnlyOnAlert = if (legacy) {
                if (legacyEnabled) o.optBoolean("showOnlyOnAlert", true) else false
            } else {
                o.optBoolean("showOnlyOnAlert", def.showOnlyOnAlert)
            },
            corner = GamingCorner.fromName(o.optString("corner", def.corner.name)),
            alertDurationMs = o.optInt("alertDurationMs", def.alertDurationMs),
            minDurationEnabled = if (legacy) legacyEnabled else
                o.optBoolean("minDurationEnabled", def.minDurationEnabled),
            reduceMotion = if (legacy) {
                if (legacyEnabled) o.optBoolean("reduceMotion", true) else false
            } else {
                o.optBoolean("reduceMotion", def.reduceMotion)
            },
            passive = if (legacy) {
                if (legacyEnabled) o.optBoolean("passive", true) else false
            } else {
                o.optBoolean("passive", def.passive)
            },
            hideControls = if (legacy) legacyEnabled else
                o.optBoolean("hideControls", def.hideControls),
            forbidden = areas
        )
    }

    private fun JSONObject.optFloat(key: String, def: Float): Float =
        if (has(key) && !isNull(key)) optDouble(key, def.toDouble()).toFloat() else def
}
