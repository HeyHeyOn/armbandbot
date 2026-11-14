package com.heyheyon.armbandbot

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** 331: "전체" selects or clears every item, and an empty choice cannot be applied. */
class RecordFilterToggleAllUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun allTogglesClearAndRestoreAndEmptyBlocksApply() {
        var gallery: Set<String>? = setOf("unset")
        var scope: DashboardRecordScope? = null
        val options = dashboardScopeOptions(listOf(DashboardScopeBot("a", "A", true), DashboardScopeBot("b", "B", true)), emptySet())
        compose.setContent { MaterialTheme {
            DashboardRecordFilterDialog(null, DashboardRecordScope.All, listOf("g1", "g2"), options, true,
                onDismiss = {}, onApply = { g, s -> gallery = g; scope = s })
        } }
        compose.onNodeWithTag("record-filter-gallery-ALL").performClick().assertIsOff()
        listOf("g1", "g2").forEach { compose.onNodeWithTag("record-filter-gallery-$it").assertIsOff() }
        compose.onNodeWithTag("record-filter-empty").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("record-filter-apply").assertIsNotEnabled()
        compose.onNodeWithTag("record-filter-gallery-g2").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithTag("record-filter-empty").assertDoesNotExist()
        compose.onNodeWithTag("record-filter-scope-ALL").performScrollTo().performClick().assertIsOff()
        listOf("a", "b").forEach { compose.onNodeWithTag("record-filter-scope-$it").performScrollTo().assertIsOff() }
        compose.onNodeWithTag("record-filter-apply").assertIsNotEnabled()
        compose.onNodeWithTag("record-filter-scope-ALL").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithTag("record-filter-apply").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(setOf("g2"), gallery); assertEquals(DashboardRecordScope.All, scope) }
    }
}
