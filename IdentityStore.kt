package com.peermesh.app.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

object IdentityStore {
    private const val PREF = "peermesh_identity"
    private const val K_USERNAME = "username"
    private const val K_PORT = "port"
    private const val K_DEVICE_KEY = "device_key"

    private fun prefs(ctx: Context) = EncryptedSharedPreferences.create(
        ctx,
        PREF,
        MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun setUsername(ctx: Context, name: String) {
        prefs(ctx).edit().putString(K_USERNAME, name).apply()
    }

    fun getUsername(ctx: Context): String? = prefs(ctx).getString(K_USERNAME, null)

    fun setPort(ctx: Context, port: Int) {
        prefs(ctx).edit().putInt(K_PORT, port).apply()
    }

    fun getPort(ctx: Context): Int = prefs(ctx).getInt(K_PORT, 4545)

    /** Get or create this device's 32-byte symmetric AES key. */
    fun getOrCreateDeviceKey(ctx: Context): ByteArray {
        val p = prefs(ctx)
        val existing = p.getString(K_DEVICE_KEY, null)
        if (existing != null) {
            return android.util.Base64.decode(existing, android.util.Base64.NO_WRAP)
        }
        val key = ByteArray(32)
        java.security.SecureRandom().nextBytes(key)
        p.edit().putString(K_DEVICE_KEY, android.util.Base64.encodeToString(key, android.util.Base64.NO_WRAP)).apply()
        return key
    }
}
