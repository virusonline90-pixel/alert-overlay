package gg.alertoverlay.app.alerts

import android.view.View
import android.view.animation.DecelerateInterpolator
import gg.alertoverlay.app.storage.AlertAnim
import gg.alertoverlay.app.storage.AlertSettings
import gg.alertoverlay.app.util.dpToPx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Interface entre o apresentador de alertas e a janela flutuante. */
interface AlertHost {
    fun createAlertView(event: AlertEvent, style: AlertSettings): View
    fun addAlertView(view: View)
    fun removeAlertView(view: View)
    fun revealForAlert()
    fun hideAfterAlert()
}

/**
 * Consome a fila do [AlertCenter] em ordem (FIFO), exibindo um alerta por vez
 * com a duracao configurada. Cada alerta e' roteado para a janela indicada em
 * [AlertEvent.windowId] (ou para a primeira janela, se ausente). Deve rodar na
 * thread principal.
 */
class AlertPresenter(
    private val scope: CoroutineScope,
    private val sound: AlertSound,
    private val hostProvider: (String?) -> AlertHost?,
    private val styleProvider: (String?) -> AlertSettings,
    private val durationProvider: (String?) -> Int,
    private val reduceMotionProvider: () -> Boolean
) {

    private var job: Job? = null
    private var busy = false
    private var pendingWake = false

    fun onAlertQueued() {
        // Sempre executa na thread principal: submit pode vir do bridge JS em
        // outra thread, e o drain tambem roda na main.
        scope.launch {
            if (busy) {
                pendingWake = true
                return@launch
            }
            busy = true
            try {
                job = launch { drain() }.also { it.join() }
            } finally {
                busy = false
            }
            if (pendingWake) {
                pendingWake = false
                onAlertQueued()
            }
        }
    }

    private suspend fun drain() {
        while (true) {
            val next = AlertCenter.takeNext()
            if (next == null) break
            showOnce(next)
        }
    }

    private suspend fun showOnce(event: AlertEvent) {
        val host = hostProvider(event.windowId) ?: return
        val style = styleProvider(event.windowId)
        val reduce = reduceMotionProvider()
        // Alertas REAIS ja sao desenhados pelo proprio widget do LivePix dentro
        // da WebView. Criar um cartao nativo por cima duplicaria o alerta na
        // tela. Para eles, o app apenas revela a janela no Gaming Mode, mantem
        // a duracao e registra no historico/fila. Som e estilo tambem sao do
        // widget nesse caso.
        val isTest = event.source == AlertEvent.Source.TEST
        val view = if (isTest) host.createAlertView(event, style) else null
        host.revealForAlert()
        if (view != null) {
            host.addAlertView(view)
            if (reduce) {
                view.alpha = 1f
            } else {
                animateIn(view, style.enterAnim)
            }
            if (style.sound) {
                sound.play(style.volume)
            }
        }

        delay(durationProvider(event.windowId).coerceIn(800, 60_000).toLong())

        if (view != null) {
            if (reduce) {
                view.alpha = 0f
            } else {
                animateOut(view, style.exitAnim)
                delay(ANIM_MS)
            }
            host.removeAlertView(view)
        }
        host.hideAfterAlert()
        delay(40)
    }

    fun clearActive() {
        job?.cancel()
        job = null
        busy = false
    }

    private fun animateIn(view: View, anim: AlertAnim) {
        view.alpha = 0f
        val animator = view.animate()
            .alpha(1f)
            .setDuration(ANIM_MS)
            .setInterpolator(DecelerateInterpolator())
        when (anim) {
            AlertAnim.NONE -> {
                view.alpha = 1f
                return
            }
            AlertAnim.FADE -> Unit
            AlertAnim.SLIDE_UP -> {
                view.translationY = view.context.dpToPx(24).toFloat()
                animator.translationY(0f)
            }
            AlertAnim.SLIDE_SIDE -> {
                view.translationX = view.context.dpToPx(48).toFloat()
                animator.translationX(0f)
            }
            AlertAnim.SCALE -> {
                // Respeita a escala global do alerta definida pelo usuario.
                val base = view.scaleX.coerceAtLeast(0.1f)
                view.scaleX = base * 0.86f
                view.scaleY = base * 0.86f
                animator.scaleX(base).scaleY(base)
            }
        }
        animator.start()
    }

    private fun animateOut(view: View, anim: AlertAnim) {
        val animator = view.animate()
            .alpha(0f)
            .setDuration(ANIM_MS)
            .setInterpolator(DecelerateInterpolator())
        when (anim) {
            AlertAnim.NONE -> {
                view.alpha = 0f
                return
            }
            AlertAnim.FADE -> Unit
            AlertAnim.SLIDE_UP -> animator.translationY(-view.context.dpToPx(18).toFloat())
            AlertAnim.SLIDE_SIDE -> animator.translationX(view.context.dpToPx(48).toFloat())
            AlertAnim.SCALE -> {
                val base = view.scaleX.coerceAtLeast(0.1f)
                animator.scaleX(base * 0.9f).scaleY(base * 0.9f)
            }
        }
        animator.start()
    }

    companion object {
        private const val ANIM_MS = 200L
    }
}
