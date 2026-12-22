package com.heyheyon.armbandbot

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URI

/** Revalidate on import, even if a snapshot was originally created by this app. */
internal object SnapshotMedia {
    private val voice = Regex("""https://(?:m|gall)\.dcinside\.com/voice/player\?vr=([a-zA-Z0-9_+%=/.-]{1,1024})(?:&vr_open=1)?""")
    private val streamHost = Regex("""(?:vr|dcm\d+|dcimg\d+|image|images)\.dcinside\.(?:com|co\.kr)""")
    private val hex = Regex("[0-9a-fA-F]{6}")
    fun voiceUrl(raw: String): String? {
        val v = voice.matchEntire(raw.trim().replaceFirst(Regex("^//"),"https://"))?.groupValues?.get(1) ?: return null
        return "https://m.dcinside.com/voice/player?vr=$v"
    }
    fun stream(raw: String): String? {
        val uri = runCatching { URI(raw.trim().replaceFirst(Regex("^//"),"https://")) }.getOrNull() ?: return null
        if (uri.scheme != "https" || uri.userInfo != null || uri.port != -1 || !streamHost.matches(uri.host.orEmpty())) return null
        if (uri.rawPath !in listOf("/viewvoice.php","/viewmovie.php","/dccon.php","/viewimage.php","/viewimageM.php") &&
            !uri.rawPath.orEmpty().matches(Regex("""(?i)/[^?#]+\.(mp4|webm|mp3|ogg|m4a|wav)"""))) return null
        return uri.toASCIIString()
    }
    fun sticker(e: Element): BodyElement.TextSticker {
        fun color(prefix: String, fallback: String): String = e.getAllElements().asSequence()
            .flatMap { it.classNames().asSequence() }.filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }.firstOrNull(hex::matches) ?: fallback
        return BodyElement.TextSticker(e.wholeText().trim().ifEmpty { e.text() },color("cbg_","3b4890"),color("ctxt_","ffffff"))
    }
    fun image(e: Element): String? =
        listOf("data-gif","data-original","data-src","src").firstNotNullOfOrNull { safeSnapshotMediaUrl(e.attr(it)) }
    fun voicePlayers(html: String): List<String> {
        if (!html.contains("voice/player") && !html.contains("vr_copy")) return emptyList()
        return Jsoup.parseBodyFragment(html).select("iframe[src], [vr_copy]").mapNotNull { e ->
            voiceUrl(e.attr("src")) ?: e.attr("vr_copy").takeIf(String::isNotBlank)
                ?.let { voiceUrl("https://m.dcinside.com/voice/player?vr=$it") }
        }
    }
    fun normalize(root: Element) {
        root.select("img,video").forEach { e ->
            val gif = safeSnapshotMediaUrl(e.attr("data-gif"))
            if (gif != null) {
                e.tagName("img").empty().attr("src",gif).removeAttr("data-original").removeAttr("data-gif").removeAttr("data-src")
                // Retain the MP4 token for pre-existing filter entries, not as a second displayed sticker.
            } else if (e.hasClass("written_dccon") && image(e) == null && stream(e.attr("data-mp4")) != null) {
                e.tagName("video").empty().attr("src",e.attr("data-mp4")).attr("controls","")
            } else if (e.tagName()=="img") {
                image(e)?.let { e.attr("src",it) }
            }
            e.removeClass("lazy")
        }
        val existing = root.select("iframe[src*=voice/player]").mapNotNull { voiceUrl(it.attr("src")) }.toMutableSet()
        root.select("[vr_copy]").forEach { e ->
            val url = voiceUrl("https://m.dcinside.com/voice/player?vr="+e.attr("vr_copy")) ?: return@forEach
            if (existing.add(url)) e.replaceWith(Element("iframe").attr("src",url))
            else if (e.selectFirst("iframe[src*=voice/player]") != null) e.removeAttr("vr_copy")
            else e.remove()
        }
    }
    fun clip(e: Element): BodyElement.Clip? {
        val raw=e.attr("data-ab-media").ifBlank { e.attr("src") }.ifBlank { e.selectFirst("source")?.attr("src").orEmpty() }
        voiceUrl(raw)?.let { return BodyElement.Clip(it,true) }
        DcMediaDetection.canonicalMovieUrl(raw)?.let { return BodyElement.Clip(it,false) }
        val url=stream(raw) ?: return null
        return BodyElement.Clip(url,e.tagName()=="audio" || e.attr("data-kind")=="voice" || url.contains("/viewvoice.php"))
    }
    fun link(clip: BodyElement.Clip): Element = Element("a").addClass("ab-play")
        .attr("data-ab-media",clip.url).attr("data-kind",if(clip.audio) "voice" else "movie")
        .attr("href",clip.url).text(if(clip.audio) "▶ 음성 재생" else "▶ 동영상 재생")

    // Resolve transient source URLs only when the viewer explicitly starts playback.
    fun resolve(clip: BodyElement.Clip): String {
        stream(clip.url)?.let { return it }
        val player=voiceUrl(clip.url)?.plus("&vr_open=1") ?: requireNotNull(DcMediaDetection.canonicalMovieUrl(clip.url))
        val referringPage = DcinsidePostUrls.parsePostLocator(clip.postUrl)?.let {
            MobilePostReader.url(PostKey(it.gallType,it.gallId,it.postNo))
        } ?: "https://m.dcinside.com/"
        val doc=Jsoup.connect(player).userAgent("Mozilla/5.0 (Linux; Android 15; Mobile)")
            .referrer(referringPage).followRedirects(false).timeout(12000).maxBodySize(512*1024).get()
        val sources=if(clip.audio) doc.select("input[id^=audiofile_], audio[src], audio source[src]") else doc.select("video source[src], video[src]")
        return requireNotNull(sources.firstNotNullOfOrNull { stream(it.attr("value").ifBlank {it.attr("src")}) })
    }
}
