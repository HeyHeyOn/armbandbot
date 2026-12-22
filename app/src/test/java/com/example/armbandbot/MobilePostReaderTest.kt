package com.heyheyon.armbandbot

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class MobilePostReaderTest {
    private val key = PostKey("M", "lab", "42")
    private val reader = MobilePostReader
    private fun page(body: String = "본문", details: String = "", badge: String = "", id: String = "lab") =
        Jsoup.parse("""<meta name="csrf-token" content="secret"><input id=id value="$id"><input id=no value=42>
            <input id=subject value="[원제] 글"><div class=gallview-tit-box><span class=tit>[일반] [원제] 글 $badge</span>
            <ul class=ginfo2><li><div class=ginfo-area><button class=nick>작성자</button><a href="/gallog/writer">아이콘</a></div></li>
            <li>2026.12.22 19:34</li></ul></div><div class=gall-thum-btm-inner><ul class=ginfo2><li>조회수 87</li></ul>
            <div class=thum-txtin><div class=adv-groupno>숨은광고</div>$body</div></div>
            <div id=comment_box><div class=all-comment-tit><span class=ct>[0]</span></div>$details</div>""")
    private fun row(n: Int, reply: Boolean = false, memo: String = "내용$n") =
        """<li no="$n" class="${if(reply) "comment-add" else "comment"}"><div class=ginfo-area>
        <button class=nick>닉<span class=nicknum>1</span></button>
        ${if (reply) "<span class='ip blockCommentIp'>(127.1)</span>" else "<a href='/gallog/name'><span class='sp-nick new'></span><span class=blockCommentId data-info=name></span></a>"}
        </div><p class=txt>$memo</p><span class=date>12.22 19:35<em>수정</em></span></li>"""
    private fun list(p: Int, total: Int, rows: String, pages: Int = 1) =
        """<ul class=all-comment-lst><input id=cpage value=$p><input id=reple_totalCnt value=$total>$rows</ul>
            <div class=paging><span class=pgnum><strong>$p</strong>/$pages</span></div>"""

    @Test fun mobileAddressAndPageIdentityAreBound() {
        assertEquals("https://m.dcinside.com/board/lab/42", reader.url(key))
        val mini = key.copy(gallType="MI")
        assertEquals("https://m.dcinside.com/mini/lab/42", reader.url(mini))
        assertEquals("MI", DcinsidePostUrls.parsePostLocator(reader.url(mini))!!.gallType)
        assertTrue(runCatching { reader.url(key.copy(gallId="../x")) }.isFailure)
        assertTrue(runCatching { reader.article(page(), mini) }.isFailure)
        assertTrue(runCatching { reader.article(page(), key.copy(postNo="3")) }.isFailure)
        assertTrue(runCatching { reader.article(Jsoup.parse("error"), key) }.isFailure)
        assertEquals("[원제] 글", reader.article(page(id="mi\$lab"), mini).select(".title_subject").text())
    }
    @Test fun emptyOnlyWhenConfirmed() {
        assertEquals(0, reader.comments(page()) { error("unexpected") }.length())
        assertTrue(runCatching { reader.comments(page().also { it.selectFirst(".ct")!!.text("[1]") }) { error("missing") } }.isFailure)
        assertTrue(runCatching { reader.comments(Jsoup.parse("error")) { error("missing") } }.isFailure)
    }
    @Test fun multiplePagesIncludeRepliesAndDeduplicateByNumber() {
        val calls = mutableListOf<Int>()
        val rows = reader.comments(page(details=list(1,4,row(1)+row(2,true),3))) { n ->
            calls += n
            Jsoup.parse(if (n==2) list(2,4,row(2,true,"수정됨")+row(3),3) else list(3,4,row(4,true),3))
        }
        assertEquals(listOf(2,3), calls)
        assertEquals(4, rows.length())
        val first = rows.getJSONObject(0)
        assertEquals("name",first.getString("user_id"))
        assertEquals("닉",first.getString("name"))
        assertTrue(first.getString("gallog_icon").contains("newnik.gif"))
        val r = rows.getJSONObject(1)
        assertEquals("수정됨",r.getString("memo"))
        assertEquals("127.1",r.getString("ip"))
        assertEquals(1,r.getInt("depth"))
        assertEquals("12.22 19:35", r.getString("reg_date"))
    }
    @Test fun partialRepeatedAndChangingPagesFailClosed() {
        val first=page(details=list(1,3,row(1),2))
        listOf("",list(1,3,row(2),2),list(2,3,row(1),2),list(2,4,row(2)+row(3),2),
            list(2,3,row(2),2),list(2,3,row(2).replace("data-info=name","data-info=other")+row(3),2))
            .forEach { html -> assertTrue(runCatching { reader.comments(first) { Jsoup.parse(html) } }.isFailure) }
        val denied = ScanDenied(ScanStep.COMMENTS,key,429,false,9000)
        assertSame(denied,runCatching { reader.comments(first) { throw denied } }.exceptionOrNull())
    }
    @Test fun snapshotRoundTripAndLegacyFile() {
        val doc=page("본문<img src='placeholder' data-original='https://dcimg1.dcinside.com/test.jpg' alt='사진'>",
            list(1,2,row(6)+row(7,true,"<a class=mention>@닉</a>답글<br>둘째줄")))
        val live=reader.article(doc,key)
        val rows=reader.comments(doc){error("no other pages")}
        assertEquals("본문",live.select(".write_div").text())
        val saved=renderSnapshotDocument(live,rows,"7",null)
        assertFalse(saved.html().contains("secret"))
        assertFalse(saved.html().contains("placeholder"))
        assertTrue(live.select(".view_comment").isEmpty())
        val file=File.createTempFile("mobile-test",".html")
        try {
            file.writeText(saved.html())
            val data=parseSnapshot(file.path)
            assertEquals("[원제] 글",data.title)
            assertEquals("작성자(writer)",data.author)
            assertEquals("2026.12.22 19:34",data.date)
            assertEquals("87",data.viewCount)
            assertTrue(data.bodyElements.any{it is BodyElement.ImageElement && it.url.endsWith("test.jpg")})
            assertEquals(2,data.comments.size)
            assertFalse(data.comments.first().isBlocked)
            assertTrue(data.comments.last().isBlocked && data.comments.last().isReply)
            assertEquals(0,data.comments.last().parentIndex)
            assertTrue(data.comments.last().content.contains("답글"))
            file.writeText("<span class=title_subject>예전 글</span><div class=write_div>옛 본문</div>")
            assertEquals("예전 글",parseSnapshot(file.path).title)
        }finally { file.delete() }
    }
    @Test fun embeddedCardIsSeparateFromOuterPostAndInert() {
        val src="https://m.dcinside.com/board/lab/72"
        val html="""바깥<div class=crosspost-view><div class=gallview-tit-box><span class=tit data-href="$src">원갤</span><button class=nick>원작성자</button></div>
            <div class=gallview-tit-box data-href="$src"><span class=tit>원제목</span></div><div class=thum-txtin>원문<script>ignored()</script></div></div>"""
        val doc=page(html,badge="<span class=badge>(펌)</span>")
        val article=reader.article(doc,key)
        assertEquals("바깥",article.select(".write_div").text())
        val card=checkNotNull(reader.crosspost(doc,key))
        val resolved=PumSourceResolver(PumHttpClient {error("no remote request")}).resolveMobileCard(card)
        assertEquals("원문",resolved.bodyText)
        val saved=renderSnapshotDocument(article,null,null,resolved)
        val preview=parseSnapshotPumPreview(saved.selectFirst("#pum_container"))
        assertEquals("원제목",preview?.title)
        assertEquals("원문",preview?.previewText)
        assertEquals("원작성자",preview?.author)
        assertNull(reader.crosspost(page(html.replace("m.dcinside.com","example.org"),badge="<span class=badge>(펌)</span>"),key))
    }
}
