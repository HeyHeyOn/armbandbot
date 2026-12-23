package com.heyheyon.armbandbot

import androidx.test.platform.app.InstrumentationRegistry
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ScanRecoveryAndroidTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val key = PostKey("M","lab","42")

    @Test fun recoverRateLimitOnlyAfterConfirmedCycle() {
        val prefs = context.scanAccessPrefs("recovery_fixture")
        prefs.edit().clear().commit()
        try {
            val e = ScanDenied(ScanStep.DETAIL,key,429,false,0)
            val state = ScanAccess(prefs)
            assertEquals(60000L,state.denied(e,0,0))
            assertTrue(state.success(ScanStep.DETAIL,key))
            val next = ScanAccess(prefs)
            assertEquals(120000L,next.denied(e,61000,0))
            assertEquals(5000L,next.postDelayFloorMs)
            assertEquals(listOf(2,1,3),resumeScanRows(listOf(3,2,1),"2") { it.toString() })
            next.startCycle()
            next.listConfirmed()
            assertTrue(next.success(ScanStep.DETAIL,key))
            next.completed(key,"글",1,"작성자")
            assertTrue(next.alreadyCompleted(key,"글",1,"작성자"))
            assertFalse(next.alreadyCompleted(key,"글",2,"작성자"))
            next.finishLists()
            assertEquals(0L,next.postDelayFloorMs)
            next.startCycle()
            assertFalse(next.alreadyCompleted(key,"글",1,"작성자"))
        } finally { prefs.edit().clear().commit() }
    }

    @Test fun truncatedAuthorAndDeletedSlotsRetainOnlyRealTargetsAndStableFiles() {
        val root = File(context.cacheDir,"scan-test-" + System.nanoTime()).apply { check(mkdirs()) }
        try {
            val dir = snapshotDirectoryForScope(root,"fixture","fixture")
            val initial = File(dir,"lab_42_initial.html")
            val latest = File(dir,"lab_42_latest.html")
            fun visit(memo:String) {
                val page = Jsoup.parse("""<input id=id value=lab><input id=no value=42>
                    <div class=gallview-tit-box><span class=tit>제목</span><div class=ginfo-area>
                    <button class=nick>가나다라마바사..</button><a href=/gallog/fixture></a></div></div>
                    <div class=thum-txtin>본문</div><div id=comment_box>
                    <div class=all-comment-tit><span class=ct>[1]</span></div>
                    <ul class=all-comment-lst><input id=cpage value=1><input id=reple_totalCnt value=2>
                    <li class=comment><div class=delted>해당 댓글은 삭제되었습니다.</div></li>
                    <li class=comment-add no=33><div class=ginfo-area><button class=nick>닉</button>
                    <span>(127.1)</span></div><p class=txt>$memo</p></li></ul></div>""")
                val writer = MobilePostReader.article(page,key).selectFirst(".gall_writer")!!
                assertTrue(MobilePostReader.matchesWriter(writer,"fixture","fixture","가나다라마바사아"))
                assertFalse(MobilePostReader.matchesWriter(writer,"different","different","가나다라마바사아"))
                val evidence = MobileEvidence(page,key)
                val rows = MobilePostReader.comments(page,evidence) { error("extra") }
                assertEquals(1,rows.length())
                assertEquals("33",rows.getJSONObject(0).getString("no"))
                saveGeneralSnapshotPreservingExistingInitial(initial,latest,initial.path,evidence.save(null).html(),
                    listOf(root),relocateToRequestedDirectory=true)
            }
            visit("답글")
            visit("답글")
            assertFalse(latest.exists())
            assertEquals("답글",parseSnapshot(initial.path).comments.single().content)
            assertTrue(initial.readText().contains("해당 댓글은 삭제되었습니다."))
            visit("수정")
            assertEquals("수정",parseSnapshot(latest.path).comments.single().content)
            assertEquals("답글",parseSnapshot(initial.path).comments.single().content)
        } finally { root.deleteRecursively() }
    }
}
