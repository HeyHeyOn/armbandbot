package com.heyheyon.armbandbot

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Connection
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Only the normalized article and comment data escape a single read. No login form or CSRF state is archived. */
internal data class MobilePost(val document: Document, val comments: JSONArray, val crosspost: MobileCard? = null, val evidence: MobileEvidence? = null)

internal data class MobileCard(
    val key: PostKey, val title: String, val author: String, val gallery: String, val body: Element,
)

internal object MobilePostReader {
    private const val ORIGIN = "https://m.dcinside.com"
    private const val UA = "Mozilla/5.0 (Linux; Android 15; Mobile)"
    private val galleryId = Regex("[a-zA-Z0-9_-]+")
    private val number = Regex("[1-9][0-9]*")
    private val navigation = Regex("""(\d+)\s*/\s*(\d+)""")
    private val deletedMessages = setOf(
        "해당 댓글은 삭제되었습니다.", "이 댓글은 게시물 작성자가 삭제하였습니다.",
        "이 댓글은 관리자가 삭제하였습니다.", "이 댓글은 작성자가 삭제하였습니다.",
    )
    private val headPrefix = Regex("""^\[[^\]]+\]\s+""")
    private val anonymousIp = Regex("""\(([0-9a-fA-F.:*]+)\)""")

    fun url(key: PostKey): String {
        require(galleryId.matches(key.gallId) && number.matches(key.postNo))
        val section = if (key.gallType == "MI") "mini" else "board"
        return "$ORIGIN/$section/${key.gallId}/${key.postNo}"
    }

    private fun wireId(key: PostKey) = if (key.gallType == "MI") "mi$${key.gallId}" else key.gallId

    fun read(
        key: PostKey, cookie: String, includeComments: Boolean = true,
        beforeRequest: () -> Unit,
    ): MobilePost {
        val url = url(key)
        val session = Jsoup.newSession().userAgent(UA).followRedirects(false).timeout(15_000)
            .maxBodySize(8 * 1024 * 1024)
        if (cookie.isNotBlank()) session.header("Cookie", cookie)
        fun fetch(request: Connection, step: ScanStep): Document {
            val response = scanResponse(request, step, key, beforeRequest)
            if (response.statusCode() != 200) {
                response.bodyStream().close()
                error("모바일 ${step.label} 응답 확인 실패 (${response.statusCode()})")
            }
            return response.parse()
        }
        val first = fetch(session.newRequest().url(url), ScanStep.DETAIL)
        val card = crosspost(first, key)
        val article = article(first, key)
        if (!includeComments) return MobilePost(article, JSONArray(), card)
        val evidence = MobileEvidence(first, key)
        val comments = comments(first, evidence) { page ->
            val token = first.select("meta[name=csrf-token]").attr("content")
            check(token.isNotEmpty()) { "모바일 댓글 요청 정보 누락" }
            val request = session.newRequest().url("$ORIGIN/ajax/response-comment")
                .header("Referer", url).header("Origin", ORIGIN)
                .header("X-Requested-With", "XMLHttpRequest").header("X-CSRF-TOKEN", token)
                .data("id", wireId(key)).data("no", key.postNo).data("cpage", page.toString())
                .data("managerskill", first.select("input#managerskill").attr("value"))
                .data("csort", first.select("input#csort").attr("value")).data("permission_pw", "")
                .method(Connection.Method.POST)
            fetch(request, ScanStep.COMMENTS)
        }
        return MobilePost(article, comments, card, evidence)
    }

    // Bind the site flag to the same trusted metadata block as the gallery and post.
    // A nickname, a blank IP, or an input embedded in a post must never enable this mode.
    internal fun isAnonymousMini(page: Document, key: PostKey): Boolean {
        if (key.gallType != "MI") return false
        val id = page.select("input#id").singleOrNull() ?: return false
        val no = page.select("input#no").singleOrNull() ?: return false
        val flag = page.select("input#anonymous").singleOrNull() ?: return false
        return id.attr("value") == wireId(key) && no.attr("value") == key.postNo &&
            flag.parent() === id.parent() && flag.parent() === no.parent() &&
            flag.closest(".thum-txtin, #comment_box, .crosspost-view, form") == null &&
            flag.attr("type") == "hidden" && flag.attr("name") == "anonymous" && flag.attr("value") == "1"
    }

