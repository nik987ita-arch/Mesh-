package com.peermesh.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.peermesh.app.R
import com.peermesh.app.data.AppDatabase
import com.peermesh.app.data.Contact
import com.peermesh.app.data.Message
import com.peermesh.app.databinding.ActivityChatListBinding
import com.peermesh.app.databinding.ItemChatBinding

class ChatListActivity : AppCompatActivity() {

    private lateinit var b: ActivityChatListBinding
    private val adapter = ContactAdapter(::open)

    private val listener: () -> Unit = {
        runOnUiThread { refresh() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityChatListBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_add) {
                startActivity(Intent(this, AddContactActivity::class.java))
                true
            } else false
        }
        b.toolbar.inflateMenu(R.menu.menu_chat_list)
        b.recycler.layoutManager = LinearLayoutManager(this)
        b.recycler.adapter = adapter
    }

    override fun onStart() {
        super.onStart()
        AppDatabase.get().addListener(listener)
        refresh()
    }

    override fun onStop() {
        AppDatabase.get().removeListener(listener)
        super.onStop()
    }

    private fun refresh() {
        val list = AppDatabase.get().listContacts()
        adapter.submit(list)
        b.empty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun open(c: Contact) {
        val i = Intent(this, ChatActivity::class.java)
        i.putExtra("contactId", c.id)
        startActivity(i)
    }

    class ContactAdapter(val onClick: (Contact) -> Unit) : RecyclerView.Adapter<ContactAdapter.VH>() {
        private val items = mutableListOf<Row>()
        data class Row(val contact: Contact, val last: Message?)

        fun submit(contacts: List<Contact>) {
            val db = AppDatabase.get()
            items.clear()
            contacts.forEach { items += Row(it, db.lastMessageFor(it.id)) }
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemChatBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }
        override fun getItemCount(): Int = items.size
        override fun onBindViewHolder(holder: VH, position: Int) {
            val r = items[position]
            holder.b.title.text = r.contact.username
            val sub = when {
                r.last == null -> "tap to chat"
                r.last.type == com.peermesh.app.data.MessageType.TEXT -> r.last.text ?: ""
                r.last.type == com.peermesh.app.data.MessageType.IMAGE -> "📷 image"
                r.last.type == com.peermesh.app.data.MessageType.VIDEO -> "🎬 video"
                else -> ""
            }
            holder.b.subtitle.text = sub
            holder.b.root.setOnClickListener { onClick(r.contact) }
        }
        class VH(val b: ItemChatBinding) : RecyclerView.ViewHolder(b.root)
    }
}
