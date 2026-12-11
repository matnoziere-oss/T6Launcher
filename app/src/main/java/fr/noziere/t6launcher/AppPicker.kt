package fr.noziere.t6launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView

/** Fenêtre « choisir l'appli » pour un raccourci. */
object AppPicker {

    fun show(
        activity: Activity,
        title: String,
        apps: List<AppEntry>,
        allowAuto: Boolean,
        onPick: (ComponentName?) -> Unit
    ) {
        val items = ArrayList<AppEntry?>()
        if (allowAuto) items.add(null)
        items.addAll(apps)

        val inflater = activity.layoutInflater
        val adapter = object : BaseAdapter() {
            override fun getCount(): Int = items.size
            override fun getItem(position: Int): Any? = items[position]
            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = convertView ?: inflater.inflate(R.layout.item_picker, parent, false)
                val icon = view.findViewById<ImageView>(R.id.icon)
                val label = view.findViewById<TextView>(R.id.label)
                val entry = items[position]
                if (entry == null) {
                    icon.setImageResource(R.drawable.ic_tune)
                    label.text = "Automatique (deviner d'après le nom)"
                } else {
                    icon.setImageDrawable(Apps.icon(activity, entry.component))
                    label.text = entry.label
                }
                return view
            }
        }

        AlertDialog.Builder(activity, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(title)
            .setAdapter(adapter) { _, which -> onPick(items[which]?.component) }
            .setNegativeButton("Annuler", null)
            .show()
    }
}
