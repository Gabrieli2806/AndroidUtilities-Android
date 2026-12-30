package com.g2806.androidutilities.apps

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.g2806.androidutilities.App
import com.g2806.androidutilities.MainActivity
import com.g2806.androidutilities.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/** Keeps the app running while apps are being copied, with their progress in a notification. */
class TransferService : Service() {
    private val scope: CoroutineScope = MainScope()
    private var watching = false

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val transfers = (application as App).transfers
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0
        ServiceCompat.startForeground(this, NOTIFICATION, notification(transfers.items.value), type)
        if (!watching) {
            watching = true
            scope.launch(Dispatchers.Main) {
                transfers.items.collect { items ->
                    if (items.none { it.active }) stopSelf()
                    else getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification(items))
                    delay(500)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() = scope.cancel()

    private fun notification(items: List<Transfer>): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.transfer_channel), NotificationManager.IMPORTANCE_LOW))
        val t = items.firstOrNull { it.active && it.state != Transfer.State.Waiting } ?: items.firstOrNull { it.active }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(t?.let { getString(it.text, it.name, it.device) } ?: getString(R.string.app_name))
            .setContentText(if (t?.state is Transfer.State.Confirm) getString(R.string.transfer_confirm) else null)
            .setProgress(100, t?.let { if (it.total > 0) (it.done * 100 / it.total).toInt() else 0 } ?: 0, t?.state != Transfer.State.Copying)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private companion object {
        const val CHANNEL = "transfers"
        const val NOTIFICATION = 1
    }
}
