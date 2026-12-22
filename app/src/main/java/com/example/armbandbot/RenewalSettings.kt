package com.heyheyon.armbandbot

import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heyheyon.armbandbot.ui.*

@Composable
private fun renewalRevision(p:SharedPreferences):Int {
    var n by remember(p) { mutableIntStateOf(0) }
    DisposableEffect(p) {
        val listener=SharedPreferences.OnSharedPreferenceChangeListener { _,k ->
            if(k==null || k.startsWith("renew") || k.startsWith("remote_channel_") || k=="target_urls") n++
        }
        p.registerOnSharedPreferenceChangeListener(listener)
        onDispose { p.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return n
}

@Composable
private fun renewalToggle(p:SharedPreferences,c:BotColorScheme,open:(()->Unit)?=null):(Boolean)->Unit {
    var ask by remember { mutableStateOf(false) }
    val gallery=p.getString(RENEW_GALLERY,"").orEmpty()
    val ready=gallery in renewalGalleries(p) && (p.getBoolean(remoteListPrefKey(RENEW,"enabled"),false) ||
        p.getString(RENEW_IDS,"").orEmpty().lineSequence().any { renewalId(it)!=null })
    if(ask) AlertDialog(onDismissRequest={ask=false},containerColor=c.card,titleContentColor=c.text,textContentColor=c.subText,
        title={Text(if(ready)"갱신 차단을 켤까요?" else "대상 설정 필요")},
        text={Text(if(ready)"$gallery 갤러리 전체에 적용됩니다. 등록된 계정은 새 글을 쓰지 않아도 차단됩니다. 원격 명단에 추가되는 계정도 포함합니다." else "대상 갤러리를 선택하고 식별코드를 등록하거나 원격 목록을 연결해 주세요.")},
        confirmButton={TextButton(onClick={
            if(ready) p.edit().putBoolean(RENEW_ON,true).remove(RENEW_DUE).apply() else open?.invoke()
            ask=false
        },modifier=Modifier.testTag("renew-confirm")) {Text(if(ready)"켜기" else "설정 확인",color=c.accent)}},
        dismissButton={TextButton(onClick={ask=false}){Text("취소",color=c.text)}})
    return { next ->
        if(next) ask=true else p.edit().putBoolean(RENEW_ON,false).remove(RENEW_DUE)
            .remove(renewalKey(gallery,"approved")).apply()
    }
}

@Composable
internal fun RenewalEntry(p:SharedPreferences,c:BotColorScheme,open:(String)->Unit) {
    val revision=renewalRevision(p)
    val enabled=remember(revision){p.getBoolean(RENEW_ON,false)}
    ModernSettingItem("갱신 차단","등록한 계정의 차단 기간을 자동 갱신",Icons.Default.Update,c,enabled,
        renewalToggle(p,c) {open(RENEW)}) {open(RENEW)}
}

private fun minutesText(v:Int)=when {
    v%1440==0 -> "${v/1440}일"
    v%60==0 -> "${v/60}시간"
    else -> "${v}분"
}

@Composable
internal fun RenewalScreen(p:SharedPreferences,c:BotColorScheme,back:()->Unit) {
    val revision=renewalRevision(p)
    val enabled=remember(revision){p.getBoolean(RENEW_ON,false)}
    val gallery=p.getString(RENEW_GALLERY,"").orEmpty()
    val targets=renewalGalleries(p)
    val local=p.getString(RENEW_IDS,"").orEmpty()
    val remote=remember(revision){cachedRemoteChannelValues(p,RENEW).orEmpty()}
    val all=remember(revision){(local.lines()+remote).map(String::trim).filter(String::isNotBlank)}
    val invalid=remember(revision){all.filter {renewalId(it)==null}}
    val count=remember(revision){all.mapNotNull(::renewalId).distinct().size}
    val hours=p.getInt(RENEW_HOURS,744)
    val lead=p.getInt(RENEW_LEAD,1440)
    val interval=p.getInt(RENEW_INTERVAL,360)
    val holds=p.getStringSet(renewalKey(gallery,"holds"),emptySet()).orEmpty()
    val approved=p.getStringSet(renewalKey(gallery,"approved"),emptySet()).orEmpty()
    val logs=p.getString(RENEW_LOG,"").orEmpty()
    var dialog by remember {mutableStateOf("")}
    var selected by remember {mutableStateOf("")}
    val close={dialog=""}
    BackHandler(onBack=back)
    Column(Modifier.fillMaxSize().background(c.bg).testTag("renew-screen")) {
        SettingsDetailHeader("갱신 차단",c,back) {
            IconButton(onClick={dialog="도움말"}) {Icon(Icons.Default.HelpOutline,"도움말",tint=c.accent)}
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            ModernSettingsBlock("갱신 차단",if(enabled)"명단과 설정을 편집하려면 먼저 꺼 주세요." else "명단을 준비한 후 켜 주세요.",
                Icons.Default.Update,c,trailing={ModernSettingsSwitch(enabled,renewalToggle(p,c),c,Modifier.testTag("renew-switch"))}) {
                Text("대상 갤러리",fontWeight=FontWeight.Bold,color=c.text)
                if(targets.isEmpty())Text("봇에 갤러리 주소를 먼저 추가하세요.",color=c.subText)
                targets.forEach {g->
                    Row(Modifier.fillMaxWidth().clickable(enabled=!enabled) {
                        p.edit().putString(RENEW_GALLERY,g).remove(RENEW_DUE).apply()
                    }.padding(vertical=10.dp)) {
                        Icon(if(g==gallery)Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,null,tint=c.accent)
                        Text("  ${g.substringAfter('/')} · ${if(g.startsWith("MI/"))"미니" else "마이너"}",color=c.text)
                    }
                }
                Text("선택한 갤러리 전체에 적용됩니다. IP는 지원하지 않습니다.",color=c.subText,fontSize=12.sp)
            }
            RemoteListTextCard("식별코드 목록",local,c,p,RENEW,enabled=!enabled){dialog="식별코드 목록"}
            Text("중복 제외 ${count}개 · 원격 ${remote.size}개 · 형식 오류 ${invalid.size}개",color=c.subText,fontSize=13.sp)
            if(invalid.isNotEmpty()) Text("검사 제외  "+invalid.take(3).joinToString(", "),color=c.accent,maxLines=3)
            ModernSettingsBlock("갱신 설정","차단 사유 · "+p.getString(RENEW_REASON,"갱차"),Icons.Default.Schedule,c,trailing={}) {
                Text("${renewalPeriods[hours]} 차단 · 만료 ${minutesText(lead)} 전 갱신",color=c.text)
                Text("${minutesText(interval)}마다 확인",color=c.subText)
                TextButton(enabled=!enabled,onClick={dialog="갱신 설정"},modifier=Modifier.testTag("renew-edit")) {Text("기간 및 사유 변경")}
            }
            ModernSettingsBlock("처리 현황","해제되거나 결과가 불분명한 계정은 보류합니다.",Icons.Default.History,c,trailing={}) {
                Text(logs.lineSequence().first().ifBlank {"아직 확인 기록이 없습니다."},color=c.text,fontSize=13.sp)
                TextButton(onClick={dialog="보류 목록"}) {Text("보류 목록  ${(holds-approved).size}개")}
                TextButton(onClick={dialog="처리 기록"}) {Text("처리 기록 보기")}
            }
        }
    }
    when(dialog) {
        "식별코드 목록" -> {
            var value by remember {mutableStateOf(TextFieldValue(local))}
            AlertDialog(onDismissRequest=close,containerColor=c.card,title={Text(dialog,color=c.text)},
                text={SearchableListEditor(RENEW,p,value,"식별코드를 한 줄에 하나씩 입력하세요.",c){value=it}},
                confirmButton={TextButton(onClick={
                    p.edit().putString(RENEW_IDS,normalizeOrderedMultilineText(value.text).text).remove(RENEW_DUE).apply()
                    close()
                }){Text("저장")}},dismissButton={TextButton(onClick=close){Text("취소")}})
        }
        "갱신 설정" -> RenewalPeriodDialog(p,c,close)
        "재개 확인" -> AlertDialog(onDismissRequest=close,containerColor=c.card,
            title={Text("다시 차단할까요?",color=c.text)},
            text={Text("$gallery · ${selected.substringBefore(':')} 계정의 현재 기록에 한해 다음 확인 시 차단을 허용합니다.",color=c.text)},
            confirmButton={TextButton(onClick={
                if(enabled && selected in holds) p.edit().putStringSet(renewalKey(gallery,"approved"),approved+selected).remove(RENEW_DUE).apply()
                close()
            }){Text("재개")}},dismissButton={TextButton(onClick=close){Text("취소")}})
        "보류 목록","처리 기록","도움말" -> AlertDialog(onDismissRequest=close,containerColor=c.card,
            title={Text(dialog,color=c.text)},text={
                when(dialog) {
                    "보류 목록" -> LazyColumn(Modifier.heightIn(max=380.dp)) {
                        item {Text("수동 해제·자연 만료는 사후 구분할 수 없습니다. 사유를 확인한 뒤 개별 재개하세요. 화이트리스트는 계속 보호합니다.",color=c.subText)}
                        items((holds-approved).sorted()) {token->
                            TextButton(enabled=enabled,onClick={selected=token;dialog="재개 확인"}) {Text(token.substringBefore(':')+"  ·  재개")}
                        }
                    }
                    "처리 기록" -> Text(logs.ifBlank {"처리 기록이 없습니다."},color=c.text,modifier=Modifier.verticalScroll(rememberScrollState()))
                    else -> Text("봇의 작동 시간에만 한 갤러리의 명단을 확인합니다. 한 줄에 영문·숫자 5~20자의 식별코드 하나를 입력하세요. 구름 버튼으로 원격 목록을 연결할 수 있습니다.\n\n기존 차단은 만료 전에 갱신합니다. 명단에서 지우면 갱신만 중지하고 차단은 해제하지 않습니다. 원격 수신 실패나 차단 상태 확인 실패 시 새 조치를 보류합니다.\n\n기존 해제 기록이 있으면 보류 목록에서 재개해야 합니다. 닉네임 예외가 있는데 닉네임을 확인할 수 없는 경우도 보호합니다. 봇이 꺼져 만료된 경우 재개가 필요할 수 있습니다.",color=c.text,modifier=Modifier.verticalScroll(rememberScrollState()))
                }
            },confirmButton={TextButton(onClick=close){Text("닫기")}})
    }
}

@Composable
private fun RenewalPeriodDialog(p:SharedPreferences,c:BotColorScheme,close:()->Unit) {
    var hours by remember {mutableIntStateOf(p.getInt(RENEW_HOURS,744))}
    var lead by remember {mutableStateOf(p.getInt(RENEW_LEAD,1440).toString())}
    var interval by remember {mutableStateOf(p.getInt(RENEW_INTERVAL,360).toString())}
    var reason by remember {mutableStateOf(p.getString(RENEW_REASON,"갱차").orEmpty())}
    val valid=lead.toIntOrNull() in 1..(hours*60-5) && interval.toIntOrNull() in 1..minOf(lead.toIntOrNull()?:0,1440) && reason.isNotBlank() && reason.length<=20
    AlertDialog(onDismissRequest=close,containerColor=c.card,title={Text("갱신 설정",color=c.text)},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            renewalPeriods.entries.chunked(3).forEach {items->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    items.forEach { (h,label)->FilterChip(selected=h==hours,onClick={
                        hours=h;lead=minOf(1440,h*30).toString();interval=minOf(360,h*15).toString()
                    },label={Text(label)}) }
                }
            }
            val field=OutlinedTextFieldDefaults.colors(focusedTextColor=c.text,unfocusedTextColor=c.text,unfocusedLabelColor=c.subText,focusedLabelColor=c.accent)
            OutlinedTextField(lead,{lead=it},singleLine=true,label={Text("만료 몇 분 전 갱신")},colors=field)
            OutlinedTextField(interval,{interval=it},singleLine=true,label={Text("확인 간격 (분)")},colors=field)
            OutlinedTextField(reason,{reason=it},singleLine=true,label={Text("차단 사유 (20자 이내)")},colors=field)
            if(!valid)Text("갱신 시점은 1~${hours*60-5}분, 확인 간격은 갱신 시점 이내로 최대 1440분입니다. 사유도 확인하세요.",color=c.accent)
        }
    },confirmButton={TextButton(enabled=valid,onClick={
        p.edit().putInt(RENEW_HOURS,hours).putInt(RENEW_LEAD,lead.toInt()).putInt(RENEW_INTERVAL,interval.toInt())
            .putString(RENEW_REASON,reason.trim()).remove(RENEW_DUE).apply()
        close()
    }){Text("저장")}},dismissButton={TextButton(onClick=close){Text("취소")}})
}
