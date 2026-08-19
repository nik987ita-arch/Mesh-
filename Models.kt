package com.peermesh.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.concurrent.CopyOnWriteArrayList

/** Plain data classes used by UI & DB. */
data class Contact(
    val id: Long,
    val username: String,
    val ip: String,
    val port: Int
)

enum class MessageType { TEXT, IMAGE, VIDEO }

enum class MessageStatus { PENDING, SENT, FAILED }

data class Message(
    val id: Long,
    val contactId: Long,
    val direction: Direction,
    val type: MessageType,
    val text: String?,        // for TEXT
    val mediaPath: String?,   // for IMAGE/VIDEO, local file
    val mime: String?,        // for media
    val timestamp: Long,
    var status: MessageStatus
) {
    enum class Direction { IN, OUT }
}

/** Lightweight SQLite helper (no Room to keep build simple). */
class AppDatabase private constructor(ctx: Context) : SQLiteOpenHelper(ctx, "peermesh.db", null, 1) {

    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE contacts(
                 id INTEGER PRIMARY KEY AUTOINCREMENT,
                 username TEXT UNIQUE,
                 ip TEXT,
                 port INTEGER
               )""".trimIndent()
        )
        db.execSQL(
            """CREATE TABLE messages(
                 id INTEGER PRIMARY KEY AUTOINCREMENT,
                 contact_id INTEGER,
                 direction INTEGER,
                 type INTEGER,
                 text TEXT,
                 media_path TEXT,
                 mime TEXT,
                 ts INTEGER,
                 status INTEGER
               )""".trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { /* no-op */ }

    fun addListener(l: () -> Unit) { listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    fun notifyChanged() { listeners.forEach { it() } }

    // ---- contacts ----
    fun upsertContact(username: String, ip: String, port: Int): Long {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("username", username)
            put("ip", ip)
            put("port", port)
        }
        val existing = db.rawQuery("SELECT id FROM contacts WHERE username=?", arrayOf(username))
        val id: Long
        if (existing.moveToFirst()) {
            id = existing.getLong(0)
            existing.close()
            db.update("contacts", cv, "id=?", arrayOf(id.toString()))
        } else {
            existing.close()
            id = db.insert("contacts", null, cv)
        }
        notifyChanged()
        return id
    }

    fun listContacts(): List<Contact> {
        val db = readableDatabase
        val c = db.rawQuery("SELECT id,username,ip,port FROM contacts ORDER BY username", null)
        val out = mutableListOf<Contact>()
        while (c.moveToNext()) {
            out += Contact(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3))
        }
        c.close()
        return out
    }

    fun getContact(id: Long): Contact? {
        val db = readableDatabase
        val c = db.rawQuery("SELECT id,username,ip,port FROM contacts WHERE id=?", arrayOf(id.toString()))
        val out = if (c.moveToFirst()) Contact(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3)) else null
        c.close()
        return out
    }

    fun findContactByUsername(name: String): Contact? {
        val db = readableDatabase
        val c = db.rawQuery("SELECT id,username,ip,port FROM contacts WHERE username=?", arrayOf(name))
        val out = if (c.moveToFirst()) Contact(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3)) else null
        c.close()
        return out
    }

    // ---- messages ----
    fun insertMessage(m: Message): Long {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("contact_id", m.contactId)
            put("direction", m.direction.ordinal)
            put("type", m.type.ordinal)
            put("text", m.text)
            put("media_path", m.mediaPath)
            put("mime", m.mime)
            put("ts", m.timestamp)
            put("status", m.status.ordinal)
        }
        val id = db.insert("messages", null, cv)
        notifyChanged()
        return id
    }

    fun updateMessageStatus(id: Long, status: MessageStatus) {
        val db = writableDatabase
        val cv = ContentValues().apply { put("status", status.ordinal) }
        db.update("messages", cv, "id=?", arrayOf(id.toString()))
        notifyChanged()
    }

    fun listMessages(contactId: Long): List<Message> {
        val db = readableDatabase
        val c = db.rawQuery(
            "SELECT id,contact_id,direction,type,text,media_path,mime,ts,status FROM messages WHERE contact_id=? ORDER BY ts ASC, id ASC",
            arrayOf(contactId.toString())
        )
        val out = mutableListOf<Message>()
        while (c.moveToNext()) {
            out += Message(
                id = c.getLong(0),
                contactId = c.getLong(1),
                direction = Message.Direction.values()[c.getInt(2)],
                type = MessageType.values()[c.getInt(3)],
                text = c.getString(4),
                mediaPath = c.getString(5),
                mime = c.getString(6),
                timestamp = c.getLong(7),
                status = MessageStatus.values()[c.getInt(8)]
            )
        }
        c.close()
        return out
    }

    fun lastMessageFor(contactId: Long): Message? {
        val db = readableDatabase
        val c = db.rawQuery(
            "SELECT id,contact_id,direction,type,text,media_path,mime,ts,status FROM messages WHERE contact_id=? ORDER BY ts DESC, id DESC LIMIT 1",
            arrayOf(contactId.toString())
        )
        val out = if (c.moveToFirst()) Message(
            id = c.getLong(0),
            contactId = c.getLong(1),
            direction = Message.Direction.values()[c.getInt(2)],
            type = MessageType.values()[c.getInt(3)],
            text = c.getString(4),
            mediaPath = c.getString(5),
            mime = c.getString(6),
            timestamp = c.getLong(7),
            status = MessageStatus.values()[c.getInt(8)]
        ) else null
        c.close()
        return out
    }

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun init(ctx: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppDatabase(ctx.applicationContext).also { INSTANCE = it }
            }
        fun get(): AppDatabase = INSTANCE!!
    }
}
