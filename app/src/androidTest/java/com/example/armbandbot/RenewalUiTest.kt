package com.heyheyon.armbandbot

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.heyheyon.armbandbot.ui.botColors
import org.junit.*
import org.junit.Assert.*

class RenewalUiTest {
    @get:Rule val compose=createComposeRule()
    private val p get()=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("renewal_ui",Context.MODE_PRIVATE)
    @Before fun start() {p.edit().clear().putString("target_urls","https://gall.dcinside.com/mgallery/board/lists/?id=test").commit()}
    @After fun cleanup(){p.edit().clear().commit()}
    @Test fun lightListAndConfirmation() = checkUi(false)
    @Test fun darkListAndConfirmation() = checkUi(true)
    private fun checkUi(dark:Boolean) {
        compose.setContent {MaterialTheme {RenewalScreen(p,botColors(dark)) {}}}
        compose.onNodeWithTag("renew-switch").assertIsOff()
        compose.onNodeWithText("test · 마이너",substring=true).performScrollTo().performClick()
        compose.onNodeWithTag("remote-cloud-renewal").performScrollTo().performClick()
        compose.onNodeWithTag("remote-list-dialog").assertExists()
        compose.onNodeWithText("취소").performClick()
        compose.onNodeWithText("식별코드 목록").performScrollTo().performClick()
        compose.onNodeWithTag("list-search-editor").performTextInput("sample123\nsample123")
        compose.onNodeWithText("저장").performClick()
        compose.waitForIdle()
        assertEquals("sample123",p.getString(RENEW_IDS,null))
        compose.onNodeWithTag("renew-edit").performScrollTo().performClick()
        compose.onNodeWithText("1시간").performClick()
        compose.onNodeWithText("저장").performClick()
        compose.waitForIdle()
        assertEquals(1,p.getInt(RENEW_HOURS,0))
        compose.onNodeWithTag("renew-switch").performScrollTo().performClick()
        compose.onNodeWithText("취소").performClick()
        compose.onNodeWithTag("renew-switch").assertIsOff().performClick()
        compose.onNodeWithTag("renew-confirm").performClick()
        compose.onNodeWithTag("renew-switch").assertIsOn()
        compose.onNodeWithTag("renew-edit").assertIsNotEnabled()
        compose.onNodeWithTag("renew-switch").performClick().assertIsOff()
    }
}
