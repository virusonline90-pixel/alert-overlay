package gg.alertoverlay.app.storage

import org.json.JSONArray
import org.json.JSONObject

/**
 * URL padrao de exemplo (widget oficial do LivePix). O usuario pode trocar
 * livremente por qualquer URL http/https que gere alertas em HTML.
 */
const val WIDGET_URL =
    "https://widget.livepix.gg/embed/291aae3a-f84f-47b9-bb43-0b35711486a2"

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
    val scale: Float = 1f,
    val x: Int = -1,
    val y: Int = -1,
    val opacity: Float = 1f,
    val cornerRadiusDp: Int = 18,
    val borderWidthDp: Int = 2,
    val borderColor: Int = 0xFF8B5CF6.toInt(),
    val backgroundColor: Int = 0x00000000,
    val locked: Boolean = false,
    val showControls: Boolean = true,
    // Normal: interativo por padrao (botoes/arrastar/redimensionar funcionam).
    // O modo passivo (FLAG_NOT_TOUCHABLE) e' opt-in no perfil Normal e padrao
    // no perfil Gaming.
    val passive: Boolean = false,
    val visible: Boolean = true,
    val marginDp: Int = 8,
    val compact: Boolean = false
) {
    /** Tamanho efetivo com escala aplicada, ja limitado por MIN/MAX. */
    fun effectiveWidthDp(): Int = (widthDp * scale).toInt().coerceIn(MIN_SIZE_DP, MAX_SIZE_DP)
    fun effectiveHeightDp(): Int = (heightDp * scale).toInt().coerceIn(MIN_SIZE_DP, MAX_SIZE_DP)

    companion object {
        const val MIN_SIZE_DP = 120
        const val MAX_SIZE_DP = 1200

        fun gamingDefault() = OverlayConfig(
            widthDp = 480,
            heightDp = 150,
            opacity = 1f,
            borderWidthDp = 0,
            passive = true,
            showControls = false,
            visible = true
        )
    }
}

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

data class GamingSettings(
    val enabled: Boolean = false,
    val showOnlyOnAlert: Boolean = true,
    val corner: GamingCorner = GamingCorner.TOP_END,
    val alertDurationMs: Int = 5000,
    val reduceMotion: Boolean = true,
    val passive: Boolean = true,
    val forbidden: List<ForbiddenArea> = defaultForbidden()
) {
    companion object {
        // Coordenadas relativas medidas sobre a tela em paisagem (MLBB).
        // O usuario pode ativar/desativar cada area na tela Gaming Mode.
        fun defaultForbidden() = listOf(
            ForbiddenArea("minimap", "Minimapa (sup. esq.)", 0f, 0f, 0.24f, 0.26f),
            ForbiddenArea("skills", "Habilidades (inf. dir.)", 0.58f, 0.58f, 1f, 1f),
            ForbiddenArea("joystick", "Joystick (inf. esq.)", 0f, 0.52f, 0.32f, 1f),
            ForbiddenArea("top_hud", "HUD superior", 0f, 0f, 1f, 0.09f)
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

    private const val CURRENT_VERSION = 3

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
            val gamingSettings = gamingModeFromJson(o.optJSONObject("gamingSettings"))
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
                    val url = normalizeUrl(w.optString("url", "")) ?: WIDGET_URL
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
                    heightDp = 172,
                    scale = 1f,
                    passive = false
                )
            }
            AppSettings(
                windows = listOf(
                    WindowProfile(
                        id = "w1",
                        name = "Janela 1",
                        url = WIDGET_URL,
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

    private fun overlayToJson(c: OverlayConfig) = JSONObject().apply {
        put("widthDp", c.widthDp)
        put("heightDp", c.heightDp)
        put("scale", c.scale.toDouble())
        put("x", c.x)
        put("y", c.y)
        put("opacity", c.opacity.toDouble())
        put("cornerRadiusDp", c.cornerRadiusDp)
        put("borderWidthDp", c.borderWidthDp)
        put("borderColor", c.borderColor)
        put("backgroundColor", c.backgroundColor)
        put("locked", c.locked)
        put("showControls", c.showControls)
        put("passive", c.passive)
        put("visible", c.visible)
        put("marginDp", c.marginDp)
        put("compact", c.compact)
    }

    private fun overlayFromJson(o: JSONObject?, def: OverlayConfig): OverlayConfig {
        if (o == null) return def
        return def.copy(
            widthDp = o.optInt("widthDp", def.widthDp),
            heightDp = o.optInt("heightDp", def.heightDp),
            scale = o.optFloat("scale", def.scale),
            x = o.optInt("x", def.x),
            y = o.optInt("y", def.y),
            opacity = o.optFloat("opacity", def.opacity),
            cornerRadiusDp = o.optInt("cornerRadiusDp", def.cornerRadiusDp),
            borderWidthDp = o.optInt("borderWidthDp", def.borderWidthDp),
            borderColor = o.optInt("borderColor", def.borderColor),
            backgroundColor = o.optInt("backgroundColor", def.backgroundColor),
            locked = o.optBoolean("locked", def.locked),
            showControls = o.optBoolean("showControls", def.showControls),
            passive = o.optBoolean("passive", def.passive),
            visible = o.optBoolean("visible", def.visible),
            marginDp = o.optInt("marginDp", def.marginDp),
            compact = o.optBoolean("compact", def.compact)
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

    private fun gamingModeToJson(g: GamingSettings) = JSONObject().apply {
        put("enabled", g.enabled)
        put("showOnlyOnAlert", g.showOnlyOnAlert)
        put("corner", g.corner.name)
        put("alertDurationMs", g.alertDurationMs)
        put("reduceMotion", g.reduceMotion)
        put("passive", g.passive)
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

    private fun gamingModeFromJson(o: JSONObject?): GamingSettings {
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

        return def.copy(
            enabled = o.optBoolean("enabled", def.enabled),
            showOnlyOnAlert = o.optBoolean("showOnlyOnAlert", def.showOnlyOnAlert),
            corner = GamingCorner.fromName(o.optString("corner", def.corner.name)),
            alertDurationMs = o.optInt("alertDurationMs", def.alertDurationMs),
            reduceMotion = o.optBoolean("reduceMotion", def.reduceMotion),
            passive = o.optBoolean("passive", def.passive),
            forbidden = areas
        )
    }

    private fun JSONObject.optFloat(key: String, def: Float): Float =
        if (has(key) && !isNull(key)) optDouble(key, def.toDouble()).toFloat() else def
}
