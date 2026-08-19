package com.peermesh.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.peermesh.app.data.IdentityStore
import com.peermesh.app.service.MeshService

class SplashActivity : AppCompatActivity() {

    private val notifPerm = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { startServiceSafe() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (IdentityStore.getUsername(this).isNullOrBlank()) {
            startActivity(Intent(this, ProfileActivity::class.java))
            finish()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                startServiceSafe()
            }
        } else {
            startServiceSafe()
        }
    }

    private fun startServiceSafe() {
        val intent = Intent(this, MeshService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        startActivity(Intent(this, ChatListActivity::class.java))
        finish()
    }
}
