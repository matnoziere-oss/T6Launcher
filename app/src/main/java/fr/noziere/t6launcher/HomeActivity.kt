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

/**
 * Écran d'accueil façon constructeur :
 *  - grande carte avec la photo du van (appui long = changer la photo)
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
    private lateinit var heroImage: ImageView
    private lateinit var heroHint: TextView
    private lateinit var heroTitle: TextView
    private lateinit var heroSubtitle: TextView

    private val navViews = LinkedHashMap<NavItem, View>()
    private val io: ExecutorService = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var apps: List<AppEntry> = emptyList()
    private var heroStampShown = Long.MIN_VALUE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(R.layout.activity_home)

        heroImage = findViewById(R.id.hero_image)
        heroHint = findViewById(R.id.hero_hint)
        heroTitle = findViewById(R.id.hero_title)
        heroSubtitle = findViewById(R.id.hero_subtitle)

        val hero = findViewById<View>(R.id.hero)
        hero.clipToOutline = true
        hero.setOnLongClickListener {
            HeroPhoto.pick(this)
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
        showHero()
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

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == HeroPhoto.REQUEST && resultCode == RESULT_OK) {
            HeroPhoto.importFrom(this, data?.data) { showHero() }
        }
    }

    // ---------- Barre du bas ----------

    private fun buildNav() {
        val bar = findViewById<LinearLayout>(R.id.nav_bar)
        val dim = getColor(R.color.text_dim)
        val bright = getColor(R.color.text)
        for (item in NavItem.values()) {
            val view = layoutInflater.inflate(R.layout.item_nav, bar, false)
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
            bar.addView(view)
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
        io.execute {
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

    // ---------- Photo du van ----------

    private fun showHero() {
        val stamp = prefs.heroStamp
        if (stamp == heroStampShown) return
        heroStampShown = stamp

        val file = HeroPhoto.file(this)
        if (!file.exists()) {
            heroImage.setImageDrawable(null)
            heroHint.visibility = View.VISIBLE
            return
        }
        heroHint.visibility = View.GONE
        io.execute {
            val bitmap = ImageUtil.decodeSampled(file, 1280, 720)
            main.post {
                if (isDestroyed) return@post
                if (bitmap != null) {
                    heroImage.setImageBitmap(bitmap)
                } else {
                    heroImage.setImageDrawable(null)
                    heroHint.visibility = View.VISIBLE
                }
            }
        }
    }
}
