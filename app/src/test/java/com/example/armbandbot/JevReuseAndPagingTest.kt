package com.heyheyon.armbandbot

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class JevReuseAndPagingTest {
    private class MemoryStore : JevResultStore {
        val data = mutableMapOf<String, MutableMap<String, JevScore>>()
        override fun read(bot: String, ids: Set<String>) = data[bot].orEmpty().filterKeys { it in ids }
        override fun write(bot: String, values: Map<String, JevScore>) {
            data.getOrPut(bot) { mutableMapOf() }.putAll(values)
        }
    }
    private val store = MemoryStore()
    private val cfg = AiFilterConfig(true, AiFilterProvider.JEV, "", "fixture", JEV_MODEL, "policy",
        reviewMode = false, cacheScope = "bot1")
    private val base = aiTestSample("title", "post", "first").posts.single()
    private val sent = mutableListOf<List<String>>()
    private fun run(post: AiFilterPostInput = base, c: AiFilterConfig = cfg, preview: Boolean = false,
                    failAt: Int = -1): AiFilterBatchEvaluation {
        AiFilterClient.clearCacheForTest()
        return AiFilterClient(c, jevStore = store, preview = preview, decisionCaller = { payload ->
            val items = payload.getJSONObject("state").getJSONObject("items")
            val answers = JSONObject()
            sent.add(items.keys().asSequence().map { key ->
                answers.put(key, JSONObject().put("type","noul").put("noul",0.949999))
                items.getJSONObject(key).getString("body")
            }.toList())
            if (sent.size == failAt) "{}" else JSONObject().put("answers", answers).toString()
        }).evaluateBatch(AiFilterBatchRequest(listOf(post)))
    }

    @Test fun onlyChangedItemsAreTransmittedAfterMemoryLoss() {
        run()
        val newer = base.copy(comments = base.comments + AiFilterCommentInput("2", "", "user", "new"))
        run(newer)
        assertEquals(listOf("new"), sent.last())
        val changed = newer.copy(title = "other", comments = newer.comments.reversed())
        run(changed)
        assertEquals(listOf("post"), sent.last())
        run(changed.copy(comments = listOf(newer.comments.last().copy(body = "edit"))))
        assertEquals(listOf("edit"), sent.last())
        assertEquals(4, sent.size)
        assertEquals(3, store.data.getValue("bot1").size)
    }

    @Test fun exactProbabilitySurvivesThresholdAndActionChanges() {
        run()
        val lower = cfg.copy(thresholds = JevThresholds(70,94))
        assertEquals(AiFilterDecisionType.BLOCK,run(c=lower).postDecisions.single().decision.type)
        assertEquals(AiFilterDecisionType.REVIEW,run(c=lower.copy(reviewMode=true)).postDecisions.single().decision.type)
        assertEquals(AiFilterDecisionType.REVIEW,run().postDecisions.single().decision.type)
        assertEquals(1,sent.size)
    }

    @Test fun policyModelGalleryAndBotAreIsolated() {
        run()
        run(c=cfg.copy(cacheScope="bot2"))
        run(c=cfg.copy(userPrompt="different"))
        run(c=cfg.copy(model="newer"))
        run(base.copy(postKey=PostKey("MI","different","1")))
        assertEquals(5,sent.size)
    }

    @Test fun previewCannotSeedOrReadAndBrokenChunkCannotPublish() {
        run(preview=true)
        assertTrue(store.data.isEmpty())
        val many=base.copy(comments=(1..64).map { AiFilterCommentInput(it.toString(),"","","comment$it") })
        assertNotNull(run(many,failAt=3).failureReason)
        assertTrue(store.data.isEmpty())
        assertNull(run(many).failureReason)
        assertEquals(65,store.data.getValue("bot1").size)
        run(many)
        assertEquals(6,sent.size)
        run(preview=true)
        assertEquals(7,sent.size)
    }

    private fun page(number:Int, end:Int, ids:List<Int>):String {
        val nav="<em>$number</em>" + if(number<end) "<a href=\"javascript:viewComments(${number+1},'D',true)\">다음</a>" else ""
        return JSONObject().put("pagination",nav).put("total_cnt",235)
            .put("comments",JSONArray(ids.map { JSONObject().put("no",it.toString()).put("memo","page$number") })).toString()
    }

    @Test fun navigationExpandsBeyondFiveAndDeduplicatesByNumber() {
        val pages=mutableListOf<Int>()
        val rows=DcCommentPages.collect { n-> pages+=n; page(n,7,listOf(0,n,n+1)) }
        assertEquals((1..7).toList(),pages)
        assertEquals(8,rows.length())
        assertEquals("page7", rows.getJSONObject(6).getString("memo"))
    }
    @Test fun zeroAndDeletedRowsAndFallback() {
        assertEquals(0,DcCommentPages.collect { """{"total_cnt":"0","comments":null}""" }.length())
        val rows=DcCommentPages.collect { n->JSONObject().put("total_cnt","201").put("comments",
            JSONArray((1..(if (n==3) 1 else 100)).map { JSONObject().put("no",it+100*n) })).toString() }
        assertEquals(201,rows.length())
    }
    @Test fun missingOrRepeatedPagesNeverBecomeComplete() {
        for (broken in listOf("{}", """{"total_cnt":235,"comments":null}""", page(1,2,listOf(1)),page(2,2,listOf(1)))) {
            assertTrue(runCatching { DcCommentPages.collect { n-> if(n==1)page(1,2,listOf(1)) else broken } }.isFailure)
        }
    }
    @Test fun stoppedScanPropagatesAndDoesNotContinue() {
        var calls=0
        val failure=runCatching { DcCommentPages.collect { n->
            calls++
            if(n==2) throw java.util.concurrent.CancellationException()
            page(n,8,listOf(n))
        } }.exceptionOrNull()
        assertTrue(failure is java.util.concurrent.CancellationException)
        assertEquals(2,calls)
    }
}
