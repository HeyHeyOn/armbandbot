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

    @Test fun dashboardCountsStickerElementsNotRepeatedSourceAttributes() {
        val url = "https://dcimg5.dcinside.com/dccon.php?no=SAME"
        for (attr in listOf("data-src", "data-original")) {
            val image = """<img class="written_dccon lazy" $attr="$url" alt="콘">"""
            val element = Jsoup.parseBodyFragment(row(5, memo = image + image)).selectFirst("li")!!
            val saved = reader.comment(element, "5")!!.getString("memo")
            assertEquals(url, Jsoup.parseBodyFragment(saved).selectFirst("img")!!.attr("src"))
            assertEquals(listOf("SAME", "SAME"), DcconFilter.dashboardDcconPreviewItems(saved).map { it.token })
            assertEquals(listOf("SAME"), DcconFilter.extractDcconRefs(saved).map { it.token })
        }
    }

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
    @Test fun mobileMediaSurviveSavingAndReopeningTogether() {
        val image="https://dcimg1.dcinside.com/dccon.php?no=gif123456789"
        val movie="https://m.dcinside.com/movie/player?no=7&amp;mobile=M&amp;gid=lab"
        val html="""앞<img class="written_dccon lazy" src="loading" data-original="loading" data-gif="$image"
            data-mp4="https://dcimg1.dcinside.com/dccon.php?no=mp4123456789" onerror="leak()">
            <div class="written_dccon txtdccon cbg_ab12fe"><p class=ctxt_ffffff>문구</p></div>
            <iframe src="https://m.dcinside.com/voice/player?vr=testAudio"></iframe>뒤"""
        val source=page(html+"<iframe src='$movie'></iframe>",list(1,1,row(1,memo=html)
            .replace("<p class=txt>","<div class=txt>").replace("뒤</p>","뒤</div>")))
        source.head().appendElement("link").attr("rel","stylesheet")
            .attr("href","https://nstatic.dcinside.com/dc/m/css/common.css")
        val article=reader.article(source,key)
        assertTrue(DcMediaDetection.hasAttachedMovie(article))
        val evidence=MobileEvidence(source,key)
        reader.comments(source,evidence){error("extra")}
        val saved=evidence.save("1")
        assertEquals(2,saved.select("img[src*='gif123456789']").size)
        assertEquals(2,saved.select("a.ab-play[data-kind=voice]").size)
        assertFalse(saved.html().contains("loading"))
        assertFalse(saved.html().contains("secret"))
        assertTrue(saved.select("iframe,script,[onerror],input,form").isEmpty())
        val display=Jsoup.parse(MobileSnapshotLayout.forViewer(saved.html()))
        assertEquals(1,display.select("body .gallview-tit-box").size)
        assertEquals(1,display.select(".all-comment-lst .txtdccon").size)
        assertTrue(display.select("script,iframe").isEmpty())
        assertEquals(1, display.select("link[rel=stylesheet]").size)
        assertEquals(3,display.select("a.ab-play[href]").size)
        val file=File.createTempFile("media-test",".html")
        try {
            file.writeText(saved.html())
            val data=parseSnapshot(file.path)
            val c=data.comments.single()
            assertTrue(c.isBlocked && c.content.contains("앞") && c.content.contains("뒤"))
            for(items in listOf(data.bodyElements,c.attachments)) {
                assertEquals(image,items.filterIsInstance<BodyElement.ImageElement>().single().url)
                val text=items.filterIsInstance<BodyElement.TextSticker>().single()
                assertEquals("ab12fe",text.background)
                assertEquals("문구",text.text)
                assertTrue(items.filterIsInstance<BodyElement.Clip>().single().audio)
            }
            assertEquals(1,data.bodyElements.filterIsInstance<BodyElement.DcMovieElement>().size)
        } finally { file.delete() }
    }
    @Test fun onlyNativeMediaAndTrustedPlayersAreAccepted() {
        assertNull(SnapshotMedia.stream("https://vr.dcinside.com.example.org/viewvoice.php?id=a"))
        assertNull(SnapshotMedia.stream("file:///viewvoice.php"))
        assertNull(SnapshotMedia.voiceUrl("https://m.dcinside.com/voice/player?vr=x&target=y"))
        assertNull(DcMediaDetection.canonicalMovieUrl("https://m.dcinside.com/movie/player?no=0"))
        assertNull(DcMediaDetection.canonicalMovieUrl("https://m.dcinside.com/movie/player?no=2&next=a"))
        assertTrue(SnapshotMedia.voicePlayers("voice/player").isEmpty())
        val video=Jsoup.parseBodyFragment("<video><source src='https://dcm1.dcinside.co.kr/viewmovie.php?no=x'></video>")
        assertEquals(false,SnapshotMedia.clip(video.selectFirst("video")!!)?.audio)
        val audio=Jsoup.parseBodyFragment("<audio src='https://vr.dcinside.com/viewvoice.php?no=x'></audio>")
        assertEquals(true,SnapshotMedia.clip(audio.selectFirst("audio")!!)?.audio)
    }
    @Test fun rawPageKeepsNativeBadgesAndIpAcrossCommentPagesWithoutInventingMissingData() {
        val source=page("원문",list(1,2,row(1),2))
        source.selectFirst(".gallview-tit-box .ginfo-area a")!!.html("<span class='sp-nick fix'></span>")
        source.selectFirst(".gallview-tit-box .nick")!!.attr("onclick","private()")
        source.body().append("<div class=user-menu>private</div><input name=token value=secret>")
        val evidence=MobileEvidence(source,key)
        reader.comments(source,evidence){Jsoup.parse(list(2,2,row(2,true),2))}
        val raw=evidence.save("2")
        assertEquals(1,raw.select(".gallview-tit-box button.nick + a .sp-nick.fix").size)
        assertEquals(1,raw.select("#comment_box .comment .sp-nick.new").size)
        assertEquals("(127.1)",raw.select(".comment-add .ginfo-area .ip").text())
        assertTrue(raw.select(".ab-bar,.ab-mobile,.write_div,.gall_writer,input,script,[onclick]").isEmpty())
        assertFalse(raw.html().contains("private"))
        assertFalse(raw.html().contains("secret"))
        assertTrue(source.select("[onclick]").isNotEmpty())
        assertEquals(2,MobileSnapshotLayout.forApp(raw.clone()).select(".cmt_txtbox").size)
        val old=MobileSnapshotLayout.forViewer("<div class=write_div>이전 파일</div>")
        assertFalse(old.contains("sp-nick"))
    }
    @Test fun spamAndCommentTextComeOnlyFromThePostAndReply() {
        val source=page("아주 긴 반복 게시물 본문입니다",list(1,1,row(7,true,"<a class=mention>@다른사람</a>댓글내용")))
        val article=reader.article(source,key)
        val body=article.select(".write_div").text()
        val first=RepeatSpamPost(key,"uid:writer",1L,"제목",body)
        assertTrue(RepeatSpamText.matches(first,first.copy(title="다른제목",body="아주 긴 반복 게시물 본문입니다"),100,8))
        assertFalse(body.contains("숨은광고"))
        assertEquals("댓글내용",CommentModerationText.extract(reader.comments(source){error("extra")}.getJSONObject(0).getString("memo")))
    }
    @Test fun voiceOutsideMemoAndDuplicateCopyControlAreReadOnce() {
        val voice = "<iframe src='https://m.dcinside.com/voice/player?vr=testAudio'></iframe>"
        val r = row(3).replace("</li>",voice+"<button vr_copy=testAudio>복사</button></li>")
        val memo=reader.comments(page(details=list(1,1,r))){error("extra")}.getJSONObject(0).getString("memo")
        assertEquals("내용3",CommentModerationText.extract(memo))
        assertEquals(1,SnapshotMedia.voicePlayers(memo).size)
    }

    @Test fun deletedSlotsDoNotHideLiveRepliesOrBecomeTargets() {
        val gone = "<li class=comment><div class=delted>해당 댓글은 삭제되었습니다.</div></li>"
        for ((visible,deleted) in listOf(33 to 2,37 to 7)) {
            val byPoster = gone.replace("해당 댓글은 삭제되었습니다.", "이 댓글은 게시물 작성자가 삭제하였습니다.")
            val slots = if (deleted == 2) byPoster.repeat(2) else gone + byPoster.repeat(deleted-1)
            val first = page(details=list(1,visible+deleted,slots+(1..visible).joinToString("") { row(it, true) }))
            first.selectFirst(".ct")!!.text("[$visible]")
            val evidence = MobileEvidence(first,key)
            val comments = reader.comments(first,evidence) { error("unexpected") }
            assertEquals(visible,comments.length())
            assertEquals(visible.toString(),comments.getJSONObject(visible-1).getString("no"))
            assertEquals(deleted,evidence.save(null).select("li.comment > .delted").size)
        }
    }

    @Test fun shortenedNickOnlyForMatchingRegisteredAccountAndExactPrefix() {
        val writer = reader.article(page(),key).selectFirst(".gall_writer")!!
        writer.attr("data-nick","가나다라마바사..")
        for (full in listOf("가나다라마바사아","가나다라마바사아자","가나다라마바사아자차카타파하123"))
            assertTrue(reader.matchesWriter(writer,"writer","writer",full))
        for (full in listOf("가나다라마바사","가나다라마바차아","가나다라"))
            assertFalse(reader.matchesWriter(writer,"writer","writer",full))
        assertFalse(reader.matchesWriter(writer,"other","other","가나다라마바사아"))
        writer.attr("data-nick","가나..")
        assertFalse(reader.matchesWriter(writer,"writer","writer","가나다라마바사아"))
        writer.attr("data-uid","").attr("data-ip","127.0").attr("data-nick","가나다라마바사..")
        assertFalse(reader.matchesWriter(writer,"","127.0","가나다라마바사아"))
        assertFalse(reader.matchesWriter(writer,"","128.0","가나다라마바사.."))
        assertTrue(reader.matchesWriter(writer,"","127.0","가나다라마바사.."))
    }

    @Test fun entirelyDeletedPageCanPrecedeLivePageButBrokenRowsStillFail() {
        val gone = "<li class=comment><div class=delted>해당 댓글은 삭제되었습니다.</div></li>"
        val first = page(details=list(1,3,gone.repeat(2),2))
        first.selectFirst(".ct")!!.text("[1]")
        val evidence = MobileEvidence(first,key)
        val replies = reader.comments(first,evidence) { Jsoup.parse(list(2,3,row(5,true),2)) }
        assertEquals(1,replies.length())
        assertEquals("5",replies.getJSONObject(0).getString("no"))
        assertEquals(2,evidence.save(null).select(".delted").size)
        assertEquals(0,reader.comments(page(details=list(1,2,gone.repeat(2)))) { error("extra") }.length())
        for (invalid in listOf(gone.replace("delted","txt"), gone.replace("해당","다른"),
                gone.replace("class=comment","class=comment no=X"), row(1).replace("no=\"1\"",""))) {
            assertThrows(IllegalStateException::class.java) { reader.comments(page(details=list(1,1,invalid))) { error("extra") } }
        }
        assertThrows(IllegalStateException::class.java) { reader.comments(page(details=list(1,2,gone+row(2)))) { error("extra") } }
    }

    @Test fun identicalGeneralEvidenceIsReusedAndChangedContentAndMissingFilesAreSaved() {
        val root = java.nio.file.Files.createTempDirectory("scan").toFile()
        try {
            val dir = snapshotDirectoryForScope(root,"test","test")
            val initial = File(dir,"lab_42_initial.html")
            val latest = File(dir,"lab_42_latest.html")
            fun save(body:String, memo:String, no:Int=1, views:Int=87):String {
                val first = page(body,list(1,1,row(no,memo=memo)))
                first.selectFirst(".gall-thum-btm-inner .ginfo2 li")!!.text("조회수 $views")
                val evidence = MobileEvidence(first,key)
                reader.comments(first,evidence) { error("unexpected") }
                return saveGeneralSnapshotPreservingExistingInitial(initial,latest,initial.path,
                    evidence.save(null).html(), listOf(root),relocateToRequestedDirectory=true)
            }
            save("내용","원댓글")
            val old = initial.readBytes()
            save("내용","원댓글",views=88)
            assertFalse(latest.exists())
            save("내용","수정")
            assertTrue(latest.readText().contains("수정"))
            assertTrue(latest.setLastModified(123000))
            save("내용","수정")
            assertEquals(123000,latest.lastModified())
            save("내용","수정",no=2)
            assertNotEquals(123000L,latest.lastModified())
            save("본문수정","수정",no=2)
            assertTrue(latest.readText().contains("본문수정"))
            assertArrayEquals(old,initial.readBytes())
            assertTrue(latest.delete())
            save("본문수정","수정",no=2)
            assertTrue(latest.isFile)
        } finally { root.deleteRecursively() }
    }
}
