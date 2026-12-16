package fr.noziere.t6launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Réglages propres au launcher (bouton en haut à droite de l'accueil). */
class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var rows: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(R.layout.activity_settings)
        rows = findViewById(R.id.rows)
        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        Ui.applyFullscreen(window, prefs.fullscreen)
        build()
    }

    private fun build() {
        rows.removeAllViews()

        imageRows(
            ImageTarget.WALLPAPER,
            "photo plein écran derrière les cartes en verre (clé USB, mémoire…). " +
                "Raccourci : appui long sur la photo ou sur l'heure"
        )

        row(
            "Côté des cartes",
            if (prefs.cardsLeft) "À gauche : le van reste visible à droite de la photo · touche pour passer à droite"
            else "À droite · touche pour passer à gauche"
        ) {
            prefs.cardsLeft = !prefs.cardsLeft
            build()
        }

        row("Texte principal", prefs.title) {
            editText("Texte principal", prefs.title) {
                prefs.title = it
                build()
            }
        }

        row("Sous-titre", prefs.subtitle) {
            editText("Sous-titre", prefs.subtitle) {
                prefs.subtitle = it
                build()
            }
        }

        accentRow()

        row(
            "Plein écran",
            if (prefs.fullscreen) "Activé : barres système d'Android masquées"
            else "Désactivé : barres système visibles"
        ) {
            prefs.fullscreen = !prefs.fullscreen
            Ui.applyFullscreen(window, prefs.fullscreen)
            build()
        }

        row(
            "Raccourcis",
            "Appui long sur un bouton de l'accueil pour choisir l'appli qu'il ouvre. " +
                "Touche ici pour tout remettre en automatique."
        ) {
            prefs.clearSlots()
            toast("Raccourcis remis en automatique")
        }

        row(
            "Affichage de la musique",
            if (MediaListener.isGranted(this)) "Accès aux notifications : autorisé"
            else "Accès aux notifications : à autoriser (touche ici, puis active « T6 Launcher »)"
        ) { openSafely(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }

        row(
            "Écran d'accueil par défaut",
            "Ouvre le réglage Android « Appli d'accueil » : choisis T6 Launcher " +
                "(ou « Menu » pour revenir à l'interface Dynavin)"
        ) { openSafely(Intent(Settings.ACTION_HOME_SETTINGS)) }

        row("Paramètres Android", "Ouvre les paramètres complets d'Android") {
            openSafely(Intent(Settings.ACTION_SETTINGS))
        }

        row("Version", versionName(), null)
    }

    private fun imageRows(target: ImageTarget, description: String) {
        val has = Images.exists(this, target)
        row(
            target.title,
            if (has) "Image enregistrée · touche pour la changer" else "Aucune image · $description"
        ) { Images.pick(this, target) }
        if (has) {
            row("Retirer : " + target.title.lowercase(), "Revenir à l'affichage sans image") {
                Images.remove(this, target)
                build()
            }
        }
    }

    private fun row(title: String, summary: String, onClick: (() -> Unit)?): View {
        val view = layoutInflater.inflate(R.layout.item_setting, rows, false)
        view.findViewById<TextView>(R.id.title).text = title
        view.findViewById<TextView>(R.id.summary).text = summary
        if (onClick != null) {
            view.setOnClickListener { onClick() }
        } else {
            view.foreground = null
        }
        rows.addView(view)
        return view
    }

    private fun accentRow() {
        val view = row("Couleur d'accent", "Barre active, bouton lecture, icônes caméras", null)
        val extra = view.findViewById<LinearLayout>(R.id.extra)
        extra.visibility = View.VISIBLE
        val current = prefs.accent
        for (color in Prefs.ACCENTS) {
            val swatch = View(this)
            swatch.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                if (color == current) setStroke(5, Color.WHITE)
            }
            swatch.layoutParams = LinearLayout.LayoutParams(56, 56).apply { rightMargin = 20 }
            swatch.setOnClickListener {
                prefs.accent = color
                build()
            }
            extra.addView(swatch)
        }
    }

    private fun editText(title: String, current: String, onSave: (String) -> Unit) {
        val input = EditText(this).apply {
            setText(current)
            setSingleLine()
            setSelection(text.length)
        }
        val pad = (20 * resources.displayMetrics.density).toInt()
        val box = FrameLayout(this).apply {
            setPadding(pad, pad / 2, pad, 0)
            addView(input)
        }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(title)
            .setView(box)
            .setPositiveButton("OK") { _, _ -> onSave(input.text.toString()) }
            .setNeutralButton("Par défaut") { _, _ -> onSave("") }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun openSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (e2: Exception) {
                toast("Réglage introuvable sur cet autoradio")
            }
        }
    }

    private fun versionName(): String =
        try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        } catch (e: Exception) {
            "?"
        }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
