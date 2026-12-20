package com.heyheyon.armbandbot

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AiBeta4Test {
    private val config = AiFilterConfig(true, AiFilterProvider.JEV, "", "secret-key-10", JEV_MODEL, "광고 금지", reviewMode = false)
    private val post = aiTestSample("글", "본문", "댓글").posts.single()
    private val original = post.copy(comments = (1..65).map {
        post.comments.single().copy(commentId = it.toString(), body = "댓글$it")
    })
    private var now = 100L
    private val sent = mutableListOf<List<String>>()
    private fun client(preview: Boolean = false) = AiFilterClient(config, preview = preview, clockMillis = { now }, decisionCaller = { payload ->
        val data = payload.getJSONObject("state").getJSONObject("items")
        val keys = data.keys().asSequence().toList()
        sent.add(keys.map { data.getJSONObject(it).getString("body") })
        val answers = JSONObject()
        keys.forEachIndexed { i, key ->
            val text = data.getJSONObject(key).getString("body")
            val probability = if (text == "댓글1") .99 else .01
            // Malformed last answer must invalidate every answer from this request.
            val type = if (sent.size == 2 && i == keys.lastIndex) "text" else "noul"
            answers.put(key, JSONObject().put("type",type).put("noul",probability))
        }
        JSONObject().put("answers",answers).toString()
    })
    private fun AiFilterClient.runOne(p: AiFilterPostInput = original) = evaluateBatch(AiFilterBatchRequest(listOf(p)))
    @Before fun init() = AiFilterClient.clearCacheForTest()

    @Test fun resumeKeepsWholeChunkOnlyAndPromotesAfterCompletion() {
        val c = client()
        val bad = c.runOne()
        assertNotNull(bad.failureReason)
        assertTrue(bad.postDecisions.isEmpty())
        val ok = c.runOne()
        assertEquals(listOf(32,32,32,2), sent.map { it.size })
        assertEquals(sent[1].toSet(),sent[2].toSet())
        val decisions = ok.postDecisions.single().commentDecisions
        assertEquals(listOf("1"),decisions.filter { it.decision.type == AiFilterDecisionType.BLOCK }.map { it.commentId })
        assertEquals(decisions,client().runOne().postDecisions.single().commentDecisions)
        assertEquals(4, sent.size)
    }

    @Test fun retriesFollowRealIdsAfterEditAndReordering() {
        val c = client()
        assertNotNull(c.runOne().failureReason)
        val changed = original.comments.map { if (it.commentId == "1") it.copy(body = "수정 완료") else it }.reversed()
        val result = c.runOne(original.copy(comments = changed)).postDecisions.single()
        assertEquals(changed.map { it.commentId }, result.commentDecisions.map { it.commentId })
        assertTrue(result.commentDecisions.all { it.decision.type == AiFilterDecisionType.ALLOW })
        assertEquals(35, sent.drop(2).sumOf { it.size })
        assertTrue(sent.drop(2).flatten().contains("수정 완료"))
    }

    @Test fun expiredRetryIsNotReused() {
        val c = client()
        assertNotNull(c.runOne().failureReason)
        now += AiFilterClient.CACHE_TTL_MS
        assertNull(c.runOne().failureReason)
        assertEquals(66, sent.drop(2).sumOf { it.size })
    }

    @Test fun failedWorkIsNotSharedAcrossClientsOrManualTests() {
        assertNotNull(client().runOne().failureReason)
        assertNull(client().runOne().failureReason)
        assertEquals(66, sent.drop(2).sumOf { it.size })
        assertNull(client(preview = true).runOne().failureReason)
        assertEquals(66, sent.drop(5).sumOf { it.size })
    }

    @Test fun chatAndJevCountEachFieldAndPreviewNeverIncludesCredentials() {
        val input = aiTestSample("글😀", "긴 글\n", "가😄나")
        for (provider in AiFilterProvider.entries) {
            val cfg = config.copy(provider = provider, endpoint = "https://example.invalid/?key=secret-key-10")
            val preview = previewAiSample(cfg, input)
            assertFalse(preview.json.contains(cfg.apiKey))
            val root = JSONObject(preview.json)
            val p = when (provider) {
                AiFilterProvider.JEV -> root.getJSONObject("state").getJSONObject("items").getJSONObject("p0")
                AiFilterProvider.GEMINI_DIRECT -> JSONObject(root.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
                    .getJSONObject(0).getString("text")).getJSONArray("posts").getJSONObject(0)
                else -> JSONObject(root.getJSONArray("messages").getJSONObject(1).getString("content"))
                    .getJSONArray("posts").getJSONObject(0)
            }
            assertEquals(2, p.getInt("title_chars"))
            assertEquals(4, p.getInt("body_chars"))
            val c = if (provider == AiFilterProvider.JEV) root.getJSONObject("state").getJSONObject("items").getJSONObject("p0_c0")
                else p.getJSONArray("comments").getJSONObject(0)
            assertEquals(3, c.getInt("body_chars"))
            assertEquals(AiFilterClient(cfg).buildProviderPayloadForTest(input).toByteArray().size, preview.bytes)
        }
    }

    @Test fun commentAloneHasOneQuestionAndNoBlankPostVerdict() {
        val input = aiTestSample("", "", "댓글1")
        val payload = JSONObject(previewAiSample(config.copy(apiKey = ""), input).json)
        assertEquals(1, payload.getJSONObject("questions").length())
        assertTrue(payload.getJSONObject("questions").has("p0_c0"))
        val result = client(true).evaluateBatch(input)
        val text = aiTestResult(result, false, true, false)
        assertTrue(text.startsWith("댓글  차단 대상"))
        assertFalse(text.contains("게시글"))
    }

    @Test fun exampleAppendNeverOverwritesOrDuplicates() {
        val policy = "기존 위반 기준"
        for (example in AiPolicyExample.entries) {
            val updated = appendAiPolicy(policy, example.text)
            assertEquals(policy + "\n" + example.text, updated)
            assertEquals(updated, appendAiPolicy(updated, example.text))
            assertEquals(example.text, appendAiPolicy("", example.text))
        }
        assertEquals(policy, appendAiPolicy(policy, "  "))
    }
}
