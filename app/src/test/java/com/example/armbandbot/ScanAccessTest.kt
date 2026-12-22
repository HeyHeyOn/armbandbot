package com.heyheyon.armbandbot

import java.net.InetSocketAddress
import org.jsoup.Jsoup
import org.jsoup.HttpStatusException
import org.junit.Assert.*
import org.junit.Test

class ScanAccessTest {
    private val key = PostKey("M", "laboratory1", "2409")
    private fun response(status: Int, challenge: Boolean = false, retry: String? = null): String {
        val server = LocalHttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/view") {
            if (challenge) it.responseHeaders.add("cf-mitigated", "challenge")
            if (retry != null) it.responseHeaders.add("Retry-After", retry)
            it.responseHeaders.add("Content-Type", "text/html")
            val bytes = "test".toByteArray()
            it.sendResponseHeaders(status, bytes.size.toLong())
            it.responseBody.write(bytes)
            it.close()
        }
        server.start()
        try {
            return scanResponse(Jsoup.connect("http://127.0.0.1:${server.address.port}/view"),
                ScanStep.DETAIL, key) {}.body()
        } finally { server.stop(0) }
    }

    @Test fun challengePreventsParsingEvenOn200() {
        for (code in listOf(403, 200, 503)) {
            val failure = assertThrows(ScanDenied::class.java) { response(code, true) }
            assertTrue(failure.challenge)
            assertEquals(code, failure.status)
            assertEquals(key, failure.key)
            assertFalse(failure.message.orEmpty().contains("http://"))
        }
    }

    @Test fun ordinary403IsNotCalledCloudflareAnd404IsNotAnAccessPause() {
        assertFalse(assertThrows(ScanDenied::class.java) { response(403) }.challenge)
        assertEquals(404, assertThrows(HttpStatusException::class.java) { response(404) }.statusCode)
        assertEquals("test", response(200))
    }

    @Test fun retryAfterIsAMinimum() {
        val e = assertThrows(ScanDenied::class.java) { response(429, retry = "1800") }
        assertEquals(1_800_000L, e.retryMs)
        assertEquals(120_000L, parseScanRetry("Wed, 21 Oct 2015 07:28:00 GMT", 1445412360000))
        assertEquals(0L, parseScanRetry("-1", 0))
    }

    @Test fun restartDoesNotLosePendingOrAccelerateRetry() {
        val p = MemoryPreferences()
        val e = ScanDenied(ScanStep.DETAIL, key, 403, true, 0)
        val state = ScanAccess(p)
        assertEquals(60_000L, state.denied(e, 1000, 5000))
        val restored = ScanAccess(p)
        assertEquals(58_000L, restored.remaining(3000))
        assertEquals(key, restored.pending)
        assertFalse(restored.success(ScanStep.LIST))
        assertEquals(120_000L, restored.denied(e, 61_000, 5000))
        assertEquals(2, restored.attempt)
        assertTrue(restored.success(ScanStep.DETAIL))
        assertEquals(0, state.attempt)
        assertNull(state.pending)
    }

    @Test fun waitIsBoundedAndHonorsSlowerPreferences() {
        val state = ScanAccess(MemoryPreferences())
        val e = ScanDenied(ScanStep.COMMENTS, key, 429, false, 0)
        assertEquals(100_000L, state.denied(e, 0, 100_000L))
        repeat(8) { state.denied(e, 0, 1000) }
        assertEquals(900_000L, state.remaining(0))
        assertFalse(state.success(ScanStep.DETAIL))
        assertFalse(state.success(ScanStep.LIST))
        assertTrue(state.success(ScanStep.COMMENTS))
    }

    @Test fun stopLoginAndScheduleTakePrecedence() {
        val state = ScanAccess(MemoryPreferences())
        state.denied(ScanDenied(ScanStep.DETAIL, key, 403, true, 0), 0, 5000)
        for (s in listOf("중지됨","예약 대기","로그인 필요")) assertEquals(s,state.label(s, 0))
        assertTrue(state.label("실행 중", 0).startsWith("접근 제한"))
        assertEquals("접근 재확인 중",state.label("실행 중", 61_000))
    }

    @Test fun singleForbiddenDoesNotBlockAllPostsButRepeatedDenialPauses() {
        val state = ScanAccess(MemoryPreferences())
        val e = ScanDenied(ScanStep.DETAIL, key, 403, false, 0)
        assertTrue(state.isolatedForbidden(e))
        assertFalse(state.isolatedForbidden(e))
        state.success(ScanStep.DETAIL, key)
        assertTrue(state.isolatedForbidden(e))
        assertFalse(ScanAccess(MemoryPreferences()).isolatedForbidden(ScanDenied(ScanStep.DETAIL, key, 403, true, 0)))
    }

    @Test fun unrelatedSuccessDoesNotClearPendingAndMissingPostCanRetire() {
        val state = ScanAccess(MemoryPreferences())
        state.denied(ScanDenied(ScanStep.COMMENTS, key, 403, true, 0), 0, 500)
        state.startCycle()
        state.listConfirmed()
        state.markPendingSeen()
        assertFalse(state.success(ScanStep.COMMENTS, PostKey("M", "other", "2409")))
        assertFalse(state.retireMissing())
        assertEquals(key, state.pending)
        state.startCycle()
        assertFalse(state.retireMissing())
        state.listConfirmed()
        assertTrue(state.retireMissing())
        assertEquals(0, state.attempt)
    }

    @Test fun readableFirstPageCannotResetRecurringSecondPageDenials() {
        val state = ScanAccess(MemoryPreferences())
        val error = ScanDenied(ScanStep.LIST, null, 403, true, 0)
        assertEquals(60_000L, state.denied(error, 0, 0))
        state.startCycle()
        state.listConfirmed()
        assertEquals(120_000L, state.denied(error, 60_000, 0))
        state.startCycle()
        state.listConfirmed()
        state.incompleteList()
        assertFalse(state.finishLists())
        assertEquals(2, state.attempt)
        state.startCycle()
        state.listConfirmed()
        assertTrue(state.finishLists())
        assertEquals(0, state.attempt)
    }
}
