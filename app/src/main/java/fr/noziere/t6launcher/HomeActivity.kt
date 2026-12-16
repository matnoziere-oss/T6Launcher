package fr.noziere.t6launcher

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * Écran d'accueil « verre liquide » :
 *  - photo de fond plein écran (appui long sur la photo ou sur l'heure pour la changer)
 *  - colonne en verre : musique en cours + caméras avant / arrière (à gauche ou à droite)
 *  - « Bonne route » du côté libre
 *  - dock en verre : Accueil, Média, Navigation, CarPlay, Téléphone, Radio, Applis, Réglages
 * Appui long sur n'importe quel raccourci = choisir l'appli qu'il ouvre.
 */
class HomeActivity : Activity() {

    private enum class NavItem(val label: String, val icon: Int, val slot: Slot?) {
        HOME("Accueil", R.drawable.ic_home, null),
        MEDIA("Média", R.drawable.ic_music, Slot.MEDIA),
        NAVIGATION("Navigation", R.drawable.ic_navigation, Slot.NAVIGATION),
        CARPLAY("CarPlay", R.drawable.ic_car, Slot.CARPLAY),
        PHONE("Téléphone", R.drawable.ic_phone, Slot.PHONE),
        RADIO("Radio", R.drawable.ic_radio, Slot.RADIO),
        APPS("Applis", R.drawable.ic_apps, null),
        SETTINGS("Réglages", R.drawable.ic_settings, Slot.SETTINGS)
    }

    private lateinit var prefs: Prefs
    private lateinit var media: MediaPanel
    private lateinit var content: View
    private lateinit var wallpaper: ImageView
    private lateinit var scrimTop: View
    private lateinit var scrimBottom: View
    private lateinit var hint: TextView
    private lateinit var column: View
    private lateinit var titleBlock: LinearLayout
    private lateinit var heroTitle: TextView
    private lateinit var heroSubtitle: TextView
    private lateinit var navBar: GlassLayout

    private val backdrop = Backdrop()
    private val glassViews = ArrayList<GlassLayout>()
    private val navViews = LinkedHashMap<NavItem, View>()
    private val io: ExecutorService = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    private var backgroundStamp = Long.MIN_VALUE
    private var backgroundWidth = 0
    private var backgroundHeight = 0

    @Volatile
    private var apps: List<AppEntry> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        Images.migrate(this)
        setContentView(R.layout.activity_home)

        content = findViewById(R.id.home_content)
        wallpaper = findViewById(R.id.wallpaper)
        scrimTop = findViewById(R.id.scrim_top)
        scrimBottom = findViewById(R.id.scrim_bottom)
        hint = findViewById(R.id.hero_hint)
        column = findViewById(R.id.column)
        titleBlock = findViewById(R.id.title_block)
        heroTitle = findViewById(R.id.hero_title)
        heroSubtitle = findViewById(R.id.hero_subtitle)
        navBar = findViewById(R.id.nav_bar)

        for (id in intArrayOf(R.id.media_card, R.id.cam_front, R.id.cam_rear, R.id.nav_bar)) {
            val glass = findViewById<GlassLayout>(id)
            glass.backdrop = backdrop
            glassViews.add(glass)
        }
        navBar.radius = 26f

        val pickBackground = View.OnLongClickListener {
            Images.pick(this, ImageTarget.WALLPAPER)
            true
        }
        wallpaper.setOnLongClickListener(pickBackground)
        hint.setOnLongClickListener(pickBackground)
        findViewById<View>(R.id.top_bar).setOnLongClickListener(pickBackground)

        findViewById<View>(R.id.btn_launcher_settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        bindShortcut(R.id.cam_front, Slot.CAM_FRONT)
        bindShortcut(R.id.cam_rear, Slot.CAM_REAR)
        buildNav()

        val mediaCard = findViewById<View>(R.id.media_card)
        media = MediaPanel(this, mediaCard) { launchSlot(Slot.MEDIA) }
        mediaCard.setOnLongClickListener {
            pickFor(Slot.MEDIA)
            true
        }

        // La photo floutée dépend de la taille réelle de l'écran : on la (re)calcule
        // dès que cette taille est connue ou change.
        content.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) refreshBackground()
        }
    }

    override fun onResume() {
        super.onResume()
        Ui.applyFullscreen(window, prefs.fullscreen)
        heroTitle.text = prefs.title
        heroSubtitle.text = prefs.subtitle
        applySide(prefs.cardsLeft)
        applyAccent(prefs.accent)
        refreshBackground()
        refreshApps()
        media.start()
    }

    override fun onPause() {
        media.stop()
        super.onPause()
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) Ui.applyFullscreen(window, prefs.fullscreen)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Écran d'accueil : la touche retour ne fait rien.
    }

    // ---------- Disposition ----------

    /** Colonne à gauche (le van reste visible à droite) ou à droite. Titre du côté libre. */
    private fun applySide(cardsLeft: Boolean) {
        val side = if (cardsLeft) Gravity.LEFT else Gravity.RIGHT
        val other = if (cardsLeft) Gravity.RIGHT else Gravity.LEFT

        (column.layoutParams as FrameLayout.LayoutParams).gravity = side
        (titleBlock.layoutParams as FrameLayout.LayoutParams).gravity = Gravity.BOTTOM or other
        titleBlock.gravity = other
        heroTitle.gravity = other
        heroSubtitle.gravity = other
        column.requestLayout()
        titleBlock.requestLayout()
    }

    // ---------- Barre du bas ----------

    private fun buildNav() {
        val dim = getColor(R.color.glass_dim)
        val bright = 0xFFFFFFFF.toInt()
        for (item in NavItem.values()) {
            val view = layoutInflater.inflate(R.layout.item_nav, navBar, false)
            val color = if (item == NavItem.HOME) bright else dim
            view.findViewById<ImageView>(R.id.nav_icon).apply {
                setImageResource(item.icon)
                imageTintList = ColorStateList.valueOf(color)
            }
            view.findViewById<TextView>(R.id.nav_label).apply {
                text = item.label
                setTextColor(color)
            }
            view.setOnClickListener { onNav(item) }
            val slot = item.slot
            if (slot != null) {
                view.setOnLongClickListener {
                    pickFor(slot)
                    true
                }
            }
            navBar.addView(view)
            navViews[item] = view
        }
    }

    private fun onNav(item: NavItem) {
        when (item) {
            NavItem.HOME -> Unit
            NavItem.APPS -> startActivity(Intent(this, DrawerActivity::class.java))
            else -> item.slot?.let { launchSlot(it) }
        }
    }

    private fun applyAccent(color: Int) {
        val tint = ColorStateList.valueOf(color)
        findViewById<View>(R.id.hero_accent).setBackgroundColor(color)
        findViewById<ImageView>(R.id.cam_front_icon).imageTintList = tint
        findViewById<ImageView>(R.id.cam_rear_icon).imageTintList = tint
        for ((item, view) in navViews) {
            val indicator = view.findViewById<View>(R.id.nav_indicator)
            indicator.backgroundTintList = tint
            indicator.visibility = if (item == NavItem.HOME) View.VISIBLE else View.INVISIBLE
        }
        media.setAccent(color)
    }

    // ---------- Raccourcis ----------

    private fun bindShortcut(id: Int, slot: Slot) {
        val view = findViewById<View>(id)
        view.setOnClickListener { launchSlot(slot) }
        view.setOnLongClickListener {
            pickFor(slot)
            true
        }
    }

    private fun refreshApps() {
        runInBackground {
            val list = Apps.load(applicationContext)
            main.post { apps = list }
        }
    }

    private fun currentApps(): List<AppEntry> {
        if (apps.isEmpty()) apps = Apps.load(this)
        return apps
    }

    private fun launchSlot(slot: Slot) {
        val target = Apps.resolve(this, prefs, slot, currentApps())
        if (target != null && Apps.launch(this, target)) return
        Toast.makeText(this, "Choisis l'appli pour « ${slot.title} »", Toast.LENGTH_SHORT).show()
        pickFor(slot)
    }

    private fun pickFor(slot: Slot) {
        val list = currentApps()
        AppPicker.show(this, "Appli pour « ${slot.title} »", list, true) { picked ->
            prefs.setSlot(slot, picked)
            val name = if (picked == null) "automatique"
            else list.firstOrNull { it.component == picked }?.label ?: picked.packageName
            Toast.makeText(this, "${slot.title} → $name", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- Photo de fond + verre ----------

    /** Recharge la photo (et sa version floutée) seulement si elle ou l'écran ont changé. */
    private fun refreshBackground() {
        val w = content.width
        val h = content.height
        if (w <= 0 || h <= 0) return
        val stamp = prefs.imageStamp(ImageTarget.WALLPAPER)
        if (stamp == backgroundStamp && w == backgroundWidth && h == backgroundHeight) return
        backgroundStamp = stamp
        backgroundWidth = w
        backgroundHeight = h

        val file = Images.file(this, ImageTarget.WALLPAPER)
        if (!file.exists()) {
            showBackground(null)
            return
        }
        runInBackground {
            val result = try {
                Backdrop.build(file, w, h)
            } catch (e: Throwable) {
                null
            }
            main.post {
                if (!isDestroyed) showBackground(result)
            }
        }
    }

    private fun showBackground(result: Backdrop.Result?) {
        val has = result != null
        wallpaper.setImageBitmap(result?.sharp)
        wallpaper.visibility = if (has) View.VISIBLE else View.GONE
        scrimTop.visibility = if (has) View.VISIBLE else View.GONE
        scrimBottom.visibility = if (has) View.VISIBLE else View.GONE
        hint.visibility = if (has) View.GONE else View.VISIBLE
        backdrop.root = if (has) content else null
        backdrop.blurred = result?.blurred
        for (glass in glassViews) glass.invalidate()
    }

    private fun runInBackground(task: () -> Unit) {
        try {
            io.execute { task() }
        } catch (e: RejectedExecutionException) {
            // écran en cours de fermeture
        }
    }
}
