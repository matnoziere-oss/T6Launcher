package fr.noziere.t6launcher

import android.content.ComponentName
import android.content.Context

/** Réglages du launcher, stockés localement sur l'autoradio. */
class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("t6launcher", Context.MODE_PRIVATE)

    var accent: Int
        get() = sp.getInt(KEY_ACCENT, DEFAULT_ACCENT)
        set(value) = sp.edit().putInt(KEY_ACCENT, value).apply()

    /** Texte principal de la carte photo. Vide = valeur par défaut. */
    var title: String
        get() = sp.getString(KEY_TITLE, null) ?: DEFAULT_TITLE
        set(value) = putOrRemove(KEY_TITLE, value)

    var subtitle: String
        get() = sp.getString(KEY_SUBTITLE, null) ?: DEFAULT_SUBTITLE
        set(value) = putOrRemove(KEY_SUBTITLE, value)

    var fullscreen: Boolean
        get() = sp.getBoolean(KEY_FULLSCREEN, true)
        set(value) = sp.edit().putBoolean(KEY_FULLSCREEN, value).apply()

    /** Colonne musique + caméras à gauche (par défaut) ou à droite. */
    var cardsLeft: Boolean
        get() = sp.getBoolean(KEY_CARDS_LEFT, true)
        set(value) = sp.edit().putBoolean(KEY_CARDS_LEFT, value).apply()

    /** Change à chaque nouvelle image : sert à savoir s'il faut la recharger. */
    fun imageStamp(target: ImageTarget): Long = sp.getLong(KEY_STAMP_PREFIX + target.key, 0L)

    fun setImageStamp(target: ImageTarget, value: Long) {
        sp.edit().putLong(KEY_STAMP_PREFIX + target.key, value).apply()
    }

    fun slot(slot: Slot): ComponentName? =
        sp.getString(KEY_SLOT_PREFIX + slot.key, null)?.let { ComponentName.unflattenFromString(it) }

    /** null = revenir à la détection automatique. */
    fun setSlot(slot: Slot, component: ComponentName?) {
        val editor = sp.edit()
        if (component == null) editor.remove(KEY_SLOT_PREFIX + slot.key)
        else editor.putString(KEY_SLOT_PREFIX + slot.key, component.flattenToString())
        editor.apply()
    }

    fun clearSlots() {
        val editor = sp.edit()
        for (s in Slot.values()) editor.remove(KEY_SLOT_PREFIX + s.key)
        editor.apply()
    }

    private fun putOrRemove(key: String, value: String) {
        val v = value.trim()
        if (v.isEmpty()) sp.edit().remove(key).apply() else sp.edit().putString(key, v).apply()
    }

    companion object {
        private const val KEY_ACCENT = "accent"
        private const val KEY_TITLE = "title"
        private const val KEY_SUBTITLE = "subtitle"
        private const val KEY_FULLSCREEN = "fullscreen"
        private const val KEY_STAMP_PREFIX = "stamp_"
        private const val KEY_CARDS_LEFT = "cards_left"
        private const val KEY_SLOT_PREFIX = "slot_"

        val ACCENTS = intArrayOf(
            0xFF4DA3FF.toInt(), // bleu
            0xFF2ECC9A.toInt(), // vert
            0xFFFF9F43.toInt(), // orange
            0xFFE8EDF2.toInt()  // blanc
        )
        val DEFAULT_ACCENT = ACCENTS[0]
        const val DEFAULT_TITLE = "Bonne route"
        const val DEFAULT_SUBTITLE = "Transporter T6 · 2.0 TDI 150 DSG"
    }
}
