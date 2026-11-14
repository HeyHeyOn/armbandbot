package com.heyheyon.armbandbot

import org.junit.Assert.*
import org.junit.Test

/** 1.8.2-beta1: unverified-response backoff, notification text/tab, DB record filter toggles, notification hand-off. */
class Beta182PolicyTest {
    @Test fun unverifiedCyclesBackOffUpToTenMinutesAndResetWhenRecognised() {
        assertEquals(30_000L, unverifiedCycleDelay(30_000L, 0))
        assertEquals(30_000L, unverifiedCycleDelay(30_000L, 1))
        assertEquals(60_000L, unverifiedCycleDelay(30_000L, 2))
        assertEquals(240_000L, unverifiedCycleDelay(30_000L, 4))
        assertEquals(UNVERIFIED_MAX_DELAY_MS, unverifiedCycleDelay(30_000L, 6))
        assertEquals(UNVERIFIED_MAX_DELAY_MS, unverifiedCycleDelay(30_000L, 500))
        // A user cycle longer than the cap is never shortened.
        assertEquals(20 * 60_000L, unverifiedCycleDelay(20 * 60_000L, 3))
        assertEquals(1_000L, unverifiedCycleDelay(0L, 1))
    }

    @Test fun notificationNamesPostAndMatchedRule() {
        val text = blockNotificationText("금지어 필터 사유로 게시글이 삭제 처리되었습니다.", "번호: 123", "일반 금지어 '토토' 일치")
        assertEquals("금지어 필터 사유로 게시글이 삭제 처리되었습니다.\n번호: 123\n사유: 일반 금지어 '토토' 일치", text)
        val long = blockNotificationText("요약", "", "가".repeat(300) + "\n  끝")
        assertEquals(2, long.lines().size)
        assertTrue(long.lines()[1].length <= "사유: ".length + 120)
        assertEquals("요약", blockNotificationText("요약", " ", " "))
    }

    @Test fun holdNotificationsOpenHoldTabOthersOpenActionTab() {
        assertEquals(2, notificationDbTab("keyword 보류 처리됨"))
        assertEquals(1, notificationDbTab("유저 삭제 처리됨"))
        assertEquals(1, notificationDbTab("AI 필터 차단 처리됨"))
    }

    @Test fun recordFilterAllTogglesBetweenAllAndNoneAndEmptyCannotApply() {
        val inventory = setOf("g1", "g2")
        assertEquals(emptySet<String>(), toggleAllRecordGalleries(null))
        assertNull(toggleAllRecordGalleries(setOf("g1")))
        assertNull(toggleAllRecordGalleries(emptySet()))
        assertEquals(setOf("g2"), toggleRecordGallery(null, "g1", inventory))
        assertEquals(setOf("g1"), toggleRecordGallery(emptySet(), "g1", inventory))
        assertEquals(DashboardRecordScope.Selected(emptySet()), toggleAllRecordScopes(DashboardRecordScope.All))
        assertEquals(DashboardRecordScope.All, toggleAllRecordScopes(DashboardRecordScope.Exact("a")))
        assertEquals(DashboardRecordScope.Exact("b"), toggleRecordScope(DashboardRecordScope.All, "a", setOf("a", "b")))
        assertEquals(DashboardRecordScope.Exact("a"), toggleRecordScope(DashboardRecordScope.Selected(emptySet()), "a", setOf("a", "b")))
        assertTrue(recordFilterApplicable(null, DashboardRecordScope.All))
        assertFalse(recordFilterApplicable(emptySet(), DashboardRecordScope.All))
        assertFalse(recordFilterApplicable(null, DashboardRecordScope.Selected(emptySet())))
        assertTrue(recordFilterApplicable(setOf("g1"), DashboardRecordScope.Exact("a")))
    }

    @Test fun notificationHandOffIsOneShotAndExpires() {
        DbDashboardLaunch.consumeTab(0)
        DbDashboardLaunch.request(2, now = 1_000)
        assertTrue(DbDashboardLaunch.hasPending(now = 2_000))
        assertEquals(2, DbDashboardLaunch.consumeTab(now = 2_000))
        assertEquals(0, DbDashboardLaunch.consumeTab(now = 2_000))
        DbDashboardLaunch.request(1, now = 1_000)
        assertFalse(DbDashboardLaunch.hasPending(now = 20_000))
        assertEquals(0, DbDashboardLaunch.consumeTab(now = 20_000))
        DbDashboardLaunch.request(9, now = 0)
        assertEquals(2, DbDashboardLaunch.consumeTab(now = 0))
    }
}
