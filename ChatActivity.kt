package com.peermesh.app.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.peermesh.app.R
import com.peermesh.app.data.AppDatabase
import com.peermesh.app.data.Contact
import com.peermesh.app.data.IdentityStore
import com.peermesh.app.data.Message
import com.peermesh.app.data.MessageStatus
import com.peermesh.app.data.MessageType
import com.peermesh.app.databinding.ActivityChatBinding
import com.peermesh.app.databinding.ItemMessageInBinding
import com.peermesh.app.databinding.ItemMessageOutBinding
import com.peermesh.app.net.MeshClient
import com.peermesh.app.util.MimeUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ChatActivity : AppCompatActivity() {

    private lateinit var b: ActivityChatBinding
    private lateinit var contact: Contact
    private val adapter = MessageAdapter()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val listener: () -> Unit = { runOnUiThread { refresh() } }

    private val pickMedia = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) sendMedia(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityChatBinding.inflate(layoutInflater)
        setContentView(b.root)
        val id = intent.getLongExtra("contactId", -1)
        val c = AppDatabase.get().getContact(id)
        if (c == null) { finish(); return }
        contact = c
        b.toolbar.title = contact.username
        b.toolbar.setSubtitle("${contact.ip}:${contact.port}")
        b.recycler.layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        b.recycler.adapter = adapter
        b.btnSend.setOnClickListener { sendText() }
        b.btnAttach.setOnClickListener { pickMedia.launch("*/*") }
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
        val list = AppDatabase.get().listMessages(contact.id)
        adapter.submit(list)
        b.recycler.scrollToPosition(maxOf(0, list.size - 1))
    }

    private fun sendText() {
        val text = b.editMessage.text.toString().trim()
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.err_no_text, Toast.LENGTH_SHORT).show(); return
        }
        val me = IdentityStore.getUsername(this) ?: "me"
        val key = IdentityStore.getOrCreateDeviceKey(this)
        val msg = Message(
            id = 0,
            contactId = contact.id,
            direction = Message.Direction.OUT,
            type = MessageType.TEXT,
            text = text,
            mediaPath = null,
            mime = null,
            timestamp = System.currentTimeMillis(),
            status = MessageStatus.PENDING
        )
        val id = AppDatabase.get().insertMessage(msg)
        b.editMessage.setText("")
        scope.launch {
            val ok = MeshClient.sendText(contact.ip, contact.port, me, text, key)
            AppDatabase.get().updateMessageStatus(id, if (ok) MessageStatus.SENT else MessageStatus.FAILED)
        }
    }

    private fun sendMedia(uri: Uri) {
        val me = IdentityStore.getUsername(this) ?: "me"
        val key = IdentityStore.getOrCreateDeviceKey(this)
        val mime = contentResolver.getType(uri) ?: MimeUtil.guessFromName(uri.lastPathSegment ?: "f")
        val type = when {
            mime.startsWith("image/") -> MessageType.IMAGE
            mime.startsWith("video/") -> MessageType.VIDEO
            else -> {
                Toast.makeText(this, "Unsupported type: $mime", Toast.LENGTH_SHORT).show(); return
            }
        }
        scope.launch {
            val file: File = withContext(Dispatchers.IO) { MimeUtil.copyToCache(this@ChatActivity, uri, "media") }
            val msg = Message(
                id = 0,
                contactId = contact.id,
                direction = Message.Direction.OUT,
                type = type,
                text = null,
                mediaPath = file.absolutePath,
                mime = mime,
                timestamp = System.currentTimeMillis(),
                status = MessageStatus.PENDING
            )
            val id = AppDatabase.get().insertMessage(msg)
            val ok = MeshClient.sendMedia(contact.ip, contact.port, me, file, type, mime, key)
            AppDatabase.get().updateMessageStatus(id, if (ok) MessageStatus.SENT else MessageStatus.FAILED)
        }
    }

    // ---- adapter ----
    class MessageAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private val items = mutableListOf<Message>()

        fun submit(list: List<Message>) {
            items.clear(); items.addAll(list); notifyDataSetChanged()
        }

        override fun getItemViewType(position: Int): Int = items[position].direction.ordinal

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inf = LayoutInflater.from(parent.context)
            return if (viewType == Message.Direction.OUT.ordinal) OutVH(ItemMessageOutBinding.inflate(inf, parent, false))
            else InVH(ItemMessageInBinding.inflate(inf, parent, false))
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val m = items[position]
            when (holder) {
                is OutVH -> bindOut(holder, m)
                is InVH -> bindIn(holder, m)
            }
        }

        private fun bindOut(h: OutVH, m: Message) {
            h.b.text.text = m.text ?: ""
            h.b.text.visibility = if (m.text != null) View.VISIBLE else View.GONE
            if (m.mediaPath != null) {
                h.b.image.visibility = View.VISIBLE
                h.b.image.setImageBitmap(BitmapFactory.decodeFile(m.mediaPath))
                h.b.image.setOnClickListener { openMedia(h, m) }
            } else {
                h.b.image.visibility = View.GONE
            }
            h.b.status.text = when (m.status) {
                MessageStatus.PENDING -> h.itemView.context.getString(R.string.status_pending)
                MessageStatus.SENT -> h.itemView.context.getString(R.string.status_sent)
                MessageStatus.FAILED -> h.itemView.context.getString(R.string.status_failed)
            }
        }

        private fun bindIn(h: InVH, m: Message) {
            h.b.sender.text = ""
            h.b.text.text = m.text ?: ""
            h.b.text.visibility = if (m.text != null) View.VISIBLE else View.GONE
            if (m.mediaPath != null) {
                h.b.image.visibility = View.VISIBLE
                h.b.image.setImageBitmap(BitmapFactory.decodeFile(m.mediaPath))
                h.b.image.setOnClickListener { openMedia(h, m) }
            } else {
                h.b.image.visibility = View.GONE
            }
            h.b.status.text = ""
        }

        private fun openMedia(h: RecyclerView.ViewHolder, m: Message) {
            val ctx = h.itemView.context
            val uri = androidx.core.content.FileProvider.getUriForFile(
                ctx, "${ctx.packageName}.fp", File(m.mediaPath!!)
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, m.mime ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(intent, "Open"))
        }

        class OutVH(val b: ItemMessageOutBinding) : RecyclerView.ViewHolder(b.root)
        class InVH(val b: ItemMessageInBinding) : RecyclerView.ViewHolder(b.root)
    }
}
