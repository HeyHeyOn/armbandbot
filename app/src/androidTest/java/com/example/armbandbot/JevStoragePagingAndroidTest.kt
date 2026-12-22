package com.heyheyon.armbandbot

import androidx.test.platform.app.InstrumentationRegistry
import android.database.sqlite.SQLiteDatabase
import java.io.File
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class JevStoragePagingAndroidTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "beta-jev-reuse-fixture.db"
    private fun <T> withStore(test: (LocalJevResults) -> T): T {
        // SQLiteOpenHelper only implements AutoCloseable starting with Android 8.1.
        val db = LocalJevResults(context, dbName)
        return try { test(db) } finally { db.close() }
    }
    private fun clear() { SQLiteDatabase.deleteDatabase(File(context.noBackupFilesDir, dbName)) }

    @Test fun restartAndReclassifyWithOnlyOneNewComment() {
        clear()
        val cfg = AiFilterConfig(true, AiFilterProvider.JEV, "", "offline", JEV_MODEL,
            "offline policy", reviewMode = false, cacheScope = "one")
        var calls = 0
        val bodies = mutableListOf<String>()
        fun evaluate(post: AiFilterPostInput, config: AiFilterConfig): AiFilterPostDecision {
            AiFilterClient.clearCacheForTest()
            return withStore { store ->
                AiFilterClient(config, jevStore = store, decisionCaller = { data ->
                    calls++
                    val items = data.getJSONObject("state").getJSONObject("items")
                    val answers = JSONObject()
                    items.keys().forEach { id ->
                        bodies.add(items.getJSONObject(id).getString("body"))
                        answers.put(id,JSONObject().put("type","noul").put("noul",0.94997))
                    }
                    JSONObject().put("answers",answers).toString()
                }).evaluateBatch(AiFilterBatchRequest(listOf(post))).postDecisions.single()
            }
        }
        try {
            val post = aiTestSample("title","unchanged","first").posts.single()
            assertEquals(AiFilterDecisionType.REVIEW,evaluate(post,cfg).decision.type)
            val more = post.copy(comments=post.comments+AiFilterCommentInput("2","","","new"))
            val action = evaluate(more,cfg.copy(thresholds=JevThresholds(70,94)))
            assertEquals(AiFilterDecisionType.BLOCK,action.decision.type)
            assertEquals(3,bodies.size)
            assertEquals("new",bodies.last())
            assertEquals(2,calls)
            evaluate(more,cfg)
            assertEquals(2,calls)
            evaluate(more.copy(body="edited"),cfg)
            assertEquals("edited",bodies.last())
            assertEquals(4,bodies.size)
            withStore { it.removeBot("one") }
            evaluate(more,cfg)
            assertEquals(7,bodies.size)
        } finally { clear() }
    }

    @Test fun manyPagesAndSqliteBatchBoundaries() {
        clear()
        try {
            val rows = DcCommentPages.collect { n ->
                val nav = "<em>$n</em>"+if(n<12)"<a href=\"javascript:viewComments(${n+1},'D',true)\">다음</a>" else ""
                val arr = JSONArray()
                arr.put(JSONObject().put("no","0"))
                repeat(100) { arr.put(JSONObject().put("no",(100*(n-1)+it+1).toString())) }
                JSONObject().put("total_cnt",1200).put("comments",arr).put("pagination",nav).toString()
            }
            assertEquals(1200,rows.length())
            val entries = (0 until rows.length()).associate {
                val id = rows.getJSONObject(it).getString("no")
                aiDigest(id) to JevScore(aiDigest("body",id),it/1200.0)
            }
            withStore { it.write("a",entries) }
            withStore {
                assertEquals(entries,it.read("a",entries.keys))
                assertTrue(it.read("b",entries.keys).isEmpty())
            }
        } finally { clear() }
    }
}
