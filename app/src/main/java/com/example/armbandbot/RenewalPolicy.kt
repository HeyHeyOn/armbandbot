package com.heyheyon.armbandbot

import android.content.SharedPreferences
import org.jsoup.Jsoup
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal const val RENEW = "renewal"
internal const val RENEW_ON = "renewal_enabled"
internal const val RENEW_IDS = "renewal_ids"
internal const val RENEW_REASON = "renewal_reason"
internal const val RENEW_HOURS = "renewal_hours"
internal const val RENEW_LEAD = "renewal_lead_minutes"
internal const val RENEW_INTERVAL = "renewal_check_minutes"
internal const val RENEW_GALLERY = "renewal_gallery"
internal const val RENEW_STATE = "renew_state_"
internal val renewalPeriods = linkedMapOf(1 to "1시간", 6 to "6시간", 24 to "1일", 168 to "7일", 336 to "14일", 744 to "31일")
private val codePattern = Regex("[a-zA-Z0-9]{5,20}")
internal fun renewalId(raw: String) = raw.trim().takeIf { codePattern.matches(it) }?.lowercase(Locale.ROOT)
internal fun renewalGalleries(p: SharedPreferences) = configuredAutomationGalleries(p).map { "${it.first}/${it.second}" }

internal data class RenewalPolicy(
    val gallery: String, val ids: Set<String>, val exempt: Set<String>, val names: Set<String>,
    val reason: String, val hours: Int, val lead: Int, val interval: Int, val invalid: Int
) {
    init {
        require(gallery.matches(Regex("MI?/[A-Za-z0-9_-]+")))
        require(hours in renewalPeriods && lead in 1..(hours * 60 - 5) && interval in 1..minOf(1440,lead))
        require(reason.isNotBlank() && reason.length <= 20 && reason.none { it.isISOControl() })
    }
}

internal fun renewalPolicy(p: SharedPreferences): RenewalPolicy {
    val gallery=p.getString(RENEW_GALLERY,"").orEmpty()
    require(gallery in renewalGalleries(p)) { "대상 갤러리를 확인하세요." }
    fun remote(key:String):List<String> {
        fun k(field:String)=remoteListPrefKey(key,field)
        if (!p.getBoolean(k("enabled"),false)) return emptyList()
        // A stale blacklist or whitelist must never authorize an action.
        val items=cachedRemoteChannelValues(p,key)
        require(items!=null && p.getLong(k("last_success"),0)>0 &&
            p.getLong(k("last_success"),0)==p.getLong(k("last_attempt"),-1) &&
            p.getLong(k("synced_generation"),-1)==p.getLong(k("generation"),0)) { "원격 목록 수신 대기" }
        return items
    }
    val raw=(p.getString(RENEW_IDS,"").orEmpty().lines()+remote(RENEW)).map { it.trim() }.filter(String::isNotEmpty)
    val ids=raw.mapNotNull(::renewalId).toSet()
    val exempt=(loadOrderedMultilineValues(p,"user_whitelist")+remote("user_whitelist")).map { it.lowercase(Locale.ROOT) }.toSet()
    val names=(loadOrderedMultilineValues(p,"nickname_whitelist")+remote("nickname_whitelist")).toSet()
    return RenewalPolicy(gallery,ids,exempt,names,p.getString(RENEW_REASON,"갱차").orEmpty().trim(),
        p.getInt(RENEW_HOURS,744),p.getInt(RENEW_LEAD,1440),p.getInt(RENEW_INTERVAL,360),raw.count { renewalId(it)==null })
}

internal data class RenewalRow(val no:Long, val id:String, val nickname:String, val active:Boolean,
    val start:Long, val duration:Int, val reason:String) {
    val expires get()=start+duration*3600000L
}
internal data class RenewalPage(val rows:List<RenewalRow>, val last:Int, val available:Set<Int>)

