package com.heyheyon.armbandbot

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal

class AiBeta3Test {
    private val config = AiFilterConfig(true, AiFilterProvider.JEV, "", "fixture", JEV_MODEL, "광고", reviewMode = false)
    private val base = aiTestSample("제목", "본문", "일반").posts.single()
    private val extra = AiFilterCommentInput("2", "", "작성자", "광고")
    private var now = 100L
    private val sent = mutableListOf<JSONObject>()
    private fun run(post: AiFilterPostInput, cfg: AiFilterConfig = config, broken: Boolean = false) =
        AiFilterClient(cfg, clockMillis = { now }, decisionCaller = { payload ->
            val items = payload.getJSONObject("state").getJSONObject("items")
            sent.add(items)
            val answers = JSONObject()
            if (!broken) items.keys().forEach { id ->
                val bad = items.getJSONObject(id).getString("body") == "광고"
                answers.put(id, JSONObject().put("type", "noul").put("noul", if (bad) 0.99 else 0.1))
            }
            JSONObject().put("answers", answers).toString()
        }).evaluateBatch(AiFilterBatchRequest(listOf(post)))

    @Before fun reset() = AiFilterClient.clearCacheForTest()

    @Test fun newAndEditedCommentsOnlySendOneItemAndKeepCorrectIds() {
        run(base)
        assertEquals(2, sent.single().length())
        val more = base.copy(comments = base.comments + extra)
        val result = run(more).postDecisions.single()
        assertEquals(1, sent.last().length())
        assertEquals("광고", sent.last().getJSONObject("p0_c0").getString("body"))
        assertEquals(listOf("1", "2"), result.commentDecisions.map { it.commentId })
        assertEquals(listOf(AiFilterDecisionType.ALLOW, AiFilterDecisionType.BLOCK), result.commentDecisions.map { it.decision.type })
        val next = run(more.copy(comments = more.comments.reversed())).postDecisions.single()
        assertEquals("2", next.commentDecisions.first().commentId)
        assertEquals(2, sent.size)
        run(base.copy(comments = base.comments + extra.copy(body = "수정")))
        assertEquals(1, sent.last().length())
        run(more.copy(title = "편집"))
        assertEquals(listOf("p0"), sent.last().keys().asSequence().toList())
        assertEquals(4, sent.size)
    }

    @Test fun partialHitNeverExtendsOldExpiryAndFailedResponseIsNotSaved() {
        run(base)
        now += AiFilterClient.CACHE_TTL_MS - 1
        val more = base.copy(comments = base.comments + extra)
        assertTrue(run(more, broken = true).postDecisions.isEmpty())
        assertNull(run(more).failureReason)
        assertEquals(3, sent.size)
        now++
        run(more)
        assertEquals(4, sent.size)
        assertEquals(2, sent.last().length())
        assertFalse(sent.last().toString().contains("광고"))
    }

    @Test fun commentsOnlyNeverExposeParentOrApplyPostDecision() {
        val input = base.copy(body = "광고", comments = listOf(extra)).withoutParent()
        val post = run(input).postDecisions.single()
        assertEquals(1, sent.single().length())
        assertFalse(sent.single().toString().contains("제목"))
        assertEquals(AiFilterDecisionType.ALLOW, post.decision.type)
        assertEquals(AiFilterDecisionType.BLOCK, post.commentDecisions.single().decision.type)
        assertNotEquals(AiInputFingerprint.from(input), AiInputFingerprint.from(input.copy(includePost = true)))
        assertEquals(1, run(input.copy(comments = emptyList())).postDecisions.size)
        assertEquals(1, sent.size)
    }

    @Test fun botGalleryAndConfigIsolationAndNoDuplicateKeys() {
        run(base)
        run(base, config.copy(cacheScope = "b"))
        run(base, config.copy(guestsOnly = true))
        run(base, config.copy(scope = AiScope.POSTS))
        run(base.copy(postKey = PostKey("MI", "preview", "1")))
        assertEquals(5, sent.size)
        assertNotNull(run(base.copy(comments = base.comments + base.comments)).failureReason)
        assertEquals(5, sent.size)
    }

    @Test fun chatContextInvalidationAndPlaceholderCannotBlockAnExcludedParent() {
        var calls = 0
        val client = AiFilterClient(config.copy(provider = AiFilterProvider.OPENAI_COMPATIBLE, endpoint = "https://example.invalid"),
            apiCaller = { req, _ ->
                calls++
                val p = req.posts.single()
                val lines = listOf("P|p0|2|bad|제목") + p.comments.indices.map { "C|p0:c$it|0|ok|-" }
                """{"choices":[{"message":{"content":${JSONObject.quote(lines.joinToString("\n"))}}}]}"""
            })
        fun check(post: AiFilterPostInput) = client.evaluateBatch(AiFilterBatchRequest(listOf(post))).postDecisions.single()
        assertEquals(AiFilterDecisionType.ALLOW, check(base.withoutParent()).decision.type)
        assertEquals(AiFilterDecisionType.BLOCK, check(base).decision.type)
        check(base)
        assertEquals(2, calls)
        check(base.copy(body = "다른 문맥"))
        assertEquals(3, calls)
    }

    @Test fun usageIsProviderReportedOnlyAndUnknownIsDifferentFromZero() {
        assertEquals(AiBill(45, BigDecimal("0.000020664")),
            AiBill.read("""{"usage":{"input_tokens":40,"output_tokens":5,"cost":0.000020664}}""", true))
        assertEquals(AiBill(8, null), AiBill.read("""{"usage":{"prompt_tokens":6,"completion_tokens":2,"cost":4}}""", false))
        assertEquals(AiBill(17, null), AiBill.read("""{"usageMetadata":{"totalTokenCount":17}}""", false))
        assertEquals(AiBill(null, null), AiBill.read("bad", true))
        assertEquals(AiBill(null, null), AiBill.read("""{"usage":{"total_tokens":-2,"cost":-4}}""", true))
        assertEquals(AiBill(0, BigDecimal.ZERO), AiBill.read("""{"usage":{"total_tokens":0,"cost":0}}""", true))
    }
}
