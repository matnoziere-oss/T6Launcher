package fr.noziere.t6launcher

import android.app.Activity
import android.content.Context
import android.content.Intent
import java.io.File

/** Images personnalisables. HERO n'existe plus que pour reprendre la photo de la v1.1. */
enum class ImageTarget(val key: String, val fileName: String, val title: String) {
    HERO("hero", "hero.jpg", "Photo de la carte"),
    WALLPAPER("wallpaper", "wallpaper.jpg", "Photo de fond")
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

    /**
     * Passage à la v1.2 : la photo de la carte devient la photo de fond plein écran
     * (si aucune photo de fond n'était déjà choisie).
     */
    fun migrate(context: Context) {
        val hero = file(context, ImageTarget.HERO)
        if (!hero.exists()) return
        val wallpaper = file(context, ImageTarget.WALLPAPER)
        if (!wallpaper.exists() && hero.renameTo(wallpaper)) {
            Prefs(context).setImageStamp(ImageTarget.WALLPAPER, System.currentTimeMillis())
        } else {
            hero.delete()
        }
    }
}