internal fun parseRenewalPage(html:String, gallery:String, page:Int):RenewalPage {
    val doc=Jsoup.parse(html)
    val type=gallery.substringBefore('/')
    val id=gallery.substringAfter('/')
    val scripts=doc.select("script:not([src])").joinToString("\n") { it.data() }
    fun assigned(key:String,value:String)=Regex("""(?m)^\s*(?:var\s+)?$key\s*=\s*["']${Regex.escape(value)}["']""").containsMatchIn(scripts)
    require(assigned("mgall_id",id) && assigned("_GALLERY_TYPE_",type))
    require(doc.select("button[onclick*=user_code_avoid_pop]").isNotEmpty() && doc.select("#list_avoid_div").isNotEmpty())
    val table=doc.select("table.minor_block_list").single()
    require(table.select("th").text().contains("차단 상태"))
    // DC builds the direct-block dialog from a jQuery template, outside the live DOM.
    val template=doc.select("script#mng-usercode-avoid-tmpl").first()
    val form=if(template==null) doc else Jsoup.parseBodyFragment(template.data())
    val options=form.select("input[name=avoid_hour]").filterNot { it.hasAttr("disabled") || it.hasClass("disabled") }
        .mapNotNull { it.attr("value").toIntOrNull() }.toSet()
    val nav=doc.select(".bottom_paging_box").last() ?: error("목록 페이지 확인 실패")
    require(nav.select("em").any { it.text()==page.toString() })
    val last=nav.select("a").map { link ->
        val target=link.attr("href")+" "+link.attr("onclick")
        Regex("""[?&]page=(\d+)""").find(target)?.groupValues?.get(1)?.toIntOrNull()
            ?: link.text().toIntOrNull() ?: error("목록 페이지 확인 실패")
    }.plus(page).maxOrNull()!!
    val stamp=SimpleDateFormat("yyyy.MM.dd HH:mm:ss",Locale.ROOT).apply {
        timeZone=TimeZone.getTimeZone("Asia/Seoul"); isLenient=false
    }
    val rows=table.select("tbody tr").mapNotNull { row ->
        fun cell(css:String)=row.select(css).single()
        val writer=cell(".blocknik")
        writer.select("script").remove()
        val nick=writer.text().trim()
        val code=nick.substringAfterLast('(',"").removeSuffix(")").trim()
        if (writer.id()=="ano" || code.contains('.') || code.contains(':')) return@mapNotNull null
        val uid=renewalId(code) ?: error("식별 코드 확인 실패")
        val state=cell(".blockstate")
        val active=when {
            state.text().startsWith("차단 중") && state.select("button[onclick*=set_avoid]").isNotEmpty() -> true
            state.text()=="해제됨" && state.select("button").isEmpty() -> false
            else -> error("차단 상태 확인 실패")
        }
        val h=renewalPeriods.entries.single { it.value==cell(".blocktime").text().replace(" ","") }.key
        val date=cell(".block_date").text()+" "+cell(".block_time").text().substringAfter(':').trim()
        val start=stamp.parse(date)!!.time
        require(stamp.format(start)==date)
        RenewalRow(cell(".blocknum").attr("data-num").toLong(),uid,nick.substringBeforeLast('(').trim(),
            active,start,h,cell(".blockreason").text())
    }
    return RenewalPage(rows,last,options)
}

internal enum class RenewalAction { EXEMPT, HOLD, KEEP, ADD, RENEW }
internal fun decideRenewal(policy:RenewalPolicy,id:String,row:RenewalRow?,now:Long,
                           seen:Boolean,approved:Boolean,uncertain:Boolean):RenewalAction {
    if (id !in policy.ids || id in policy.exempt || row?.nickname in policy.names) return RenewalAction.EXEMPT
    if (policy.names.isNotEmpty() && row?.nickname.isNullOrBlank()) return RenewalAction.HOLD
    if (uncertain && !approved) return RenewalAction.HOLD
    if (row==null || !row.active) {
        if ((seen || row!=null) && !approved) return RenewalAction.HOLD
        return RenewalAction.ADD
    }
    if (now !in row.start until row.expires) return RenewalAction.HOLD
    // Do not shorten an unrelated longer sanction, or refresh immediately after another bot.
    return if (row.expires-now <= policy.lead*60000L && now-row.start >= 300000L) RenewalAction.RENEW
        else RenewalAction.KEEP
}

internal fun renewalBatch(candidates:List<String>):List<String> {
    val batch=mutableListOf<String>()
    var len=0
    for (id in candidates) {
        require(renewalId(id)==id)
        if (len+id.length>500) break
        batch.add(id); len+=id.length+1
    }
    return batch
}
