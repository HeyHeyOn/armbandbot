package com.heyheyon.armbandbot

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.heyheyon.armbandbot.ui.LocalIsDarkMode
import org.junit.*
import org.junit.Assert.*

class AiBeta9AndroidTest {
    @get:Rule val compose = createComposeRule()
    private val id = "beta9_offline"
    private val p get() = InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("bot_prefs_$id", 0)
    private var exits = 0
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun back() = compose.onNodeWithContentDescription("뒤로").performClick()
    @Before fun setup() {
        p.edit().clear().putString("ai_filter_provider", JEV_PROVIDER).putString(JEV_PROMPT, "광고").commit()
    }
    @After fun cleanup() { p.edit().clear().commit() }
    private fun screen() {
        compose.setContent {
            CompositionLocalProvider(LocalIsDarkMode provides true) {
                MaterialTheme { AiFilterSettingsPanel(id, onBack = { exits++ }) }
            }
        }
    }

    private fun choose(label: String) {
        node("ai-provider").performScrollTo().performClick()
        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()
    }

    @Test fun hiddenInvalidThresholdDoesNotInterceptExit() {
        screen()
        node("jev-review").performScrollTo().performTextReplacement("99")
        choose("Groq")
        back()
        compose.waitForIdle()
        assertEquals(1, exits)
        node("ai-invalid-labels").assertDoesNotExist()
        assertFalse(p.contains(JEV_REVIEW))
    }

    @Test fun changingProviderNeverSavesHiddenThresholdWithLimit() {
        p.edit().putInt(JEV_REVIEW, 64).commit()
        screen()
        node("jev-review").performScrollTo().performTextReplacement("73")
        choose("Gemini 직접 연결")
        node("ai-tab-1").performClick()
        node("ai-unlimited").performScrollTo().performClick()
        back()
        compose.onNodeWithText("Jev 확률 기준", substring = true).assertDoesNotExist()
        node("ai-apply-exit").performClick()
        compose.waitForIdle()
        assertEquals(1, exits)
        assertEquals(500, p.getInt(AI_DAILY_LIMIT, 0))
        assertEquals(64, p.getInt(JEV_REVIEW, 0))
    }

    @Test fun switchingBackKeepsDraftUntilExplicitApply() {
        screen()
        node("jev-block").performScrollTo().performTextReplacement("88")
        choose("Groq")
        choose("Jev (OpenRouter) · 추천")
        node("jev-block").performScrollTo().assertTextContains("88")
        assertFalse(p.contains(JEV_BLOCK))
        back()
        compose.onNodeWithText("Jev 확률 기준").assertExists()
        node("ai-apply-exit").performClick()
        compose.waitForIdle()
        assertEquals(88, p.getInt(JEV_BLOCK, 0))
    }

    @Test fun unsetCustomDurationUsesBotDefaultWithoutWritingItBack() {
        p.edit().putInt("block_duration_hours", 168).putBoolean(JEV_AUTO, true)
            .putInt("ai_block_duration_hours", -1).putBoolean("ai_use_custom_action_config", true).commit()
        screen()
        node("ai-tab-2").performClick()
        node("ai-effective-action").assertTextContains("7일", substring = true)
        node("ai-block-duration").performScrollTo().assertTextContains("7일", substring = true)
        node("ai-legacy-duration").assertDoesNotExist()
        assertEquals(-1, p.getInt("ai_block_duration_hours", 0))
        node("ai-block-duration").performClick()
        compose.onNodeWithText("6시간").performClick()
        node("ai-effective-action").assertTextContains("6시간", substring = true)
        assertEquals(6, p.getInt("ai_block_duration_hours", 0))
        assertEquals(168, p.getInt("block_duration_hours", 0))
    }

    @Test fun inheritedLegacyDurationNamesTheActualMenuAndPreservesItsValue() {
        p.edit().putInt("block_duration_hours", 12).putBoolean(JEV_AUTO, true).commit()
        screen()
        node("ai-tab-2").performClick()
        compose.onNodeWithText("‘차단 기본 설정’에서", substring = true).performScrollTo().assertIsDisplayed()
        assertEquals(12, p.getInt("block_duration_hours", 0))
    }
}
