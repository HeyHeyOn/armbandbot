package com.heyheyon.armbandbot

import android.content.Context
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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AiFilterBatchUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun timerExplanationIsVisibleWithBothThemesAndExistingValuesAreRetained() {
        val id = "ai_timer_fixture"
        val prefs = InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("bot_prefs_$id", Context.MODE_PRIVATE)
        val dark = mutableStateOf(false)
        try {
            prefs.edit().clear().putInt("ai_filter_batch_max_wait_sec", 42).commit()
            compose.setContent {
                CompositionLocalProvider(LocalIsDarkMode provides dark.value) {
                    MaterialTheme {
                        AiFilterSettingsPanel(id)
                    }
                }
            }
            compose.onNodeWithTag("ai-tab-1").performClick()
            for (theme in listOf(false, true)) {
                compose.runOnIdle { dark.value = theme }
                compose.onNodeWithText("첫 글의 대기 시간", substring = true).performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("최대 대기 시간(초)").performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("42").assertExists()
            }
            assertEquals(42, prefs.getInt("ai_filter_batch_max_wait_sec", 0))
        } finally { prefs.edit().clear().commit() }
    }
}
