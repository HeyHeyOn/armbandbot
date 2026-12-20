package com.heyheyon.armbandbot

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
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
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.time.LocalDate

class AiBeta4AndroidTest {
    @get:Rule val compose = createComposeRule()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val id = "beta4_offline"
    private val p get() = inst.targetContext.getSharedPreferences("bot_prefs_$id", Context.MODE_PRIVATE)

    @Before fun setup() {
        AiFilterClient.clearCacheForTest()
        p.edit().clear().putString("ai_filter_provider", JEV_PROVIDER).putString(JEV_PROMPT, "기존 기준")
            .putString("ai_filter_user_prompt", "일반 기준").commit()
    }
    @After fun clear() { p.edit().clear().commit() }
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun screen() {
        compose.setContent {
            CompositionLocalProvider(LocalIsDarkMode provides false) {
                MaterialTheme { AiFilterSettingsPanel(id) }
            }
        }
    }
    private fun capture(name: String) {
        compose.waitForIdle()
        SystemClock.sleep(450)
        val bitmap = checkNotNull(inst.uiAutomation.takeScreenshot())
        File(inst.targetContext.getExternalFilesDir(null), "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test fun examplesRequireExplicitAddAndRemainSeparate() {
        screen()
        node("ai-examples").performScrollTo().performClick()
        node("ai-example-SCAM").performScrollTo().performClick()
        capture("beta4-examples")
        compose.onNodeWithText("취소").performClick()
        compose.waitForIdle()
        assertEquals("기존 기준", readAiClient(p).userPrompt)
        node("ai-examples").performScrollTo().performClick()
        node("ai-example-draft").performScrollTo().performTextReplacement("수정한 기준")
        node("ai-add-example").performClick()
        compose.waitForIdle()
        assertEquals("기존 기준\n수정한 기준", readAiClient(p).userPrompt)
        assertEquals("일반 기준", p.getString("ai_filter_user_prompt", null))
        node("ai-examples").performScrollTo().performClick()
        node("ai-example-draft").performScrollTo().performTextReplacement("수정한 기준")
        node("ai-add-example").assertIsNotEnabled()
        assertFalse(p.contains(AI_USAGE))
    }

    @Test fun previewWithoutKeyOrCallAndEditingClearsIt() {
        screen()
        node("ai-sample").performScrollTo().performClick()
        node("ai-preview").performScrollTo().assertIsNotEnabled()
        node("ai-comment").performScrollTo().performTextReplacement("사과😀")
        node("ai-counts").assertTextContains("댓글 3자", substring = true)
        node("ai-preview").performScrollTo().performClick()
        node("ai-preview-json").assertDoesNotExist()
        node("ai-preview-raw").performScrollTo().performClick()
        node("ai-preview-json").assertTextContains("p0_c0", substring = true)
        node("ai-preview-json").assertTextContains("사과😀", substring = true)
        node("ai-preview-json").performScrollTo()
        capture("beta4-preview")
        node("ai-title").performScrollTo().performTextReplacement("제목")
        node("ai-preview-json").assertDoesNotExist()
        assertFalse(p.contains(AI_USAGE))
        assertTrue(readAiClient(p).apiKey.isEmpty())
    }

    @Test fun oneCallPerDayResumesOnlyOutstandingItemsAndNoPartialActions() {
        p.edit().putInt(AI_DAILY_LIMIT, 1).putString(JEV_KEY, "offline").commit()
        var date = LocalDate.of(2026,12,31)
        var now = 1000L
        val meter = AiUsageMeter(p) { date }
        val sample = aiTestSample("제목", "본문", "댓글").posts.single()
        val request = AiFilterBatchRequest(listOf(sample.copy(comments = (1..32).map {
            sample.comments.single().copy(commentId = it.toString(), body = "댓글$it")
        })))
        val sent = mutableListOf<Int>()
        val client = AiFilterClient(readAiClient(p), meter = meter, clockMillis = { now }, decisionCaller = { payload ->
            val questions = payload.getJSONObject("questions")
            sent += questions.length()
            val answers = JSONObject()
            questions.keys().forEach { key ->
                answers.put(key, JSONObject().put("type", "noul").put("noul", if (key == "p0") 0.8 else 0.01))
            }
            JSONObject().put("answers", answers).toString()
        })
        repeat(2) {
            val held = client.evaluateBatch(request)
            assertEquals(AI_LIMIT_MESSAGE, held.failureReason)
            assertTrue(held.postDecisions.isEmpty())
            assertEquals(1L, meter.snapshot().day.calls)
        }
        date = date.plusDays(1)
        now += 86_400_000L
        val completed = client.evaluateBatch(request)
        assertNull(completed.failureReason)
        assertEquals(AiFilterDecisionType.REVIEW, completed.postDecisions.single().decision.type)
        assertEquals(32, completed.postDecisions.single().commentDecisions.size)
        assertEquals(listOf(32, 1), sent)
        assertEquals(1L, meter.snapshot().day.calls)
        assertEquals(32L, meter.snapshot().day.reused)
        assertNull(client.evaluateBatch(request).failureReason)
        assertEquals(listOf(32, 1), sent)
    }
}
