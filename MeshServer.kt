package com.peermesh.app.net

import android.util.Log
import com.peermesh.app.PeerMeshApp
import com.peermesh.app.crypto.Crypto
import com.peermesh.app.data.AppDatabase
import com.peermesh.app.data.IdentityStore
import com.peermesh.app.data.Message
import com.peermesh.app.data.MessageType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.net.ServerSocket
import java.net.Socket

/**
 * Listens for incoming P2P connections. For each socket:
 *  1) read envelope, decrypt with our device key
 *  2) parse frame, identify sender via "from" header in JSON
 *  3) upsert contact if unknown, persist message
 */
class MeshServer(private val port: Int) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var running = false
    private var serverSocket: ServerSocket? = null

    fun start() {
        if (running) return
        running = true
        scope.launch {
            val ctx = PeerMeshApp.instance
            val key = IdentityStore.getOrCreateDeviceKey(ctx)
            try {
                serverSocket = ServerSocket(port)
                Log.i(TAG, "listening on $port")
                while (running) {
                    val s: Socket = try {
                        serverSocket!!.accept()
                    } catch (e: Exception) {
                        if (running) Log.w(TAG, "accept failed: ${e.message}")
                        break
                    }
                    scope.launch { handle(s, key) }
                }
            } catch (e: Exception) {
                Log.e(TAG, "server error: ${e.message}")
            }
        }
    }

    fun stop() {
        running = false
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
    }

    private fun handle(s: Socket, key: ByteArray) {
        try {
            s.use { sock ->
                val env = Protocol.readEnvelope(sock.getInputStream())
                    ?: return@use
                val plain = try {
                    Crypto.decrypt(env.ciphertext, key)
                } catch (e: Exception) {
                    Log.w(TAG, "decrypt failed: ${e.message}")
                    return@use
                }
                val frame = Protocol.parseFrame(plain)
                val ctx = PeerMeshApp.instance
                val db = AppDatabase.get()
                val from = sock.inetAddress.hostAddress ?: "?"

                // For TEXT we encode a small JSON {from, text}. For media, name is the filename.
                when (frame.type) {
                    MessageType.TEXT -> {
                        val obj = org.json.JSONObject(String(frame.payload, Charsets.UTF_8))
                        val sender = obj.optString("from", "?")
                        val body = obj.optString("text", "")
                        val contactId = db.upsertContact(sender, from, port)
                        val msg = Message(
                            id = 0,
                            contactId = contactId,
                            direction = Message.Direction.IN,
                            type = MessageType.TEXT,
                            text = body,
                            mediaPath = null,
                            mime = null,
                            timestamp = System.currentTimeMillis(),
                            status = com.peermesh.app.data.MessageStatus.SENT
                        )
                        db.insertMessage(msg)
                    }
                    MessageType.IMAGE, MessageType.VIDEO -> {
                        val sender = frame.name.substringBefore('@', "?").ifEmpty { "?" }
                        val contactId = db.upsertContact(sender, from, port)
                        val ext = when (frame.type) {
                            MessageType.IMAGE -> ".jpg"
                            MessageType.VIDEO -> ".mp4"
                            else -> ".bin"
                        }
                        val outDir = File(ctx.filesDir, "media").apply { mkdirs() }
                        val file = File(outDir, "in_${System.currentTimeMillis()}$ext")
                        file.writeBytes(frame.payload)
                        val msg = Message(
                            id = 0,
                            contactId = contactId,
                            direction = Message.Direction.IN,
                            type = frame.type,
                            text = null,
                            mediaPath = file.absolutePath,
                            mime = frame.mime,
                            timestamp = System.currentTimeMillis(),
                            status = com.peermesh.app.data.MessageStatus.SENT
                        )
                        db.insertMessage(msg)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "handler error: ${e.message}")
        }
    }

    companion object { private const val TAG = "MeshServer" }
}
