package com.heyheyon.armbandbot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import java.net.URLConnection
import java.net.URLStreamHandler
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList

/** Opt-in: real Test10 reads and real service, with explicitly labelled synthetic error responses.
 * No gallery setting changes, moderation writes, credentials or TLS overrides in this test.
 */
class ManagerPermissionLiveTest {
    @Test fun ownedPostSurvivesUnverifiedCyclesAndFreshLivePermissionRecheck() {
        val i = InstrumentationRegistry.getInstrumentation()
        val c = i.targetContext
        val fixtureFile = File(c.filesDir, "beta182_live.json")
        org.junit.Assume.assumeTrue("Explicit live fixture required", fixtureFile.isFile)
        val f = JSONObject(fixtureFile.readText())
        check(f.getString("scope") == "laboratory1" && f.getInt("headtext") == 10)
        val post = f.getString("post_id"); check(post.matches(Regex("[0-9]+")))
        val marker = f.getString("marker"); check(marker.startsWith("AB182-"))
        val cookie = f.getString("cookie"); check(cookie.isNotBlank())
        val master = c.getSharedPreferences("bot_master", Context.MODE_PRIVATE)
        check(master.getString("bot_ids_list", "").orEmpty().isBlank())
        val bot = "beta182_owned_permission"
        val p = c.getSharedPreferences("bot_prefs_$bot", Context.MODE_PRIVATE)
        val logs = CopyOnWriteArrayList<String>()
        val events = CopyOnWriteArrayList<JSONObject>()
        val faults = ConcurrentLinkedQueue<String>()
        val report = JSONObject().put("version", BuildConfig.VERSION_NAME).put("scope", "laboratory1/Test10")
            .put("post_id", post).put("real_bot_service", true).put("fault_responses_are_synthetic", true)
            .put("moderation_writes", 0).put("tls_validation_unchanged", true)
        val out = File(c.getExternalFilesDir(null), "beta182-permission-live.json")
        fun save() { out.writeText(report.put("logs", JSONArray(logs)).put("requests", JSONArray(events)).toString(2)) }
        val originalHttps = URL("https://gall.dcinside.com/")
        fun ownedPresent(): Boolean {
            val d = Jsoup.connect("https://gall.dcinside.com/mgallery/board/view/?id=laboratory1&no=$post")
                .userAgent("Mozilla/5.0").header("Cookie", cookie).timeout(20000).get()
            return d.select(".title_subject").text() == f.getString("title") &&
                d.select(".write_div").text().contains(f.getString("body")) &&
                d.select(".title_headtext").text().contains("테스트") &&
                d.select(".gallview_head .gall_writer").attr("data-uid") == f.getString("author_uid")
        }
        check(ownedPresent())
        // URL(context, spec) retains the context's original HTTPS handler. Real requests use the
        // platform implementation and its normal certificate checks; only queued list bodies differ.
        URL.setURLStreamHandlerFactory { protocol -> if (protocol != "https") null else object : URLStreamHandler() {
            override fun openConnection(u: URL): URLConnection {
                val uri = Uri.parse(u.toString())
                val list = u.host == "gall.dcinside.com" && u.path == "/mgallery/board/lists/"
                val detail = u.host == "gall.dcinside.com" && u.path == "/mgallery/board/view/"
                val commentRead = u.host == "gall.dcinside.com" && u.path == "/board/comment/"
                val sessionRead = u.host in setOf("m.dcinside.com", "www.dcinside.com") && u.path in setOf("", "/")
                check(list || detail || commentRead || sessionRead) { "Unexpected endpoint: ${u.host}${u.path}" }
                if (list || detail) check(uri.getQueryParameter("id") == "laboratory1")
                // Production intentionally removes the head filter for DC search. Search is restricted
                // to our unique title; a plain list is permitted only for permission readback.
                if (list && uri.getQueryParameter("s_keyword") != null) check(uri.getQueryParameter("s_keyword") == marker)
                if (detail) check(uri.getQueryParameter("no") == post) { "Non-owned detail request refused" }
                val fault = if (list) faults.poll() else null
                events.add(JSONObject().put("path", u.path).put("kind", if (fault == null) "real" else "synthetic")
                    .put("at_ms", android.os.SystemClock.elapsedRealtime()).put("list", list)
                    .put("search", uri.getQueryParameter("s_keyword") != null))
                if (fault != null) return SyntheticPage(u, fault)
                return URL(originalHttps, u.toString()).openConnection()
            }
            override fun openConnection(u: URL, proxy: Proxy): URLConnection = openConnection(u)
        } }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.getStringExtra("BOT_ID") != bot) return
                val text = intent.getStringExtra("LOG_MSG").orEmpty()
                if (!text.contains("cookie", true) && !text.contains("token", true)) logs.add(text)
            }
        }
        fun await(label: String, timeout: Long = 160_000, condition: () -> Boolean) {
            val until = System.currentTimeMillis() + timeout
            while (!condition() && System.currentTimeMillis() < until) Thread.sleep(200)
            check(condition()) { "$label timed out" }
        }
        fun start() = i.runOnMainSync {
            ContextCompat.startForegroundService(c, Intent(c, BotService::class.java).setAction("START").putExtra("BOT_ID", bot).putExtra("COOKIE", cookie))
        }
        fun stop() {
            i.runOnMainSync { c.startService(Intent(c, BotService::class.java).setAction("STOP").putExtra("BOT_ID", bot)) }
            await("stop", 15_000) { !p.getBoolean("is_running", false) }
            Thread.sleep(1500)
        }
        fun runCase(name: String, bodies: List<String>, stopped: Boolean = false, verify: (List<String>, List<JSONObject>) -> Unit) {
            val logStart = logs.size; val requestStart = events.size
            faults.addAll(bodies); start()
            if (stopped) await(name, 45_000) { logs.drop(logStart).any { it.contains("[권한 없음]") } }
            else await(name) { logs.drop(logStart).any { it.contains("사이클 완료!") } }
            val selectedLogs = logs.drop(logStart); val selectedRequests = events.drop(requestStart)
            check(p.getBoolean("is_running", false) != stopped)
            check(selectedLogs.none { it.contains("삭제 성공") || it.contains("차단 성공") })
            verify(selectedLogs, selectedRequests)
            stop(); check(faults.isEmpty()); check(ownedPresent())
            report.put(name, true); save()
        }
        ContextCompat.registerReceiver(c, receiver, IntentFilter("BOT_LOG_EVENT"), ContextCompat.RECEIVER_NOT_EXPORTED)
        var activity: android.app.Activity? = null
        try {
            p.edit().clear().putString("bot_name", "권한 확인 시험")
                .putString("saved_cookie", cookie).putString("target_urls", "https://gall.dcinside.com/mgallery/board/lists/?id=laboratory1&search_head=10")
                .putBoolean("independent_scan_state_enabled", true).putBoolean("is_search_mode", true)
                .putString("search_type", "search_subject").putString("search_keywords_text", marker).putStringSet("search_keywords", setOf(marker))
                .putBoolean("auto_login_enabled", false).putBoolean("is_debug_mode", true)
                .putBoolean("is_word_filter_mode", false).putBoolean("is_user_filter_mode", false)
                .putBoolean("is_nickname_filter_mode", false).putBoolean("is_ai_filter_mode", false)
                .putBoolean("is_snapshot_all", false).putBoolean("is_snapshot_blocked", false)
                .putBoolean("gallery_setting_refresh_enabled", false).putBoolean(REPEAT_ENABLED_KEY, false)
                .putBoolean(RECOMMEND_GUARD_ENABLED, false).putBoolean("noti_master", false)
                .putInt("scan_page_count", 1).putString("block_process_mode", "HOLD")
                .putFloat("delay_cycle_min_sec", 20f).putFloat("delay_cycle_max_sec", 20f).commit()
            master.edit().putString("bot_ids_list", bot).commit()
            activity = i.startActivitySync(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            runCase("real_owned_scan", emptyList()) { selectedLogs, _ ->
                check(selectedLogs.any { it.contains("매니저 권한 상태: 있음") })
                val ids = checkNotNull(GlobalBotState.getDb()).openHelper.readableDatabase.query("SELECT gallId,postNum FROM checked_posts").use { q ->
                    buildList { while(q.moveToNext()) { check(q.getString(0)=="laboratory1"); add(q.getString(1)) } }
                }
                check(ids.toSet() == setOf(post)) { "Scan was not limited to the owned post" }
            }
            runCase("empty_response_backoff_then_live_recovery", listOf("", "<p>서비스 점검 중입니다</p>")) { selectedLogs, _ ->
                check(selectedLogs.any { it.contains("연속 1회") && it.contains("20.0초") })
                check(selectedLogs.any { it.contains("연속 2회") && it.contains("40.0초") })
                check(selectedLogs.none { it.contains("[권한 없음]") })
            }
            val denial = "<p>매니저 권한이 없습니다.</p>"
            runCase("synthetic_denial_then_real_permission_recheck", listOf(denial)) { selectedLogs, requests ->
                check(selectedLogs.any { it.contains("인증 재검증") && it.contains("확인 결과: 있음") })
                val lists = requests.filter { it.getBoolean("list") }
                check(lists[0].getString("kind") == "synthetic" && lists[1].getString("kind") == "real")
                check(!lists[1].getBoolean("search"))
                check(lists[1].getLong("at_ms") - lists[0].getLong("at_ms") >= NO_PERMISSION_REVALIDATE_DELAY_MS)
                check(selectedLogs.none { it.contains("[권한 없음]") })
            }
            runCase("search_login_then_unverified_recheck", listOf("<form action='/login'><input type='password'></form>", "")) { selectedLogs, _ ->
                check(selectedLogs.any { it.contains("인증 재검증") && it.contains("확인 실패") })
                check(selectedLogs.any { it.contains("연속 1회") })
            }
            runCase("two_synthetic_denials_stop_without_moderation", listOf(denial, denial), stopped = true) { selectedLogs, requests ->
                check(selectedLogs.any { it.contains("다시 확인해도") })
                check(requests.count { it.getBoolean("list") } == 2)
            }
            report.put("owned_post_preserved", true).put("passed", true); save()
        } finally {
            stop(); i.runOnMainSync { activity?.finish() }; c.unregisterReceiver(receiver)
            fixtureFile.delete(); p.edit().clear().commit(); master.edit().clear().commit(); save()
        }
    }

    private class SyntheticPage(u: URL, html: String) : HttpURLConnection(u) {
        private val bytes = html.toByteArray(Charsets.UTF_8)
        override fun connect() { connected = true }
        override fun disconnect() { connected = false }
        override fun usingProxy() = false
        override fun getResponseCode() = 200
        override fun getResponseMessage() = "OK"
        override fun getContentType() = "text/html; charset=UTF-8"
        override fun getContentLength() = bytes.size
        override fun getInputStream() = ByteArrayInputStream(bytes)
        override fun getHeaderFields(): Map<String, List<String>> = mapOf("Content-Type" to listOf(contentType), "Content-Length" to listOf(bytes.size.toString()))
        override fun getHeaderField(name: String?) = headerFields.entries.firstOrNull { it.key.equals(name, true) }?.value?.firstOrNull()
    }
}
