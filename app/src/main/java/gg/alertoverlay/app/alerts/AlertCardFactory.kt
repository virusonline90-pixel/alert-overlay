package gg.alertoverlay.app.alerts

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import gg.alertoverlay.app.R
import gg.alertoverlay.app.storage.AlertSettings
import gg.alertoverlay.app.util.dpToPx
import gg.alertoverlay.app.util.locString
import kotlin.math.roundToInt

/**
 * Renderiza um cartao de alerta NATIVO do app.
 *
 * Usado no botao "Testar alerta", na pre-visualizacao das configuracoes de
 * estilo e, opcionalmente, em doacoes reais quando o modo "Alerta nativo para
 * doacoes reais" esta ligado. Sem esse modo, alertas reais chegam desenhados
 * pelo widget oficial dentro da WebView e o app nao reestiliza o conteudo
 * interno do widget.
 */
object AlertCardFactory {

    fun create(context: Context, event: AlertEvent, style: AlertSettings): View {
        // Escala do alerta inteiro (10% a 200%): afeta textos, espacamentos,
        // preenchimento e cantos. A janela nao muda; a largura do cartao e'
        // limitada pelo container (AlertScaleLayout).
        val s = style.alertScale.coerceIn(0.1f, 2f)
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(
                context.dpToPx((style.paddingDp + 2) * s),
                context.dpToPx(style.paddingDp * s),
                context.dpToPx((style.paddingDp + 2) * s),
                context.dpToPx(style.paddingDp * s)
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = context.dpToPx(style.cornerRadiusDp * s).toFloat()
                setColor(style.backgroundColor)
                setStroke(context.dpToPx(1.5f * s).coerceAtLeast(1), style.accentColor)
            }
            elevation = context.dpToPx(6 * s).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        if (event.source == AlertEvent.Source.TEST) {
            card.addView(label(context, context.locString(R.string.alert_test_badge), style.accentColor, 10f * style.fontScale * s, bold = true))
        }
        if (style.showName && event.name.isNotBlank()) {
            card.addView(
                label(context, event.name, style.textColor, 16f * style.fontScale * s, bold = true)
                    .withTopMargin(context, style, card, s)
            )
        }
        if (style.showAmount && event.amount.isNotBlank()) {
            card.addView(
                label(context, event.amount, style.accentColor, 22f * style.fontScale * s, bold = true)
                    .withTopMargin(context, style, card, s)
            )
        }
        val blocked = AlertSpeaker.isBlocked(event.message, style.ttsBlockedWords)
        val message = if (blocked && event.message.isNotBlank()) {
            context.locString(R.string.alert_message_blocked)
        } else {
            event.message
        }
        if (style.showMessage && message.isNotBlank()) {
            card.addView(
                label(
                    context,
                    message,
                    style.textColor,
                    13f * style.fontScale * style.messageScale.coerceIn(0.1f, 2f) * s,
                    bold = false
                ).withTopMargin(context, style, card, s)
            )
        }
        return card
    }

    private fun label(
        context: Context,
        text: String,
        color: Int,
        sizeSp: Float,
        bold: Boolean
    ): TextView = TextView(context).apply {
        this.text = text
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp.coerceIn(2f, 96f))
        if (bold) setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        maxLines = 4
        includeFontPadding = false
    }

    private fun TextView.withTopMargin(
        context: Context,
        style: AlertSettings,
        parent: LinearLayout,
        scale: Float
    ): TextView {
        if (parent.childCount == 0) return this
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = context.dpToPx(style.spacingDp * scale)
        layoutParams = lp
        return this
    }
}
