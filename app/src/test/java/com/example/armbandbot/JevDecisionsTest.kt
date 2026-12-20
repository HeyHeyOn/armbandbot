package com.heyheyon.armbandbot

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class JevDecisionsTest {
    private val config = AiFilterConfig(true, AiFilterProvider.JEV, "https://wrong.example", "secret-key",
        JEV_MODEL, "광고 금지", reviewMode = false)
    private val post = AiFilterPostInput(PostKey("M", "private-gallery", "778811"), "가😀", "uid-private", "nick-private",
        "본문", listOf("private-media"), listOf(AiFilterCommentInput("334455", "192.0.2.1", "nick-c", "구매 링크")))
    private val request = AiFilterBatchRequest(listOf(post))
    private fun answers(payload: JSONObject, probability: (String) -> Any): String {
        val result = JSONObject()
        payload.getJSONObject("questions").keys().forEach { key ->
            result.put(key, JSONObject().put("type", "noul").put("noul", probability(key)))
        }
        return JSONObject().put("answers", result).toString()
    }
    @Before fun clearCache() = AiFilterClient.clearCacheForTest()

    @Test fun dedicatedRouteNeverUsesLegacyEndpointOrAccountIdentifiers() {
        val client = AiFilterClient(config)
        assertEquals("https://openrouter.ai/api/v1/decisions", client.buildRequestUrlForTest())
        assertEquals(mapOf("Authorization" to "Bearer secret-key"), client.buildAuthHeadersForTest())
        val json = client.buildProviderPayloadForTest(request)
        for (privateValue in listOf("private-gallery", "uid-private", "nick-private", "192.0.2.1", "private-media",
                "778811", "334455", "secret-key", "messages")) assertFalse(json.contains(privateValue))
        val root = JSONObject(json)
        assertEquals(JEV_MODEL, root.getString("model"))
        val state = root.getJSONObject("state")
        assertEquals("광고 금지", state.getString("policy"))
        assertEquals("본문", state.getJSONObject("items").getJSONObject("p0").getString("body"))
        assertEquals(2, state.getJSONObject("items").getJSONObject("p0").getInt("title_chars"))
        assertEquals("noul", root.getJSONObject("questions").getJSONObject("p0_c0").getString("type"))
    }

    @Test fun boundariesCompareUnroundedProbabilitiesAndReviewOnlyNeverBlocks() {
        val policy = JevThresholds()
        for ((prob, type) in listOf(0.0 to AiFilterDecisionType.ALLOW, .69999 to AiFilterDecisionType.ALLOW,
            .70 to AiFilterDecisionType.REVIEW, .94999 to AiFilterDecisionType.REVIEW,
            .95 to AiFilterDecisionType.BLOCK, 1.0 to AiFilterDecisionType.BLOCK)) {
            assertEquals(type, policy.decide(prob, false).type)
            assertNotEquals(AiFilterDecisionType.BLOCK, policy.decide(prob, true).type)
        }
        assertFalse(JevThresholds(95, 95).valid)
        assertFalse(JevThresholds(0, 100).valid)
        assertFalse(JevThresholds(50, 101).valid)
        assertTrue(JevThresholds(1, 100).valid)
    }

    @Test fun postAndCommentDecisionsAreIndependentAcrossGalleries() {
        val second = post.copy(postKey = PostKey("MI", "other", post.postNo))
        val client = AiFilterClient(config, decisionCaller = { payload ->
            answers(payload) { key -> when (key) { "p0_c0" -> 0.99; "p1" -> .71; else -> .01 } }
        })
        val result = client.evaluateBatch(AiFilterBatchRequest(listOf(post, second)))
        assertNull(result.failureReason)
        val (a,b) = result.postDecisions
        assertEquals(AiFilterDecisionType.ALLOW, a.decision.type)
        assertEquals(AiFilterDecisionType.BLOCK, a.commentDecisions.single().decision.type)
        assertEquals("334455", a.commentDecisions.single().commentId)
        assertEquals(second.postKey, b.postKey)
        assertEquals(AiFilterDecisionType.REVIEW, b.decision.type)
        assertEquals(AiFilterDecisionType.ALLOW, b.commentDecisions.single().decision.type)
    }

    @Test fun malformedAndMissingAnswersNeverBecomeAllowOrPartialActions() {
        val invalid = listOf("{}", """{"answers":{"p0":{"type":"noul","noul":1}}}""",
            """{"answers":{"p0":{"type":"noul","noul":1},"other":{"type":"noul","noul":0}}}""",
            """{"answers":{"p0":{"type":"choice","noul":1},"p0_c0":{"type":"noul","noul":0}}}""",
            """{"error":"sensitive text"}""", "malformed-private")
        for (body in invalid) {
            val e = AiFilterClient(config, decisionCaller = { body }).evaluateBatch(request)
            assertTrue(e.postDecisions.isEmpty())
            assertNotNull(e.failureReason)
            assertFalse(e.failureReason!!.contains("private"))
        }
        for (bad in listOf("0.95", -0.01, 1.01, true, JSONObject.NULL)) {
            val e = AiFilterClient(config, decisionCaller = { args -> answers(args) { bad } }).evaluateBatch(request)
            assertNotNull(e.failureReason)
            assertTrue(e.postDecisions.isEmpty())
        }
    }

    @Test fun guardsEachChunkAndRejectsWholeBatchWhenOneFails() {
        val many = request.copy(posts = listOf(post.copy(comments = (1..65).map {
            post.comments.single().copy(commentId = it.toString())
        })))
        var gates = 0
        val sizes = mutableListOf<Int>()
        val client = AiFilterClient(config, decisionCaller = { p ->
            sizes += p.getJSONObject("questions").length()
            if (sizes.size == 2) "{}" else answers(p) { .95 }
        }, beforeRequest = { gates++ })
        assertNotNull(client.evaluateBatch(many).failureReason)
        val success = client.evaluateBatch(many)
        assertEquals(listOf(32, 32, 32, 2), sizes)
        assertEquals(4, gates)
        assertEquals(65, success.postDecisions.single().commentDecisions.size)
    }

    @Test fun cachedVerdictRespectsThresholdsAndTestsAlwaysMakeFreshRequests() {
        var calls = 0
        fun run(c: AiFilterConfig, preview: Boolean = false) = AiFilterClient(c, preview = preview,
            decisionCaller = { p -> calls++; answers(p) { .96 } }).evaluateBatch(request).postDecisions.single().decision.type
        assertEquals(AiFilterDecisionType.BLOCK, run(config))
        assertEquals(AiFilterDecisionType.BLOCK, run(config))
        assertEquals(1, calls)
        assertEquals(AiFilterDecisionType.REVIEW, run(config.copy(thresholds = JevThresholds(70, 99))))
        assertEquals(AiFilterDecisionType.REVIEW, run(config.copy(reviewMode = true)))
        repeat(2) { run(config, true) }
        assertEquals(5, calls)
    }

    @Test fun missingPolicyOrUnsafeThresholdsDoNotContactProvider() {
        var calls = 0
        for (c in listOf(config.copy(userPrompt = ""), config.copy(apiKey = ""), config.copy(thresholds = JevThresholds(70, 50)))) {
            assertNotNull(AiFilterClient(c, decisionCaller = { calls++; "{}" }).evaluateBatch(request).failureReason)
        }
        assertEquals(0, calls)
    }
}
