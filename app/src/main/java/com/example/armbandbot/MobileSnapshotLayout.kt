package com.heyheyon.armbandbot

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Comment
import org.jsoup.nodes.Node
import org.jsoup.select.NodeVisitor
import org.json.JSONArray
import java.net.URI

/**
 * The evidence file is the site's own DOM. Never feed it the Compose reader's reconstructed markup.
 * Hold references for the duration of the read only. Clone and sanitize only when actually saving.
 */
internal class MobileEvidence(private val page: Document, private val key: PostKey) {
    val anonymous = MobilePostReader.isAnonymousMini(page, key)
    var skippedComments = 0
    private val rows = linkedMapOf<String,Element>()
    fun record(row: Element) { rows[row.attr("no").ifEmpty { "deleted-${rows.size}" }] = row }

    fun save(blockedComment: String?): Document {
        val source = MobilePostReader.url(key)
        val doc = page.clone()
        doc.outputSettings().prettyPrint(false)
        doc.setBaseUri(source)
        val head = doc.head()
        val body = doc.body()
        val title = doc.title()
        val subject = doc.selectFirst("input#subject")?.attr("value")
        val viewport = head.selectFirst("meta[name=viewport]")?.attr("content")
        val styles = head.select("link[rel=stylesheet]").map { it.absUrl("href") }
            .filter(MobileSnapshotLayout::stylesheet).distinct()
        head.empty()
        head.appendElement("meta").attr("charset","utf-8")
        MobileSnapshotLayout.restrict(doc)
        head.appendElement("meta").attr("name","viewport").attr("content",viewport ?: "width=device-width, initial-scale=1")
        head.appendElement("meta").attr("name","referrer").attr("content","origin")
        head.appendElement("meta").attr("name","armbandbot-base-url").attr("content",DcinsidePostUrls.canonicalDetailUrl(key))
        head.appendElement("meta").attr("name","ab-evidence").attr("content",source)
        if (anonymous) head.appendElement("meta").attr("name", "ab-anonymous").attr("content", "1")
        head.appendElement("meta").attr("name","ab-captured-at").attr("content",System.currentTimeMillis().toString())
        if (!blockedComment.isNullOrBlank()) head.appendElement("meta").attr("name","ab-comment").attr("content",blockedComment)
        if (!subject.isNullOrBlank()) head.appendElement("meta").attr("name","ab-subject").attr("content",subject)
        doc.title(title)
        styles.forEach { head.appendElement("link").attr("rel","stylesheet").attr("href",it) }

        // Keep original ancestors, sibling order, class names and writer nodes including native IP and badges.
        val header = body.select(".gallview-tit-box").single { it.closest(".thum-txtin")==null }
        val content = body.select(".thum-txtin").single { it.closest(".crosspost-view")==null }
        val comments = body.selectFirst("#comment_box")
        val regions = mutableSetOf(header,content)
        body.selectFirst("#viewtop .gall-tit-box")?.let(regions::add)
        content.closest(".gall-thum-btm-inner")?.children()?.filter {
            it.hasClass("ginfo2") || it.hasClass("reco-area") || it.id()=="view_btn_area"
        }?.let(regions::addAll)
        if (comments != null) {
            regions.add(comments)
            val list = comments.selectFirst(".all-comment-lst")
            if (list!=null && rows.isNotEmpty()) {
                list.empty()
                rows.values.forEach { list.appendChild(it.clone()) }
            }
        }
        val ancestors = regions.flatMap { it.parents() }.toSet()
        fun prune(parent:Element) {
            parent.childNodes().toList().forEach {
                when {
                    it is Element && it in regions -> Unit
                    it is Element && it in ancestors -> prune(it)
                    else -> it.remove()
                }
            }
        }
        prune(body)
        body.select(".adv-group, .adv-groupin, .adv-groupno, #auto_picture_area, .dcads_native, .ad-md, .pwlink, .comment-del, .comment-write-btm, .reco-search, .popup, .pop-wrap").remove()
        MobileSnapshotLayout.sanitize(body)
        doc.childNodes().filterIsInstance<Comment>().forEach { it.remove() }
        doc.select("html, head").forEach { e ->
            e.attributes().asList().toList().filterNot { it.key in setOf("lang","dir","class","id") }
                .forEach { e.removeAttr(it.key) }
        }
        if (blockedComment == null) {
            // The capture clock, view count, vote totals and pagination controls are not content.
            // Hash only sanitized evidence. Preserve the native markup, including author badges and media.
            val revision = policyHash(listOf(source, subject.orEmpty(), header.outerHtml(), content.outerHtml(),
                comments?.selectFirst(".all-comment-lst")?.outerHtml().orEmpty()).joinToString("\u0000"))
            head.selectFirst("meta[name=ab-evidence]")!!.after(
                Element("meta").attr("name","ab-content-sha256").attr("content",revision))
        }
        return doc
    }
}

