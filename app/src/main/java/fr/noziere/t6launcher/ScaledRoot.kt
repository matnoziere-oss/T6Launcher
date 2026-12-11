package fr.noziere.t6launcher

import android.content.Context
import android.util.AttributeSet
import android.view.ViewGroup
import kotlin.math.roundToInt

/**
 * Conteneur racine : son enfant est mis en page sur un canevas de 1280 px de large
 * (les dimensions de la maquette), puis agrandi ou réduit pour remplir l'écran réel.
 * Le rendu est donc identique quelle que soit la densité déclarée par l'autoradio.
 * La hauteur s'adapte : si une barre système reste visible, la zone centrale se
 * contente de rétrécir.
 */
class ScaledRoot @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    private var scale = 1f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        if (w <= 0 || h <= 0) return

        scale = w / DESIGN_WIDTH.toFloat()
        val designHeight = (h / scale).roundToInt()
        val childW = MeasureSpec.makeMeasureSpec(DESIGN_WIDTH, MeasureSpec.EXACTLY)
        val childH = MeasureSpec.makeMeasureSpec(designHeight, MeasureSpec.EXACTLY)
        for (i in 0 until childCount) {
            getChildAt(i).measure(childW, childH)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            child.layout(0, 0, child.measuredWidth, child.measuredHeight)
            child.pivotX = 0f
            child.pivotY = 0f
            child.scaleX = scale
            child.scaleY = scale
        }
    }

    companion object {
        const val DESIGN_WIDTH = 1280
    }
}
