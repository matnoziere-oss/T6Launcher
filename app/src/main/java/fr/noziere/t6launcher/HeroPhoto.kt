package fr.noziere.t6launcher

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.io.File

/** La photo du van affichée sur la grande carte de l'accueil. */
object HeroPhoto {

    const val REQUEST = 4242

    fun file(context: Context): File = File(context.filesDir, "hero.jpg")

    /** Ouvre le sélecteur d'images d'Android (galerie, clé USB, fichiers…). */
    fun pick(activity: Activity) {
        val open = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*")
        val get = Intent(Intent.ACTION_GET_CONTENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*")
        for (intent in listOf(open, get)) {
            try {
                activity.startActivityForResult(intent, REQUEST)
                return
            } catch (e: ActivityNotFoundException) {
                // on essaie le sélecteur suivant
            }
        }
        Toast.makeText(activity, "Aucun sélecteur d'images sur cet autoradio", Toast.LENGTH_LONG).show()
    }

    /** À appeler depuis onActivityResult. onDone est appelé sur le fil principal. */
    fun importFrom(activity: Activity, uri: Uri?, onDone: () -> Unit) {
        if (uri == null) return
        Toast.makeText(activity, "Import de la photo…", Toast.LENGTH_SHORT).show()
        val target = file(activity)
        Thread {
            val ok = ImageUtil.importScaled(activity.applicationContext, uri, target, 1920, 1080)
            activity.runOnUiThread {
                if (ok) {
                    Prefs(activity).heroStamp = System.currentTimeMillis()
                    onDone()
                } else {
                    Toast.makeText(activity, "Impossible de lire cette image", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    fun remove(context: Context) {
        file(context).delete()
        Prefs(context).heroStamp = System.currentTimeMillis()
    }
}