internal object MobileSnapshotLayout {
    private val sheet = Regex("""https://(?:nstatic\.dcinside\.com/dc/m/css/|m\.dcinside\.com/css/)[a-zA-Z0-9_.-]+\.css(?:\?[a-zA-Z0-9=._-]+)?""")
    fun stylesheet(url:String) = sheet.matches(url)
    private const val POLICY = "default-src 'none'; script-src 'none'; style-src 'unsafe-inline' https://nstatic.dcinside.com https://m.dcinside.com; font-src https://nstatic.dcinside.com https://fonts.gstatic.com; img-src data: https://*.dcinside.com https://*.dcinside.co.kr; media-src https://*.dcinside.com https://*.dcinside.co.kr; base-uri 'none'; form-action 'none'; frame-src 'none'"
    fun restrict(doc:Document) {
        doc.head().select("meta[http-equiv]").remove()
        doc.head().prependElement("meta").attr("http-equiv","Content-Security-Policy").attr("content",POLICY)
    }
    private val unsafeStyle = Regex("""(?i)url\s*\(|@import|expression|javascript:|behavior:""")
    private val galleryLink = Regex("/gallog/[A-Za-z0-9_-]+/?")
    private val identity = Regex("[A-Za-z0-9_-]+")
    private val attrs = setOf("id","class","lang","dir","role","width","height","alt","title","style","no",
        "colspan","rowspan","align","controls","loop","muted","playsinline","selected","datetime","aria-label")
    private fun resource(url:String):String? {
        val uri=runCatching { URI(url) }.getOrNull() ?: return null
        if (uri.scheme!="https" || uri.port != -1 || uri.userInfo!=null) return null
        val host=uri.host ?: return null
        return url.takeIf { host.endsWith(".dcinside.com") || host.endsWith(".dcinside.co.kr") }
    }
    fun sanitize(body:Element) {
        body.select("script, style, link, meta, base, object, embed, input, textarea, frame, template, noscript, svg, math, canvas").remove()
        body.select("form").unwrap()
        SnapshotMedia.normalize(body)
        body.select("iframe").toList().forEach { frame ->
            val clip = SnapshotMedia.clip(frame)
            if (clip == null) frame.remove() else frame.replaceWith(SnapshotMedia.link(clip))
        }
        val hidden = mutableListOf<Node>()
        body.traverse(object:NodeVisitor {
            override fun head(node:Node, depth:Int) { if(node is Comment) hidden.add(node) }
            override fun tail(node:Node, depth:Int) = Unit
        })
        hidden.forEach { it.remove() }
        body.allElements.forEach { e ->
            val crosspost=e.attr("data-href").takeIf { it.startsWith("https://m.dcinside.com/") && DcinsidePostUrls.parsePostLocator(it)!=null }
            val gallog=e.attr("href").takeIf { it.matches(galleryLink) }
            val link = if (e.tagName()=="a" && e.hasAttr("href") && e.closest(".thum-txtin, .all-comment-lst .txt") != null)
                runCatching { URI(e.absUrl("href")) }.getOrNull()?.takeIf {
                    it.scheme in setOf("http","https") && it.userInfo==null && !it.host.isNullOrBlank()
                }?.toASCIIString() else null
            val player=if (e.hasClass("ab-play")) SnapshotMedia.clip(e) else null
            val info=e.attr("data-info").takeIf { e.hasClass("blockCommentId") && it.matches(identity) }
            val src=if (e.tagName() in listOf("img","video","audio","source")) resource(e.absUrl("src")) else null
            val poster=if(e.tagName()=="video") resource(e.absUrl("poster")) else null
            e.attributes().asList().toList().forEach { attr ->
                if (attr.key !in attrs || (attr.key=="style" && attr.value.contains(unsafeStyle))) e.removeAttr(attr.key)
            }
            if (src!=null) e.attr("src",src)
            if (poster!=null) e.attr("poster",poster)
            if (crosspost!=null) e.attr("data-href",crosspost)
            if (link!=null) e.attr("href",link).attr("rel","noreferrer noopener")
            if (gallog!=null) e.attr("href",gallog)
            if (info!=null) e.attr("data-info",info)
            if (player!=null) e.attr("href",player.url).attr("data-ab-media",player.url)
                .attr("data-kind",if(player.audio) "voice" else "movie")
            if (e.tagName()=="button") e.attr("type","button")
        }
    }

