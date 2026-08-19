package com.peermesh.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.peermesh.app.PeerMeshApp
import com.peermesh.app.R
import com.peermesh.app.data.IdentityStore
import com.peermesh.app.net.MeshServer
import com.peermesh.app.ui.SplashActivity

class MeshService : Service() {

    private var server: MeshServer? = null

    override fun onCreate() {
        super.onCreate()
        val port = IdentityStore.getPort(applicationContext)
        startForeground(NOTIF_ID, buildNotification(port))
        server = MeshServer(port).also { it.start() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        server?.stop()
        server = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(port: Int): Notification {
        val pi = PendingIntent.getActivity(
            this, 0,
            Intent(this, SplashActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, PeerMeshApp.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle(getString(R.string.service_title))
            .setContentText(getString(R.string.service_text, port))
            .setOngoing(true)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object { private const val NOTIF_ID = 1001 }
}
