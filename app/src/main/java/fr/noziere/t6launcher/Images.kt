package fr.noziere.t6launcher

import android.app.Activity
import android.content.Context
import android.content.Intent
import java.io.File

/** Les deux images personnalisables de l'accueil. */
enum class ImageTarget(val key: String, val fileName: String, val title: String) {
    HERO("hero", "hero.jpg", "Photo de la carte"),
    WALLPAPER("wallpaper", "wallpaper.jpg", "Fond d'écran")
}

object Images {

    /** Taille maximale à laquelle les images sont copiées dans le launcher. */
    const val MAX_WIDTH = 1920
    const val MAX_HEIGHT = 1080

    fun file(context: Context, target: ImageTarget): File = File(context.filesDir, target.fileName)

    fun exists(context: Context, target: ImageTarget): Boolean = file(context, target).exists()

    /** Ouvre le sélecteur d'images intégré (clé USB, mémoire de l'autoradio…). */
    fun pick(activity: Activity, target: ImageTarget) {
        activity.startActivity(
            Intent(activity, ImagePickerActivity::class.java)
                .putExtra(ImagePickerActivity.EXTRA_TARGET, target.name)
        )
    }

    fun remove(context: Context, target: ImageTarget) {
        file(context, target).delete()
        Prefs(context).setImageStamp(target, System.currentTimeMillis())
    }
}
