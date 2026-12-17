package gg.alertoverlay.app.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import gg.alertoverlay.app.alerts.AlertCardFactory
import gg.alertoverlay.app.alerts.AlertEvent
import gg.alertoverlay.app.alerts.AlertHost
import gg.alertoverlay.app.alerts.AlertScaleLayout
import gg.alertoverlay.app.gaming.SafeAreaManager
import gg.alertoverlay.app.storage.AlertSettings
import gg.alertoverlay.app.storage.GamingSettings
import gg.alertoverlay.app.storage.OverlayConfig
import gg.alertoverlay.app.util.dpToPx
import gg.alertoverlay.app.util.screenSize
import gg.alertoverlay.app.web.WidgetWebView
import gg.alertoverlay.app.web.WidgetEvents
import kotlin.math.roundToInt

/**
 * Dono da janela flutuante (WindowManager + TYPE_APPLICATION_OVERLAY).
 *
 * Flags usadas:
 *  - FLAG_NOT_FOCUSABLE: a janela nunca rouba foco/teclado do jogo ou de outro app.
 *  - FLAG_NOT_TOUCH_MODAL: toques fora da janela seguem para a camada de baixo.
 *  - FLAG_NOT_TOUCHABLE (modo passivo): todos os toques atravessam a janela e vao
 *    para o MLBB. Nesse modo a janela nao pode ser arrastada/fechada por toque;
 *    o controle e' feito pela notificacao ou pelo app.
 *  - FLAG_HARDWARE_ACCELERATED: composicao acelerada da WebView.
 *
 * Limitacao conhecida: FLAG_NOT_TOUCHABLE e' tudo-ou-nada. Se a janela estiver
 * passiva, nenhum controle interno (botoes/arrastar) recebe toques.
 */
