package com.heyheyon.armbandbot

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

/** Use real mobile normalization, preferences and service decisions. No service start or server writes. */
class MobileFilterAndroidTest {
    private val service = BotService()
    private val prefs = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("mobile_decision_fixture", Context.MODE_PRIVATE)
    private fun method(name: String) = BotService::class.java.declaredMethods.single { it.name == name }.apply { isAccessible = true }
    private fun field(v: Any, name: String) = v.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(v)
    private val photo = "<img src='loading' data-original='https://dcimg1.dcinside.com/viewimage.php?id=x'>"
    private val movie = "<iframe src='https://m.dcinside.com/movie/player?no=123&amp;mobile=M&amp;gid=lab'></iframe>"
    private val voice = "<iframe src='https://m.dcinside.com/voice/player?vr=sampleVoice'></iframe>"
    private val sticker = "<img class='written_dccon lazy' src='loading' data-gif='https://dcimg1.dcinside.com/dccon.php?no=gifToken1234' data-mp4='https://dcimg1.dcinside.com/dccon.php?no=mp4Token1234'>"
    private fun checkCase(filter:String, html:String, source:String, post:Boolean=true, comment:Boolean=true,
                          guest:Boolean=false, extra:String="", list:String="", value:String="", setKey:String="",
                          anonymous:Boolean=false, audience:String="") {
        val identity=if(anonymous) "" else if(guest) "<span class=ip>(8.8)</span>" else "<a href='/gallog/writer'><span class='sp-nick new'></span></a>"
        val info="<div class=ginfo-area><button class=nick>닉-네임</button>$identity</div>"
        for (type in listOf("M","MI")) {
            val mini = type == "MI"
            if (anonymous && !mini) continue
            val gallery = if (mini) "mi\$lab" else "lab"
            val last = if (mini) 2 else 1
            fun comments(n: Int): String {
                val row = if (n == last) "<li class=comment-add no=73>$info<div class=txt>$html</div></li>"
                    else "<li class=comment no=72>$info<div class=txt>일반 댓글</div></li>"
                return """<ul class=all-comment-lst><input id=cpage value=$n><input id=reple_totalCnt value=$last>$row</ul>
                    <div class=paging><span class=pgnum>$n/$last</span></div>"""
            }
            val page=Jsoup.parse("""<input id=id value='$gallery'><input id=no value=42>
               <div class=gallview-tit-box><span class=tit>제목</span>$info</div><div class=thum-txtin>$html</div>
               <div id=comment_box>${comments(1)}</div>""")
            if(anonymous) page.selectFirst("input#no")!!.after("<input type=hidden id=anonymous name=anonymous value=1>")
            val key=PostKey(type,"lab","42")
            val doc=MobilePostReader.article(page,key)
            val evidence=MobileEvidence(page,key)
            assertEquals(anonymous,evidence.anonymous)
            val comments=MobilePostReader.comments(page,evidence){ n -> check(n==2); Jsoup.parse(comments(n)) }
            val rows=method("filterDcUserComments").invoke(service,comments,"",false,"offline") as org.json.JSONArray
            val row=rows.getJSONObject(last-1)
            assertEquals("73",row.getString("no"))
            assertEquals(1,row.getInt("depth"))
            val author=doc.selectFirst(".gall_writer")!!
            val uid=author.attr("data-uid")
            val id=uid.ifEmpty { author.attr("data-ip") }
            val nick=author.attr("data-nick")
            assertEquals(if(anonymous) "" else if(guest) "8.8" else "writer",id)
            assertTrue(MobilePostReader.matchesWriter(author,uid,id,nick))
            assertEquals(0,evidence.skippedComments)
            assertEquals(id,row.getString("user_id").ifBlank { row.getString("ip") })
            for (phase in listOf("active","protected","off")) {
                val edit=prefs.edit().clear().putBoolean("is_"+filter+"_filter_mode",phase!="off")
                    .putString("kkang_detection_mode","dc_mark")
                if(extra.isNotBlank()) edit.putBoolean("is_"+filter+"_"+extra+"_block",true)
                if(setKey.isNotBlank()) edit.putStringSet(setKey,setOf(value))
                if(audience.isNotEmpty()) edit.putBoolean("keyword_apply_"+audience+"_only",true)
                if(phase=="protected") edit.putBoolean(if(anonymous) "is_nickname_filter_mode" else "is_user_filter_mode",true)
                edit.commit()
                if(list.isNotBlank()) persistOrderedMultilineText(prefs,list,value)
                if(phase=="protected") {
                    if(anonymous) persistOrderedMultilineText(prefs,"nickname_whitelist",nick)
                    else persistOrderedMultilineText(prefs,"user_whitelist",id)
                }
                val config=method("loadBotConfig").invoke(service,"offline",snapshotScanPreferences(prefs))!!
                val cache=mutableMapOf<String,Pair<Int,Int>>()
                val body=doc.select(".write_div")
                val p=method("analyzePost").invoke(service,config,"",id,nick,uid,"제목","제목 "+body.text(),
                    method("extractNonDcconImageAltsFromPost").invoke(service,doc),DcMediaDetection.hasAttachedMovie(doc),
                    body.outerHtml(),if(guest) "" else "newnik.gif",cache,"","",false)!!
                val c=method("analyzeComment").invoke(service,config,"",id,row.getString("name"),row.getString("user_id"),
                    row.optString("gallog_icon"),row.getString("memo"),cache,"","")!!
                val tag="$type $filter $extra $list $phase $value"
                val bp=post && phase=="active"
                val bc=comment && phase=="active"
                assertEquals(tag+" post",if(bp) "BLOCK_EXECUTE" else "ALLOW",field(p,"action").toString())
                assertEquals(tag+" comment",bc,field(c,"isBadComment"))
                if(bp) assertEquals(tag,source,field(p,"filterSource").toString())
                if(bc) assertEquals(tag,source,field(c,"filterSource").toString())
            }
        }
    }
    @org.junit.After fun reset() { prefs.edit().clear().commit() }
    @Test fun wordsAndTextStickers() {
        checkCase("word","<div class=txtdccon><p>광고내용</p></div>","KEYWORD",list="normal",value="광고")
        checkCase("word","토-^스","KEYWORD",list="bypass",value="토스")
    }
    @Test fun identities() {
        checkCase("user","내용","USER",list="user_blacklist",value="writer")
        checkCase("user","내용","USER",guest=true,list="user_blacklist",value="8.8")
        checkCase("nickname","내용","NICKNAME",list="nickname_blacklist",value="닉-네임")
        checkCase("nickname","내용","NICKNAME",list="nickname_bypass_blacklist",value="닉네임")
        checkCase("overseas_ip","내용","OVERSEAS_IP",guest=true)
    }
    @Test fun url() {
        checkCase("url","https://example.org/x","URL")
        checkCase("url","https://example.org/x","URL",false,false,list="url_whitelist",value="example.org")
    }
    @Test fun spam() = checkCase("spam_code","AB12CD","SPAM")
    @Test fun special() = checkCase("special_char","☃","SPECIAL_CHAR")
    @Test fun image() = checkCase("image",photo.replace("<img","<img alt='광고용사진'"),"IMAGE",comment=false,setKey="image_alt_blacklist",value="광고용사진")
    @Test fun animatedStickers() {
        for (token in listOf("gifToken1234","mp4Token1234"))
            checkCase("dccon",sticker,"DCCON",setKey="dccon_blacklist",value=token)
    }
    @Test fun voices() {
        checkCase("voice",voice,"VOICE",list="voice_blacklist",value="sampleVoice")
        checkCase("voice","sampleVoice voice/player","VOICE",false,false,list="voice_blacklist",value="sampleVoice")
        checkCase("voice","<span vr_copy=sampleVoice>음성</span>","VOICE",list="voice_blacklist",value="sampleVoice")
    }
    @Test fun guestAndNewAccount() {
        for (filter in listOf("yudong","kkang")) {
            val guest=filter=="yudong"
            val source=filter.uppercase()
            checkCase(filter,"일반",source,true,false,guest,"post")
            checkCase(filter,"일반",source,false,true,guest,"comment")
            checkCase(filter,photo,source,true,false,guest,"image")
            checkCase(filter,sticker,source,false,false,guest,"image")
            checkCase(filter,movie,source,true,false,guest,"dc_media")
            checkCase(filter,movie.replace("m.dcinside.com","example.org"),source,false,false,guest,"dc_media")
            checkCase(filter,voice,source,true,true,guest,"voice")
            checkCase(filter,"voice/player voice_wrap btn-voice",source,false,false,guest,"voice")
        }
    }
    @Test fun anonymousContentFiltersAndExemptions() {
        checkCase("word","광고","KEYWORD",list="normal",value="광고",anonymous=true)
        checkCase("word","토-^스","KEYWORD",list="bypass",value="토스",anonymous=true)
        checkCase("url","https://example.org/x","URL",anonymous=true)
        checkCase("dccon",sticker,"DCCON",setKey="dccon_blacklist",value="gifToken1234",anonymous=true)
        checkCase("voice",voice,"VOICE",list="voice_blacklist",value="sampleVoice",anonymous=true)
    }
    @Test fun anonymousIsNeverAGuestOrNewAccount() {
        for(filter in listOf("yudong","kkang")) {
            for(option in listOf("post","comment","voice"))
                checkCase(filter,voice,"",false,false,extra=option,anonymous=true)
            checkCase("word","광고","",false,false,list="normal",value="광고",anonymous=true,audience=filter)
        }
        checkCase("nickname","글","",false,false,list="nickname_blacklist",value="닉-네임",anonymous=true)
        checkCase("overseas_ip","글","",false,false,anonymous=true)
    }
}
