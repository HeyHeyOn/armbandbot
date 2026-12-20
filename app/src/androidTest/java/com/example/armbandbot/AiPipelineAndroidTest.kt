package com.heyheyon.armbandbot

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AiPipelineAndroidTest {
    private val config = AiFilterConfig(true, endpoint = "https://invalid.example", apiKey = "test",
        model = "fixture", userPrompt = "광고 금지", reviewMode = false)
    private val settings = AiScanSettings(config, 5, 100, 20_000)
    private fun input(no: String) = AiFilterPostInput(PostKey("M", "laboratory1", no), "제목", "id", "닉", "본문",
        emptyList(), listOf(AiFilterCommentInput("99", "id2", "다른닉", "광고")))
    private fun response(key: String, includeComment: Boolean): String {
        val entries = JSONArray().put(JSONObject("""{"type":"P","key":"$key","decision":0,"reason":"정상","evidence":"-"}"""))
        if (includeComment) entries.put(JSONObject("""{"type":"C","key":"$key:c0","decision":1,"reason":"검토","evidence":"-"}"""))
        val message = JSONObject().put("content", JSONObject().put("results", entries).toString())
        return JSONObject().put("choices", JSONArray().put(JSONObject().put("message", message))).toString()
    }

    @Test fun quietGalleryUsesTimerRetriesPartialResponseAndDeliversReviewOnOwner() = runBlocking {
        val calls = AtomicInteger()
        val owner = Thread.currentThread()
        val client = AiFilterClient(config, apiCaller = { _, registry ->
            check(Thread.currentThread() !== owner)
            response(registry.posts.single().wirePostId, calls.incrementAndGet() > 1)
        })
        val logs = java.util.concurrent.CopyOnWriteArrayList<String>()
        val pipeline = AiScanPipeline(settings, client::evaluateBatch, {}, { logs.add(it) }, retryMs = 20)
        val post = input("201")
        var done = false
        val worker = launch(Dispatchers.IO) { pipeline.run() }
        try {
            pipeline.submit(post, post.title, 1) { result ->
                assertSame(owner, Thread.currentThread())
                assertEquals(AiFilterDecisionType.ALLOW, result.decision.decision.type)
                assertEquals(AiFilterDecisionType.REVIEW, result.decision.commentDecisions.single().decision.type)
                assertTrue(result.decision.requiresFollowUp())
                assertTrue(result.matches(post.postKey, post))
                assertFalse(result.matches(post.postKey, post.copy(body = "수정됨")))
                assertFalse(result.matches(post.postKey, post.copy(comments = emptyList())))
                done = true
                true
            }
            withTimeout(5000) { while (!done) pipeline.processReady(25) }
            assertEquals(2, calls.get())
            assertTrue(logs.first().startsWith("AI 검사 실패"))
            assertEquals(listOf("AI 검사 재개"), logs.drop(1))
        } finally { worker.cancelAndJoin() }
    }

    @Test fun cancellingDuringARequestDiscardsLateDecisions() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val client = AiFilterClient(config, apiCaller = { _, registry ->
            started.complete(Unit)
            try { Thread.sleep(10_000) } catch (_: InterruptedException) { }
            response(registry.posts.single().wirePostId, true)
        })
        val pipeline = AiScanPipeline(settings, client::evaluateBatch, {}, {})
        val worker = launch(Dispatchers.IO) { pipeline.run() }
        var applied = false
        try {
            pipeline.submit(input("202"), "제목", 1) { applied = true; true }
            pipeline.finishCycle()
            withTimeout(3000) { started.await(); worker.cancelAndJoin() }
            pipeline.processReady(30)
            assertFalse(applied)
        } finally { worker.cancelAndJoin() }
    }
}
