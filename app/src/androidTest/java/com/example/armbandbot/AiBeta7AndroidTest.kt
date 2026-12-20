package com.heyheyon.armbandbot

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.heyheyon.armbandbot.ui.LocalIsDarkMode
import org.junit.*
import org.junit.Assert.*

class AiBeta7AndroidTest {
    @get:Rule val compose = createComposeRule()
    private val id = "beta7_offline"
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

    @Test fun confirmationShowsEffectiveActionAndCancelKeepsReviewMode() {
        p.edit().putInt(JEV_BLOCK, 89).putInt("block_duration_hours", 168)
            .putString("ai_block_process_mode", "HOLD").putBoolean("ai_use_custom_action_config", false).commit()
        screen()
        node("ai-tab-2").performClick()
        node("jev-auto").performScrollTo().performClick()
        node("jev-confirm-action").assertTextContains("89%", substring = true)
            .assertTextContains("7일", substring = true).assertTextContains("삭제합니다", substring = true)
        assertFalse(p.getBoolean(JEV_AUTO, false))
        node("jev-cancel").performClick()
        node("jev-auto").assertIsOff().performClick()
        node("jev-confirm").performClick()
        node("jev-auto").assertIsOn().performClick()
        node("jev-auto").assertIsOff()
        node("jev-confirm").assertDoesNotExist()
        assertFalse(p.getBoolean(JEV_AUTO, false))
    }

    @Test fun existingEnabledButUnconfiguredBotShowsAndClearsWarning() {
        p.edit().putBoolean("is_ai_filter_mode", true).commit()
        screen()
        node("ai-paused").assertIsDisplayed()
        node("ai-readiness").assertTextContains("설정 필요 · API 키")
        node("ai-provider").assertTextContains("Jev (OpenRouter)")
        node("jev-key").performScrollTo().performTextReplacement("offline")
        node("ai-paused").assertDoesNotExist()
        node("ai-readiness").assertTextContains("필수 설정 완료")
        assertTrue(p.getBoolean("is_ai_filter_mode", false))
    }

    @Test fun limitPrefillIsReversibleUntilExplicitApply() {
        screen()
        node("ai-tab-1").performClick()
        node("ai-unlimited").performScrollTo().performClick()
        node("ai-limit").assertTextContains("500")
        node("ai-limit").performScrollTo().performTextReplacement("41")
        node("ai-unlimited").performScrollTo().performClick()
        node("ai-unlimited").performScrollTo().performClick()
        node("ai-limit").assertTextContains("41")
        assertEquals(0, p.getInt(AI_DAILY_LIMIT, 0))
        node("ai-save-limit").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(41, p.getInt(AI_DAILY_LIMIT, 0))
    }

    @Test fun mixedExitSavesIndependentFieldsAndPreservesInvalidThresholdPair() {
        p.edit().putInt(JEV_REVIEW, 70).putInt(JEV_BLOCK, 95).putInt("ai_filter_timeout_sec", 30).commit()
        screen()
        node("jev-review").performScrollTo().performTextReplacement("99")
        node("jev-block").performScrollTo().performTextReplacement("91")
        node("ai-tab-1").performClick()
        node("ai-unlimited").performScrollTo().performClick()
        node("ai-batch-0").performScrollTo().performTextReplacement("9")
        node("ai-batch-3").performScrollTo().performTextReplacement("301")
        node("ai-tab-2").performClick()
        back()
        node("ai-invalid-labels").assertTextContains("Jev 확률 기준", substring = true)
            .assertTextContains("응답 제한 시간", substring = true)
        node("ai-valid-labels").assertTextContains("하루 호출 한도", substring = true)
            .assertTextContains("최대 글 수", substring = true)
        node("ai-apply-exit").performClick()
        compose.waitForIdle()
        assertEquals(1, exits)
        assertEquals(500, p.getInt(AI_DAILY_LIMIT, 0))
        assertEquals(9, p.getInt(AiBatchField.POSTS.pref, 0))
        assertEquals(30, p.getInt(AiBatchField.TIMEOUT.pref, 0))
        assertEquals(70, p.getInt(JEV_REVIEW, 0))
        assertEquals(95, p.getInt(JEV_BLOCK, 0))
    }
}
