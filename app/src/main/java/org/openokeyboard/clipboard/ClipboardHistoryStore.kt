package org.openokeyboard.clipboard

import org.json.JSONArray
import org.json.JSONObject

data class ClipItem(
    val text: String,
    val timestampMs: Long,
    val pinned: Boolean = false,
)

/**
 * Clean-room bounded clipboard ring buffer (0..16 items) with 800 ms debounce.
 */
class ClipboardHistoryStore(
    private var maxSize: Int = 12,
    private val debounceMs: Long = 800L,
) {
    private val items = mutableListOf<ClipItem>()
    private var lastAddTimeMs: Long = 0L

    fun setMaxSize(size: Int) {
        maxSize = size.coerceIn(0, 16)
        trim()
    }

    fun getMaxSize(): Int = maxSize

    fun list(): List<ClipItem> = items.sortedWith(
        compareByDescending<ClipItem> { it.pinned }.thenByDescending { it.timestampMs },
    )

    fun add(rawText: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val text = rawText.trim('\u0000')
        if (text.isBlank() || maxSize == 0) return false
        if (items.isNotEmpty() && items.first().text == text && nowMs - lastAddTimeMs <= debounceMs) {
            return false
        }
        val wasPinned = items.firstOrNull { it.text == text }?.pinned ?: false
        items.removeAll { it.text == text }
        items.add(0, ClipItem(text = text, timestampMs = nowMs, pinned = wasPinned))
        lastAddTimeMs = nowMs
        trim()
        return true
    }

    fun togglePin(text: String) {
        val idx = items.indexOfFirst { it.text == text }
        if (idx >= 0) {
            items[idx] = items[idx].copy(pinned = !items[idx].pinned)
        }
    }

    fun remove(text: String) {
        items.removeAll { it.text == text }
    }

    fun clearUnpinned() {
        items.removeAll { !it.pinned }
    }

    private fun trim() {
        while (items.size > maxSize) {
            val unpinnedIdx = items.indexOfLast { !it.pinned }
            if (unpinnedIdx >= 0) items.removeAt(unpinnedIdx) else items.removeAt(items.lastIndex)
        }
    }

    fun toJson(): String {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject()
                    .put("text", item.text)
                    .put("ts", item.timestampMs)
                    .put("pin", item.pinned),
            )
        }
        return arr.toString()
    }

    fun loadFromJson(json: String?) {
        items.clear()
        if (json.isNullOrBlank()) return
        runCatching {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                items += ClipItem(
                    text = obj.getString("text"),
                    timestampMs = obj.optLong("ts", 0L),
                    pinned = obj.optBoolean("pin", false),
                )
            }
            trim()
        }
    }
}
