package com.heyheyon.armbandbot

import android.content.SharedPreferences
import java.security.MessageDigest

internal fun ensureRemoteListSettings(p:SharedPreferences) {
    if(p.getInt(REMOTE_CHANNEL_VERSION_KEY,0)==1)return
    val before=p.all.filterValues { it!=null }.mapValues { it.value!! }
    val migrated=migrateRemoteListSnapshot(before)
    val editor=p.edit()
    migrated.filterKeys { it.startsWith("remote_channel_") || it==REMOTE_CHANNEL_VERSION_KEY }.forEach { (key,value) -> when(value) {
        is Boolean -> editor.putBoolean(key,value);is Int -> editor.putInt(key,value)
        is Long -> editor.putLong(key,value);is String -> editor.putString(key,value)
    } }
    check(editor.commit()) { "원격 목록 설정을 이전하지 못했습니다." }
}
internal fun effectiveRemoteLists(p:SharedPreferences):RemoteLists? {
    ensureRemoteListSettings(p)
    val values=linkedMapOf<String,List<String>>()
    REMOTE_CHANNEL_KEYS.filterNot { it == RENEW }.forEach { channel ->
        cachedRemoteChannelValues(p, channel)?.let { values[channel] = it }
    }
    return if(values.isEmpty())null else RemoteLists(values)
}

internal fun cachedRemoteChannelValues(p: SharedPreferences, channel: String): List<String>? = runCatching {
    fun key(field: String) = remoteListPrefKey(channel, field)
    if (!p.getBoolean(key("enabled"), false)) return null
    val kind = RemoteSourceKind.valueOf(p.getString(key("kind"), "GITHUB")!!)
    val url = resolveRemoteUrl(p.getString(key("url"), "").orEmpty(), kind)
    val source = remoteListSourceId(url, kind, p.getString(key("format"), "SIMPLE")!!)
    if (p.getString(key("cache_source"), "") != source) return null
    val cache = p.getString(key("cache"), null) ?: return null
    parseSimpleRemoteList(cache, RemoteSourceKind.JSON)
}.getOrNull()

internal fun automationPolicyRevision(p:SharedPreferences):String {
    val move=if(p.getBoolean(MOVE_ENABLED_KEY,false))p.getString(MOVE_RULES_KEY,"[]").orEmpty() else ""
    val remote=effectiveRemoteLists(p)?.revision.orEmpty()
    val masters=p.getString(FILTER_MASTER_REVISION_KEY, "").orEmpty()
    // Detection inputs only: a 처리 방식 change must not re-handle posts that were already checked.
    val user = userFilterPolicyRevision(p, includeActions = false)
    val jev = if (p.getBoolean("is_ai_filter_mode", false) && p.getString("ai_filter_provider", "") == JEV_PROVIDER) {
        val client = readAiClient(p)
        aiDigest(client.model, client.userPrompt, client.scope.name, client.guestsOnly.toString(), client.thresholds.toString())
    } else ""
    return policyHash("$jev|$move|$remote|$masters|$user|${repeatSpamPolicyRevision(p, includeActions = false)}")
}
internal fun policyHash(text:String):String=MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString(""){"%02x".format(it)}
internal fun configuredAutomationGalleries(p:SharedPreferences):Set<Pair<String,String>> = p.getString("target_urls","").orEmpty().lineSequence().mapNotNull { line->parseManagedGalleryUrl(line) }.toSet()
internal fun automationGallery(url:String):Pair<String,String> = parseManagedGalleryUrl(url)
    ?: throw IllegalArgumentException("관리할 갤러리 주소를 확인하세요. PC·모바일 주소를 사용할 수 있습니다.")
internal fun automationGalleryUrl(pair:Pair<String,String>):String="https://gall.dcinside.com/${if(pair.first=="M")"mgallery" else "mini"}/board/lists/?id=${pair.second}"
