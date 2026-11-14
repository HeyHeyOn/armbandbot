package com.heyheyon.armbandbot

import android.os.SystemClock

/**
 * One-shot hand-off from a moderation notification to the DB screen it opens.
 * A stale request (the screen never opened) expires so a later manual visit starts on the first tab.
 */
internal object DbDashboardLaunch {
    private const val TTL_MS = 15_000L
    private var tab: Int? = null
    private var requestedAt = 0L

    @Synchronized fun request(dbTab: Int, now: Long = SystemClock.elapsedRealtime()) {
        tab = dbTab.coerceIn(0, 2); requestedAt = now
    }

    @Synchronized fun hasPending(now: Long = SystemClock.elapsedRealtime()): Boolean =
        tab != null && now - requestedAt <= TTL_MS

    @Synchronized fun consumeTab(now: Long = SystemClock.elapsedRealtime()): Int {
        val value = tab?.takeIf { now - requestedAt <= TTL_MS } ?: 0
        tab = null
        return value
    }
}
