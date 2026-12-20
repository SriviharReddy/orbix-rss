package me.ash.reader.infrastructure.rss.provider.feedly

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class FeedlyPendingOp(
    val id: String = UUID.randomUUID().toString(),
    val type: String,
    val action: String? = null,
    val ids: List<String> = emptyList(),
    val asOf: Long? = null,
) {
    companion object {
        const val TYPE_ENTRIES_READ = "entries_read"
        const val TYPE_ENTRIES_SAVED = "entries_saved"
        const val TYPE_FEEDS_READ = "feeds_read"
        const val TYPE_CATEGORIES_READ = "categories_read"
    }
}

@Singleton
class FeedlyOutbox @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("feedly_outbox", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val listType = object : TypeToken<List<FeedlyPendingOp>>() {}.type

    @Synchronized
    fun peek(accountId: Int): List<FeedlyPendingOp> {
        val json = prefs.getString(key(accountId), null) ?: return emptyList()
        return runCatching {
                gson.fromJson<List<FeedlyPendingOp>>(json, listType) ?: emptyList()
            }
            .getOrDefault(emptyList())
    }

    @Synchronized
    fun append(accountId: Int, op: FeedlyPendingOp) {
        val ops = peek(accountId).toMutableList()
        ops.add(op)
        // Keep the queue bounded in case of a very long offline period.
        while (ops.size > 1000) {
            ops.removeAt(0)
        }
        prefs.edit().putString(key(accountId), gson.toJson(ops)).apply()
    }

    @Synchronized
    fun removeDelivered(accountId: Int, deliveredIds: Set<String>) {
        if (deliveredIds.isEmpty()) return
        val remaining = peek(accountId).filterNot { it.id in deliveredIds }
        if (remaining.isEmpty()) {
            prefs.edit().remove(key(accountId)).apply()
        } else {
            prefs.edit().putString(key(accountId), gson.toJson(remaining)).apply()
        }
    }

    @Synchronized
    fun clear(accountId: Int) {
        prefs.edit().remove(key(accountId)).apply()
    }

    private fun key(accountId: Int) = "account_$accountId"
}
