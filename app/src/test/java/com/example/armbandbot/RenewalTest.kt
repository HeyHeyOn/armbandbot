package com.heyheyon.armbandbot

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RenewalTest {
    private val gallery="M/test"
    private val id="abcde123"
    private val p=MemoryPreferences().apply {
        edit().putBoolean("is_running",true).putBoolean(RENEW_ON,true)
            .putString("target_urls","https://gall.dcinside.com/mgallery/board/lists/?id=test")
            .putString(RENEW_GALLERY,gallery).putString(RENEW_IDS,"$id\nabcde123\nBAD\n1.2.3.4").commit()
    }
    private val now=1234567890000L
    private val policy get()=renewalPolicy(snapshotScanPreferences(p))
    private val past=RenewalRow(125L,id,"testnick",false,now-3700000,1,"test")
    private val live=past.copy(active=true,start=now-600000)
    private fun k(name:String)=renewalKey(gallery,name)
    private class Fake(var record:RenewalRow?):RenewalGateway {
        var writes=0
        var onWrite:()->Unit={}
        var result:RenewalRow?=null
        override fun read()=listOfNotNull(record).associateBy { it.id }
        override fun submit(ids:List<String>,guard:()->Unit):Boolean {
            onWrite();guard();writes++;record=result;return result!=null
        }
    }
    private fun run(fake:Fake)=processRenewals(p,policy,fake,now){}
    @Test fun validatesAndBoundsWirePayload() {
        assertEquals(setOf(id),policy.ids)
        assertEquals(2,policy.invalid)
        assertNull(renewalId("a23456789012345678901"))
        val ids=(10000..10100).map(Int::toString)
        assertEquals(83,renewalBatch(ids).size)
        assertTrue(renewalBatch(ids).joinToString("\n").length<=500)
    }
    @Test fun currentAndExpiredAreDistinct() {
        val short=policy.copy(hours=1,lead=15,interval=10)
        fun decide(row:RenewalRow?)=decideRenewal(short,id,row,now,false,false,false)
        assertEquals(RenewalAction.KEEP,decide(live))
        assertEquals(RenewalAction.RENEW,decide(live.copy(start=now-2700000)))
        assertEquals(RenewalAction.HOLD,decide(live.copy(start=now-3600000)))
        assertEquals(RenewalAction.HOLD,decide(past))
        assertEquals(RenewalAction.ADD,decide(null))
    }
    @Test fun firstWriteReadbackAndRestart() {
        val f=Fake(null)
        f.result=live.copy(no=126,start=now,reason="갱차",duration=744)
        run(f);run(f)
        assertEquals(1,f.writes)
        assertTrue(p.getString(RENEW_LOG,"")!!.contains("신규 1"))
        f.record=null;run(f)
        assertEquals(1,f.writes)
    }
    @Test fun approvalIsSpecificToReleasedRowAndConsumed() {
        val f=Fake(past)
        run(f);assertEquals(0,f.writes)
        p.edit().putStringSet(k("approved"),setOf("$id:124")).commit()
        run(f);assertEquals(0,f.writes)
        p.edit().putStringSet(k("approved"),setOf("$id:125")).commit()
        run(f);run(f)
        assertEquals(1,f.writes)
        assertTrue(p.getStringSet(k("approved"),null)!!.isEmpty())
    }
    @Test fun confirmedRenewalAndNoBlindResend() {
        val f=Fake(live)
        f.result=live.copy(no=127,start=now,duration=744,reason="갱차")
        run(f);run(f)
        assertTrue(p.getString(RENEW_LOG,"")!!.contains("갱신 1"))
        assertEquals(1,f.writes)
        f.record=past.copy(no=127);run(f)
        assertEquals(1,f.writes)
    }
    @Test fun uncertainResponseSurvivesFailure() {
        val f=Fake(null);run(f);run(f)
        assertEquals(1,f.writes)
        assertTrue(id in p.getStringSet(k("pending"),null)!!)
    }
    @Test fun whitelistWinsEvenWithFilterOff() {
        val f=Fake(live)
        p.edit().putString("user_whitelist_text",id.uppercase()).commit()
        run(f)
        p.edit().remove("user_whitelist_text").putString("nickname_whitelist_text","testnick").commit()
        run(f);f.record=null;run(f)
        assertEquals(0,f.writes)
    }
    @Test fun rechecksJustBeforePosting() {
        for(key in listOf(RENEW_ON,"is_running","target_urls",RENEW_IDS,"user_whitelist_text")) {
            val f=Fake(null)
            f.onWrite={p.edit().apply { when(key) {
                RENEW_ON,"is_running" -> putBoolean(key,false)
                else -> putString(key,if(key=="user_whitelist_text")id else "")
            } }.commit()}
            assertTrue(runCatching {run(f)}.isFailure)
            assertEquals(0,f.writes)
            p.edit().putBoolean(RENEW_ON,true).putBoolean("is_running",true).putString(RENEW_IDS,id)
                .putString("target_urls","https://gall.dcinside.com/test").remove(k("seen")).remove(k("pending"))
                .remove("user_whitelist_text").commit()
        }
    }
    @Test fun remoteFailureAnd304RespectLastSuccess()= runBlocking {
        fun rk(s:String)=remoteListPrefKey(RENEW,s)
        p.edit().putBoolean(rk("enabled"),true).putString(rk("url"),"https://raw.githubusercontent.com/a/b/main/a.txt").commit()
        suspend fun send(status:Int,text:String="",at:Long)=RemoteListClient {_,_->RemoteDownload(status,text.toByteArray(),"tag")}.sync(p,true,at)
        assertTrue(runCatching {policy}.isFailure)
        send(200,"abcde123\nremote9",1)
        assertEquals(setOf(id,"remote9"),policy.ids)
        assertNull(effectiveRemoteLists(p))
        send(503,at=2)
        assertTrue(runCatching {policy}.isFailure)
        send(304,at=3)
        assertTrue("remote9" in policy.ids)
        send(200,"",4)
        assertEquals(setOf(id),policy.ids)
    }
    @Test fun copyClearsApprovalsAndSwitchButPreservesList() {
        p.edit().putStringSet(k("approved"),setOf("abcde:1")).commit()
        val copy=prepareCopiedBotSettingsSnapshot(p.all,"copy")
        assertEquals(false,copy[RENEW_ON])
        assertEquals(p.getString(RENEW_IDS,""),copy[RENEW_IDS])
        assertFalse(copy.containsKey(k("approved")))
    }
    @Test fun parsesRowInsteadOfFilterAndRejectsWrongGallery() {
        val html="""<script>var mgall_id = 'test';
            var _GALLERY_TYPE_ = "M";</script>
            <button onclick="user_code_avoid_pop()"></button><div id=list_avoid_div></div>
            <script id="mng-usercode-avoid-tmpl" type="text/x-jquery-tmpl"><input name=avoid_hour value=1><input name=avoid_hour value=744 disabled></script><table class=minor_block_list><thead><tr><th>차단 상태</th></tr></thead>
            <tbody><tr><td class=blocknum data-num=123>1</td><td class=blocknik>testnick ($id)<script>중복</script></td>
            <td class=blocktime>1시간</td><td class=blockreason>test</td><td><span class=block_date>2026.12.22</span>
            <span class=block_time>처리 시간 : 13:44:37</span></td><td class=blockstate>해제됨</td></tr></tbody></table>
            <div class=bottom_paging_box><em>1</em><a href="?page=2">2</a></div>"""
        val result=parseRenewalPage(html,gallery,1)
        assertEquals(2,result.last)
        assertEquals(setOf(1),result.available)
        assertFalse(result.rows.single().active)
        assertEquals(id,result.rows.single().id)
        assertTrue(runCatching{parseRenewalPage(html,"MI/test",1)}.isFailure)
        assertTrue(runCatching{parseRenewalPage(html,gallery,2)}.isFailure)
        assertTrue(runCatching{parseRenewalPage(html.replace("해제됨","오류"),gallery,1)}.isFailure)
    }
}