    private data class Writer(val nick: String, val uid: String, val ip: String)

    private fun writer(area: Element): Writer {
        val nick = area.selectFirst(".nick")?.clone()?.also { it.select(".nicknum, .nickmark, .blind").remove() }?.text()?.trim().orEmpty()
        val link = area.select("a[href^=/gallog/]").attr("href").removePrefix("/gallog/").trimEnd('/')
        val code = area.select(".blockCommentId").attr("data-info").trim()
        check(link.isBlank() || code.isBlank() || link == code) { "모바일 작성자 정보 불일치" }
        val ip = area.children().asSequence().filter { it.tagName() == "span" }
            .mapNotNull { anonymousIp.matchEntire(it.text().trim())?.groupValues?.get(1) }.firstOrNull().orEmpty()
        return Writer(nick, code.ifBlank { link }, ip)
    }

    // DC truncates long registered names after seven characters. Never use a prefix as identity.
    internal fun matchesWriter(writer: Element, uid: String, author: String, nick: String): Boolean {
        val mobileUid = writer.attr("data-uid")
        if (mobileUid != uid || mobileUid.ifEmpty { writer.attr("data-ip") } != author) return false
        if (author.isBlank() && writer.attr("data-anonymous") != "1") return false
        val shown = writer.attr("data-nick")
        if (shown == nick) return true
        if (uid.isBlank() || !shown.endsWith("..")) return false
        val prefix = shown.dropLast(2)
        return prefix.codePointCount(0, prefix.length) == 7 && nick.length > prefix.length && nick.startsWith(prefix)
    }

    private fun normalizeMedia(root: Element) {
        SnapshotMedia.normalize(root)
    }

    // The mobile site embeds the original in the page. Never treat the nested author as the poster
    // and never issue a credentialed request to a URL supplied by the article.
    internal fun crosspost(page: Document, outer: PostKey): MobileCard? {
        val card = page.select(".thum-txtin > .crosspost-view").singleOrNull() ?: return null
        val badge = page.selectFirst(".gallview-tit-box .tit .badge")?.text()
        if (badge != "(펌)") return null
        val urls = card.select("[data-href]").map { it.attr("data-href") }.distinct()
        val raw = urls.singleOrNull() ?: return null
        if (!raw.matches(Regex("""https://m\.dcinside\.com/(?:board|mini)/[A-Za-z0-9_-]+/[1-9][0-9]*"""))) return null
        val locator = DcinsidePostUrls.parsePostLocator(raw) ?: return null
        val key = PostKey(locator.gallType, locator.gallId, locator.postNo)
        if (key.gallId == outer.gallId && key.postNo == outer.postNo) return null
        val body = card.select(".thum-txtin").singleOrNull()?.clone() ?: return null
        body.select("script, template, .adv-groupno, form, input").remove()
        normalizeMedia(body)
        return MobileCard(key, card.select(".gallview-tit-box[data-href] > .tit").text(),
            card.select(".nick").text(), card.selectFirst(".tit[data-href]")?.ownText().orEmpty(), body)
    }

