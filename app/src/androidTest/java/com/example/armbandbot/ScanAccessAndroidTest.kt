package com.heyheyon.armbandbot

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.heyheyon.armbandbot.ui.botColors
import org.junit.*
import org.junit.Assert.*

class ScanAccessAndroidTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val id = "scan_access_ui_fixture"
    private val prefs get() = context.getSharedPreferences(id, Context.MODE_PRIVATE)
    private val key = PostKey("M", "test", "101")
    private val error = ScanDenied(ScanStep.DETAIL, key, 403, true, 0)
    @Before @After fun clearFixtures() {
        prefs.edit().clear().commit()
        context.scanAccessPrefs(id).edit().clear().commit()
    }

    @Test fun waitingStatusAndRecoveryAreVisible() {
        prefs.edit().putString("saved_cookie", "synthetic").commit()
        val state = ScanAccess(context.scanAccessPrefs(id))
        compose.setContent { MaterialTheme {
            BotRunStatusPill(rememberBotRunStatus(prefs, true, id), botColors(false))
        } }
        compose.onNodeWithText("실행 중").assertIsDisplayed()
        compose.runOnIdle { state.denied(error, System.currentTimeMillis(), 1000) }
        compose.onNodeWithText("접근 제한", substring = true).assertIsDisplayed()
        compose.runOnIdle { state.success(ScanStep.DETAIL, key) }
        compose.onNodeWithText("실행 중").assertIsDisplayed()
    }

    @Test fun restoredCooldownIsPerBotAndListDoesNotClearDetail() {
        val state = ScanAccess(context.scanAccessPrefs(id))
        state.denied(error, 1000, 1000)
        val restored = ScanAccess(context.scanAccessPrefs(id))
        assertEquals(59_000L, restored.remaining(2000))
        assertEquals(0L, ScanAccess(context.scanAccessPrefs(id + "_other")).remaining(2000))
        assertEquals(key, restored.pending)
        assertFalse(restored.success(ScanStep.LIST))
        assertEquals(120_000L, restored.denied(ScanDenied(ScanStep.COMMENTS, key, 429, false, 0), 61000, 0))
        assertFalse(restored.success(ScanStep.DETAIL, key))
        assertTrue(restored.success(ScanStep.COMMENTS, key))
        assertNull(state.pending)
        assertEquals(0, state.attempt)
    }
}
