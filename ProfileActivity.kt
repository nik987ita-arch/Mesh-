package com.peermesh.app.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.peermesh.app.data.IdentityStore
import com.peermesh.app.databinding.ActivityProfileBinding

class ProfileActivity : AppCompatActivity() {
    private lateinit var b: ActivityProfileBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(b.root)
        val current = IdentityStore.getUsername(this)
        b.editUsername.setText(current)
        b.btnContinue.setOnClickListener {
            val name = b.editUsername.text.toString().trim()
            if (name.isEmpty()) {
                Toast.makeText(this, com.peermesh.app.R.string.err_no_username, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            IdentityStore.setUsername(this, name)
            startActivity(Intent(this, SplashActivity::class.java))
            finish()
        }
    }
}
