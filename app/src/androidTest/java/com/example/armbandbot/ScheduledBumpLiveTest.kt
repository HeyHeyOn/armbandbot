package com.heyheyon.armbandbot

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.jsoup.Jsoup
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.ZoneId

/** Opt-in natural-clock test on one newly owned post in laboratory1/Test10. */
class ScheduledBumpLiveTest {
    @Test fun serviceRaisesOwnedTestPostOnce() {
        val inst = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("automation_live") == "authorized_fixture")
        val ctx = inst.targetContext
        val file = File(ctx.filesDir, "scheduled_bump_live.json")
        val fixture = JSONObject(file.readText())
        val key = strictAutomationPost(fixture.getString("url")).key
        val marker = fixture.getString("marker")
        val cookie = fixture.getString("cookie")
        check(key.gallType == "M" && key.gallId == "laboratory1" && key.postNo == fixture.getString("post_no"))
        check(marker.startsWith("AB191-") && fixture.getInt("headtext") == 10)
        val master = ctx.getSharedPreferences("bot_master", Context.MODE_PRIVATE)
        check(master.getString("bot_ids_list", "").isNullOrEmpty())
        val id = "owned_bump_live"
        val prefs = ctx.getSharedPreferences("bot_prefs_$id", Context.MODE_PRIVATE)
        val gallery = automationGalleryUrl("M" to key.gallId)
        val report = JSONObject().put("post", key.postNo).put("scope", "laboratory1/Test10")
        val output = File(ctx.getExternalFilesDir(null), "scheduled-bump-live.json")
        fun headPost(): String? = Jsoup.connect(gallery).userAgent("Mozilla/5.0").header("Cookie", cookie).timeout(15000).get()
            .select("tr.ub-content").firstOrNull { it.attr("data-type") !in setOf("icon_notice", "icon_slow") && it.attr("data-no").matches(Regex("[1-9][0-9]*")) }?.attr("data-no")
        fun start() = inst.runOnMainSync {
            ContextCompat.startForegroundService(ctx, Intent(ctx, BotService::class.java).setAction("START").putExtra("BOT_ID", id).putExtra("COOKIE", cookie))
        }
        fun stop() = inst.runOnMainSync { ctx.startService(Intent(ctx, BotService::class.java).setAction("STOP").putExtra("BOT_ID", id)) }
        fun awaitUntil(deadline: Long, condition: () -> Boolean) {
            while (!condition()) {
                check(System.currentTimeMillis() < deadline) { "Timed out. " + prefs.getString("automation_last_status", "실행 상태 없음") }
                Thread.sleep(500)
            }
        }
        val activity = inst.startActivitySync(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            val detail = Jsoup.connect(DcinsidePostUrls.canonicalDetailUrl(key)).userAgent("Mozilla/5.0").header("Cookie", cookie).timeout(15000).get()
            check(detail.select(".title_subject").text().contains(marker) && detail.select(".title_headtext").text() == "[테스트]")
            check(automationHasBumpControl(detail))
            val before = headPost()
            check(before != null && before != key.postNo)
            report.put("before_top", before)
            val whenDue = (System.currentTimeMillis() / 60000 + 2) * 60000
            val local = Instant.ofEpochMilli(whenDue).atZone(ZoneId.systemDefault())
            val minute = local.hour * 60 + local.minute
            val kind = "BUMP:${local.toLocalDate()}T${formatMinuteOfDay(minute)}"
            GlobalBotState.initDb(ctx)
            val db = checkNotNull(GlobalBotState.getDb()).openHelper.readableDatabase
            fun claims() = db.query("SELECT postNum,actionKind,status,claimedAt FROM moderation_action_claims WHERE actorBotId=?", arrayOf(id)).use { c ->
                buildList { while (c.moveToNext()) add((0..3).map { c.getString(it) }) }
            }
            check(master.edit().putString("bot_ids_list", id).commit())
            check(prefs.edit().putString("bot_name", "예약 끌올 검증").putString("target_urls", "$gallery&search_head=10")
                .putString("saved_cookie", cookie).putBoolean("is_search_mode", true)
                .putString(orderedMultilineTextKey("search_keywords"), marker).putStringSet("search_keywords", setOf(marker))
                .putBoolean(MOVE_ENABLED_KEY, false).putBoolean(BUMP_ENABLED_KEY, true)
                .putBoolean("gallery_setting_refresh_enabled", false).putBoolean("is_word_filter_mode", false)
                .putBoolean("is_user_filter_mode", false).putBoolean("is_nickname_filter_mode", false)
                .putFloat("delay_cycle_min_sec", 3f).putFloat("delay_cycle_max_sec", 3.1f)
                .putString(BUMP_RULES_KEY, encodeBumpRules(listOf(BumpRule("owned", fixture.getString("url"), listOf(minute))))).commit())
            start()
            awaitUntil(whenDue - 1000) { prefs.getBoolean("is_running", false) }
            check(System.currentTimeMillis() < whenDue && claims().isEmpty())
            report.put("scheduled_at", whenDue).put("before_due_no_claim", true)
            awaitUntil(whenDue + 120000) { claims().any { it[2] == "SUCCEEDED" } }
            val claim = claims().single()
            check(claim[0] == key.postNo && claim[1] == kind && claim[3].toLong() >= whenDue)
            check(headPost() == key.postNo)
            report.put("after_top", key.postNo).put("claimed_at", claim[3].toLong())
            stop()
            awaitUntil(System.currentTimeMillis() + 20000) { !prefs.getBoolean("is_running", true) }
            start()
            awaitUntil(System.currentTimeMillis() + 20000) { prefs.getBoolean("is_running", false) }
            Thread.sleep(15000)
            check(claims() == listOf(claim))
            report.put("after_restart_claims", 1).put("passed", true)
        } finally {
            stop()
            inst.runOnMainSync { activity.finish() }
            file.delete()
            output.writeText(report.toString(2))
        }
    }
}
