// KMK -->
package eu.kanade.tachiyomi.data.keepalive

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.PendingIntentCompat
import androidx.core.content.ContextCompat
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.notificationBuilder
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class KeepAliveService : Service() {

    override fun onCreate() {
        super.onCreate()
        showNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Injekt.get<BasePreferences>().keepAlive().set(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        showNotification()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showNotification() {
        val openIntent = PendingIntentCompat.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
            false,
        )
        val stopIntent = PendingIntentCompat.getService(
            this,
            1,
            Intent(this, KeepAliveService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE,
            false,
        )

        val notification = notificationBuilder(Notifications.CHANNEL_KEEP_ALIVE) {
            setSmallIcon(R.drawable.ic_komikku)
            setContentTitle(stringResource(KMR.strings.keep_alive_notification_title))
            setContentText(stringResource(KMR.strings.keep_alive_notification_text))
            setContentIntent(openIntent)
            addAction(R.drawable.ic_close_24dp, stringResource(KMR.strings.keep_alive_turn_off), stopIntent)
            setOngoing(true)
            setAutoCancel(false)
        }.build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(Notifications.ID_KEEP_ALIVE, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Notifications.ID_KEEP_ALIVE, notification)
        }
    }

    companion object {
        const val ACTION_STOP = "eu.kanade.tachiyomi.KEEP_ALIVE_STOP"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, KeepAliveService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, KeepAliveService::class.java))
        }
    }
}
// KMK <--
