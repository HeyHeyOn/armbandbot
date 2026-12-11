package com.heyheyon.armbandbot

import kotlinx.coroutines.CancellationException
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test
import java.net.SocketTimeoutException

class ScheduledBumpTest {
    private val key = PostKey("M", "laboratory1", "42")
    private val control = """<button onclick="update_bump(42)">끌올</button>"""
    private val html = """<input id="no" value="42"><input id="gallery_id" value="laboratory1"><div class="write_div">본문</div>"""
    private var sends = 0
    private var claimStatus: ClaimStatus? = null

    private fun run(page: String = html + control, reply: () -> String = {"""{"result":"success"}"""}, verify: () -> Boolean = {true}): String? =
        runScheduledBump(key, { Jsoup.parse(page) }, { true }, { action ->
            action().also { claimStatus = classifyModerationClaimStatus(it) }
        }, { sends++; reply() }, verify)

    @Test fun ordinaryPostWithControlDoesNotNeedTabs() {
        assertEquals("끌올 완료", run()); assertEquals(1, sends)
        assertEquals(ClaimStatus.SUCCEEDED, claimStatus)
    }
    @Test fun invalidDetailDoesNotSendAndNextReservationContinues() {
        assertTrue(run(html.replace("42", "41") + control)!!.contains("요청 전"))
        assertEquals("끌올 완료", run()); assertEquals(1, sends)
    }
    @Test fun articleContentIsNotAnAdministrativeControl() {
        assertTrue(run(html.replace("본문", control))!!.contains("관리 버튼"))
        assertTrue(run(html)!!.contains("관리 버튼")); assertEquals(0, sends)
    }
    @Test fun noticeAndPinnedPostsStayExcluded() {
        for (label in listOf("공지", "고정")) assertTrue(run(html + control + """<b class="title_headtext">$label</b>""")!!.contains("제외"))
        assertEquals(0, sends)
    }
    @Test fun replyWithoutConfirmationKeepsUnknownClaim() {
        assertTrue(run(reply = { "unexpected" })!!.contains("응답 미확인"))
        assertEquals(ClaimStatus.UNKNOWN, claimStatus)
        assertTrue(run(reply = { throw SocketTimeoutException() })!!.contains("응답 미확인"))
        assertTrue(run(reply = {"""{"result":"fail"}"""})!!.contains("거절"))
        assertEquals(ClaimStatus.FAILED, claimStatus)
    }
    @Test fun successWithoutListConfirmationIsDistinguished() {
        assertTrue(run(verify = {false})!!.contains("서버 승인"))
        assertEquals(ClaimStatus.UNKNOWN, claimStatus)
        assertTrue(run(verify = {throw SocketTimeoutException()})!!.contains("목록 확인 실패"))
    }
    @Test(expected = CancellationException::class) fun cancellationPropagates() { run(verify = { throw CancellationException() }) }
    @Test(expected = SchedulePausedException::class) fun schedulePausePropagates() { run(reply = { throw SchedulePausedException() }) }
    @Test fun malformedSiblingsAndAmbiguousIdsDoNotBlockValidReservation() {
        val good = """{"id":"a","url":"https://gall.dcinside.com/mgallery/board/view/?id=laboratory1&no=42","minutes":[540]}"""
        val duplicate = good.replace("\"a\"", "\"b\"")
        val result = readBumpRules("[$good,null,$duplicate,$duplicate,{}]")
        assertEquals(listOf("a"), result.rules.map { it.id }); assertEquals(4, result.invalidCount)
    }
}
