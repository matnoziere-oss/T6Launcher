package fr.noziere.t6launcher

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService

/**
 * Service vide : Android exige un « écouteur de notifications » autorisé
 * pour qu'une appli puisse lire ce qui est en cours de lecture (titre, pochette)
 * et piloter lecture / pause / suivant. Il ne lit ni ne stocke aucune notification.
 */
class MediaListener : NotificationListenerService() {

    companion object {
        fun component(context: Context): ComponentName = ComponentName(context, MediaListener::class.java)

        fun isGranted(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                ?: return false
            val me = component(context)
            return flat.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
