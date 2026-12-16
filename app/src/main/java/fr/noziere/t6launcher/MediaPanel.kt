package fr.noziere.t6launcher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView

/**
 * Carte « En cours » : affiche le morceau joué par n'importe quelle appli qui
 * publie une session média Android, avec précédent / lecture-pause / suivant.
 * Nécessite l'accès aux notifications (voir MediaListener).
 */
class MediaPanel(
    private val activity: Activity,
    root: View,
    private val openMediaApp: () -> Unit
) {
    private val sessionManager =
        activity.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager

    private val source: TextView = root.findViewById(R.id.media_source)
    private val title: TextView = root.findViewById(R.id.media_title)
    private val artist: TextView = root.findViewById(R.id.media_artist)
    private val art: ImageView = root.findViewById(R.id.media_art)
    private val progress: ProgressBar = root.findViewById(R.id.media_progress)
    private val btnPrev: ImageView = root.findViewById(R.id.media_prev)
    private val btnPlay: ImageView = root.findViewById(R.id.media_play)
    private val btnNext: ImageView = root.findViewById(R.id.media_next)

    private val handler = Handler(Looper.getMainLooper())
    private val dimColor = activity.getColor(R.color.text_dim)
    private val labelCache = HashMap<String, String>()
    private var controller: MediaController? = null
    private var started = false

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list) }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = render()
        override fun onPlaybackStateChanged(state: PlaybackState?) = render()
        override fun onSessionDestroyed() = attach(null)
    }

    private val ticker = object : Runnable {
        override fun run() {
            updateProgress()
            handler.postDelayed(this, 1000)
        }
    }

    init {
        art.clipToOutline = true
        root.setOnClickListener {
            if (!MediaListener.isGranted(activity)) {
                openAccessSettings()
            } else {
                val pkg = controller?.packageName
                val launch = pkg?.let { activity.packageManager.getLaunchIntentForPackage(it) }
                if (launch != null) {
                    try {
                        activity.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Exception) {
                        openMediaApp()
                    }
                } else {
                    openMediaApp()
                }
            }
        }
        btnPrev.setOnClickListener { controller?.transportControls?.skipToPrevious() }
        btnNext.setOnClickListener { controller?.transportControls?.skipToNext() }
        btnPlay.setOnClickListener {
            val c = controller ?: return@setOnClickListener
            if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
            else c.transportControls.play()
        }
        render()
    }

    fun start() {
        if (started) return
        started = true
        if (!MediaListener.isGranted(activity)) {
            showNoAccess()
            return
        }
        val listener = MediaListener.component(activity)
        try {
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, listener, handler)
            pick(sessionManager.getActiveSessions(listener))
        } catch (e: SecurityException) {
            showNoAccess()
            return
        }
        handler.post(ticker)
    }

    fun stop() {
        if (!started) return
        started = false
        handler.removeCallbacks(ticker)
        try {
            sessionManager.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (e: Exception) {
            // déjà retiré
        }
        controller?.unregisterCallback(callback)
        controller = null
    }

    fun setAccent(color: Int) {
        // La barre de progression reste blanche (style verre), seul le bouton lecture prend l'accent.
        btnPlay.backgroundTintList = ColorStateList.valueOf(color)
    }

    private fun pick(list: List<MediaController>?) {
        val sessions = list.orEmpty()
        val best = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull()
        if (best?.sessionToken != controller?.sessionToken) attach(best) else render()
    }

    private fun attach(newController: MediaController?) {
        controller?.unregisterCallback(callback)
        controller = newController
        newController?.registerCallback(callback, handler)
        render()
    }

    private fun render() {
        val c = controller
        val metadata = c?.metadata
        if (c == null || metadata == null) {
            source.text = activity.getString(R.string.now_playing)
            title.text = "Aucune lecture"
            artist.text = "Touche ici pour ouvrir Média"
            showPlaceholderArt()
            setPlaying(false)
            progress.progress = 0
            return
        }

        source.text = activity.getString(R.string.now_playing) + " · " + appLabel(c.packageName)
        title.text = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "—"
        artist.text = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?: ""

        val bitmap = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (bitmap != null) {
            art.imageTintList = null
            art.scaleType = ImageView.ScaleType.CENTER_CROP
            art.setPadding(0, 0, 0, 0)
            art.setImageBitmap(bitmap)
        } else {
            showPlaceholderArt()
        }

        setPlaying(c.playbackState?.state == PlaybackState.STATE_PLAYING)
        updateProgress()
    }

    private fun showNoAccess() {
        source.text = activity.getString(R.string.now_playing)
        title.text = "Musique non affichée"
        artist.text = "Touche ici pour autoriser l'accès aux notifications"
        showPlaceholderArt()
        setPlaying(false)
        progress.progress = 0
    }

    private fun showPlaceholderArt() {
        art.setImageResource(R.drawable.ic_music)
        art.imageTintList = ColorStateList.valueOf(dimColor)
        art.scaleType = ImageView.ScaleType.FIT_CENTER
        art.setPadding(28, 28, 28, 28)
    }

    private fun setPlaying(playing: Boolean) {
        btnPlay.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
    }

    private fun updateProgress() {
        val c = controller
        val state = c?.playbackState
        val duration = c?.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        if (c == null || state == null || duration <= 0L) {
            progress.progress = 0
            return
        }
        var position = state.position
        if (state.state == PlaybackState.STATE_PLAYING && state.lastPositionUpdateTime > 0L) {
            val elapsed = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
            position += (elapsed * state.playbackSpeed).toLong()
        }
        progress.progress = (position.coerceIn(0L, duration) * 1000L / duration).toInt()
    }

    private fun appLabel(packageName: String): String =
        labelCache.getOrPut(packageName) {
            try {
                val pm = activity.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
            } catch (e: Exception) {
                packageName
            }
        }

    private fun openAccessSettings() {
        try {
            activity.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (e: Exception) {
            try {
                activity.startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (e2: Exception) {
                // rien à faire
            }
        }
    }
}
