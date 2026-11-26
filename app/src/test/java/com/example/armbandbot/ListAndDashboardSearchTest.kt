package com.heyheyon.armbandbot

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ListAndDashboardSearchTest {
    @Test fun duplicateAndCommentLinesKeepOriginalOffsetsAcrossLineEndings() {
        val draft = "\r\n중복 #유지\r\n\n다른 글\r중복 #유지\n"
        val lines = localSearchLines(draft)
        assertEquals(listOf(2, 4, 5), lines.map { it.line })
        for (row in lines) assertEquals(row.text, draft.substring(row.start, row.start + row.text.length))
        val target = lines.last()
        assertEquals("\r\n중복 #유지\r\n\n다른 글\r교체\n",
            draft.replaceRange(target.start, target.start + target.text.length, "교체"))
        val large = (1..10000).joinToString("\n") { "id-$it #메모" }
        val last = localSearchLines(large).last()
        assertEquals(10000, last.line)
        assertEquals(last.text, large.substring(last.start))
    }

    @Test fun completeDirectMatchesAvoidSnapshotsAndPartialMatchesKeepEveryBadge() = runBlocking {
        val row = CheckedPost("M", "g", "123", 0, title = "123", scopeId = "s")
        var loads = 0
        val number = DashboardSearchMatchCode.POST_NUMBER
        val title = DashboardSearchMatchCode.POST_TITLE
        val comment = DashboardSearchMatchCode.COMMENT_CONTENT
        suspend fun search(codes: Set<DashboardSearchMatchCode>, path: Boolean = true) =
            searchDashboardRows(listOf(row), "123", { true }, checkedPostDashboardComparator("CHECK", true),
                5, CheckedPost::toDashboardSearchDocument, { loads++; DashboardSearchDocument(commentContents = listOf("123")) },
                enabledCodes = codes, inDisplayOrder = true, hasSnapshot = { path }).single().matches
        assertEquals(listOf(number, title), search(setOf(number, title)))
        assertEquals(0, loads)
        assertEquals(listOf(number, title), search(setOf(number, title, comment), false))
        assertEquals(0, loads)
        assertEquals(listOf(number, title, comment), search(setOf(number, title, comment)))
        assertEquals(1, loads)
    }
}
