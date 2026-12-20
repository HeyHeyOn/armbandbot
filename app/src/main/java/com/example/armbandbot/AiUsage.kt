package com.heyheyon.armbandbot

import android.content.SharedPreferences
import org.json.JSONObject
import java.math.BigDecimal
import java.time.LocalDate

internal const val AI_TARGETS = "ai_filter_targets"
internal const val AI_GUEST_ONLY = "ai_filter_guest_only"
internal const val AI_DAILY_LIMIT = "ai_filter_daily_call_limit"
internal const val AI_USAGE = "ai_usage_counters_v1"
internal const val AI_LIMIT_MESSAGE = "오늘의 AI 호출 한도에 도달했습니다."
internal class AiLimitReached : Exception(AI_LIMIT_MESSAGE)

internal enum class AiScope(val label: String) {
    ALL("글과 댓글"), POSTS("글만"), COMMENTS("댓글만");

    companion object {
        fun read(value: String?) = entries.firstOrNull { it.name == value } ?: ALL
    }
}

internal fun AiFilterPostInput.withoutParent() = copy(
    includePost = false, title = "", body = "", authorIdOrIp = "", nickname = "", mediaSources = emptyList(),
)

internal data class AiBill(val tokens: Long?, val usd: BigDecimal?) {
    companion object {
        fun read(text: String, openRouter: Boolean): AiBill {
            val root = runCatching { JSONObject(text) }.getOrNull()
            val usage = root?.optJSONObject("usage")
            val gemini = root?.optJSONObject("usageMetadata")
            fun count(n: Any?) = (n as? Number)?.toString()?.toLongOrNull()?.takeIf { it in 0..1_000_000_000L }
            val input = count(usage?.opt("input_tokens")) ?: count(usage?.opt("prompt_tokens"))
            val output = count(usage?.opt("output_tokens")) ?: count(usage?.opt("completion_tokens"))
            val tokens = count(usage?.opt("total_tokens")) ?: count(gemini?.opt("totalTokenCount"))
                ?: if (input != null && output != null) input + output else null
            val usd = if (openRouter) (usage?.opt("cost") as? Number)?.toString()?.toBigDecimalOrNull()
                ?.takeIf { it.signum() >= 0 && it.scale() in -10..30 && it.precision() <= 40 } else null
            return AiBill(tokens, usd)
        }
    }
}

internal data class AiTotals(
    val period: String, val calls: Long = 0, val reused: Long = 0, val tokens: Long = 0,
    val tokenReports: Long = 0, val usd: BigDecimal = BigDecimal.ZERO, val costReports: Long = 0,
) {
    fun add(bill: AiBill) = copy(
        tokens = tokens + (bill.tokens ?: 0), tokenReports = tokenReports + if (bill.tokens != null) 1 else 0,
        usd = usd + (bill.usd ?: BigDecimal.ZERO), costReports = costReports + if (bill.usd != null) 1 else 0,
    )
    fun json() = JSONObject().put("period", period).put("calls", calls).put("reused", reused)
        .put("tokens", tokens).put("tokenReports", tokenReports).put("usd", usd.toPlainString()).put("costReports", costReports)
}

internal data class AiUsage(val day: AiTotals, val month: AiTotals)

// One lock across preview and worker clients. Never hold it while talking to the provider.
internal class AiUsageMeter(private val prefs: SharedPreferences, private val today: () -> LocalDate = { LocalDate.now() }) {
    private companion object { val lock = Any() }

    fun snapshot(): AiUsage = synchronized(lock) { read(today().toString()) }

    private fun read(date: String): AiUsage {
        val data = runCatching { JSONObject(prefs.getString(AI_USAGE, "{}").orEmpty()) }.getOrNull()
        fun totals(key: String, period: String): AiTotals {
            val row = data?.optJSONObject(key)
            if (row == null || row.optString("period") != period) return AiTotals(period)
            return AiTotals(period, row.optLong("calls"), row.optLong("reused"), row.optLong("tokens"),
                row.optLong("tokenReports"), row.optString("usd").toBigDecimalOrNull() ?: BigDecimal.ZERO, row.optLong("costReports"))
        }
        return AiUsage(totals("day", date), totals("month", date.take(7)))
    }

    private fun change(reserve: Boolean = false, edit: (AiTotals) -> AiTotals): String = synchronized(lock) {
        val date = today().toString()
        val current = read(date)
        if (reserve) {
            val limit = prefs.getInt(AI_DAILY_LIMIT, 0)
            if (limit > 0 && current.day.calls >= limit) throw AiLimitReached()
        }
        val json = JSONObject().put("day", edit(current.day).json()).put("month", edit(current.month).json())
        prefs.edit().putString(AI_USAGE, json.toString()).apply()
        date
    }

    fun exhausted(): Boolean = synchronized(lock) {
        val limit = prefs.getInt(AI_DAILY_LIMIT, 0)
        limit > 0 && read(today().toString()).day.calls >= limit
    }

    fun reserve() = change(reserve = true) { it.copy(calls = it.calls + 1) }
    fun reuse(count: Int) = change { it.copy(reused = it.reused + count) }
    fun finish(ticket: String, bill: AiBill) {
        if (bill.tokens == null && bill.usd == null) return
        change { if (ticket.startsWith(it.period)) it.add(bill) else it }
    }
}