    /** Keep the existing filter, snapshot renderer and historical file format on the same DOM contract. */
    internal fun article(page: Document, key: PostKey): Document {
        check(page.select("input#id").singleOrNull()?.attr("value") == wireId(key) &&
            page.select("input#no").singleOrNull()?.attr("value") == key.postNo) { "모바일 갤러리 또는 글 번호 불일치" }
        val header = checkNotNull(page.select(".gallview-tit-box").singleOrNull { it.closest(".thum-txtin") == null }) { "모바일 제목 영역 누락" }
        val title = checkNotNull(header.selectFirst(".tit")).text().trim()
        val area = checkNotNull(header.selectFirst(".ginfo-area"))
        val author = writer(area)
        val body = checkNotNull(page.select(".thum-txtin").singleOrNull { it.closest(".crosspost-view") == null }) { "모바일 본문 누락" }.clone()
        check(title.isNotBlank() && author.nick.isNotBlank()) { "모바일 제목 또는 작성자 누락" }
        body.select(".crosspost-view, .adv-groupno, .adv-group, .adv-groupin, #auto_picture_area, template, .dcads_native, noscript, form, input").remove()
        normalizeMedia(body)
        val doc = Document.createShell(DcinsidePostUrls.canonicalDetailUrl(key))
        doc.outputSettings().prettyPrint(false)
        val container = doc.body().appendElement("div").attr("id", "container")
        val head = container.appendElement("div").addClass("gallview_head")
        val h = head.appendElement("h3").addClass("title")
        val subject = page.select("input#subject").singleOrNull()?.attr("value")?.trim().orEmpty()
        val clean = subject.ifBlank { title.replaceFirst(headPrefix, "").ifBlank { title } }
        if (header.select(".tit .badge").text() == "(펌)") h.appendElement("span").addClass("font_blue009").text("(펌)")
        h.appendElement("span").addClass("title_subject").text(clean)
        val writer = head.appendElement("span").addClass("gall_writer").attr("data-nick", author.nick)
            .attr("data-uid", author.uid).attr("data-ip", author.ip).text(author.nick)
        if (isAnonymousMini(page, key)) writer.attr("data-anonymous", "1")
        val date = header.select(".ginfo2 > li").getOrNull(1)?.text().orEmpty()
        head.appendElement("span").addClass("gall_date").attr("title", date).text(date)
        head.appendElement("span").addClass("gall_count").text(page.selectFirst(".gall-thum-btm-inner > .ginfo2 > li")?.text().orEmpty())
        container.appendElement("div").addClass("view_content_wrap").appendChild(body.attr("class", "write_div"))
        return doc
    }

