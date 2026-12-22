package com.heyheyon.armbandbot

import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import org.jsoup.Connection
import org.jsoup.Jsoup
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.locks.ReentrantLock

internal const val RENEW_LOG = "renew_state_log"
internal const val RENEW_DUE = "renew_state_due"
internal fun renewalKey(gallery:String,field:String) = "$RENEW_STATE$gallery:$field"
private val renewalLocks=Array(32) { ReentrantLock() }

internal interface RenewalGateway {
    fun read():Map<String,RenewalRow>
    fun submit(ids:List<String>,guard:()->Unit):Boolean
}

private class GalleryRenewalGateway(
    val policy:RenewalPolicy, private val cookie:String, private val agent:String
):RenewalGateway {
    private val type=policy.gallery.substringBefore('/')
    private val id=policy.gallery.substringAfter('/')
    private val origin="https://gall.dcinside.com"
    private val url="$origin/${if(type=="MI") "mini" else "mgallery"}/management/block?id=$id"
    private val gate=RuntimeRequestGate.requireCurrent()
    private val token=automationCiToken(org.jsoup.nodes.Document(""),cookie)
    private fun connection(address:String)=Jsoup.connect(address).userAgent(agent).header("Cookie",cookie)
        .header("Referer",url).followRedirects(false).timeout(15000)

    override fun read():Map<String,RenewalRow> {
        val result=mutableMapOf<String,RenewalRow>()
        var page=1
        var last=1
        val pages=mutableSetOf<String>()
        while (page<=last) {
            val response=executeGatedJsoup(connection(if(page==1) url else "$url&page=$page"),gate::beforeRequest)
            check(response.statusCode()==200)
            val body=response.body()
            val list=parseRenewalPage(body,policy.gallery,page)
            check(policy.hours in list.available) { "선택한 차단 기간을 사용할 수 없습니다." }
            check(pages.add(policyHash(body)))
            last=maxOf(last,list.last)
            check(last<=100)
            for(row in list.rows) {
                if(row.id !in policy.ids) continue
                val old=result[row.id]
                if(old==null || (row.active && !old.active) || (row.active==old.active && row.no>old.no)) result[row.id]=row
            }
            page++
        }
        return result
    }

    override fun submit(ids:List<String>,guard:()->Unit):Boolean {
        require(ids.isNotEmpty() && renewalBatch(ids)==ids && ids.all { it in policy.ids } && token.isNotBlank())
        val request=connection("$origin/ajax/managements_ajax/user_code_avoid")
            .header("Origin",origin).header("X-Requested-With","XMLHttpRequest")
            .header("Accept","application/json, text/javascript, */*; q=0.01")
            .data("ci_t",token).data("gallery_id",id).data("_GALLTYPE_",type)
            .data("user_codes",ids.joinToString("\n")).data("avoid_hour",policy.hours.toString())
            .data("avoid_reason","0").data("avoid_reason_txt",policy.reason)
            .ignoreContentType(true).method(Connection.Method.POST)
        val response=executeGatedJsoup(request) { gate.beforeRequest();guard();gate.check() }
        return response.statusCode()==200 && JSONObject(response.body()).optString("result")=="success"
    }
}

internal fun recordRenewal(p:SharedPreferences,message:String,log:(String)->Unit) {
    val stamp=SimpleDateFormat("MM.dd HH:mm",Locale.KOREA).format(Date())
    val history=(listOf("$stamp  $message")+p.getString(RENEW_LOG,"").orEmpty().lines()).take(60)
    p.edit().putString(RENEW_LOG,history.joinToString("\n").trimEnd()).apply()
    log(message)
}

