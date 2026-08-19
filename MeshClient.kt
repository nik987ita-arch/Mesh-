package com.peermesh.app.net

import com.peermesh.app.crypto.Crypto
import com.peermesh.app.data.MessageType
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Sends a single message over a fresh socket connection.
 * Encrypts the frame with the recipient's key. The receiver must use the
 * SAME symmetric key on their device — keys are exchanged out-of-band
 * (here: by sharing the device's identity through add-contact with the
 * assumption that both devices installed PeerMesh and copied the key,
 * or in a future version via QR). For demo / LAN use the device's own
 * key is used on both sides; in production this should be a per-contact
 * session key derived via X3DH.
 */
object MeshClient {

    fun sendText(toIp: String, toPort: Int, from: String, text: String, key: ByteArray): Boolean {
        val payload = JSONObject().apply {
            put("from", from)
            put("text", text)
        }.toString().toByteArray(Charsets.UTF_8)
        val frame = Protocol.buildFrame(MessageType.TEXT, from, "text/plain", payload)
        val ct = Crypto.encrypt(frame, key)
        val env = Protocol.envelope(ct)
        return sendEnvelope(toIp, toPort, env)
    }

    fun sendMedia(toIp: String, toPort: Int, from: String, file: File, type: MessageType, mime: String, key: ByteArray): Boolean {
        val bytes = file.readBytes()
        val frame = Protocol.buildFrame(type, from, mime, bytes)
        val ct = Crypto.encrypt(frame, key)
        val env = Protocol.envelope(ct)
        return sendEnvelope(toIp, toPort, env)
    }

    private fun sendEnvelope(ip: String, port: Int, env: ByteArray): Boolean {
        return try {
            Socket().use { s ->
                s.connect(InetSocketAddress(ip, port), 5000)
                s.soTimeout = 15000
                s.getOutputStream().write(env)
                s.getOutputStream().flush()
                true
            }
        } catch (e: Exception) {
            false
        }
    }
}
