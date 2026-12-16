package fr.noziere.t6launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout

/**
 * Carte « verre dépoli » : affiche derrière elle la portion floutée de la photo
 * de fond, un voile sombre léger et un liseré clair. Sans photo, une carte sombre.
 */
class GlassLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    var backdrop: Backdrop? = null

    var radius = 22f
        set(value) {
            field = value
            invalidate()
        }

    private val path = Path()
    private val rect = RectF()
    private val destination = Rect()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TINT }
    private val solidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOLID }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        color = STROKE
    }

    init {
        setWillNotDraw(false)
    }

    override fun onDraw(canvas: Canvas) {
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        path.reset()
        path.addRoundRect(rect, radius, radius, Path.Direction.CW)

        val blurred = backdrop?.blurred
        val root = backdrop?.root
        canvas.save()
        canvas.clipPath(path)
        if (blurred != null && root != null) {
            // Position de cette carte dans l'écran d'accueil.
            var x = 0
            var y = 0
            var view: View = this
            while (view !== root) {
                x += view.left
                y += view.top
                val parent = view.parent
                if (parent !is View) break
                view = parent
            }
            destination.set(-x, -y, -x + root.width, -y + root.height)
            canvas.drawBitmap(blurred, null, destination, bitmapPaint)
            canvas.drawRect(rect, tintPaint)
        } else {
            canvas.drawRect(rect, solidPaint)
        }
        canvas.restore()

        rect.inset(0.75f, 0.75f)
        canvas.drawRoundRect(rect, radius, radius, strokePaint)
        super.onDraw(canvas)
    }

    companion object {
        private const val TINT = 0x520E1218            // voile sombre 32 %
        private val SOLID = 0xE6151B23.toInt()          // carte sombre sans photo
        private const val STROKE = 0x38FFFFFF           // liseré blanc 22 %
    }
}