internal fun runRenewalCycle(p:SharedPreferences,cookie:String,agent:String,log:(String)->Unit) {
    try {
        if(!p.getBoolean(RENEW_ON,false) || !p.getBoolean("is_running",false)) return
        val now=System.currentTimeMillis()
        val due=p.getLong(RENEW_DUE,0)
        if (due>now && due-now<=86400000L) return
        p.edit().putLong(RENEW_DUE,now+300000L).apply()
        val policy=renewalPolicy(snapshotScanPreferences(p))
        val lock=renewalLocks[policy.gallery.hashCode() and 31]
        if (!lock.tryLock()) {
            p.edit().putLong(RENEW_DUE,now+60000L).apply()
            return
        }
        try {
            processRenewals(p,policy,GalleryRenewalGateway(policy,cookie,agent),now,log)
        } finally { lock.unlock() }
    } catch(e:CancellationException) { throw e }
    catch(e:SchedulePausedException) { throw e }
    catch(e:Exception) {
        val msg=when(e.message) {
            "원격 목록 수신 대기","대상 갤러리를 확인하세요.","선택한 차단 기간을 사용할 수 없습니다." -> e.message!!
            else -> "권한·차단 목록·처리 결과 확인 실패"
        }
        recordRenewal(p,"$msg · 자동 처리 보류",log)
    }
}

internal fun processRenewals(p:SharedPreferences,policy:RenewalPolicy,gateway:RenewalGateway,now:Long,log:(String)->Unit) {
    val gallery=policy.gallery
    fun k(field:String)=renewalKey(gallery,field)
    fun read(field:String)=p.getStringSet(k(field),emptySet()).orEmpty().toSet()
    fun current() {
        check(p.getBoolean(RENEW_ON,false) && p.getBoolean("is_running",false))
        check(renewalPolicy(snapshotScanPreferences(p))==policy)
    }
    current()
    val status=if(policy.ids.isEmpty()) emptyMap() else gateway.read()
    current()
    val pending=read("pending").toMutableSet()
    val seen=read("seen").toMutableSet()
    val approvals=read("approved")
    val holds=linkedSetOf<String>()
    val candidates=mutableListOf<String>()
    var next=now+policy.interval*60000L
    var kept=0
    var protected=0
    for(id in policy.ids) {
        val row=status[id]
        val key="$id:${row?.no ?: 0}"
        val action=decideRenewal(policy,id,row,now,id in seen,key in approvals,id in pending)
        if(row!=null) seen.add(id)
        when(action) {
            RenewalAction.EXEMPT -> protected++
            RenewalAction.HOLD -> holds.add(key)
            RenewalAction.KEEP -> {
                kept++
                if(row!=null) next=minOf(next,maxOf(row.start+300000L,row.expires-policy.lead*60000L))
            }
            else -> candidates.add(id)
        }
    }
    val batch=renewalBatch(candidates)
    val remaining=candidates.size-batch.size
    if(remaining>0) next=minOf(next,now+60000L)
    val common=p.edit().putStringSet(k("seen"),seen.toSet()).putStringSet(k("holds"),holds)
        .putStringSet(k("approved"),approvals.filter { it.substringBefore(':') in candidates && it.substringBefore(':') !in batch }.toSet())
    // A lost reply, cancellation or restart can never trigger a blind replay.
    if(batch.isNotEmpty()) {
        pending.addAll(batch)
        seen.addAll(batch)
        check(common.putStringSet(k("seen"),seen.toSet()).putStringSet(k("pending"),pending.toSet()).commit())
        val success=gateway.submit(batch,::current)
        val confirmed=gateway.read()
        val verified=batch.filter { uid ->
            val row=confirmed[uid]
            row!=null && row.active && row.no!=(status[uid]?.no) && row.duration==policy.hours &&
                row.reason==policy.reason && row.start>=now-120000L
        }
        pending.removeAll(verified.toSet())
        for(id in batch-verified.toSet()) holds.add("$id:${confirmed[id]?.no ?: 0}")
        check(p.edit().putStringSet(k("pending"),pending.toSet()).putStringSet(k("holds"),holds.toSet()).commit())
        val renewed=verified.count { status[it]?.active==true }
        recordRenewal(p,"$gallery · 신규 ${verified.size-renewed} · 갱신 $renewed · 미확인 ${batch.size-verified.size}"+
            (if(!success)" · 서버 응답 확인 필요" else "")+" · "+batch.joinToString(", "),log)
        next=minOf(next,now+(policy.hours*60-policy.lead)*60000L)
    } else check(common.commit())
    current()
    p.edit().putLong(RENEW_DUE,next).apply()
    recordRenewal(p,"$gallery · 유지 $kept · 보호 $protected · 보류 ${holds.size} · 형식 오류 ${policy.invalid} · 대기 $remaining",log)
}