class OverlayWindowManager(
    private val context: Context,
    private val host: Host,
    val windowId: String
) : AlertHost, WidgetEvents {

    interface Host {
        fun onRequestReload()
        fun onRequestClose()
        fun onRequestToggleLock()
        fun onRequestMinimize()
        fun onRequestRestore()
        fun onRequestHide()
        fun onWebAlert(event: AlertEvent)
        fun onGeometrySaved(gaming: Boolean, x: Int, y: Int, widthDp: Int, heightDp: Int)
        fun onAttachError(message: String)
        fun onWidgetLoaded()
        fun onWidgetReady(url: String)
        fun onWidgetError(message: String)
        fun onWidgetRetry(seconds: Int)
        fun onBlockedNavigation(url: String)
        fun onWindowState(state: OverlayController.WindowUiState)
    }

    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = context.resources.displayMetrics.density

    private var root: FrameLayout? = null
    private var contentRoot: FrameLayout? = null
    private var webView: WidgetWebView? = null
    private var errorBox: LinearLayout? = null
    private var errorText: TextView? = null
    private var retryText: TextView? = null
    private var topBar: LinearLayout? = null
    private var lockButton: TextView? = null
    private var bubble: TextView? = null
    private var resizeHandle: TextView? = null
    private var idleHint: TextView? = null
    private var alertHost: FrameLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private val uiHandler = Handler(Looper.getMainLooper())
    private val hideHintRunnable = Runnable { idleHint?.visibility = View.GONE }

    private var config: OverlayConfig = OverlayConfig()
    private var url: String = gg.alertoverlay.app.storage.WIDGET_URL
    private var gamingProfile: Boolean = false
    private var gamingSettings: GamingSettings = GamingSettings()
    private var alertStyle: AlertSettings = AlertSettings()

    private var attached: Boolean = false
    private var destroyed: Boolean = false
    private var minimized: Boolean = false
    private var gamingReveal: Boolean = false
    private var errorVisible: Boolean = false

    private var lastX: Int = 0
    private var lastY: Int = 0
    private var lastW: Int = 0
    private var lastH: Int = 0
    private var lastHidden: Boolean = true

    // estado de arraste/redimensionamento
    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var startW = 0
    private var startH = 0
    private var dragging = false
    private var resizing = false

    val isAttached: Boolean get() = attached
    val isCollapsed: Boolean get() = lastHidden || minimized

    fun updateWindow(
        url: String,
        config: OverlayConfig,
        gamingProfile: Boolean,
        gamingSettings: GamingSettings,
        alertStyle: AlertSettings
    ) {
        val profileChanged = this.gamingProfile != gamingProfile
        val urlChanged = this.url != url
        this.url = url
        this.config = config
        this.gamingProfile = gamingProfile
        this.gamingSettings = gamingSettings
        this.alertStyle = alertStyle
        webView?.setMessageScale(alertStyle.messageScale)
        webView?.setAlertScale(alertStyle.alertScale)
        if ((profileChanged || urlChanged) && attached) {
            // Ao trocar de perfil/URL, nao herda o estado minimizado anterior.
            minimized = false
            gamingReveal = false
        }
        if (urlChanged && attached) {
            errorVisible = false
            webView?.loadWidget(url)
        }
        if (attached) render()
    }

    fun attach() {
        if (attached || destroyed) return
        if (!Settings.canDrawOverlays(context)) {
            host.onAttachError("Permissao de sobreposicao nao concedida.")
            return
        }
        val views = createViews()
        val r = views.first
        val p = WindowManager.LayoutParams().apply {
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            format = PixelFormat.TRANSLUCENT
            gravity = Gravity.TOP or Gravity.START
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
            width = 1
            height = 1
        }
        root = r
        params = p
        val added = runCatching { windowManager.addView(r, p) }
        if (added.isFailure) {
            webView?.shutdown()
            webView = null
            root = null
            params = null
            destroyed = true
            host.onAttachError("Falha ao adicionar a janela flutuante.")
            return
        }
        attached = true
        webView?.setMessageScale(alertStyle.messageScale)
        webView?.setAlertScale(alertStyle.alertScale)
        webView?.loadWidget(url)
        render()
    }

    fun detach() {
        destroyed = true
        attached = false
        val r = root
        if (r != null) runCatching { windowManager.removeViewImmediate(r) }
        runCatching { webView?.shutdown() }
        webView = null
        root = null
        contentRoot = null
        errorBox = null
        errorText = null
        retryText = null
        topBar = null
        lockButton = null
        bubble = null
        resizeHandle = null
        idleHint = null
        alertHost = null
        uiHandler.removeCallbacks(hideHintRunnable)
        params = null
        host.onWindowState(OverlayController.WindowUiState())
    }

    fun reloadWidget() {
        webView?.reloadWidget()
    }

    fun minimize() {
        if (!minimized) {
            minimized = true
            render()
        }
    }

    fun restoreFromMinimize() {
        if (minimized) {
            minimized = false
            render()
        }
    }

    fun hideError() {
        errorVisible = false
        errorBox?.visibility = View.GONE
    }

    fun showError(message: String) {
        errorVisible = true
        errorText?.text = message
        errorBox?.visibility = View.VISIBLE
    }

    fun setRetryCountdown(seconds: Int) {
        if (!errorVisible) return
        retryText?.text =
            if (seconds > 0) "Reconectando em ${seconds}s…" else "Tentar novamente"
    }

    fun onConfigurationChanged() {
        if (attached) render()
    }

    // ---------------------------------------------------------------- layout

    private fun render() {
        val r = root ?: return
        val cr = contentRoot ?: return
        val p = params ?: return
        if (!attached || destroyed) return

        val screen = context.screenSize()
        val marginPx = context.dpToPx(config.marginDp)

        applyContainerStyle(r, cr)

        val hiddenWindow = !config.visible ||
            (gamingProfile && gamingSettings.showOnlyOnAlert && !gamingReveal)
        // No perfil normal, a bolha do modo minimizado continua clicavel mesmo
        // com o modo passivo ligado (unica excecao ao FLAG_NOT_TOUCHABLE).
        val bubbleTouchable = minimized && !gamingProfile && config.visible
        val passiveEffective = hiddenWindow ||
            (gamingProfile && gamingSettings.passive) ||
            (config.passive && !bubbleTouchable)

        // Com FLAG_NOT_TOUCHABLE a janela nao recebe toque nenhum; mostrar
        // botoes/alcancas nesse estado so confundiria o usuario.
        val controlsAllowed = !gamingProfile && !passiveEffective
        val showControls = config.showControls && !config.compact && controlsAllowed && !minimized
        topBar?.visibility = if (showControls) View.VISIBLE else View.GONE
        resizeHandle?.visibility = if (showControls && !config.locked) View.VISIBLE else View.GONE
        bubble?.visibility = if (minimized) View.VISIBLE else View.GONE
        cr.visibility = if (minimized) View.GONE else View.VISIBLE
        lockButton?.text = if (config.locked) "🔒" else "🔓"

        val desiredW: Int
        val desiredH: Int
        val desiredX: Int
        val desiredY: Int

        if (hiddenWindow) {
            desiredW = 1
            desiredH = 1
            desiredX = 0
            desiredY = 0
        } else if (minimized) {
            val size = context.dpToPx(BUBBLE_DP)
            desiredW = size
            desiredH = size
            desiredX = (screen.width - size - marginPx).coerceAtLeast(0)
            desiredY = marginPx.coerceAtLeast(0)
        } else {
            val maxW = (screen.width - 2 * marginPx).coerceAtLeast(48)
            val maxH = (screen.height - 2 * marginPx).coerceAtLeast(48)
            desiredW = context.dpToPx(config.effectiveWidthDp()).coerceIn(48, maxW)
            desiredH = context.dpToPx(config.effectiveHeightDp()).coerceIn(48, maxH)

            if (gamingProfile) {
                val placement = SafeAreaManager.place(
                    overlayW = desiredW,
                    overlayH = desiredH,
                    screenW = screen.width,
                    screenH = screen.height,
                    marginPx = marginPx,
                    preferred = gamingSettings.corner,
                    forbidden = gamingSettings.forbidden
                )
                desiredX = placement.x
                desiredY = placement.y
            } else {
                val ix = if (config.x >= 0 && config.y >= 0) config.x else screen.width - desiredW - marginPx
                val iy = if (config.x >= 0 && config.y >= 0) config.y else marginPx
                val (cx, cy) = SafeAreaManager.clampFree(
                    ix, iy, desiredW, desiredH, screen.width, screen.height, marginPx
                )
                desiredX = cx
                desiredY = cy
            }
        }

        p.width = desiredW
        p.height = desiredH
        p.x = desiredX
        p.y = desiredY
        p.alpha = if (hiddenWindow) 0f else 1f

        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        if (passiveEffective) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        p.flags = flags
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            p.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        runCatching { windowManager.updateViewLayout(r, p) }

        lastX = desiredX
        lastY = desiredY
        lastW = desiredW
        lastH = desiredH
        lastHidden = hiddenWindow

        host.onWindowState(
            OverlayController.WindowUiState(
                attached = attached,
                visible = !hiddenWindow && !minimized,
                passive = passiveEffective,
                minimized = minimized,
                rect = if (!hiddenWindow && !minimized) {
                    Rect(desiredX, desiredY, desiredX + desiredW, desiredY + desiredH)
                } else null,
                screenWidth = screen.width,
                screenHeight = screen.height
            )
        )
    }

    private fun applyContainerStyle(root: FrameLayout, contentRoot: FrameLayout) {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = context.dpToPx(config.cornerRadiusDp).toFloat()
            setColor(config.backgroundColor)
            if (config.borderWidthDp > 0) {
                setStroke(context.dpToPx(config.borderWidthDp).coerceAtLeast(1), config.borderColor)
            }
        }
        root.background = bg
        root.outlineProvider = ViewOutlineProvider.BACKGROUND
        root.clipToOutline = true
        contentRoot.alpha = config.opacity.coerceIn(0.1f, 1f)
    }

    // ---------------------------------------------------------------- views

    private fun createViews(): Pair<FrameLayout, WidgetWebView> {
        val ctx = context
        val r = FrameLayout(ctx)

        val cr = FrameLayout(ctx)
        r.addView(
            cr,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        contentRoot = cr

        val wv = WidgetWebView(ctx, this, { event -> host.onWebAlert(event.copy(windowId = windowId)) })
        cr.addView(
            wv,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        )
        webView = wv

        // Caixa de erro / reconexao
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(ctx.dpToPx(14), ctx.dpToPx(12), ctx.dpToPx(14), ctx.dpToPx(10))
            background = GradientDrawable().apply {
                cornerRadius = ctx.dpToPx(12).toFloat()
                setColor(0xE60B0912.toInt())
                setStroke(ctx.dpToPx(1), 0xFF3A2F55.toInt())
            }
        }
        val et = TextView(ctx).apply {
            setTextColor(0xFFF5F3FF.toInt())
            textSize = 13f
            gravity = Gravity.CENTER
            maxLines = 4
        }
        val rt = TextView(ctx).apply {
            text = "Tentar novamente"
            setTextColor(0xFF38BDF8.toInt())
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(ctx.dpToPx(8), ctx.dpToPx(8), ctx.dpToPx(8), ctx.dpToPx(4))
            setOnClickListener { host.onRequestReload() }
        }
        box.addView(et)
        box.addView(rt)
        cr.addView(
            box,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                val m = ctx.dpToPx(10)
                setMargins(m, m, m, m)
            }
        )
        errorBox = box
        errorText = et
        retryText = rt

        // Area dos alertas nativos (teste / pre-visualizacao)
        val ah = FrameLayout(ctx)
        cr.addView(
            ah,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        alertHost = ah

        // Aviso curto de "conectado, aguardando alertas"
        val hint = TextView(ctx).apply {
            text = "Conectado — aguardando alertas"
            textSize = 11f
            setTextColor(0xFFCBD5E1.toInt())
            gravity = Gravity.CENTER
            setPadding(ctx.dpToPx(8), ctx.dpToPx(3), ctx.dpToPx(8), ctx.dpToPx(3))
            background = GradientDrawable().apply {
                cornerRadius = ctx.dpToPx(10).toFloat()
                setColor(0x990B0912.toInt())
                setStroke(ctx.dpToPx(1), 0x4D8B5CF6)
            }
            visibility = View.GONE
        }
        // Fica ATRAS da WebView: quando o cartao branco do widget aparece, ele
        // cobre o aviso; quando nao ha alerta (WebView transparente), o aviso
        // confirma que a janela esta ativa.
        cr.addView(
            hint,
            0,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.START
            ).apply {
                val m = ctx.dpToPx(8)
                setMargins(m, m, m, m)
            }
        )
        idleHint = hint

        // Barra de controles (tambem area de arraste)
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dpToPx(3), ctx.dpToPx(2), ctx.dpToPx(3), ctx.dpToPx(2))
            background = GradientDrawable().apply {
                cornerRadius = ctx.dpToPx(14).toFloat()
                setColor(0xB30B0912.toInt())
            }
        }
        fun glyph(text: String, desc: String, onClick: (() -> Unit)? = null): TextView =
            TextView(ctx).apply {
                this.text = text
                textSize = 14f
                setTextColor(0xFFF5F3FF.toInt())
                gravity = Gravity.CENTER
                setPadding(ctx.dpToPx(7), ctx.dpToPx(4), ctx.dpToPx(7), ctx.dpToPx(4))
                contentDescription = desc
                if (onClick != null) setOnClickListener { onClick() }
            }

        val dragGlyph = glyph("⠿", "Arrastar")
        val reloadBtn = glyph("⟳", "Recarregar widget") { host.onRequestReload() }
        val lockBtn = glyph("🔓", "Bloquear posicao") { host.onRequestToggleLock() }
        val minBtn = glyph("—", "Minimizar") { host.onRequestMinimize() }
        val hideBtn = glyph("▢", "Ocultar overlay") { host.onRequestHide() }
        val closeBtn = glyph("✕", "Fechar overlay") { host.onRequestClose() }

        listOf(dragGlyph, reloadBtn, lockBtn, minBtn, hideBtn, closeBtn).forEach { bar.addView(it) }
        lockButton = lockBtn
        bar.setOnTouchListener(dragListener())
        dragGlyph.setOnTouchListener(dragListener())
        cr.addView(
            bar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                val m = ctx.dpToPx(6)
                setMargins(m, m, m, m)
            }
        )
        topBar = bar

        // Alca de redimensionamento (canto inferior direito)
        val handle = TextView(ctx).apply {
            text = "◢"
            textSize = 14f
            setTextColor(0xFF38BDF8.toInt())
            gravity = Gravity.BOTTOM or Gravity.END
            setPadding(ctx.dpToPx(4), ctx.dpToPx(4), ctx.dpToPx(4), ctx.dpToPx(4))
            contentDescription = "Redimensionar"
            setOnTouchListener(resizeListener())
        }
        cr.addView(
            handle,
            FrameLayout.LayoutParams(ctx.dpToPx(30), ctx.dpToPx(30), Gravity.BOTTOM or Gravity.END)
        )
        resizeHandle = handle

        // Bolha do modo minimizado
        val b = TextView(ctx).apply {
            text = "A"
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF8B5CF6.toInt())
                setStroke(ctx.dpToPx(2), 0xFF38BDF8.toInt())
            }
            visibility = View.GONE
            contentDescription = "Restaurar overlay"
            setOnClickListener { host.onRequestRestore() }
        }
        r.addView(
            b,
            FrameLayout.LayoutParams(
                context.dpToPx(BUBBLE_DP),
                context.dpToPx(BUBBLE_DP),
                Gravity.CENTER
            )
        )
        bubble = b

        return r to wv
    }

    private fun dragListener() = View.OnTouchListener { _, ev ->
        if (config.locked || gamingProfile) return@OnTouchListener false
        val p = params ?: return@OnTouchListener false
        val r = root ?: return@OnTouchListener false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = ev.rawX
                downRawY = ev.rawY
                startX = p.x
                startY = p.y
                dragging = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging) return@OnTouchListener true
                val screen = context.screenSize()
                val marginPx = context.dpToPx(config.marginDp)
                val nx = startX + (ev.rawX - downRawX).toInt()
                val ny = startY + (ev.rawY - downRawY).toInt()
                val (cx, cy) = SafeAreaManager.clampFree(
                    nx, ny, p.width, p.height, screen.width, screen.height, marginPx
                )
                p.x = cx
                p.y = cy
                runCatching { windowManager.updateViewLayout(r, p) }
                lastX = cx
                lastY = cy
                publishGeometry()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    dragging = false
                    config = config.copy(x = p.x, y = p.y)
                    host.onGeometrySaved(false, p.x, p.y, config.widthDp, config.heightDp)
                    render()
                }
            }
        }
        true
    }

    private fun resizeListener() = View.OnTouchListener { _, ev ->
        if (config.locked || gamingProfile) return@OnTouchListener false
        val p = params ?: return@OnTouchListener false
        val r = root ?: return@OnTouchListener false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = ev.rawX
                downRawY = ev.rawY
                startW = p.width
                startH = p.height
                startX = p.x
                startY = p.y
                resizing = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!resizing) return@OnTouchListener true
                val screen = context.screenSize()
                val marginPx = context.dpToPx(config.marginDp)
                val minPx = context.dpToPx(OverlayConfig.MIN_SIZE_DP)
                val maxW = (screen.width - startX - marginPx).coerceAtLeast(minPx)
                val maxH = (screen.height - startY - marginPx).coerceAtLeast(minPx)
                val newW = (startW + (ev.rawX - downRawX).toInt()).coerceIn(minPx, maxW)
                val newH = (startH + (ev.rawY - downRawY).toInt()).coerceIn(minPx, maxH)
                p.width = newW
                p.height = newH
                runCatching { windowManager.updateViewLayout(r, p) }
                lastW = newW
                lastH = newH
                publishGeometry()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (resizing) {
                    resizing = false
                    val scale = config.scale.coerceAtLeast(0.1f)
                    val newWidthDp =
                        ((p.width / density) / scale).roundToInt().coerceIn(1, OverlayConfig.MAX_SIZE_DP)
                    val newHeightDp =
                        ((p.height / density) / scale).roundToInt().coerceIn(1, OverlayConfig.MAX_SIZE_DP)
                    config = config.copy(
                        widthDp = newWidthDp,
                        heightDp = newHeightDp,
                        x = p.x,
                        y = p.y
                    )
                    host.onGeometrySaved(false, p.x, p.y, newWidthDp, newHeightDp)
                    render()
                }
            }
        }
        true
    }

    private fun publishGeometry() {
        // O estado consolidado e' publicado em render() ao fim do gesto.
    }

    // ------------------------------------------------------------- AlertHost

    override fun createAlertView(event: AlertEvent, style: AlertSettings): View =
        AlertCardFactory.create(context, event, style)

    override fun addAlertView(view: View) {
        // Um alerta real/teste esta na tela: esconde o aviso de espera.
        uiHandler.removeCallbacks(hideHintRunnable)
        idleHint?.visibility = View.GONE
        val wrap = AlertScaleLayout(context).apply {
            widthFraction = alertStyle.alertScale.coerceIn(0.1f, 1f)
        }
        wrap.addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        val m = context.dpToPx(10)
        lp.setMargins(m, m, m, m)
        wrap.layoutParams = lp
        alertHost?.addView(wrap)
    }

    override fun removeAlertView(view: View) {
        val parent = view.parent
        if (parent is AlertScaleLayout) {
            (parent.parent as? ViewGroup)?.removeView(parent)
        } else {
            (parent as? ViewGroup)?.removeView(view)
        }
    }

    override fun revealForAlert() {
        if (gamingProfile && gamingSettings.showOnlyOnAlert && !gamingReveal) {
            gamingReveal = true
            render()
        }
    }

    override fun hideAfterAlert() {
        if (gamingProfile && gamingSettings.showOnlyOnAlert && gamingReveal) {
            gamingReveal = false
            render()
        }
    }

    // ----------------------------------------------------------- WidgetEvents

    override fun onWidgetLoaded() {
        host.onWidgetLoaded()
        showIdleHint()
    }

    /**
     * O widget oficial fica vazio entre alertas (o template so desenha o cartao
     * quando chega uma notificacao). Mostra um aviso curto para o usuario saber
     * que a janela esta funcionando, sem poluir a tela por muito tempo.
     */
    private fun showIdleHint() {
        val hint = idleHint ?: return
        if (minimized || !config.visible) return
        hint.text = "Conectado — aguardando alertas"
        hint.visibility = View.VISIBLE
        uiHandler.removeCallbacks(hideHintRunnable)
        uiHandler.postDelayed(hideHintRunnable, 8_000L)
    }
    override fun onWidgetReady(url: String) = host.onWidgetReady(url)
    override fun onWidgetError(message: String) = host.onWidgetError(message)
    override fun onWidgetRetry(seconds: Int) = host.onWidgetRetry(seconds)
    override fun onBlockedNavigation(url: String) = host.onBlockedNavigation(url)

    companion object {
        private const val BUBBLE_DP = 50
    }
}
