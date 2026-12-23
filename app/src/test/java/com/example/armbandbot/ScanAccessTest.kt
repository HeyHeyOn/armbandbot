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

    @Test fun another429BeforeCycleCompletionRetainsBackoffAcrossRestart() {
        val p = MemoryPreferences()
        val e = ScanDenied(ScanStep.DETAIL,key,429,false,0)
        val state = ScanAccess(p)
        assertEquals(60_000L, state.denied(e,0,1000))
        state.startCycle()
        state.listConfirmed()
        assertTrue(state.success(ScanStep.DETAIL,key))
        assertNull(state.pending)
        val restored = ScanAccess(p)
        assertEquals(120_000L, restored.denied(ScanDenied(ScanStep.COMMENTS,key,429,false,0),61_000,1000))
        restored.startCycle()
        restored.listConfirmed()
        assertTrue(restored.success(ScanStep.COMMENTS,key))
        restored.finishLists()
        assertEquals(60_000L, restored.denied(e,182_000,1000))
    }

    @Test fun interruptedScanResumesAtTailThenRevisitsHeadWithoutDroppingNewRows() {
        val rows = listOf("6","5","4","3","2","1")
        assertEquals(listOf("3","2","1","6","5","4"),resumeScanRows(rows,"3") { it })
        assertSame(rows,resumeScanRows(rows,"missing") { it })
        val state = ScanAccess(MemoryPreferences())
        state.completed(key,"a",1,"user")
        assertTrue(state.alreadyCompleted(key,"a",1,"user"))
        assertFalse(state.alreadyCompleted(key,"a",2,"user"))
        assertFalse(state.alreadyCompleted(key,"b",1,"user"))
        assertFalse(state.alreadyCompleted(key,"a",1,"other"))
        assertFalse(state.alreadyCompleted(key.copy(gallId="other"),"a",1,"user"))
        state.startCycle()
        assertFalse(state.alreadyCompleted(key,"a",1,"user"))
    }

    @Test fun rateLimitGrowsAcrossPartialCyclesHonoringRetryAfterThenResets() {
        val state = ScanAccess(MemoryPreferences())
        val errors = listOf(60L,120L,240L,480L,900L,900L)
        assertEquals(0L,state.postDelayFloorMs)
        for ((i,sec) in errors.withIndex()) {
            val e = ScanDenied(ScanStep.DETAIL,key,429,false,0)
            assertEquals(sec*1000,state.denied(e,i*1000000L,0))
            assertEquals(i+1,state.attempt)
            assertEquals(listOf(3L,5L,8L,12L,12L,12L)[i]*1000,state.postDelayFloorMs)
            state.startCycle()
            state.listConfirmed()
            assertTrue(state.success(ScanStep.DETAIL,key))
            state.incompleteList()
            assertFalse(state.finishLists())
        }
        assertEquals(1800000L,state.denied(ScanDenied(ScanStep.LIST,null,429,false,1800000),7000000L,10))
        state.startCycle()
        state.listConfirmed()
        assertTrue(state.finishLists())
        assertEquals(0L,state.postDelayFloorMs)
    }

    @Test fun rateLimitedPassResumesOnlyCompletedRowsUntilCycleOrPolicyChanges() {
        val state = ScanAccess(MemoryPreferences())
        val e = ScanDenied(ScanStep.DETAIL,key,429,false,0)
        val earlier = key.copy(postNo="2412")
        state.startCycle("v1")
        state.completed(earlier,"글",3,"user")
        state.denied(e,0,0)
        state.startCycle("v1")
        assertFalse(state.alreadyCompleted(key,"글",3,"user"))
        assertTrue(state.alreadyCompleted(earlier,"글",3,"user"))
        assertFalse(state.alreadyCompleted(earlier,"글",4,"user"))
        state.denied(e,61000,0)
        state.startCycle("v2")
        assertFalse(state.alreadyCompleted(earlier,"글",3,"user"))
        state.completed(earlier,"글",3,"user")
        state.listConfirmed()
        assertTrue(state.success(ScanStep.DETAIL,key))
        state.finishLists()
        state.startCycle("v2")
        assertFalse(state.alreadyCompleted(earlier,"글",3,"user"))
    }
}
