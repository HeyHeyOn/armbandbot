package com.heyheyon.armbandbot

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.heyheyon.armbandbot.ui.LocalIsDarkMode
import org.junit.*
import org.junit.Assert.*
import java.io.File

class AiBeta5AndroidTest {
    @get:Rule val compose = createComposeRule()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val id = "beta5_offline"
    private val p get() = inst.targetContext.getSharedPreferences("bot_prefs_$id", 0)
    private var parentEnabled = false

    @Before fun setup() { p.edit().clear().commit() }
    @After fun clear() { p.edit().clear().commit() }
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun screen(compact: Boolean = false) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalIsDarkMode provides compact,
                LocalDensity provides if (compact) Density(density.density, 1.2f) else density) {
                MaterialTheme {
                    Box(if (compact) Modifier.width(320.dp) else Modifier) {
                        AiFilterSettingsPanel(id, onEnabledChange = { parentEnabled = it })
                    }
                }
            }
        }
    }
    private fun capture(name: String) {
        compose.waitForIdle()
        SystemClock.sleep(450)
        val bitmap = checkNotNull(inst.uiAutomation.takeScreenshot())
        File(inst.targetContext.getExternalFilesDir(null), "beta5-$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test fun requiredAddressIsExplicitAndMasterNotifiesParent() {
        p.edit().putString("ai_filter_endpoint", "https://old.invalid").commit()
        screen()
        node("ai-readiness").assertTextContains("API 주소, API 키", substring = true)
        node("ai-endpoint").assertIsDisplayed()
        capture("setup")
        assertEquals("", readAiClient(p).endpoint)
        node("ai-master").assertIsOff().performClick()
        node("ai-fix-setup").assertExists().performClick()
        compose.runOnIdle { assertFalse(parentEnabled || p.getBoolean("is_ai_filter_mode", false)) }
        val endpoint = "https://example.invalid/v1/chat/completions"
        node("ai-endpoint").performScrollTo().performTextReplacement(endpoint)
        node("ai-api-key").performScrollTo().performTextReplacement("offline")
        node("ai-readiness").assertTextContains("필수 설정 완료")
        assertEquals(endpoint, readAiClient(p).endpoint)
        node("ai-master").assertIsOff().performClick()
        compose.runOnIdle { assertTrue(parentEnabled && p.getBoolean("is_ai_filter_mode", false)) }
        node("ai-master").performClick()
        compose.runOnIdle { assertFalse(parentEnabled || p.getBoolean("is_ai_filter_mode", true)) }
    }

    @Test fun draftSurvivesTabsAndOnlyValidNumbersAreSavedTogether() {
        screen(true)
        node("ai-tab-1").performClick()
        compose.onNodeWithText("댓글만").assertIsDisplayed()
        capture("compact")
        val timeout = node("ai-batch-3")
        timeout.performScrollTo().performTextReplacement("1")
        timeout.assertTextContains("1")
        node("ai-batch-apply").assertIsNotEnabled()
        timeout.performScrollTo().performTextReplacement("120")
        node("ai-tab-0").performClick()
        node("ai-tab-1").performClick()
        timeout.performScrollTo().assertTextContains("120")
        node("ai-batch-0").performScrollTo().performTextReplacement("8")
        timeout.performScrollTo().performTextReplacement("301")
        node("ai-batch-apply").performScrollTo().assertIsNotEnabled()
        assertFalse(p.contains("ai_filter_batch_max_posts"))
        assertEquals(20000, readAiClient(p).timeoutMs)
        timeout.performScrollTo().performTextReplacement("120")
        node("ai-batch-apply").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(120000, readAiClient(p).timeoutMs)
        assertEquals(8, p.getInt("ai_filter_batch_max_posts", 0))
        timeout.performScrollTo().performTextReplacement("10")
        node("ai-batch-apply-cancel").performScrollTo().performClick()
        timeout.assertTextContains("120")
    }

    @Test fun resetRequiresConfirmationAndInheritedModeIsShown() {
        p.edit().putString("ai_filter_system_prompt", "직접 작성").putString("ai_filter_user_prompt", "내 기준")
            .putString("block_process_mode", "HOLD").commit()
        screen()
        node("ai-tab-2").performClick()
        node("ai-effective-action").assertTextContains("봇 기본 · 보류")
        node("ai-custom-action").assertIsOff().performClick()
        node("ai-effective-action").assertTextContains("개별 차단 설정 · 보류")
        capture("action")
        node("ai-tab-0").performClick()
        node("ai-system-expand").performScrollTo().performClick()
        node("ai-reset-request").performScrollTo().performClick()
        compose.onNodeWithText("취소").performClick()
        assertEquals("직접 작성", readAiClient(p).systemPrompt)
        node("ai-reset-request").performScrollTo().performClick()
        node("ai-reset-confirm").performClick()
        compose.waitForIdle()
        assertEquals(DefaultAiFilterSystemPrompt, readAiClient(p).systemPrompt)
        assertEquals("내 기준", readAiClient(p).userPrompt)
    }

    @Test fun reviewOnlyHidesInactiveOverrideWithoutErasingIt() {
        p.edit().putString("ai_filter_provider", JEV_PROVIDER).putBoolean("ai_use_custom_action_config", true)
            .putString("ai_block_process_mode", "DELETE").commit()
        screen(true)
        node("ai-tab-2").performClick()
        node("ai-effective-action").assertTextContains("보류만", substring = true)
        node("ai-custom-action").assertDoesNotExist()
        node("jev-auto").performScrollTo().performClick()
        node("jev-confirm-action").assertTextContains("글이나 댓글만 삭제", substring = true)
        node("jev-confirm").performClick()
        node("ai-effective-action").assertTextContains("개별 차단 설정 · 삭제만")
        node("ai-custom-action").assertIsOn()
    }
}