    // Only the structured app reader projects a saved page into the historical parsing contract.
    fun forApp(doc:Document):Document {
        val raw=doc.head().selectFirst("meta[name=ab-evidence]")?.attr("content") ?: return doc
        val locator=requireNotNull(DcinsidePostUrls.parsePostLocator(raw))
        val key=PostKey(locator.gallType,locator.gallId,locator.postNo)
        require(raw==MobilePostReader.url(key))
        doc.setBaseUri(raw)
        doc.select("input").remove()
        doc.body().appendElement("input").attr("id","id").attr("value",if(key.gallType=="MI") "mi$"+key.gallId else key.gallId)
        doc.body().appendElement("input").attr("id","no").attr("value",key.postNo)
        doc.head().selectFirst("meta[name=ab-subject]")?.let {
            doc.body().appendElement("input").attr("id","subject").attr("value",it.attr("content"))
        }
        doc.select("a.ab-play").forEach { a ->
            val clip=SnapshotMedia.clip(a) ?: return@forEach
            a.replaceWith(Element("iframe").attr("src",clip.url))
        }
        val article=MobilePostReader.article(doc,key)
        val card=MobilePostReader.crosspost(doc,key)?.let { card ->
            PumSourceResolver(PumHttpClient { error("offline") }).resolveMobileCard(card)
        }
        val anonymous = key.gallType == "MI" && doc.head().selectFirst("meta[name=ab-anonymous]")?.attr("content") == "1"
        val comments=JSONArray()
        doc.select("#comment_box .all-comment-lst > li[no]").forEach { row ->
            val no=row.attr("no")
            if (no.toLongOrNull()?.let { it > 0 } == true) MobilePostReader.safeComment(row,no,anonymous)?.let { comments.put(it) }
        }
        return renderSnapshotDocument(article,comments,doc.head().selectFirst("meta[name=ab-comment]")?.attr("content"),card)
    }

    fun forViewer(html:String):String {
        val doc=Jsoup.parse(html)
        doc.outputSettings().prettyPrint(false)
        doc.select("script,iframe,form,object,embed,base,meta[http-equiv],input").remove()
        doc.select("link").filterNot { stylesheet(it.attr("href")) || it.attr("href").startsWith("https://nstatic.dcinside.com/") }.forEach { it.remove() }
        doc.select(".armbandbot-dc-movie").forEach { e ->
            SnapshotMedia.clip(e.attr("data-ab-media",e.attr("data-movie-url")))?.let { e.replaceWith(SnapshotMedia.link(it)) }
        }
        doc.select("a.ab-play").forEach { e ->
            val clip=SnapshotMedia.clip(e)
            if (clip==null) e.removeAttr("href") else e.attr("href",clip.url)
        }
        restrict(doc)
        return doc.html()
    }
}
