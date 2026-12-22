package com.heyheyon.armbandbot

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class AiScanPipelineTest {
    private val settings = AiScanSettings(
        AiFilterConfig(true, endpoint = "https://invalid.example", apiKey = "test", model = "test", userPrompt = ""),
        maxPosts = 3, maxWaitMs = 60_000, maxWeight = 20_000,
    )
    private fun input(n: Int) = AiFilterPostInput(PostKey("M", "test", n.toString()), "title", "id", "nick", "body", emptyList(), emptyList())
    private val allow = AiFilterDecision(AiFilterDecisionType.ALLOW, "ok", "other", 100, "")
    private fun evaluate(r: AiFilterBatchRequest) = AiFilterBatchEvaluation(r.posts.map { AiFilterPostDecision(it.postKey, allow) })
    private suspend fun AiScanPipeline.until(done: () -> Boolean) {
        withTimeout(3000) { while (!done()) processReady(15) }
    }

    @Test fun deniedFollowUpUsesAlreadyEvaluatedResultOnResume() = runBlocking {
        val calls = AtomicInteger()
        val pipeline = AiScanPipeline(settings.copy(maxPosts = 1), { calls.incrementAndGet(); evaluate(it) }, {}, {})
        val job = launch(Dispatchers.IO) { pipeline.run() }
        var applied = 0
        try {
            val key = input(1).postKey
            pipeline.submit(input(1), "title", 0) {
                if (++applied == 1) throw ScanDenied(ScanStep.DETAIL, key, 403, true, 0)
                true
            }
            try {
                pipeline.until { applied > 0 }
                fail("scan owner must pause")
            } catch (e: ScanDenied) { assertEquals(key, e.key) }
            assertTrue(pipeline.isPending(key, "title", 0))
            pipeline.until { applied == 2 }
            assertFalse(pipeline.isPending(key, "title", 0))
            assertEquals(1, calls.get())
        } finally { job.cancelAndJoin() }
    }

    @Test fun incompleteSettingsOnlyNotifyOnceAcrossRetries() = runBlocking {
        val calls = AtomicInteger()
        val messages = java.util.concurrent.CopyOnWriteArrayList<String>()
        val pipeline = AiScanPipeline(settings.copy(client = settings.client.copy(apiKey = ""), maxPosts = 1), {
            calls.incrementAndGet()
            AiFilterBatchEvaluation(failureReason = "AI API Key 설정이 비어 있습니다")
        }, {}, { messages.add(it) }, retryMs = 10)
        val job = launch(Dispatchers.IO) { pipeline.run() }
        try {
            pipeline.submit(input(1), "title", 0) { fail("unexpected action"); false }
            withTimeout(3000) { while (calls.get() < 4) delay(10) }
        } finally { job.cancelAndJoin() }
        assertEquals(1, messages.size)
        assertTrue(messages.single().contains("설정 필요 · API 키"))
    }

    @Test fun failureLogResetsOnRecoveryAndChangesOnNewCause() = runBlocking {
        val calls = AtomicInteger()
        val messages = java.util.concurrent.CopyOnWriteArrayList<String>()
        val pipeline = AiScanPipeline(settings.copy(maxPosts = 1), { request ->
            when (calls.incrementAndGet()) {
                1, 2 -> AiFilterBatchEvaluation(failureReason = "HTTP 401")
                3, 5 -> AiFilterBatchEvaluation(failureReason = "HTTP 429")
                else -> evaluate(request)
            }
        }, {}, { messages.add(it) }, retryMs = 10)
        val job = launch(Dispatchers.IO) { pipeline.run() }
        var completed = 0
        try {
            for (i in 1..2) {
                pipeline.submit(input(i), "title", 0) { completed++; true }
                pipeline.until { completed == i }
            }
        } finally { job.cancelAndJoin() }
        assertEquals(6, calls.get())
        assertEquals(5, messages.size)
        assertTrue(messages.first().contains("인증 실패"))
        assertTrue(messages[1].contains("제공자 요청 한도 초과"))
        assertEquals(messages[1], messages[3])
        assertEquals("AI 검사 재개", messages[2])
        assertEquals("AI 검사 재개", messages[4])
    }

    @Test fun dailyLimitRecoveryLogsOnceOnlyAfterCompleteResults() = runBlocking {
        val calls = AtomicInteger()
        val messages = java.util.concurrent.CopyOnWriteArrayList<String>()
        val pipeline = AiScanPipeline(settings.copy(maxPosts = 1), { request ->
            when (calls.incrementAndGet()) {
                2, 3 -> AiFilterBatchEvaluation(failureReason = AI_LIMIT_MESSAGE)
                4 -> AiFilterBatchEvaluation(emptyList())
                else -> evaluate(request)
            }
        }, {}, { messages.add(it) }, retryMs = 10)
        val job = launch(Dispatchers.IO) { pipeline.run() }
        var completed = 0
        try {
            for (i in 1..3) {
                pipeline.submit(input(i), "title", 0) { completed++; true }
                pipeline.until { completed == i }
            }
        } finally { job.cancelAndJoin() }
        assertEquals(6, calls.get())
        assertEquals(3, messages.size)
        assertEquals(AI_LIMIT_MESSAGE, messages.first())
        assertTrue(messages[1].contains("일부 판정 누락"))
        assertEquals("AI 검사 재개", messages.last())
    }

    @Test fun settingsReplacementRetainsRecoveryOnlyForTheAffectedBot() = runBlocking {
        val messages = java.util.concurrent.CopyOnWriteArrayList<String>()
        val first = AiScanPipeline(settings.copy(maxPosts = 1), {
            AiFilterBatchEvaluation(failureReason = AI_LIMIT_MESSAGE)
        }, {}, { messages.add(it) })
        val job = launch(Dispatchers.IO) { first.run() }
        try {
            first.submit(input(1), "title", 0) { fail("unexpected action"); false }
            withTimeout(3000) { while (messages.isEmpty()) delay(10) }
        } finally { job.cancelAndJoin() }
        suspend fun succeed(state: AiScanLogState) {
            val replacement = AiScanPipeline(settings.copy(maxPosts = 1), ::evaluate, {}, { messages.add(it) }, logState = state)
            val worker = launch(Dispatchers.IO) { replacement.run() }
            var done = false
            try {
                replacement.submit(input(2), "title", 0) { done = true; true }
                replacement.until { done }
            } finally { worker.cancelAndJoin() }
        }
        succeed(AiScanLogState())
        assertEquals(listOf(AI_LIMIT_MESSAGE), messages)
        succeed(first.logState)
        succeed(first.logState)
        assertEquals(listOf(AI_LIMIT_MESSAGE, "AI 검사 재개"), messages)
    }

    @Test fun deadlineRunsWithoutAnotherPostOrCycle() = runBlocking {
        val pipeline = AiScanPipeline(settings.copy(maxWaitMs = 60), ::evaluate, {}, {})
        var applied = false
        val worker = launch(Dispatchers.IO) { pipeline.run() }
        try {
            pipeline.submit(input(1), "title", 0) { applied = true; true }
            pipeline.until { applied }
            assertFalse(pipeline.isPending(input(1).postKey, "title", 0))
        } finally { worker.cancelAndJoin() }
    }

    @Test fun cycleEndDrainsBacklogOnceAndRespectsBatchSize() = runBlocking {
        val sizes = mutableListOf<Int>()
        val pipeline = AiScanPipeline(settings, { sizes += it.posts.size; evaluate(it) }, {}, {})
        val applied = mutableListOf<String>()
        for (n in 1..8) repeat(2) { assertTrue(pipeline.submit(input(n), "title", 0) { applied += it.postKey.postNo; true }) }
        pipeline.finishCycle()
        val worker = launch(Dispatchers.IO) { pipeline.run() }
        try {
            pipeline.until { applied.size == 8 }
            assertEquals((1..8).map(Int::toString), applied)
            assertEquals(listOf(3, 3, 2), sizes)
        } finally { worker.cancelAndJoin() }
    }

    @Test fun slowProviderDoesNotBlockScanAndSupersededResultIsIgnored() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        val pipeline = AiScanPipeline(settings.copy(maxPosts = 1), {
            started.complete(Unit)
            check(release.await(3, TimeUnit.SECONDS))
            evaluate(it)
        }, {}, {})
        val applied = mutableListOf<String>()
        val worker = launch(Dispatchers.IO) { pipeline.run() }
        try {
            pipeline.submit(input(1), "title", 0) { applied += "stale"; true }
            withTimeout(2000) { started.await() }
            pipeline.submit(input(1).copy(body = "edited"), "title", 0) { applied += "fresh"; true }
            pipeline.submit(input(2), "title", 0) { applied += "other"; true }
            release.countDown()
            pipeline.until { applied.size >= 2 }
            assertEquals(listOf("fresh", "other"), applied)
        } finally { release.countDown(); worker.cancelAndJoin() }
    }

    @Test fun interruptedAndIncompleteRequestsRetryAndApplyRetriesDoNotCallProviderAgain() = runBlocking {
        val calls = AtomicInteger()
        var attempts = 0
        val pipeline = AiScanPipeline(settings.copy(maxPosts = 1), {
            when (calls.incrementAndGet()) {
                1 -> throw SchedulePausedException()
                2 -> AiFilterBatchEvaluation()
                else -> evaluate(it)
            }
        }, {}, {}, retryMs = 20)
        val worker = launch(Dispatchers.IO) { pipeline.run() }
        try {
            pipeline.submit(input(1), "title", 0) { ++attempts == 2 }
            pipeline.until { attempts == 2 }
            assertEquals(3, calls.get())
        } finally { worker.cancelAndJoin() }
    }

    @Test fun overflowRejectsNewWorkWithoutEvictingExistingDecisions() {
        val pipeline = AiScanPipeline(settings, ::evaluate, {}, {})
        for (n in 1..120) assertTrue(pipeline.submit(input(n), "title", 0) { true })
        assertFalse(pipeline.submit(input(121), "title", 0) { true })
        assertTrue(pipeline.isPending(input(1).postKey, "title", 0))
        pipeline.forget(input(1).postKey)
        assertTrue(pipeline.submit(input(121), "title", 0) { true })
    }

    @Test fun reviewOfEitherTargetRequiresASecondRead() {
        val post = AiFilterPostDecision(input(1).postKey, allow)
        assertFalse(post.requiresFollowUp())
        for (type in listOf(AiFilterDecisionType.BLOCK, AiFilterDecisionType.REVIEW)) {
            val decision = allow.copy(type = type)
            assertTrue(post.copy(decision = decision).requiresFollowUp())
            assertTrue(post.copy(commentDecisions = listOf(AiFilterCommentDecision("c", decision))).requiresFollowUp())
        }
    }

    @Test fun weightBoundarySplitsBacklogAndSendsOversizedPostAlone() {
        val queue = AiBatchQueue(10, 60_000, 100)
        for ((index, size) in listOf(55, 55, 155, 20).withIndex()) {
            val post = input(index).copy(body = "a".repeat(size))
            queue.addOrReplace(AiBatchQueueItem(post.postKey, post))
        }
        assertTrue(queue.shouldFlush())
        assertEquals(listOf("0", "1", "2", "3"), List(4) { queue.drainFlushable().single().postNo })
        assertTrue(queue.isEmpty())
    }

    @Test fun forgottenInFlightPostCannotProduceAnAction() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        val pipeline = AiScanPipeline(settings.copy(maxPosts = 1), {
            started.complete(Unit)
            check(release.await(3, TimeUnit.SECONDS))
            evaluate(it)
        }, {}, {})
        val worker = launch(Dispatchers.IO) { pipeline.run() }
        try {
            var applied = false
            pipeline.submit(input(1), "title", 0) { fail("withdrawn item"); true }
            withTimeout(2000) { started.await() }
            pipeline.forget(input(1).postKey)
            pipeline.submit(input(2), "title", 0) { applied = true; true }
            release.countDown()
            pipeline.until { applied }
        } finally { release.countDown(); worker.cancelAndJoin() }
    }
}
