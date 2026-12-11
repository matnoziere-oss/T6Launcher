package fr.noziere.t6launcher

import android.app.Activity
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.TextView

/** Toutes les applis installées, en grille. */
class DrawerActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_drawer)
        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }

        val grid = findViewById<GridView>(R.id.grid)
        val appContext = applicationContext
        Thread {
            val list = Apps.load(appContext)
            val icons = list.map { Apps.icon(appContext, it.component) }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                grid.adapter = AppGridAdapter(list, icons)
                grid.setOnItemClickListener { _, _, position, _ ->
                    if (Apps.launch(this, list[position].component)) finish()
                }
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        Ui.applyFullscreen(window, Prefs(this).fullscreen)
    }

    private inner class AppGridAdapter(
        private val list: List<AppEntry>,
        private val icons: List<Drawable?>
    ) : BaseAdapter() {
        override fun getCount(): Int = list.size
        override fun getItem(position: Int): Any = list[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: layoutInflater.inflate(R.layout.item_app, parent, false)
            view.findViewById<ImageView>(R.id.icon).setImageDrawable(icons[position])
            view.findViewById<TextView>(R.id.label).text = list[position].label
            return view
        }
    }
}
