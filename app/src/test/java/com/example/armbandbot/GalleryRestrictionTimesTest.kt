package com.heyheyon.armbandbot

import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryRestrictionTimesTest {
    @Test fun sevenDaysRetainsServerMinuteValueForBothControls() {
        assertEquals(7 * 24 * 60, galleryMobileRestrictionMinutes(10080))
        assertEquals(7 * 24 * 60, galleryMobileIpRangeRestrictionMinutes(10080))
        assertEquals("7일", galleryMobileRestrictionTimes[10080])
        assertEquals("7일", galleryMobileIpRangeRestrictionTimes[10080])
    }

    @Test fun existingChoicesAndInvalidPreferenceFallbackArePreserved() {
        listOf(10, 30, 60, 180, 720, 1440, 2880, 10080).forEach {
            assertEquals(it, galleryMobileRestrictionMinutes(it))
        }
        listOf(60, 180, 360, 720, 1440, 2880, 10080).forEach {
            assertEquals(it, galleryMobileIpRangeRestrictionMinutes(it))
        }
        for (invalid in listOf(-1, 0, 7, 168, Int.MAX_VALUE)) {
            assertEquals(720, galleryMobileRestrictionMinutes(invalid))
            assertEquals(1440, galleryMobileIpRangeRestrictionMinutes(invalid))
        }
    }
    private fun exported(ints: Map<String, Int>) = BotSettingsExport(
        botName = "통피 시간", strings = emptyMap(), booleans = emptyMap(),
        ints = ints, floats = emptyMap(), stringSets = emptyMap()
    )

    @Test fun settingsJsonRoundTripKeepsSevenDays() {
        val minutes = mapOf("gallery_setting_mobile_time_minutes" to 10080, "gallery_setting_mobile_ips_time_minutes" to 10080)
        val restored = prepareImportedSettingsForNewBot(parseAndMigrateBotSettingsExport(exported(minutes).toJson()))
        minutes.forEach { (key, value) -> assertEquals(value, restored[key]) }
        assertEquals(false, restored["is_running"])
    }

    @Test fun olderSettingsFilesKeepExistingTimeDefaults() {
        val restored = parseAndMigrateBotSettingsExport(exported(emptyMap()).toJson())
        assertEquals(720, restored.ints["gallery_setting_mobile_time_minutes"])
        assertEquals(1440, restored.ints["gallery_setting_mobile_ips_time_minutes"])
    }
}
