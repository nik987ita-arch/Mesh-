package com.peermesh.app.ui

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.peermesh.app.data.AppDatabase
import com.peermesh.app.databinding.ActivityAddContactBinding

class AddContactActivity : AppCompatActivity() {
    private lateinit var b: ActivityAddContactBinding
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityAddContactBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.btnAdd.setOnClickListener {
            val name = b.editUsername.text.toString().trim()
            val ip = b.editIp.text.toString().trim()
            val port = b.editPort.text.toString().toIntOrNull() ?: 4545
            if (name.isEmpty() || ip.isEmpty()) {
                Toast.makeText(this, com.peermesh.app.R.string.err_contact_fields, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            AppDatabase.get().upsertContact(name, ip, port)
            finish()
        }
    }
}
