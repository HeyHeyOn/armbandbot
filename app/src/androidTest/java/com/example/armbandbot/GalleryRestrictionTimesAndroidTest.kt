package com.heyheyon.armbandbot

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.heyheyon.armbandbot.ui.LocalIsDarkMode
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class GalleryRestrictionTimesAndroidTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val bot = "gallery_seven_days_fixture"
    private val p get() = context.getSharedPreferences("bot_prefs_$bot", Context.MODE_PRIVATE)
    private fun assertRuntime(prefs: SharedPreferences) {
        val load = BotService::class.java.getDeclaredMethod("loadBotConfig", String::class.java, SharedPreferences::class.java).apply { isAccessible = true }
        val config = load.invoke(BotService(), bot, snapshotScanPreferences(prefs))!!
        for (name in listOf("gallerySettingMobileTimeMinutes", "gallerySettingMobileIpsTimeMinutes")) {
            assertEquals(10080, config.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(config))
        }
    }
    @org.junit.Before fun prepare() {
        GlobalBotState.initDb(context)
        p.edit().clear().putString("saved_cookie", "local-ui-no-network")
            .putBoolean("gallery_setting_refresh_enabled", true).putBoolean("gallery_setting_mobile_use", true)
            .putBoolean("gallery_setting_mobile_ips_use", true).commit()
    }
    @org.junit.After fun cleanup() { p.edit().clear().commit() }

    @Test fun actualPageSavesSevenDaysInBothThemesAndRetainsOnReentry() {
        val dark = mutableStateOf(false)
        compose.setContent { MaterialTheme(colorScheme = if (dark.value) darkColorScheme() else lightColorScheme()) {
            CompositionLocalProvider(LocalIsDarkMode provides dark.value) { key(dark.value) { BotDetailScreen(bot, false, {}, {}) } }
        } }
        for (theme in listOf(false, true)) {
            compose.runOnIdle { dark.value = theme }
            compose.onNodeWithTag("bot-tab-automation").performClick()
            compose.onNodeWithText("갤러리 설정 자동 갱신").performScrollTo().performClick()
            for ((control, preference) in listOf("mobile_time" to "gallery_setting_mobile_time_minutes", "mobile_ips_time" to "gallery_setting_mobile_ips_time_minutes")) {
                compose.onNodeWithTag("gallery-time-$control").performScrollTo().performClick()
                compose.onNodeWithTag("gallery-time-$control-10080").performScrollTo().assertIsDisplayed().performClick()
                assertEquals(10080, p.getInt(preference, 0))
            }
            assertRuntime(p)
            compose.onNodeWithContentDescription("뒤로").performClick()
            compose.onNodeWithText("갤러리 설정 자동 갱신").performScrollTo().performClick()
            compose.onNodeWithTag("gallery-time-mobile_time").performScrollTo().assertTextContains("7일")
            compose.onNodeWithTag("gallery-time-mobile_ips_time").performScrollTo().assertTextContains("7일")
            compose.waitForIdle()
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            Thread.sleep(350) // Let the system compositor present the asserted Compose frame.
            val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            File(context.getExternalFilesDir(null), "seven-days-${if(theme) "dark" else "light"}.png").outputStream().use {
                checkNotNull(image).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }; image?.recycle()
        }
    }

    @Test fun settingsExportImportRetainsSevenDaysAndKeepsRestoredBotStopped() {
        val file = File(context.cacheDir, "gallery-seven-days-backup.json")
        val master = context.getSharedPreferences("bot_master", Context.MODE_PRIVATE)
        val oldIds = master.getString("bot_ids_list", null)
        var restoredId: String? = null
        try {
            p.edit().putInt("gallery_setting_mobile_time_minutes", 10080).putInt("gallery_setting_mobile_ips_time_minutes", 10080).commit()
            assertRuntime(p)
            writeBotSettingsJson(context, Uri.fromFile(file).toString(), exportBotSettings(context, bot))
            restoredId = importBotSettingsAsNewBot(context, Uri.fromFile(file).toString())
            val restored = context.getSharedPreferences("bot_prefs_$restoredId", Context.MODE_PRIVATE)
            assertRuntime(restored)
            assertFalse(restored.getBoolean("is_running", true))
            // The existing settings-file format restores gallery automation disabled.
            assertFalse(restored.getBoolean("gallery_setting_refresh_enabled", true))
        } finally {
            restoredId?.let { context.getSharedPreferences("bot_prefs_$it", Context.MODE_PRIVATE).edit().clear().commit() }
            master.edit().apply { if(oldIds == null) remove("bot_ids_list") else putString("bot_ids_list", oldIds) }.commit()
            file.delete()
        }
    }
}
