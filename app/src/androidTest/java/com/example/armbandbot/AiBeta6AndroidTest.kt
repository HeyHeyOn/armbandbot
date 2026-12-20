package com.heyheyon.armbandbot

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.heyheyon.armbandbot.ui.LocalIsDarkMode
import org.junit.*
import org.junit.Assert.*

class AiBeta6AndroidTest {
    @get:Rule val compose = createComposeRule()
    private val id = "beta6_offline"
    private val p get() = InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("bot_prefs_$id", 0)
    private var exits = 0
    private lateinit var dispatcher: androidx.activity.OnBackPressedDispatcher
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun back() = compose.onNodeWithContentDescription("뒤로").performClick()
    @Before fun setup() {
        p.edit().clear().putString("ai_filter_provider", JEV_PROVIDER).putString(JEV_PROMPT, "광고").commit()
    }
    @After fun cleanup() { p.edit().clear().commit() }
    private fun screen() {
        compose.setContent {
            CompositionLocalProvider(LocalIsDarkMode provides true) {
                dispatcher = checkNotNull(androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                MaterialTheme { AiFilterSettingsPanel(id, onBack = { exits++ }) }
            }
        }
    }

    @Test fun changedNumbersFromThreeGroupsCanBeAppliedOnExit() {
        screen()
        node("jev-review").performScrollTo().performTextReplacement("61")
        node("ai-pending-test").assertExists()
        node("ai-sample").assertIsNotEnabled()
        node("ai-tab-1").performClick()
        node("ai-unlimited").performScrollTo().assertIsOn().performClick()
        node("ai-limit").performScrollTo().performTextReplacement("14")
        node("ai-batch-0").performScrollTo().performTextReplacement("8")
        node("ai-tab-2").performClick()
        back()
        node("ai-keep-editing").performClick()
        assertFalse(p.contains(AI_DAILY_LIMIT))
        assertEquals(0, exits)
        back()
        node("ai-apply-exit").performClick()
        compose.waitForIdle()
        assertEquals(1, exits)
        assertEquals(61, p.getInt(JEV_REVIEW, 0))
        assertEquals(14, p.getInt(AI_DAILY_LIMIT, 0))
        assertEquals(8, p.getInt(AiBatchField.POSTS.pref, 0))
    }

    @Test fun invalidDraftBlocksApplyAndCanBeDiscarded() {
        screen()
        node("jev-review").performScrollTo().performTextReplacement("99")
        node("ai-tab-2").performClick()
        // Exercise the app's back handler independently of the IME. Signed UI also uses KEYCODE_BACK.
        compose.runOnIdle { dispatcher.onBackPressed() }
        node("ai-keep-editing").assertIsDisplayed()
        node("ai-apply-exit").assertDoesNotExist()
        node("ai-discard-exit").performClick()
        compose.waitForIdle()
        assertEquals(1, exits)
        assertFalse(p.contains(JEV_REVIEW))
    }

    @Test fun oldDurationIsPreservedUntilNewSharedDurationSelected() {
        p.edit().putBoolean(JEV_AUTO, true).putBoolean("ai_use_custom_action_config", true)
            .putInt("ai_block_duration_hours", 720).commit()
        screen()
        node("ai-tab-2").performClick()
        node("ai-effective-action").assertTextContains("720시간", substring = true)
        node("ai-legacy-duration").performScrollTo().assertIsDisplayed()
        node("ai-block-duration").performScrollTo().performClick()
        assertEquals(720, p.getInt("ai_block_duration_hours", 0))
        compose.onNodeWithText("12시간").assertDoesNotExist()
        compose.onNodeWithText("336시간 (14일)").performScrollTo().performClick()
        node("ai-effective-action").assertTextContains("14일", substring = true)
        node("ai-legacy-duration").assertDoesNotExist()
        assertEquals(336, p.getInt("ai_block_duration_hours", 0))
    }

    @Test fun listEntryRequiresSetupAndOffersNavigation() {
        var opened = false
        compose.setContent {
            CompositionLocalProvider(LocalIsDarkMode provides false) {
                MaterialTheme { AiFilterListItem(p, false, { fail("incomplete setup") }, { opened = true }) }
            }
        }
        compose.onNodeWithText("설정 필요 · API 키").assertExists()
        compose.onNode(isToggleable()).performClick()
        node("ai-fix-setup").performClick()
        compose.runOnIdle { assertTrue(opened) }
        assertFalse(p.contains("is_ai_filter_mode"))
    }
}
