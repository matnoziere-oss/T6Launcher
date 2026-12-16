package fr.noziere.t6launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.View
import java.io.File
import kotlin.math.max

/**
 * Fond de l'accueil pour l'effet « verre » :
 *  - la photo nette, recadrée exactement à la taille de l'écran ;
 *  - une version floutée et un peu plus saturée, calculée UNE seule fois.
 * Android 11 ne sait pas flouter en direct (arrivé avec Android 12) : les cartes
 * en verre affichent donc la bonne portion de cette image floutée derrière elles.
 * Coût à l'affichage : quasi nul.
 */
class Backdrop {

    /** La vue qui occupe tout l'écran d'accueil (sert de repère pour les positions). */
    var root: View? = null

    /** Photo floutée (petite, agrandie à l'affichage), ou null s'il n'y a pas de photo. */
    var blurred: Bitmap? = null

    class Result(val sharp: Bitmap, val blurred: Bitmap)

    companion object {

        fun build(file: File, width: Int, height: Int): Result? {
            val source = ImageUtil.decodeSampled(file, width, height) ?: return null

            // Recadrage centré au format de l'écran.
            val target = width.toFloat() / height
            val ratio = source.width.toFloat() / source.height
            val cropW: Int
            val cropH: Int
            if (ratio > target) {
                cropH = source.height
                cropW = (source.height * target).toInt()
            } else {
                cropW = source.width
                cropH = (source.width / target).toInt()
            }
            val cropped = Bitmap.createBitmap(
                source,
                (source.width - cropW) / 2,
                (source.height - cropH) / 2,
                max(1, cropW),
                max(1, cropH)
            )
            val sharp = Bitmap.createScaledBitmap(cropped, width, height, true)

            // Flou : on réduit l'image à 1/8, on la floute, puis elle sera agrandie
            // avec lissage à l'affichage, ce qui équivaut à un grand flou.
            val small = Bitmap.createScaledBitmap(sharp, max(1, width / 8), max(1, height / 8), true)
            val blurred = saturate(boxBlur(small, 3, 3), 1.35f)
            return Result(sharp, blurred)
        }

        private fun saturate(bitmap: Bitmap, amount: Float): Bitmap {
            val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(amount) })
            }
            Canvas(out).drawBitmap(bitmap, 0f, 0f, paint)
            return out
        }

        private fun boxBlur(bitmap: Bitmap, radius: Int, passes: Int): Bitmap {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            val temp = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            repeat(passes) {
                blurPass(pixels, temp, w, h, radius, true)
                blurPass(temp, pixels, w, h, radius, false)
            }
            return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        }

        private fun blurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
            val lines = if (horizontal) h else w
            val length = if (horizontal) w else h
            for (line in 0 until lines) {
                for (i in 0 until length) {
                    var red = 0
                    var green = 0
                    var blue = 0
                    var count = 0
                    for (k in -r..r) {
                        val j = (i + k).coerceIn(0, length - 1)
                        val c = if (horizontal) src[line * w + j] else src[j * w + line]
                        red += (c shr 16) and 0xFF
                        green += (c shr 8) and 0xFF
                        blue += c and 0xFF
                        count++
                    }
                    val index = if (horizontal) line * w + i else i * w + line
                    dst[index] = (0xFF shl 24) or ((red / count) shl 16) or ((green / count) shl 8) or (blue / count)
                }
            }
        }
    }
}
