package com.daily.punch.data

import android.content.Context
import android.net.Uri

/**
 * Persisted SAF link state. Kept in SharedPreferences so a linked document survives
 * process death without introducing another database.
 */
class SyncStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val documentUri: String?
        get() = prefs.getString(KEY_URI, null)

    val isPending: Boolean
        get() = prefs.getBoolean(KEY_PENDING, false)

    fun link(uri: Uri) {
        prefs.edit()
            .putString(KEY_URI, uri.toString())
            .putBoolean(KEY_PENDING, false)
            .apply()
    }

    fun unlink() {
        prefs.edit()
            .remove(KEY_URI)
            .putBoolean(KEY_PENDING, false)
            .apply()
    }

    fun markPending(pending: Boolean) {
        prefs.edit().putBoolean(KEY_PENDING, pending).apply()
    }

    private companion object {
        const val PREFS_NAME = "punch_sync"
        const val KEY_URI = "document_uri"
        const val KEY_PENDING = "sync_pending"
    }
}
