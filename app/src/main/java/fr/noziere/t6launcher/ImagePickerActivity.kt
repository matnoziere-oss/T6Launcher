package fr.noziere.t6launcher

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * Choix d'une image (photo de la carte ou fond d'écran).
 * Affiche directement les images de la clé USB (en premier) et de la mémoire
 * de l'autoradio. En secours : le sélecteur de fichiers d'Android.
 * L'image choisie est copiée dans le launcher : la clé peut être retirée ensuite.
 */
class ImagePickerActivity : Activity() {

    private data class ImageItem(val uri: Uri, val name: String, val onUsb: Boolean, val date: Long)

    private lateinit var target: ImageTarget
    private lateinit var grid: GridView
    private lateinit var empty: TextView
    private lateinit var status: TextView

    private val io: ExecutorService = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())
    private val thumbs = LruCache<String, Bitmap>(48)
    private var items: List<ImageItem> = emptyList()
    private var importing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val requested = intent.getStringExtra(EXTRA_TARGET)
        target = ImageTarget.values().firstOrNull { it.name == requested } ?: ImageTarget.WALLPAPER

        setContentView(R.layout.activity_picker)
        findViewById<TextView>(R.id.picker_title).text = target.title + " : choisis une image"
        grid = findViewById(R.id.grid)
        empty = findViewById(R.id.empty)
        status = findViewById(R.id.status)

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<View>(R.id.btn_refresh).setOnClickListener { loadImages() }
        findViewById<View>(R.id.btn_system_picker).setOnClickListener { openSystemPicker() }
        grid.setOnItemClickListener { _, _, position, _ ->
            items.getOrNull(position)?.let { importImage(it.uri) }
        }

        if (hasPermission()) {
            loadImages()
        } else {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), REQ_PERMISSION)
        }
    }

    override fun onResume() {
        super.onResume()
        Ui.applyFullscreen(window, Prefs(this).fullscreen)
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_PERMISSION) return
        if (hasPermission()) {
            loadImages()
        } else {
            showEmpty(
                "Sans l'accès aux photos, le launcher ne peut pas lister les images de la clé USB.\n" +
                    "Touche « Autre sélecteur », ou autorise l'accès dans les paramètres Android."
            )
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_SYSTEM_PICKER && resultCode == RESULT_OK) {
            data?.data?.let { importImage(it) }
        }
    }

    private fun hasPermission(): Boolean =
        checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    // ---------- Liste des images ----------

    private fun loadImages() {
        status.text = "Recherche des images…"
        empty.visibility = View.GONE
        runInBackground {
            val found = queryImages()
            main.post {
                if (isDestroyed) return@post
                items = found
                grid.adapter = ImageAdapter()
                val usb = found.count { it.onUsb }
                status.text = if (found.isEmpty()) "" else "${found.size} images, dont $usb sur la clé USB"
                if (found.isEmpty()) {
                    showEmpty(
                        "Aucune image trouvée.\n" +
                            "Branche la clé USB (photos JPG ou PNG), attends quelques secondes, " +
                            "puis touche « Actualiser ».\nSinon, touche « Autre sélecteur »."
                    )
                }
            }
        }
    }

    private fun queryImages(): List<ImageItem> {
        val result = ArrayList<ImageItem>()
        val volumes: List<String> =
            if (Build.VERSION.SDK_INT >= 29) MediaStore.getExternalVolumeNames(this).toList()
            else listOf("external")
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_MODIFIED
        )
        for (volume in volumes) {
            val collection =
                if (Build.VERSION.SDK_INT >= 29) MediaStore.Images.Media.getContentUri(volume)
                else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val onUsb = Build.VERSION.SDK_INT >= 29 && volume != MediaStore.VOLUME_EXTERNAL_PRIMARY
            try {
                contentResolver.query(
                    collection, projection, null, null,
                    MediaStore.Images.Media.DATE_MODIFIED + " DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
                    while (cursor.moveToNext()) {
                        val uri = ContentUris.withAppendedId(collection, cursor.getLong(idCol))
                        val name = cursor.getString(nameCol) ?: ""
                        result.add(ImageItem(uri, name, onUsb, cursor.getLong(dateCol)))
                    }
                }
            } catch (e: Exception) {
                // volume illisible : on passe au suivant
            }
        }
        // Clé USB d'abord, puis les plus récentes.
        return result.sortedWith(compareByDescending<ImageItem> { it.onUsb }.thenByDescending { it.date })
    }

    private fun showEmpty(message: String) {
        empty.text = message
        empty.visibility = View.VISIBLE
    }

    private fun loadThumb(uri: Uri): Bitmap? =
        try {
            if (Build.VERSION.SDK_INT >= 29) contentResolver.loadThumbnail(uri, Size(320, 240), null)
            else ImageUtil.decodeUriSampled(this, uri, 320, 240)
        } catch (e: Exception) {
            null
        }

    private inner class ImageAdapter : BaseAdapter() {
        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Any = items[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: layoutInflater.inflate(R.layout.item_image, parent, false)
            val item = items[position]
            val thumb = view.findViewById<ImageView>(R.id.thumb)
            thumb.clipToOutline = true
            view.findViewById<TextView>(R.id.label).text = item.name
            view.findViewById<View>(R.id.badge_usb).visibility = if (item.onUsb) View.VISIBLE else View.GONE

            val key = item.uri.toString()
            thumb.tag = key
            val cached = thumbs.get(key)
            if (cached != null) {
                thumb.setImageBitmap(cached)
            } else {
                thumb.setImageDrawable(null)
                runInBackground {
                    val bitmap = loadThumb(item.uri)
                    main.post {
                        if (bitmap != null) thumbs.put(key, bitmap)
                        if (thumb.tag == key) thumb.setImageBitmap(bitmap)
                    }
                }
            }
            return view
        }
    }

    // ---------- Import ----------

    private fun importImage(uri: Uri) {
        if (importing) return
        importing = true
        status.text = "Import de l'image…"
        val out = Images.file(this, target)
        val appContext = applicationContext
        runInBackground {
            val ok = ImageUtil.importScaled(appContext, uri, out, Images.MAX_WIDTH, Images.MAX_HEIGHT)
            main.post {
                importing = false
                if (isDestroyed) return@post
                if (ok) {
                    Prefs(this).setImageStamp(target, System.currentTimeMillis())
                    Toast.makeText(this, "Image enregistrée", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    status.text = ""
                    Toast.makeText(this, "Impossible de lire cette image", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun openSystemPicker() {
        val open = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*")
        val get = Intent(Intent.ACTION_GET_CONTENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*")
        for (intent in listOf(open, get)) {
            try {
                startActivityForResult(intent, REQ_SYSTEM_PICKER)
                return
            } catch (e: ActivityNotFoundException) {
                // on essaie le sélecteur suivant
            }
        }
        Toast.makeText(this, "Aucun autre sélecteur sur cet autoradio", Toast.LENGTH_LONG).show()
    }

    private fun runInBackground(task: () -> Unit) {
        try {
            io.execute { task() }
        } catch (e: RejectedExecutionException) {
            // écran en cours de fermeture
        }
    }

    companion object {
        const val EXTRA_TARGET = "target"
        private const val REQ_PERMISSION = 7
        private const val REQ_SYSTEM_PICKER = 8
    }
}
