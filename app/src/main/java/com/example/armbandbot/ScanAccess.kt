package com.heyheyon.armbandbot

import android.content.Context
import android.content.SharedPreferences
import org.jsoup.Connection
import org.jsoup.HttpStatusException
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

internal enum class ScanStep(val label: String) { LIST("목록"), DETAIL("본문"), COMMENTS("댓글") }

internal class ScanDenied(
    val step: ScanStep,
    val key: PostKey?,
    val status: Int,
    val challenge: Boolean,
    val retryMs: Long,
) : IOException("${step.label} HTTP $status · " + when {
    challenge -> "Cloudflare 보안 확인 필요"
    status == 429 -> "요청 횟수 제한"
    status == 503 -> "서버 일시 중단"
    else -> "접근 거부"
})

internal fun parseScanRetry(value: String?, now: Long): Long {
    val text = value?.trim() ?: return 0
    text.toLongOrNull()?.let { return TimeUnit.SECONDS.toMillis(it.coerceAtLeast(0)) }
    return runCatching {
        (ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - now)
            .coerceAtLeast(0)
    }.getOrDefault(0)
}

/** Only DC list, article and comment reads. Never retry a write or interpret an AI API error here. */
internal fun scanResponse(
    connection: Connection, step: ScanStep, key: PostKey? = null, beforeRequest: () -> Unit,
): Connection.Response {
    val gate = RuntimeRequestGate.context.get()
    val scans = gate?.spacing?.scans
    val response = executeGatedJsoup(connection.ignoreHttpErrors(true)) {
        beforeRequest()
        if (scans != null) {
            scans.awaitSlot(gate::check)
            gate.check()
        }
    }
    val status = response.statusCode()
    if (status == 429) scans?.rateLimited()
    val challenge = response.header("cf-mitigated").equals("challenge", ignoreCase = true)
    val retry = parseScanRetry(response.header("Retry-After"), System.currentTimeMillis())
    if (challenge || status == 403 || status == 429 || (status == 503 && retry > 0)) {
        response.bodyStream().close()
        throw ScanDenied(step, key, status, challenge, retry)
    }
    if (status !in 200..399) {
        response.bodyStream().close()
        throw HttpStatusException("HTTP error fetching URL", status, response.url().toString())
    }
    return response
}

// Runtime-only data, separate from transferable bot settings and login credentials.
internal fun Context.scanAccessPrefs(botId: String): SharedPreferences =
    getSharedPreferences("scan_access_$botId", Context.MODE_PRIVATE)

internal class ScanAccess(private val prefs: SharedPreferences) {
    val failedReads = FailedReadBackoff()
    val attempt get() = prefs.getInt("attempt", 0)
    // A successful retry settles that target only. Persist rate pressure until a whole scan succeeds.
    private val rateLevel get() = prefs.getInt("rate_level", 0)
    val postDelayFloorMs: Long get() = when (rateLevel) {
        0 -> 0L
        1 -> 3_000L
        2 -> 5_000L
        3 -> 8_000L
        else -> 12_000L
    }
    val pending: PostKey?
        get() {
            val parts = prefs.getString("pending", null)?.split(':', limit = 3) ?: return null
            return if (parts.size == 3) PostKey(parts[0], parts[1], parts[2]) else null
        }

    fun remaining(now: Long = System.currentTimeMillis()) = (prefs.getLong("until", 0) - now).coerceAtLeast(0)

    fun denied(error: ScanDenied, now: Long, configuredDelay: Long): Long {
        val rateLimited = error.status == 429
        val count = (maxOf(attempt, if (rateLimited) rateLevel else 0) + 1).coerceAtMost(1000)
        val backoff = minOf(900_000L, 60_000L shl minOf(count - 1, 4))
        val wait = maxOf(backoff, configuredDelay, error.retryMs).coerceAtMost(Long.MAX_VALUE - now)
        val edit = prefs.edit().putInt("attempt", count).putLong("until", now + wait)
        if (rateLimited) edit.putInt("rate_level", count)
        // A failed list on a retry must not discard a pending article or lower the recovery bar.
        if (error.key != null || pending == null) {
            edit.putString("step", error.step.name)
            error.key?.let { edit.putString("pending", "${it.gallType}:${it.gallId}:${it.postNo}") }
        }
        edit.apply()
        return wait
    }

    private var seenPending = false
    private var plainDenied = false

    // A private or otherwise inaccessible article must not stall every other article.
    fun isolatedForbidden(error: ScanDenied): Boolean {
        if (error.challenge || error.status != 403 || error.retryMs > 0 || error.step != ScanStep.DETAIL ||
            plainDenied || attempt > 0) return false
        plainDenied = true
        return true
    }

    private var completeLists = true
    private var confirmedList = false

    // A pinned row can occur on every page and in several searches. Remember only completed
    // work in this pass. A pending retry or a changed row must always go through the normal gates.
    private val completedRows = hashMapOf<PostKey, ScanRow>()
    fun completed(key: PostKey, title: String, count: Int, author: String) {
        if (completedRows.size < 10_000) completedRows[key] = ScanRow(title, count, author)
    }
    fun alreadyCompleted(key: PostKey, title: String, count: Int, author: String): Boolean =
        completedRows[key] == ScanRow(title, count, author)

    private var progressRevision: String? = null

    fun startCycle(revision: String = "") {
        // A 429 interrupts the current pass. Carry completed rows into the retry only for
        // the same policy. The next regular cycle must honour the user's full-rescan option.
        if (attempt == 0 || rateLevel == 0 || revision != progressRevision) completedRows.clear()
        if (revision != progressRevision) failedReads.clear()
        progressRevision = revision
        seenPending = false
        completeLists = true
        confirmedList = false
    }

    fun listConfirmed() { confirmedList = true }
    fun incompleteList() { completeLists = false }

    fun finishLists(): Boolean {
        if (!completeLists || !confirmedList) return false
        val recovered = success(ScanStep.LIST)
        if (attempt == 0 && rateLevel > 0) prefs.edit().remove("rate_level").apply()
        return recovered
    }
    fun markPendingSeen() { seenPending = true }

    fun retireMissing(): Boolean {
        if (!completeLists || !confirmedList || seenPending || pending == null) return false
        reset()
        if (rateLevel > 0) prefs.edit().remove("rate_level").apply()
        return true
    }

    private fun reset() {
        // clear() alone does not notify listeners on Android 7 through 10.
        prefs.edit().remove("attempt").remove("pending").remove("step").remove("until").apply()
        plainDenied = false
    }

    fun success(step: ScanStep, key: PostKey? = null): Boolean {
        if (step != ScanStep.LIST) plainDenied = false
        if (key != null && pending != key) return false
        if (attempt == 0 || prefs.getString("step", null) != step.name) return false
        reset()
        return true
    }

    fun label(base: String, now: Long): String {
        if (base != "실행 중" || attempt == 0) return base
        val wait = remaining(now)
        return if (wait == 0L) "접근 재확인 중" else "접근 제한 · ${1 + (wait - 1) / 60_000}분 후 재시도"
    }
}

// Process the unfinished tail before revisiting the top of a busy page. Do not discard changed rows.
internal fun <T> resumeScanRows(rows: List<T>, pending: String, number: (T) -> String): List<T> {
    val index = rows.indexOfFirst { number(it) == pending }
    return if (index <= 0) rows else rows.drop(index) + rows.take(index)
}
