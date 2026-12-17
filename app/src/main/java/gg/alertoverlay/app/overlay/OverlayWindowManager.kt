package gg.alertoverlay.app.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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
import gg.alertoverlay.app.R
import gg.alertoverlay.app.alerts.AlertCardFactory
import gg.alertoverlay.app.alerts.AlertEvent
import gg.alertoverlay.app.alerts.AlertHost
import gg.alertoverlay.app.alerts.AlertScaleLayout
import gg.alertoverlay.app.gaming.SafeAreaManager
import gg.alertoverlay.app.storage.AlertSettings
import gg.alertoverlay.app.storage.GamingSettings
import gg.alertoverlay.app.storage.OverlayConfig
import gg.alertoverlay.app.util.WindowGeometry
import gg.alertoverlay.app.util.locString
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
 *  - FLAG_NOT_TOUCHABLE (modo passivo do Modo Jogo): todos os toques atravessam a
 *    janela e vao para o jogo.
 *  - FLAG_HARDWARE_ACCELERATED: composicao acelerada da WebView.
 */
class OverlayWindowManager(
    private val context: Context,
    private val host: Host,
    val windowId: String
) : AlertHost, WidgetEvents {

    interface Host {
        fun onRequestReload()
        fun onRequestClose()
        fun onWebAlert(event: AlertEvent)
        fun onGeometrySaved(x: Int, y: Int, widthDp: Int, heightDp: Int)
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
    private var moveOverlay: View? = null
    private var moveButton: TextView? = null
    private var moveMode: Boolean = false
    private var resizeHandle: TextView? = null
    private var idleHint: TextView? = null
    private var alertHost: FrameLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private val uiHandler = Handler(Looper.getMainLooper())
    private val hideHintRunnable = Runnable { idleHint?.visibility = View.GONE }

    private var config: OverlayConfig = OverlayConfig()
    private var url: String = ""
    private var gamingSettings: GamingSettings = GamingSettings()
    private var alertStyle: AlertSettings = AlertSettings()

    private var attached: Boolean = false
    private var destroyed: Boolean = false
    private var gamingReveal: Boolean = false
    private var wasHiddenWindow: Boolean = false
    private var errorVisible: Boolean = false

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

    /**
     * Janela estatica (QR code, imagem): nunca recebe alertas, entao o Modo Jogo
     * "somente durante alertas" nao pode escondê-la. Vale a opcao manual ou
     * uma URL que aponta direto para uma imagem.
     */
    private fun keepVisibleEffective(): Boolean =
        config.keepVisibleInGame || isImageUrl(url)

    fun updateWindow(
        url: String,
        config: OverlayConfig,
        gamingSettings: GamingSettings,
        alertStyle: AlertSettings
    ) {
        val revealModeChanged =
            this.gamingSettings.showOnlyOnAlert != gamingSettings.showOnlyOnAlert
        val urlChanged = this.url != url
        this.url = url
        this.config = config
        this.gamingSettings = gamingSettings
        this.alertStyle = alertStyle
        webView?.setMessageScale(alertStyle.messageScale)
        webView?.setAlertScale(alertStyle.alertScale)
        applyNativeVisibility()
        if ((revealModeChanged || urlChanged) && attached) {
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
            host.onAttachError(context.locString(R.string.overlay_perm_missing))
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
            host.onAttachError(context.locString(R.string.overlay_attach_add_failed))
            return
        }
        attached = true
        webView?.setMessageScale(alertStyle.messageScale)
        webView?.setAlertScale(alertStyle.alertScale)
        webView?.loadWidget(url)
        applyNativeVisibility()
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
        moveOverlay = null
        moveButton = null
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
            if (seconds > 0) context.locString(R.string.overlay_retry_countdown, seconds)
            else context.locString(R.string.overlay_retry)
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
            (gamingSettings.showOnlyOnAlert && !gamingReveal &&
                !keepVisibleEffective())
        val passiveEffective = hiddenWindow || gamingSettings.passive
        val showControls = config.showControls && !gamingSettings.hideControls &&
            !passiveEffective
        webView?.setControlsVisible(showControls)
        // Posicao segura fixa a janela no canto: nao faz sentido arrastar.
        val movementLocked = config.locked || gamingSettings.safePlacement
        if (movementLocked || !showControls) moveMode = false
        topBar?.visibility = if (showControls) View.VISIBLE else View.GONE
        moveButton?.visibility = if (movementLocked) View.GONE else View.VISIBLE
        moveButton?.contentDescription =
            if (moveMode) context.locString(R.string.overlay_desc_move_off)
            else context.locString(R.string.overlay_desc_move_on)
        moveButton?.setTextColor(
            if (moveMode) 0xFF38BDF8.toInt() else 0xFFF5F3FF.toInt()
        )
        moveOverlay?.visibility =
            if (moveMode && showControls && !hiddenWindow) View.VISIBLE else View.GONE
        resizeHandle?.visibility =
            if (showControls && !movementLocked) View.VISIBLE else View.GONE

        val desiredW: Int
        val desiredH: Int
        val desiredX: Int
        val desiredY: Int

        if (hiddenWindow) {
            desiredW = 1
            desiredH = 1
            desiredX = 0
            desiredY = 0
        } else {
            val maxW = (screen.width - 2 * marginPx).coerceAtLeast(48)
            val maxH = (screen.height - 2 * marginPx).coerceAtLeast(48)
            desiredW = context.dpToPx(config.effectiveWidthDp()).coerceIn(48, maxW)
            desiredH = context.dpToPx(config.effectiveHeightDp()).coerceIn(48, maxH)
            if (gamingSettings.safePlacement) {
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
                val (cx, cy) = WindowGeometry.clampFree(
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

        // Uma pagina de imagem carregada enquanto a janela estava em 1x1/alpha 0
        // fica com o zoom de "visao geral" calculado para 1 px e nao reaparece
        // ao voltar: recarrega quando a janela estatica volta a ficar visivel.
        if (wasHiddenWindow && !hiddenWindow && keepVisibleEffective()) {
            webView?.reloadWidget()
        }
        wasHiddenWindow = hiddenWindow

        host.onWindowState(
            OverlayController.WindowUiState(
                attached = attached,
                visible = !hiddenWindow,
                passive = passiveEffective,
                rect = if (!hiddenWindow) {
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
            text = context.locString(R.string.overlay_retry)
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
            text = context.locString(R.string.overlay_connected_waiting)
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

        // Camada de toque do "modo mover": cobre a janela para arrastar de
        // qualquer ponto. Fica abaixo da barra, entao o botao de sair continua
        // clicavel.
        val moverLayer = View(ctx).apply {
            visibility = View.GONE
            setOnTouchListener(dragListener())
        }
        cr.addView(
            moverLayer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        moveOverlay = moverLayer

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

        val dragGlyph = glyph("⠿", context.locString(R.string.overlay_desc_drag))
        val moveBtn = TextView(ctx).apply {
            text = "✥"
            textSize = 10f
            setTextColor(0xFFF5F3FF.toInt())
            gravity = Gravity.CENTER
            setPadding(ctx.dpToPx(2), ctx.dpToPx(2), ctx.dpToPx(2), ctx.dpToPx(2))
            contentDescription = context.locString(R.string.overlay_desc_move_on)
            setOnClickListener {
                if (!config.locked && !gamingSettings.safePlacement) {
                    moveMode = !moveMode
                    render()
                }
            }
        }
        moveButton = moveBtn
        val reloadBtn = glyph("⟳", context.locString(R.string.overlay_desc_reload)) { host.onRequestReload() }
        val closeBtn = glyph("✕", context.locString(R.string.overlay_desc_close)) { host.onRequestClose() }

        bar.addView(dragGlyph)
        bar.addView(
            moveBtn,
            LinearLayout.LayoutParams(ctx.dpToPx(22), ctx.dpToPx(22)).apply {
                gravity = Gravity.CENTER_VERTICAL
            }
        )
        bar.addView(reloadBtn)
        bar.addView(closeBtn)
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
            contentDescription = context.locString(R.string.overlay_desc_resize)
            setOnTouchListener(resizeListener())
        }
        cr.addView(
            handle,
            FrameLayout.LayoutParams(ctx.dpToPx(30), ctx.dpToPx(30), Gravity.BOTTOM or Gravity.END)
        )
        resizeHandle = handle

        return r to wv
    }

    private fun dragListener(): View.OnTouchListener {
        var screenW = 0
        var screenH = 0
        var marginPx = 0
        var lastApplyAt = 0L
        var pending = false
        var pendingX = 0
        var pendingY = 0
        return View.OnTouchListener { _, ev ->
            if (config.locked || gamingSettings.safePlacement) return@OnTouchListener false
            val p = params ?: return@OnTouchListener false
            val r = root ?: return@OnTouchListener false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    startX = p.x
                    startY = p.y
                    val screen = context.screenSize()
                    screenW = screen.width
                    screenH = screen.height
                    marginPx = context.dpToPx(config.marginDp)
                    lastApplyAt = 0L
                    pending = false
                    dragging = true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragging) return@OnTouchListener true
                    val nx = startX + (ev.rawX - downRawX).toInt()
                    val ny = startY + (ev.rawY - downRawY).toInt()
                    val (cx, cy) = WindowGeometry.clampFree(
                        nx, ny, p.width, p.height, screenW, screenH, marginPx
                    )
                    if (cx == p.x && cy == p.y && !pending) return@OnTouchListener true
                    val now = SystemClock.uptimeMillis()
                    if (now - lastApplyAt >= 16L) {
                        p.x = cx
                        p.y = cy
                        try {
                            windowManager.updateViewLayout(r, p)
                        } catch (_: Throwable) {
                        }
                        lastApplyAt = now
                        pending = false
                    } else {
                        pendingX = cx
                        pendingY = cy
                        pending = true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        if (pending) {
                            p.x = pendingX
                            p.y = pendingY
                            try {
                                windowManager.updateViewLayout(r, p)
                            } catch (_: Throwable) {
                            }
                            pending = false
                        }
                        dragging = false
                        config = config.copy(x = p.x, y = p.y)
                        host.onGeometrySaved(p.x, p.y, config.widthDp, config.heightDp)
                        render()
                    }
                }
            }
            true
        }
    }

    private fun resizeListener(): View.OnTouchListener {
        var maxW = 0
        var maxH = 0
        var minPx = 0
        var lastApplyAt = 0L
        var pending = false
        var pendingW = 0
        var pendingH = 0
        return View.OnTouchListener { _, ev ->
            if (config.locked || gamingSettings.safePlacement) return@OnTouchListener false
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
                    val screen = context.screenSize()
                    val marginPx = context.dpToPx(config.marginDp)
                    minPx = context.dpToPx(OverlayConfig.MIN_SIZE_DP)
                    maxW = (screen.width - startX - marginPx).coerceAtLeast(minPx)
                    maxH = (screen.height - startY - marginPx).coerceAtLeast(minPx)
                    lastApplyAt = 0L
                    pending = false
                    resizing = true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!resizing) return@OnTouchListener true
                    val newW = (startW + (ev.rawX - downRawX).toInt()).coerceIn(minPx, maxW)
                    val newH = (startH + (ev.rawY - downRawY).toInt()).coerceIn(minPx, maxH)
                    if (newW == p.width && newH == p.height && !pending) return@OnTouchListener true
                    val now = SystemClock.uptimeMillis()
                    if (now - lastApplyAt >= 16L) {
                        p.width = newW
                        p.height = newH
                        try {
                            windowManager.updateViewLayout(r, p)
                        } catch (_: Throwable) {
                        }
                        lastApplyAt = now
                        pending = false
                    } else {
                        pendingW = newW
                        pendingH = newH
                        pending = true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (resizing) {
                        if (pending) {
                            p.width = pendingW
                            p.height = pendingH
                            try {
                                windowManager.updateViewLayout(r, p)
                            } catch (_: Throwable) {
                            }
                            pending = false
                        }
                        resizing = false
                        val newWidthDp =
                            (p.width / density).roundToInt().coerceIn(1, OverlayConfig.MAX_SIZE_DP)
                        val newHeightDp =
                            (p.height / density).roundToInt().coerceIn(1, OverlayConfig.MAX_SIZE_DP)
                        config = config.copy(
                            widthDp = newWidthDp,
                            heightDp = newHeightDp,
                            x = p.x,
                            y = p.y
                        )
                        host.onGeometrySaved(p.x, p.y, newWidthDp, newHeightDp)
                        render()
                    }
                }
            }
            true
        }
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
        if (gamingSettings.showOnlyOnAlert && !gamingReveal) {
            gamingReveal = true
            render()
        }
    }

    override fun hideAfterAlert() {
        if (gamingSettings.showOnlyOnAlert && gamingReveal) {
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
        if (!config.visible) return
        if (alertStyle.nativeForReal) {
            hint.visibility = View.GONE
            return
        }
        if (gamingSettings.showOnlyOnAlert && !gamingReveal) return
        // Janela estatica (ex.: QR code) nao deve receber o aviso de espera.
        if (keepVisibleEffective()) {
            hint.visibility = View.GONE
            return
        }
        hint.text = context.locString(R.string.overlay_connected_waiting)
        hint.visibility = View.VISIBLE
        uiHandler.removeCallbacks(hideHintRunnable)
        uiHandler.postDelayed(hideHintRunnable, 8_000L)
    }

    /**
     * No modo "alerta nativo para doacoes reais" a WebView fica INVISIBLE
     * (mas continua carregada, executando o DOM observer e detectando eventos).
     * Assim o widget nao desenha o proprio cartao por tras do cartao nativo.
     */
    private fun applyNativeVisibility() {
        webView?.visibility = if (alertStyle.nativeForReal) View.INVISIBLE else View.VISIBLE
        if (alertStyle.nativeForReal) {
            idleHint?.visibility = View.GONE
            uiHandler.removeCallbacks(hideHintRunnable)
        }
    }
    override fun onWidgetReady(url: String) = host.onWidgetReady(url)
    override fun onWidgetError(message: String) = host.onWidgetError(message)
    override fun onWidgetRetry(seconds: Int) = host.onWidgetRetry(seconds)
    override fun onBlockedNavigation(url: String) = host.onBlockedNavigation(url)


    companion object {
        private val IMAGE_EXT = setOf("png", "jpg", "jpeg", "gif", "webp", "svg", "bmp", "avif")

        /** True se a URL aponta direto para uma imagem (extensao ou gerador de QR code). */
        fun isImageUrl(url: String): Boolean {
            val uri = runCatching { java.net.URI(url.trim()) }.getOrNull() ?: return false
            val path = uri.path?.lowercase().orEmpty()
            val ext = path.substringAfterLast('.', "")
            if (ext in IMAGE_EXT) return true
            val host = uri.host?.lowercase().orEmpty()
            val query = uri.query?.lowercase().orEmpty()
            val fmt = query.split('&').firstOrNull { it.startsWith("format=") }?.substringAfter('=')
            return host.contains("qrserver") || host.contains("qrcode") ||
                path.contains("qrcode") || path.contains("qr-code") || fmt in IMAGE_EXT
        }
    }
}
