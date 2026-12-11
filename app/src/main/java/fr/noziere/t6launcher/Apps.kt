package fr.noziere.t6launcher

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import java.util.Locale

data class AppEntry(val label: String, val component: ComponentName)

/**
 * Les raccourcis de l'accueil. Chacun peut être réglé à la main (appui long),
 * sinon on devine l'appli d'après son nom, dans l'ordre des mots-clés.
 */
enum class Slot(val key: String, val title: String, val keywords: List<String>) {
    MEDIA("media", "Média", listOf("musique", "music", "média", "media", "lecteur", "player", "usb")),
    NAVIGATION("navigation", "Navigation", listOf("navigation", "navi", "gps", "maps", "waze", "igo", "sygic")),
    CARPLAY("carplay", "CarPlay", listOf("z-link", "zlink", "carplay", "car play", "autolink")),
    PHONE("phone", "Téléphone", listOf("téléphone", "telephone", "phone", "appel", "dialer", "bluetooth")),
    RADIO("radio", "Radio", listOf("radio", "dab", "tuner")),
    SETTINGS("settings", "Réglages", listOf("réglages", "reglages", "car setting", "paramètres", "parametres", "settings", "setting")),
    CAM_FRONT("cam_front", "Caméra avant", listOf("caméra avant", "front", "caméra", "camera", "avm", "cam")),
    CAM_REAR("cam_rear", "Caméra arrière", listOf("caméra arrière", "rear", "recul", "caméra", "camera", "avm", "cam"))
}

object Apps {

    /** Toutes les applis lançables, triées par nom (sans le launcher lui-même). */
    fun load(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .map {
                AppEntry(
                    it.loadLabel(pm).toString(),
                    ComponentName(it.activityInfo.packageName, it.activityInfo.name)
                )
            }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    fun icon(context: Context, component: ComponentName): Drawable? =
        try {
            context.packageManager.getActivityIcon(component)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }

    fun isInstalled(context: Context, component: ComponentName): Boolean =
        try {
            context.packageManager.getActivityInfo(component, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }

    /** Lance l'appli sans animation de transition. Renvoie false si impossible. */
    fun launch(context: Context, component: ComponentName): Boolean {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            context.startActivity(intent, ActivityOptions.makeCustomAnimation(context, 0, 0).toBundle())
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Appli choisie à la main si elle existe encore, sinon devinée. */
    fun resolve(context: Context, prefs: Prefs, slot: Slot, apps: List<AppEntry>): ComponentName? {
        prefs.slot(slot)?.let { if (isInstalled(context, it)) return it }
        return guess(slot, apps)
    }

    fun guess(slot: Slot, apps: List<AppEntry>): ComponentName? {
        var best: AppEntry? = null
        var bestScore = Int.MAX_VALUE
        for (app in apps) {
            val label = app.label.lowercase(Locale.getDefault())
            val index = slot.keywords.indexOfFirst { label.contains(it) }
            if (index < 0) continue
            // Les applis Android génériques passent après celles de Dynavin.
            var score = index * 10
            if (app.component.packageName.startsWith("com.android.")) score += 5
            if (score < bestScore) {
                bestScore = score
                best = app
            }
        }
        return best?.component
    }
}
