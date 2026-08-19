package com.peermesh.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.peermesh.app.data.AppDatabase

class PeerMeshApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        AppDatabase.init(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val ch = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = getString(R.string.service_channel_desc) }
            nm.createNotificationChannel(ch)
        }
    }

    companion object {
        const val CHANNEL_ID = "peermesh_service"
        lateinit var instance: PeerMeshApp
            private set
    }
}
