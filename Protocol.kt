package com.peermesh.app.net

import com.peermesh.app.data.MessageType
import org.json.JSONObject

/**
 * Wire protocol (after encryption layer).
 *
 *  - 4 bytes  : magic "PM01"
 *  - 1 byte   : type (0=TEXT, 1=IMAGE, 2=VIDEO)
 *  - 4 bytes  : name length (BE int)
 *  - N bytes  : name (utf-8)
 *  - 4 bytes  : mime length (BE int)
 *  - M bytes  : mime (utf-8)
 *  - 4 bytes  : payload length (BE int)
 *  - P bytes  : payload (text bytes for TEXT, raw file for IMAGE/VIDEO)
 *
 *  The entire framed body (everything after magic) is what gets encrypted before
 *  going on the socket. The encryption blob is then prefixed with 4 bytes
 *  "PME1" + 4 bytes length (BE) of the blob. So the on-wire format is:
 *
 *      "PME1" + [4B length][ciphertext]
 *
 *  Decryption order is reversed.
 */
object Protocol {

    const val MAGIC_ENC = "PME1"
    const val MAGIC_FRAME = "PM01"
    const val TYPE_TEXT: Byte = 0
    const val TYPE_IMAGE: Byte = 1
    const val TYPE_VIDEO: Byte = 2

    fun typeByte(t: MessageType): Byte = when (t) {
        MessageType.TEXT -> TYPE_TEXT
        MessageType.IMAGE -> TYPE_IMAGE
        MessageType.VIDEO -> TYPE_VIDEO
    }

    fun typeFromByte(b: Byte): MessageType = when (b) {
        TYPE_TEXT -> MessageType.TEXT
        TYPE_IMAGE -> MessageType.IMAGE
        TYPE_VIDEO -> MessageType.VIDEO
        else -> MessageType.TEXT
    }

    /** Build the plaintext frame body. */
    fun buildFrame(type: MessageType, name: String, mime: String, payload: ByteArray): ByteArray {
        val nameB = name.toByteArray(Charsets.UTF_8)
        val mimeB = mime.toByteArray(Charsets.UTF_8)
        val out = java.io.ByteArrayOutputStream()
        out.write(MAGIC_FRAME.toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(typeByte(type)))
        writeInt(out, nameB.size); out.write(nameB)
        writeInt(out, mimeB.size); out.write(mimeB)
        writeInt(out, payload.size); out.write(payload)
        return out.toByteArray()
    }

    data class Parsed(val type: MessageType, val name: String, val mime: String, val payload: ByteArray)

    fun parseFrame(buf: ByteArray): Parsed {
        require(buf.size >= 4 + 1 + 4) { "frame too short" }
        val magic = String(buf, 0, 4, Charsets.US_ASCII)
        require(magic == MAGIC_FRAME) { "bad frame magic: $magic" }
        val type = typeFromByte(buf[4])
        var pos = 5
        val nameLen = readInt(buf, pos); pos += 4
        val name = String(buf, pos, nameLen, Charsets.UTF_8); pos += nameLen
        val mimeLen = readInt(buf, pos); pos += 4
        val mime = String(buf, pos, mimeLen, Charsets.UTF_8); pos += mimeLen
        val payLen = readInt(buf, pos); pos += 4
        val payload = buf.copyOfRange(pos, pos + payLen)
        return Parsed(type, name, mime, payload)
    }

    private fun writeInt(out: java.io.OutputStream, v: Int) {
        out.write((v ushr 24) and 0xFF)
        out.write((v ushr 16) and 0xFF)
        out.write((v ushr 8) and 0xFF)
        out.write(v and 0xFF)
    }

    private fun readInt(buf: ByteArray, pos: Int): Int {
        return ((buf[pos].toInt() and 0xFF) shl 24) or
                ((buf[pos + 1].toInt() and 0xFF) shl 16) or
                ((buf[pos + 2].toInt() and 0xFF) shl 8) or
                (buf[pos + 3].toInt() and 0xFF)
    }

    fun envelope(ciphertext: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        out.write(MAGIC_ENC.toByteArray(Charsets.US_ASCII))
        writeInt(out, ciphertext.size)
        out.write(ciphertext)
        return out.toByteArray()
    }

    data class OpenEnvelope(val ciphertext: ByteArray, val bytesConsumed: Int)
    fun readEnvelope(`in`: java.io.InputStream): OpenEnvelope? {
        val head = readN(`in`, 8) ?: return null
        val magic = String(head, 0, 4, Charsets.US_ASCII)
        if (magic != MAGIC_ENC) throw java.io.IOException("bad envelope magic: $magic")
        val len = readInt(head, 4)
        val body = readN(`in`, len) ?: throw java.io.IOException("eof reading body")
        return OpenEnvelope(body, 8 + len)
    }

    private fun readN(`in`: java.io.InputStream, n: Int): ByteArray? {
        val buf = ByteArray(n)
        var off = 0
        while (off < n) {
            val r = `in`.read(buf, off, n - off)
            if (r <= 0) return if (off == 0) null else throw java.io.IOException("eof")
            off += r
        }
        return buf
    }
}
