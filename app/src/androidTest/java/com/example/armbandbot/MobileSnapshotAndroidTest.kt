package com.heyheyon.armbandbot

import androidx.test.platform.app.InstrumentationRegistry
import org.jsoup.Jsoup
import org.junit.Test
import org.junit.Assert.*
import java.io.File

class MobileSnapshotAndroidTest {
    @Test fun initialLatestAndBlockedFilesReopenInViewer() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(ctx.cacheDir, "mobile-fixture-" + System.nanoTime())
        check(dir.mkdir())
        try {
            val first = Jsoup.parse("""<input id=id value=lab><input id=no value=50><input id=subject value=제목>
                <div class=gallview-tit-box><span class=tit>[테스트] 제목</span>
                <div class=ginfo-area><button class=nick>작성자</button><span>(127.1)</span></div></div>
                <div class=thum-txtin>본문<img src=loading data-original="https://dcimg1.dcinside.com/test.jpg"></div>
                <div id=comment_box><ul class=all-comment-lst><input id=cpage value=1><input id=reple_totalCnt value=2>
                <li class=comment no=31><div class=ginfo-area><button class=nick>닉</button><a href=/gallog/test></a></div>
                <p class=txt>댓글</p></li><li class=comment-add no=32><div class=ginfo-area><button class=nick>닉</button>
                <span class=ip>(127.2)</span></div><p class=txt>답글</p></li></ul></div>""")
            val doc = MobilePostReader.article(first, PostKey("M","lab","50"))
            val evidence = MobileEvidence(first,PostKey("M","lab","50"))
            val comments = MobilePostReader.comments(first,evidence) { error("unexpected request") }
            val initial = File(dir, "lab_50_initial.html")
            val latest = File(dir, "lab_50_latest.html")
            val blocked = File(dir, "lab_50_blocked_123.html")
            fun render(id: String?) = evidence.save(id).html()
            initial.writeText(render(null))
            blocked.writeText(render("32"))
            comments.remove(1)
            latest.writeText(renderSnapshotDocument(doc, comments, null, null).html())
            val previous = parseSnapshot(initial.path)
            assertEquals("제목", previous.title)
            assertEquals("작성자(127.1)",previous.author)
            assertTrue(previous.bodyElements.any { it is BodyElement.ImageElement && it.url.endsWith("test.jpg") })
            assertEquals(2, previous.comments.size)
            assertTrue(previous.comments.none { it.isBlocked })
            assertEquals("댓글",parseSnapshot(latest.path).comments.single().content)
            val reply = parseSnapshot(blocked.path).comments.last()
            assertTrue(reply.isReply && reply.isBlocked)
            assertEquals(0,reply.parentIndex)
            assertEquals("답글",reply.content)
        } finally { dir.deleteRecursively() }
    }
}
