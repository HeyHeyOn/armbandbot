package com.heyheyon.armbandbot

/** Private to one sequential AI worker. Never publish an incomplete batch to the scan loop. */
internal class JevProgress {
    private data class Saved(val at: Long, val decision: AiFilterDecision)
    private val saved = object : LinkedHashMap<String, Saved>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Saved>?) = size > 4096
    }
    private var pausedAt: Long? = null

    fun pause(now: Long) {
        if (pausedAt == null && saved.isNotEmpty()) pausedAt = now
    }

    // Only time blocked by the local daily budget is excluded from the retry window.
    fun resume(now: Long) {
        val paused = pausedAt ?: return
        pausedAt = null
        val elapsed = now - paused
        if (elapsed !in 0..(26 * 60 * 60 * 1000L)) saved.clear()
        else saved.entries.forEach { entry -> entry.setValue(entry.value.copy(at = entry.value.at + elapsed)) }
    }

    fun find(key: String, now: Long): AiFilterDecision? {
        val value = saved[key] ?: return null
        if ((pausedAt ?: now) - value.at in 0 until AiFilterClient.CACHE_TTL_MS) return value.decision
        saved.remove(key)
        return null
    }

    fun put(key: String, decision: AiFilterDecision, now: Long) {
        saved[key] = Saved(now, decision)
    }

    fun remove(key: String) { saved.remove(key) }
}
