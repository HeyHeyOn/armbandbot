package com.heyheyon.armbandbot

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.heyheyon.armbandbot.ui.LocalIsDarkMode
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*

class AiBeta3AndroidTest {
    @get:Rule val compose = createComposeRule()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val id = "ai_beta3_fixture"
    private val p get() = inst.targetContext.getSharedPreferences("bot_prefs_$id", Context.MODE_PRIVATE)
    @Before fun init() {
        AiFilterClient.clearCacheForTest()
        p.edit().clear().putString("ai_filter_provider", JEV_PROVIDER)
            .putString(JEV_KEY, "offline").putString(JEV_PROMPT, "광고").commit()
    }
    @After fun clear() { p.edit().clear().commit() }

    @Test fun concurrentDailyCapAndMonthRollover() {
        var date = LocalDate.of(2026, 12, 30)
        p.edit().putInt(AI_DAILY_LIMIT, 5).commit()
        val pool = Executors.newFixedThreadPool(6)
        try {
            val calls = (1..24).map { pool.submit<Boolean> {
                try { AiUsageMeter(p) { date }.reserve(); true } catch (_: AiLimitReached) { false }
            } }
            assertEquals(5, calls.count { it.get() })
        } finally { pool.shutdownNow() }
        val meter = AiUsageMeter(p) { date }
        assertEquals(5L, meter.snapshot().day.calls)
        date = date.plusDays(1)
        meter.finish("2026-12-30", AiBill(20, null))
        assertEquals(0L, meter.snapshot().day.tokens)
        assertEquals(20L, meter.snapshot().month.tokens)
        val ticket = meter.reserve()
        assertEquals(6L, meter.snapshot().month.calls)
        date = date.plusDays(1)
        meter.finish(ticket, AiBill(5, null))
        assertEquals(0L, meter.snapshot().month.calls)
        assertEquals(0L, meter.snapshot().month.tokens)
    }

    @Test fun splitCallsReusePreviewAndMalformedResponseShareBudget() {
        val meter = AiUsageMeter(p)
        val post = aiTestSample("제목", "본문", "댓글").posts.single()
        val many = AiFilterBatchRequest(listOf(post.copy(comments = (1..32).map { post.comments.single().copy(commentId = "$it") })))
        p.edit().putInt(AI_DAILY_LIMIT, 3).commit()
        var calls = 0
        fun run(preview: Boolean) = AiFilterClient(readAiClient(p), meter = meter, preview = preview, decisionCaller = { payload ->
            calls++
            val answers = JSONObject()
            if (!preview) payload.getJSONObject("questions").keys().forEach {
                answers.put(it, JSONObject().put("type", "noul").put("noul", 0.05))
            }
            JSONObject().put("answers", answers).put("usage", JSONObject().put("input_tokens", 20)
                .put("output_tokens", 2).put("cost", 0.000020664)).toString()
        }).evaluateBatch(many)
        assertNull(run(false).failureReason)
        assertEquals(2, calls)
        assertNull(run(false).failureReason)
        assertEquals(33L, meter.snapshot().day.reused)
        assertNotNull(run(true).failureReason)
        assertEquals(AI_LIMIT_MESSAGE, run(true).failureReason)
        assertEquals(3, calls)
        assertNull(run(false).failureReason)
        val totals = meter.snapshot().day
        assertEquals(3L, totals.calls)
        assertEquals(66L, totals.reused)
        assertEquals(66L, totals.tokens)
        assertEquals("0.000061992", totals.usd.toPlainString())
        assertEquals(3L, totals.costReports)
        assertFalse(p.getString(AI_USAGE, "")!!.contains("댓글"))
    }

    @Test fun scopeBudgetUiUpdatesAndCopiesOnlySettings() {
        val dark = mutableStateOf(false)
        compose.setContent {
            CompositionLocalProvider(LocalIsDarkMode provides dark.value) {
                MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) { AiUsageCard(p) } }
            }
        }
        fun node(tag: String) = compose.onNodeWithTag(tag)
        node("ai-scope-ALL").assertIsSelected()
        node("ai-scope-POSTS").performClick()
        node("ai-scope-COMMENTS").performClick()
        node("ai-guests").assertIsOff().performClick()
        node("ai-unlimited").performScrollTo().assertIsOn().performClick()
        node("ai-limit").performScrollTo().performTextReplacement("")
        node("ai-save-limit").assertIsNotEnabled()
        node("ai-limit").performTextReplacement("25")
        node("ai-save-limit").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(AiScope.COMMENTS, readAiClient(p).scope)
        assertTrue(readAiClient(p).guestsOnly)
        assertEquals(25, p.getInt(AI_DAILY_LIMIT, 0))
        val meter = AiUsageMeter(p)
        meter.finish(meter.reserve(), AiBill(30, "0.00000045".toBigDecimal()))
        meter.reserve()
        meter.reuse(12)
        compose.onAllNodesWithText("호출 2회")[0].performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("이전 판정 재사용 12건")[0].performScrollTo().assertIsDisplayed()
        val imported = prepareImportedSettingsForNewBot(parseAndMigrateBotSettingsExport(exportBotSettings(p).toJson()))
        assertEquals("COMMENTS", imported[AI_TARGETS])
        assertEquals(true, imported[AI_GUEST_ONLY])
        assertEquals(25, imported[AI_DAILY_LIMIT])
        assertFalse(imported.containsKey(AI_USAGE))
        assertFalse(prepareCopiedBotSettingsSnapshot(p.all, "복사").containsKey(AI_USAGE))
        for (theme in listOf(false, true)) {
            compose.runOnIdle { dark.value = theme }
            node("ai-scope-ALL").performScrollTo()
            compose.waitForIdle()
            val bitmap = checkNotNull(inst.uiAutomation.takeScreenshot())
            File(inst.targetContext.getExternalFilesDir(null), "beta3-usage-$theme.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }
    }
}
