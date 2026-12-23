package com.heyheyon.armbandbot

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CancellationException

class AnonymousMiniTest {
    private val key = PostKey("MI", "sample", "42")
    private val reader = MobilePostReader
    private val flag = "<input type=hidden id=anonymous name=anonymous value=1>"
    private fun row(no: String, reply: Boolean = false, info: String = "") =
        """<li class="${if (reply) "comment-add" else "comment"}" no="$no"><div class=ginfo-area>
        <button class=nick>익명<span class=nicknum>2</span></button>$info</div><div class=txt>내용$no</div></li>"""
    private fun list(rows: String, total: Int, n: Int = 1, end: Int = 1) =
        """<ul class=all-comment-lst><input id=cpage value=$n><input id=reple_totalCnt value=$total>$rows</ul>
        <div class=paging><span class=pgnum>$n/$end</span></div>"""
    private fun page(html: String = list(row("1"), 1), signal: String = flag) =
        Jsoup.parse("""<div class=brick-wid><input id=id value="mi${'$'}sample"><input id=no value=42>$signal
        <div class=gallview-tit-box><span class=tit>제목</span><div class=ginfo-area><button class=nick>익명</button></div></div>
        <div class=thum-txtin>본문</div><div id=comment_box>$html</div></div>""")

    @Test fun onlyTrustedMiniMetadataAllowsUnidentifiedAuthor() {
        val doc = page()
        assertTrue(reader.isAnonymousMini(doc, key))
        assertFalse(reader.isAnonymousMini(doc, key.copy(gallType="M")))
        assertFalse(reader.isAnonymousMini(doc, key.copy(gallId="other")))
        assertFalse(reader.isAnonymousMini(doc, key.copy(postNo="43")))
        val writer = reader.article(doc, key).selectFirst(".gall_writer")!!
        assertTrue(reader.matchesWriter(writer, "", "", "익명"))
        assertFalse(reader.matchesWriter(writer, "", "", "다른이름"))
        assertFalse(reader.matchesWriter(writer, "id", "id", "익명"))
        for (bad in listOf("", flag + flag, flag.replace("value=1","value=0"), "<form>$flag</form>")) {
            val other = page(signal=bad)
            other.selectFirst(".thum-txtin")!!.append(flag)
            assertFalse(reader.isAnonymousMini(other, key))
            assertFalse(reader.matchesWriter(reader.article(other,key).selectFirst(".gall_writer")!!,"","","익명"))
        }
    }

    @Test fun anonymousRepliesAcrossPagesRoundTripAndDeletedSlotsAreExcluded() {
        val deleted = "<li class=comment><div class=delted>해당 댓글은 삭제되었습니다.</div></li>"
        val doc = page(list(row("1") + deleted, 3, end=2))
        val evidence = MobileEvidence(doc,key)
        val rows = reader.comments(doc,evidence) {
            assertEquals(2,it)
            Jsoup.parse(list(row("1") + row("2",true),3,2,2))
        }
        assertEquals(2,rows.length())
        assertEquals(0,evidence.skippedComments)
        val reply = rows.getJSONObject(1)
        assertEquals(1, reply.getInt("depth"))
        assertEquals("익명",reply.getString("name"))
        assertEquals("",reply.getString("user_id"))
        assertEquals("",reply.getString("ip"))
        val saved = evidence.save("2")
        assertEquals(3,saved.select(".all-comment-lst > li").size)
        val app = MobileSnapshotLayout.forApp(Jsoup.parse(saved.outerHtml()))
        assertEquals(2, app.select("li.ub-content").size)
        assertTrue(app.select(".dc-blocked-cmt").text().contains("내용2"))
    }

