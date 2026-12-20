package com.heyheyon.armbandbot

import org.junit.Assert.*
import org.junit.Test

class AiSettingsUxTest {
    private val blank = AiFilterConfig(true, endpoint = "", apiKey = "", model = "model", userPrompt = "")

    @Test fun onlyUnsetAiDurationInheritsTheBotDefault() {
        assertNull(filterDurationOverride("ai", -1))
        for (hours in listOf(1, 6, 12, 24, 72, 168, 336, 720, 744)) {
            assertEquals(hours, filterDurationOverride("ai", hours))
        }
        assertEquals(6, filterDurationOverride("keyword", 6))
    }

    @Test fun requiredFieldsDependOnProvider() {
        assertEquals(listOf("API 주소", "API 키"), aiSetupMissing(blank))
        assertEquals(listOf("API 키", "위반 기준"), aiSetupMissing(blank.copy(provider = AiFilterProvider.JEV)))
        assertTrue(aiSetupMissing(blank.copy(provider = AiFilterProvider.LM_STUDIO)).isEmpty())
        assertEquals(listOf("API 키"), aiSetupMissing(blank.copy(provider = AiFilterProvider.GROQ)))
    }

    @Test fun invalidAddressIsNotMarkedReady() {
        assertEquals(listOf("올바른 API 주소"), aiSetupMissing(blank.copy(apiKey = "offline", endpoint = "example.invalid")))
        assertTrue(aiSetupMissing(blank.copy(apiKey = "offline", endpoint = "https://example.invalid/v1")).isEmpty())
    }

    @Test fun settingFailuresOnlyReportSafeLabels() {
        val raw = "private-response https://fake.invalid/key"
        assertEquals("설정 필요 · API 주소, API 키", aiFailureLabel(blank, raw))
        val configured = blank.copy(apiKey = "dummy", endpoint = "https://example.invalid")
        assertEquals("호출 또는 응답 오류", aiFailureLabel(configured, raw))
        assertTrue(aiFailureLabel(configured, "HTTP 401").startsWith("인증 실패"))
        assertEquals("일부 판정 누락", aiFailureLabel(configured, null))
    }

    @Test fun numericGroupsValidateAndResetDrafts() {
        val d = AiNumericDraft(AiNumberGroup.THRESHOLDS, listOf("70", "95"))
        d.set(0, "95")
        assertTrue(d.changed)
        assertFalse(d.valid)
        d.reset()
        assertFalse(d.changed)
        assertTrue(d.valid)
        for (v in listOf("", "-1", "2147483648")) assertFalse(AiNumberGroup.LIMIT.valid(listOf(v)))
        for (v in listOf("0", "1", "150")) assertTrue(AiNumberGroup.LIMIT.valid(listOf(v)))
    }

    @Test fun batchInputsAreValidatedWithoutClamping() {
        for (field in AiBatchField.entries) {
            assertNull(field.parse(""))
            assertNull(field.parse("2147483648"))
            assertNull(field.parse((field.min - 1).toString()))
            assertEquals(field.min, field.parse(field.min.toString()))
            assertEquals(field.max, field.parse(field.max.toString()))
        }
        assertEquals(120, AiBatchField.TIMEOUT.parse("120"))
        assertNull(AiBatchField.TIMEOUT.parse("301"))
    }
}
