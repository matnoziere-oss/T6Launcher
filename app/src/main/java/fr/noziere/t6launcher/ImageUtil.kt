package fr.noziere.t6launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

object ImageUtil {

    private fun sampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var size = 1
        while (width / (size * 2) >= reqWidth && height / (size * 2) >= reqHeight) size *= 2
        return size
    }

    /** Charge une image en mémoire à une taille proche de l'écran (évite de saturer la RAM). */
    fun decodeSampled(file: File, reqWidth: Int, reqHeight: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
        }
        return BitmapFactory.decodeFile(file.path, options)
    }

    /** Comme decodeSampled, mais pour une image fournie par Android (clé USB, galerie…). */
    fun decodeUriSampled(context: Context, uri: Uri, reqWidth: Int, reqHeight: Int): Bitmap? =
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                null
            } else {
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
                }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            }
        } catch (e: Exception) {
            null
        }

    /**
     * Copie l'image choisie dans le stockage privé du launcher, redimensionnée
     * et remise à l'endroit (photos de téléphone). Renvoie true si c'est réussi.
     */
    fun importScaled(context: Context, uri: Uri, out: File, maxWidth: Int, maxHeight: Int): Boolean {
        return try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxWidth, maxHeight)
            }
            var bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: return false

            val rotation = resolver.openInputStream(uri)?.use { exifRotation(it) } ?: 0
            if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            }

            val tmp = File(out.parentFile, out.name + ".tmp")
            FileOutputStream(tmp).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            if (out.exists()) out.delete()
            tmp.renameTo(out)
        } catch (e: Exception) {
            false
        }
    }

    private fun exifRotation(input: InputStream): Int =
        try {
            when (ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (e: Exception) {
            0
        }
}
