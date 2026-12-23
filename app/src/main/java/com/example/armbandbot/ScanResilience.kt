package com.heyheyon.armbandbot

import java.util.ArrayDeque

/** Only use this after matching the two post writers or parsing a validated comment row.
 * An absent identity is never a guest, even if the site uses a common display name. */
internal enum class ScanWriter {
    MEMBER, GUEST, ANONYMOUS;

    fun inAudience(guestsOnly: Boolean, membersOnly: Boolean = false): Boolean =
        (!guestsOnly && !membersOnly) || (guestsOnly && this == GUEST) || (membersOnly && this == MEMBER)

    fun needsHold(block: Boolean, unresolvedExemptions: Boolean): Boolean =
        this == ANONYMOUS && (block || unresolvedExemptions)

    companion object {
        fun of(uid: String, idOrIp: String) = when {
            uid.isNotBlank() -> MEMBER
            idOrIp.isNotBlank() -> GUEST
            else -> ANONYMOUS
        }
    }
}

/** Per running bot, never exported or used to acknowledge a moderation action. */
internal class FailedReadBackoff(private val now: () -> Long = { System.nanoTime() / 1_000_000 }) {
    private data class Entry(val row: ScanRow, val level: Int, val until: Long)
    private val failures = LinkedHashMap<PostKey, Entry>()

    @Synchronized fun clear() = failures.clear()
    @Synchronized fun success(key: PostKey) { failures.remove(key) }

    @Synchronized fun waiting(key: PostKey, row: ScanRow): Boolean {
        val last = failures[key] ?: return false
        if (row != last.row) {
            failures.remove(key)
            return false
        }
        return now() < last.until
    }

    @Synchronized fun failed(key: PostKey, row: ScanRow) {
        val old = failures.remove(key)
        val level = if (old?.row == row) (old.level + 1).coerceAtMost(3) else 0
        if (failures.size >= 2048) failures.remove(failures.keys.first())
        failures[key] = Entry(row, level, now() + minOf(900_000L, 120_000L shl level))
    }
}

internal data class ScanRow(val title: String, val count: Int, val author: String)

/** Fair admission across list, detail, reply-page and recommendation reads, never writes.
 * No monitor is held during sleep or network I/O. Stopped jobs relinquish their place. */
internal class SharedScanPacer(
    private val multipleBots: () -> Boolean,
    private val now: () -> Long = { System.nanoTime() / 1_000_000 },
    private val sleep: (Long) -> Unit = Thread::sleep,
) {
    private val waiting = ArrayDeque<Any>()
    private var last: Long? = null
    private var slowUntil = Long.MIN_VALUE

    @Synchronized fun rateLimited() {
        slowUntil = now() + 300_000L
    }

    fun awaitSlot(check: () -> Unit) {
        val slot = Any()
        synchronized(this) { waiting.addLast(slot) }
        try {
            while (true) {
                check()
                val pause = synchronized(this) {
                    val time = now()
                    val gap = when {
                        time < slowUntil -> 3000L
                        multipleBots() -> 1000L
                        else -> 0L
                    }
                    val remaining = (last ?: (time - gap)) + gap - time
                    when {
                        waiting.peekFirst() !== slot -> 100L
                        remaining > 0 -> minOf(remaining, 100L)
                        else -> { last = time; 0L }
                    }
                }
                if (pause == 0L) return
                sleep(pause)
            }
        } finally {
            synchronized(this) { waiting.remove(slot) }
        }
    }
}
