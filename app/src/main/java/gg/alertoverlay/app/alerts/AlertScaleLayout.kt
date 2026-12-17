package gg.alertoverlay.app.alerts

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout

/**
 * Container de um unico filho usado para reduzir o alerta inteiro sem mudar a
 * janela. Quando [widthFraction] e' menor que 1, o filho e' medido com essa
 * fracao da largura disponivel (e centralizado); a altura acompanha o
 * conteudo. Com 1.0 o filho ocupa toda a largura disponivel.
 */
class AlertScaleLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var widthFraction: Float = 1f
        set(value) {
            field = value.coerceIn(0.1f, 1f)
            requestLayout()
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val wMode = MeasureSpec.getMode(widthMeasureSpec)
        val wSize = MeasureSpec.getSize(widthMeasureSpec)
        val hMode = MeasureSpec.getMode(heightMeasureSpec)
        val hSize = MeasureSpec.getSize(heightMeasureSpec)

        val child = if (childCount > 0) getChildAt(0) else null
        var childW = 0
        var childH = 0
        if (child != null && child.visibility != View.GONE) {
            val cwSpec = if (wMode == MeasureSpec.UNSPECIFIED) {
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            } else {
                childW = (wSize * widthFraction).toInt().coerceAtLeast(1)
                MeasureSpec.makeMeasureSpec(childW, MeasureSpec.EXACTLY)
            }
            child.measure(cwSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            if (wMode == MeasureSpec.UNSPECIFIED) childW = child.measuredWidth
            childH = child.measuredHeight
        }

        val desiredW = (if (wMode == MeasureSpec.UNSPECIFIED) childW else wSize) +
            paddingLeft + paddingRight
        val desiredH = childH + paddingTop + paddingBottom
        val measuredW = if (wMode == MeasureSpec.UNSPECIFIED) desiredW else wSize
        val measuredH = when (hMode) {
            MeasureSpec.EXACTLY -> hSize
            MeasureSpec.AT_MOST -> desiredH.coerceAtMost(hSize)
            else -> desiredH
        }
        setMeasuredDimension(measuredW, measuredH)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val child = if (childCount > 0) getChildAt(0) else null
        if (child != null && child.visibility != View.GONE) {
            val availW = right - left - paddingLeft - paddingRight
            val cw = child.measuredWidth
            val x = paddingLeft + (availW - cw) / 2
            val y = paddingTop
            child.layout(x, y, x + cw, y + child.measuredHeight)
        }
    }
}