    @Test fun ordinaryGalleryKeepsGoodRowsWithoutInventingIdentityForBadRows() {
        val bad = row("1") + row("2",info="<a href='/gallog/user'></a><span class=blockCommentId data-info=other></span>") + row("")
        val doc = page(list(bad + row("3",info="<span class=ip>(127.1)</span>"),4),signal="")
        val evidence = MobileEvidence(doc,key)
        val rows = reader.comments(doc,evidence) { error("one page") }
        assertFalse(evidence.anonymous)
        assertEquals(3,evidence.skippedComments)
        assertEquals(1,rows.length())
        assertEquals("3",rows.getJSONObject(0).getString("no"))
        val app = MobileSnapshotLayout.forApp(evidence.save(null))
        assertEquals("본문",app.select(".write_div").text())
        assertEquals(1,app.select("li.ub-content").size)
    }

    @Test fun anonymousModeStillRejectsIncompletePagesAndConflictingCopies() {
        val doc = page(list(row("1"),2,end=2))
        val evidence = MobileEvidence(doc,key)
        assertTrue(runCatching { reader.comments(doc,evidence) { Jsoup.parse(list(row("2"),3,2,2)) } }.isFailure)
        val denied = ScanDenied(ScanStep.COMMENTS,key,429,false,0L)
        assertSame(denied,runCatching { reader.comments(doc,evidence) { throw denied } }.exceptionOrNull())
        val rows = reader.comments(doc,evidence) {
            Jsoup.parse(list(row("1").replace("익명","") + row("2"),2,2,2))
        }
        assertEquals("2",rows.getJSONObject(0).getString("no"))
        assertEquals(1,evidence.skippedComments)
    }

    @Test fun anonymousCannotBeTargetedByIdentity() {
        val anon = ScanWriter.of("", "")
        assertTrue(anon.inAudience(false))
        assertFalse(anon.inAudience(true))
        assertFalse(anon.inAudience(false,true))
        assertTrue(anon.needsHold(true,false))
        assertTrue(anon.needsHold(false,true))
        assertFalse(anon.needsHold(false,false))
        assertTrue(ScanWriter.of("","127.1").inAudience(true))
        assertFalse(ScanWriter.of("id","id").needsHold(true,true))
    }

    @Test fun retryIsBoundedAndNewInformationResetsIt() {
        var time = 0L
        val waits = FailedReadBackoff { time }
        val row = ScanRow("글", 1, "익명")
        for(ms in listOf(120000L,240000L,480000L,900000L,900000L)) {
            waits.failed(key,row)
            time += ms-1
            assertTrue(waits.waiting(key,row))
            assertFalse(waits.waiting(key.copy(gallId="other"),row))
            time++
            assertFalse(waits.waiting(key,row))
        }
        for(change in listOf(row.copy(count=2),row.copy(title="변경"),row.copy(author="다른 작성자"))) {
            waits.failed(key,row)
            assertFalse(waits.waiting(key,change))
            assertFalse(waits.waiting(key,row))
        }
        waits.failed(key,row)
        waits.success(key)
        assertFalse(waits.waiting(key,row))
        val access = ScanAccess(MemoryPreferences())
        access.startCycle("A")
        access.failedReads.failed(key,row)
        access.startCycle("A")
        assertTrue(access.failedReads.waiting(key,row))
        access.startCycle("B")
        assertFalse(access.failedReads.waiting(key,row))
    }

    @Test fun sharedReadBudgetRecoversAndReleasesCancelledWaiters() {
        var time = 0L
        var multiple = false
        val pacer = SharedScanPacer({multiple},{time},{ time += it; check(time < 310000L) })
        repeat(2) { pacer.awaitSlot {} }
        assertEquals(0L,time)
        multiple=true
        pacer.awaitSlot {}
        assertEquals(1000L,time)
        pacer.rateLimited()
        multiple=false
        assertTrue(runCatching { pacer.awaitSlot { if(time>=1200L) throw CancellationException() } }.exceptionOrNull() is CancellationException)
        pacer.awaitSlot {}
        assertEquals(4000L,time)
        time = 301000L
        repeat(2) { pacer.awaitSlot {} }
        assertEquals(301000L,time)
    }
}