    internal fun comments(first: Document, evidence: MobileEvidence? = null, next: (Int) -> Document): JSONArray {
        val box = checkNotNull(first.select("#comment_box").singleOrNull()) { "모바일 댓글 영역 누락" }
        val count = box.selectFirst(".all-comment-tit .ct")?.text()?.trim()?.removeSurrounding("[", "]")
            ?.replace(",", "")?.toIntOrNull()
        if (box.selectFirst(".all-comment-lst") == null) {
            check(count == 0) { "모바일 댓글 목록 누락" }
            return JSONArray()
        }
        val items = linkedMapOf<String, JSONObject?>()
        var unnumbered = 0
        val anonymous = evidence?.anonymous == true
        var deleted = 0
        var page = 1
        var last = 1
        var total = -1
        while (page <= last) {
            val fragment = if (page == 1) box else next(page)
            val list = checkNotNull(fragment.select(".all-comment-lst").singleOrNull()) { "댓글 목록 누락 ($page)" }
            val actual = list.select("input#cpage").attr("value").toIntOrNull()
            val size = list.select("input#reple_totalCnt").attr("value").toIntOrNull()
            check(actual == page && size != null && size >= 0) { "댓글 페이지 불일치 ($page)" }
            if (page == 1) total = size
            check(size == total) { "조회 도중 댓글 수 변경" }
            val nav = fragment.selectFirst(".paging .pgnum")?.text()
            val match = nav?.let { navigation.matchEntire(it.trim()) }
            check(nav == null || match?.groupValues?.get(1)?.toIntOrNull() == page) { "댓글 페이지 표시 불일치" }
            val end = match?.groupValues?.get(2)?.toIntOrNull() ?: ((size - 1) / 100 + 1)
            check(end in page..10_000 && (page == 1 || end == last)) { "댓글 마지막 페이지 불일치" }
            last = end
            val before = items.size + deleted + unnumbered
            for (row in list.children()) {
                if (row.tagName() != "li" || !(row.hasClass("comment") || row.hasClass("comment-add"))) continue
                val no = row.attr("no")
                // reple_totalCnt includes deleted slots. A missing number alone is never evidence of deletion.
                if (no.isEmpty() && row.childrenSize() == 1 && row.ownText().isBlank()) {
                    val marker = row.child(0)
                    if (marker.tagName() == "div" && marker.childrenSize() == 0 &&
                        (marker.hasClass("delted") || marker.hasClass("deleted")) &&
                        marker.text() in deletedMessages) {
                        deleted++
                        evidence?.record(row)
                        continue
                    }
                }
                if (no == "0") continue
                // Keep the native row as evidence, but never moderate an uncertain target.
                evidence?.record(row)
                if (!number.matches(no)) {
                    check(evidence != null) { "모바일 댓글 번호 누락" }
                    unnumbered++
                    continue
                }
                val item = if (evidence == null) comment(row, no) else safeComment(row, no, anonymous)
                // If either copy of a boundary row was malformed, omit both from moderation.
                if (no !in items || items[no] != null) items[no] = item
            }
            check(items.size + deleted + unnumbered > before || (total == 0 && last == 1)) { "모바일 댓글 페이지 반복 또는 누락 ($page)" }
            page++
        }
        val visible = items.size + unnumbered
        check(visible + deleted == total) { "모바일 댓글 전체 수 불일치 ($visible + 삭제 $deleted/$total)" }
        if (deleted > 0 && count != null) check(visible == count) { "모바일 표시 댓글 수 불일치" }
        val result = JSONArray()
        for (item in items.values) if (item != null) result.put(item)
        val skipped = visible - result.length()
        if (evidence != null) evidence.skippedComments = skipped
        else check(skipped == 0) { "모바일 댓글 정보 누락" }
        return result
    }

    // Row parsing is local only. Transport, cancellation and page validation stay outside this catch.
    internal fun safeComment(row: Element, no: String, anonymous: Boolean): JSONObject? =
        try {
            comment(row, no, anonymous)
        } catch (e: java.util.concurrent.CancellationException) {
            throw e
        } catch (_: IllegalStateException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    internal fun comment(row: Element, no: String, anonymous: Boolean = false): JSONObject? {
        val area = row.selectFirst(".ginfo-area") ?: return null
        val author = writer(area)
        val text = row.selectFirst(".txt")
        val memo = text?.clone() ?: Element("div")
        // Voice and text stickers can also be siblings of the text container.
        val mediaSelector = "iframe[src*=voice/player], [vr_copy], .written_dccon, .txtdccon, video, audio"
        val candidates = row.select(mediaSelector).toSet()
        candidates.filter { media ->
            media !== text && media.parents().none { it === text || it === area || it in candidates }
        }.forEach { memo.appendChild(it.clone()) }
        if (text == null && memo.childrenSize() == 0) return null
        check(author.nick.isNotBlank() && (anonymous || author.uid.isNotBlank() || author.ip.isNotBlank())) { "모바일 댓글 작성자 확인 실패" }
        normalizeMedia(memo)
        memo.select("[onclick]").removeAttr("onclick")
        val icon = area.select(".sp-nick").first()
        val iconHtml = if (icon?.hasClass("new") == true) "newnik.gif" else icon?.outerHtml().orEmpty()
        return JSONObject().put("no", no).put("depth", if (row.hasClass("comment-add")) 1 else 0)
            .put("name", author.nick).put("user_id", author.uid).put("ip", author.ip)
            .put("reg_date", row.selectFirst(".date")?.ownText()?.trim().orEmpty())
            .put("memo", memo.html()).put("gallog_icon", iconHtml)
    }
}
