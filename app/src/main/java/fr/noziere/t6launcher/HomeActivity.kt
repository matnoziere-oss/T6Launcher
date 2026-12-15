package fr.noziere.t6launcher

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * Écran d'accueil façon constructeur :
 *  - fond d'écran au choix (appui long sur l'heure)
 *  - grande carte avec la photo du van (appui long dessus pour la changer)
 *  - carte « En cours » (musique) + boutons caméras avant / arrière
 *  - barre du bas : Accueil, Média, Navigation, CarPlay, Téléphone, Radio, Applis, Réglages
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
    private lateinit var hero: View
    private lateinit var heroImage: ImageView
    private lateinit var heroHint: TextView
    private lateinit var heroTitle: TextView
    private lateinit var heroSubtitle: TextView
    private lateinit var wallpaper: ImageView
    private lateinit var wallpaperScrim: View
    private lateinit var navBar: LinearLayout

    private val navViews = LinkedHashMap<NavItem, View>()
    private val io: ExecutorService = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val shownStamps = HashMap<ImageTarget, Long>()

    @Volatile
    private var apps: List<AppEntry> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(R.layout.activity_home)

        hero = findViewById(R.id.hero)
        heroImage = findViewById(R.id.hero_image)
        heroHint = findViewById(R.id.hero_hint)
        heroTitle = findViewById(R.id.hero_title)
        heroSubtitle = findViewById(R.id.hero_subtitle)
        wallpaper = findViewById(R.id.wallpaper)
        wallpaperScrim = findViewById(R.id.wallpaper_scrim)
        navBar = findViewById(R.id.nav_bar)

        hero.clipToOutline = true
        hero.setOnLongClickListener {
            Images.pick(this, ImageTarget.HERO)
            true
        }

        findViewById<View>(R.id.top_bar).setOnLongClickListener {
            Images.pick(this, ImageTarget.WALLPAPER)
            true
        }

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
    }

    override fun onResume() {
        super.onResume()
        Ui.applyFullscreen(window, prefs.fullscreen)
        heroTitle.text = prefs.title
        heroSubtitle.text = prefs.subtitle
        applyAccent(prefs.accent)
        refreshImages()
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

    // ---------- Barre du bas ----------

    private fun buildNav() {
        val dim = getColor(R.color.text_dim)
        val bright = getColor(R.color.text)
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
            indicator.setBackgroundColor(color)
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

    // ---------- Fond d'écran et photo du van ----------

    private fun refreshImages() {
        loadImage(ImageTarget.WALLPAPER, wallpaper)
        loadImage(ImageTarget.HERO, heroImage)
        applySurfaceStyle()
    }

    /** Recharge l'image seulement si elle a changé depuis le dernier affichage. */
    private fun loadImage(target: ImageTarget, view: ImageView) {
        val stamp = prefs.imageStamp(target)
        if (shownStamps[target] == stamp) return
        shownStamps[target] = stamp

        val file = Images.file(this, target)
        if (!file.exists()) {
            view.setImageDrawable(null)
            return
        }
        runInBackground {
            val bitmap = ImageUtil.decodeSampled(file, 1280, 720)
            main.post {
                if (!isDestroyed) view.setImageBitmap(bitmap)
            }
        }
    }

    /**
     * Avec un fond d'écran, les cartes deviennent légèrement transparentes.
     * Sans photo du van, la grande carte s'efface pour laisser voir le fond.
     */
    private fun applySurfaceStyle() {
        val hasWallpaper = Images.exists(this, ImageTarget.WALLPAPER)
        val hasHero = Images.exists(this, ImageTarget.HERO)

        wallpaper.visibility = if (hasWallpaper) View.VISIBLE else View.GONE
        wallpaperScrim.visibility = if (hasWallpaper) View.VISIBLE else View.GONE
        heroImage.visibility = if (hasHero) View.VISIBLE else View.GONE
        heroHint.visibility = if (hasHero || hasWallpaper) View.GONE else View.VISIBLE

        val cardAlpha = if (hasWallpaper) 205 else 255
        for (id in intArrayOf(R.id.media_card, R.id.cam_front, R.id.cam_rear)) {
            findViewById<View>(id).background?.mutate()?.alpha = cardAlpha
        }
        hero.background?.mutate()?.alpha = if (hasWallpaper && !hasHero) 0 else 255
        navBar.setBackgroundColor(if (hasWallpaper) 0xD90F141A.toInt() else getColor(R.color.nav_bg))
    }

    private fun runInBackground(task: () -> Unit) {
        try {
            io.execute { task() }
        } catch (e: RejectedExecutionException) {
            // écran en cours de fermeture
        }
    }
}
