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
import org.junit.*
import org.junit.Assert.*

class JevAndroidTest {
    @get:Rule val compose = createComposeRule()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val id = "jev_offline_fixture"
    private val p get() = inst.targetContext.getSharedPreferences("bot_prefs_$id", Context.MODE_PRIVATE)
    @Before fun init() {
        p.edit().clear().putString("ai_filter_provider", JEV_PROVIDER)
            .putString("ai_filter_api_key", "unused-legacy")
            .putString("ai_filter_model", "legacy-model")
            .putString("ai_filter_endpoint", "https://example.invalid/legacy")
            .putBoolean("ai_filter_use_custom_endpoint", true).commit()
    }
    @After fun clear() { p.edit().clear().commit() }

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = checkNotNull(inst.uiAutomation.takeScreenshot())
        File(inst.targetContext.getExternalFilesDir(null), "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
    @Test fun dedicatedCredentialsPolicyAndSafeBackup() {
        assertEquals("", readAiClient(p).apiKey)
        p.edit().putString(JEV_KEY, "placeholder-token").putString(JEV_PROMPT, "광고 제외 기준")
            .putInt(JEV_REVIEW, 60).putInt(JEV_BLOCK, 90).putBoolean(JEV_AUTO, true).commit()
        val client = readAiClient(p)
        assertEquals("placeholder-token", client.apiKey)
        assertEquals("openrouter.ai", AiFilterClient(client).endpointHost())
        assertEquals(JEV_MODEL, client.model)
        assertFalse(client.reviewMode)
        val export = exportBotSettings(p).toJson()
        assertFalse(export.toString().contains("placeholder-token"))
        assertFalse(export.toString().contains("unused-legacy"))
        val imported = prepareImportedSettingsForNewBot(parseAndMigrateBotSettingsExport(export))
        assertEquals(60, imported[JEV_REVIEW])
        assertEquals(90, imported[JEV_BLOCK])
        assertEquals("광고 제외 기준", imported[JEV_PROMPT])
        assertNotEquals(true, imported[JEV_AUTO])
        p.edit().putString("ai_filter_provider", "custom_openai").commit()
        val legacy = readAiClient(p)
        assertEquals("unused-legacy", legacy.apiKey)
        assertEquals("legacy-model", legacy.model)
        assertEquals("https://example.invalid/legacy", legacy.endpoint)
    }

    @Test fun platformJsonAndUserThresholdsRouteCommentToReviewThenBlock() {
        p.edit().putString(JEV_KEY, "fixture").putString(JEV_PROMPT, "광고 금지").commit()
        val sample = aiTestSample("제목", "본문", "광고")
        var calls = 0
        fun test() = AiFilterClient(readAiClient(p), preview = true, decisionCaller = { json ->
            calls++
            assertEquals("본문", json.getJSONObject("state").getJSONObject("items").getJSONObject("p0").getString("body"))
            """{"answers":{"p0_c0":{"type":"noul","noul":0.96},"p0":{"type":"noul","noul":0.1}}}"""
        }).evaluateBatch(sample)
        val first = test()
        assertEquals(AiFilterDecisionType.REVIEW, first.postDecisions.single().commentDecisions.single().decision.type)
        assertTrue(aiTestResult(first, false, true).contains("보류 · Jev 위반 확률 96%"))
        p.edit().putBoolean(JEV_AUTO, true).commit()
        assertTrue(aiTestResult(test(), false, true).contains("차단 대상"))
        p.edit().putInt(JEV_BLOCK, 97).commit()
        assertTrue(aiTestResult(test(), false, true).contains("보류"))
        assertEquals(3, calls)
    }

    @Test fun bothThemesThresholdEditsAndNoKeyDialogs() {
        val dark = mutableStateOf(false)
        compose.setContent {
            CompositionLocalProvider(LocalIsDarkMode provides dark.value) {
                MaterialTheme {
                    AiFilterSettingsPanel(id)
                }
            }
        }
        fun node(tag: String) = compose.onNodeWithTag(tag)
        node("jev-policy").performScrollTo().performTextReplacement("구매 링크를 포함한 광고를 금지합니다.")
        node("jev-review").performScrollTo().performTextReplacement("98")
        node("jev-save").performScrollTo().assertIsNotEnabled()
        assertEquals(70, readAiClient(p).thresholds.review)
        node("jev-review").performScrollTo().performTextReplacement("65")
        node("jev-save").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(65, readAiClient(p).thresholds.review)
        node("ai-tab-2").performClick()
        node("jev-auto").performScrollTo().assertIsOff().performClick()
        node("jev-confirm").performClick()
        compose.waitForIdle()
        assertFalse(readAiClient(p).reviewMode)
        node("jev-auto").performClick()
        node("ai-tab-0").performClick()
        for (theme in listOf(false, true)) {
            compose.runOnIdle { dark.value = theme }
            node("ai-sample").performScrollTo().assertIsDisplayed()
            capture("jev-settings-$theme")
        }
        for (tag in listOf("ai-connect", "ai-sample")) {
            node(tag).performScrollTo().performClick()
            if (tag == "ai-sample") node("ai-body").assertExists()
            node("ai-run").performClick()
            node("ai-result").assertTextContains("API 키를 입력하세요.")
            capture(tag)
            compose.onNodeWithText("닫기").performClick()
        }
    }
}
