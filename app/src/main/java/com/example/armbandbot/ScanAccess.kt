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
    val response = executeGatedJsoup(connection.ignoreHttpErrors(true), beforeRequest)
    val status = response.statusCode()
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
    val attempt get() = prefs.getInt("attempt", 0)
    val pending: PostKey?
        get() {
            val parts = prefs.getString("pending", null)?.split(':', limit = 3) ?: return null
            return if (parts.size == 3) PostKey(parts[0], parts[1], parts[2]) else null
        }

    fun remaining(now: Long = System.currentTimeMillis()) = (prefs.getLong("until", 0) - now).coerceAtLeast(0)

    fun denied(error: ScanDenied, now: Long, configuredDelay: Long): Long {
        val count = (attempt + 1).coerceAtMost(1000)
        val backoff = minOf(900_000L, 60_000L shl minOf(count - 1, 4))
        val wait = maxOf(backoff, configuredDelay, error.retryMs).coerceAtMost(Long.MAX_VALUE - now)
        val edit = prefs.edit().putInt("attempt", count).putLong("until", now + wait)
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

    fun startCycle() {
        seenPending = false
        completeLists = true
        confirmedList = false
    }

    fun listConfirmed() { confirmedList = true }
    fun incompleteList() { completeLists = false }

    fun finishLists(): Boolean = completeLists && confirmedList && success(ScanStep.LIST)
    fun markPendingSeen() { seenPending = true }

    fun retireMissing(): Boolean {
        if (!completeLists || !confirmedList || seenPending || pending == null) return false
        reset()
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
