package com.heyheyon.armbandbot

import org.json.JSONArray
import org.json.JSONObject

/** DC includes system rows, replies and deletion markers. The navigation, not the raw row count,
 * determines the final page. Do not publish a partial result after a failed or repeated page. */
internal object DcCommentPages {
    private val links = Regex("""viewComments\s*\(\s*['"]?(\d+)""", RegexOption.IGNORE_CASE)
    private val current = Regex("""<em\b[^>]*>\s*(\d+)\s*</em>""", RegexOption.IGNORE_CASE)

    fun collect(fetch: (Int) -> String): JSONArray {
        val result = JSONArray()
        val positions = HashMap<String, Int>()
        var last = 1
        var page = 1
        while (page <= last) {
            val json = JSONObject(fetch(page))
            val total = json.optInt("total_cnt", -1)
            val nav = json.optString("pagination", "")
            val active = current.find(nav)?.groupValues?.get(1)?.toIntOrNull()
            check(active == null || active == page) { "댓글 페이지 불일치 ($page)" }
            val ahead = links.findAll(nav).mapNotNull { it.groupValues[1].toIntOrNull() }.maxOrNull()
            // Some responses omit the navigation fragment. Use DC's 100-comment page as fallback.
            val end = if (active == null && ahead == null && total > 0) (total - 1) / 100 + 1
                else maxOf(active ?: 1, ahead ?: 1)
            last = maxOf(last, end)
            val rows = json.optJSONArray("comments")
            if (rows == null || rows.length() == 0) {
                check(page == 1 && last == 1 && total == 0 && (json.isNull("comments") || rows != null)) {
                    "댓글 목록 누락 ($page/$last)"
                }
                return result
            }
            val before = positions.size
            for (index in 0 until rows.length()) {
                val row = rows.getJSONObject(index)
                val id = row.optString("no", "").trim()
                if (id == "0" || row.optString("nicktype").equals("COMMENT_BOY", true)) continue
                check(id.isNotEmpty() && id.all { it in '0'..'9' }) { "댓글 번호 누락 ($page/$last)" }
                val old = positions.putIfAbsent(id, result.length())
                if (old == null) result.put(row) else result.put(old, row)
            }
            check(positions.size > before || page == 1 && last == 1) { "댓글 페이지 반복 ($page/$last)" }
            page++
        }
        return result
    }
}
