package com.heyheyon.armbandbot

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.input.TextFieldValue
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.heyheyon.armbandbot.ui.botColors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.system.measureNanoTime

class Beta190AndroidTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun prepareCache(p: SharedPreferences, channel: String, value: String) {
        val url = "https://raw.githubusercontent.com/example/lists/main/test.txt"
        fun k(field: String) = remoteListPrefKey(channel, field)
        p.edit().putBoolean(k("enabled"), true).putString(k("kind"), "GITHUB")
            .putString(k("url"), url).putString(k("cache_source"), remoteListSourceId(url, RemoteSourceKind.GITHUB, "SIMPLE"))
            .putString(k("cache"), org.json.JSONArray(listOf(value)).toString()).commit()
    }

    @Test fun localJumpEditsOnlySelectedLineAndRemoteStaysReadOnly() {
        val p = context.getSharedPreferences("search_editor_test", Context.MODE_PRIVATE)
        val key = "user_blacklist"
        val raw = "첫 줄 #보존\n192.0 #정정 대상\n마지막 줄"
        try {
            p.edit().clear().commit()
            persistOrderedMultilineText(p, key, raw)
            prepareCache(p, key, "원격 192.0")
            var draft by mutableStateOf(TextFieldValue(raw))
            compose.setContent { MaterialTheme {
                SearchableListEditor(key, p, draft, "", botColors(false)) { draft = it }
            } }
            val input = compose.onNodeWithTag("list-search-query")
            input.performTextInput("192.0")
            compose.waitUntil(10000) { compose.onAllNodesWithText("원격 · 읽기 전용").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("원격 192.0").assertHasNoClickAction()
            compose.onNodeWithText("192.0 #정정 대상").performClick()
            compose.runOnIdle {
                assertEquals("192.0 #정정 대상", draft.text.substring(draft.selection.start, draft.selection.end))
            }
            compose.onNodeWithTag("list-search-editor").performTextInput("192.1 #정정")
            compose.runOnIdle {
                assertEquals("첫 줄 #보존\n192.1 #정정\n마지막 줄", draft.text)
                assertEquals(raw, loadOrderedMultilineText(p, key))
                persistOrderedMultilineText(p, key, draft.text)
                assertEquals(draft.text, loadOrderedMultilineText(p, key))
            }
            assertEquals(listOf("원격 192.0"), cachedRemoteChannelValues(p, key))
            p.edit().putString(remoteListPrefKey(key, "url"), "https://raw.githubusercontent.com/example/lists/main/other.txt").commit()
            assertNull(cachedRemoteChannelValues(p, key))
        } finally { p.edit().clear().commit() }
    }

    @Test fun serviceProtectsPostsAndCommentsAcrossLocalAndRemoteAuthorLists() {
        val p = context.getSharedPreferences("beta190_user_policy", Context.MODE_PRIVATE)
        val service = BotService()
        fun method(name: String) = BotService::class.java.declaredMethods.single { it.name == name }.apply { isAccessible = true }
        fun field(v: Any, name: String) = v.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(v)
        fun checkAuthor(id: String, nick: String, protected: Boolean) {
            val config = method("loadBotConfig").invoke(service, "offline", snapshotScanPreferences(p))!!
            val cache = mutableMapOf<String, Pair<Int, Int>>()
            val post = method("analyzePost").invoke(service, config, "", id, nick, id, "금지", "금지", emptyList<String>(),
                false, "", "", cache, "", "", false)!!
            val comment = method("analyzeComment").invoke(service, config, "", id, nick, id, "", "금지", cache, "", "")!!
            assertEquals(protected, field(post, "isWhitelistedUser"))
            assertEquals(if (protected) "ALLOW" else "BLOCK_EXECUTE", field(post, "action").toString())
            assertEquals(protected, field(comment, "isWhitelistedUser"))
            assertEquals(!protected, field(comment, "isBadComment"))
        }
        try {
            p.edit().clear().putBoolean("is_user_filter_mode", true).putBoolean("is_nickname_filter_mode", true).commit()
            persistOrderedMultilineText(p, "normal", "금지")
            persistOrderedMultilineText(p, "user_blacklist", "duplicate\n203.0\nblocked")
            prepareCache(p, "user_whitelist", "duplicate")
            persistOrderedMultilineText(p, "nickname_whitelist", "허용")
            prepareCache(p, "nickname_blacklist", "허용")
            checkAuthor("duplicate", "기타", true)
            checkAuthor("203.0", "허용", true)
            checkAuthor("blocked", "기타", false)
            p.edit().putBoolean("is_nickname_filter_mode", false).commit()
            checkAuthor("203.0", "허용", false)
        } finally { p.edit().clear().commit() }
    }

    @Test fun largeRoomSearchAndBrowseMatchFullInventory() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.postDao()
            val count = 12000
            dao.insertOrUpdateAll((1..count).map { n ->
                CheckedPost("M", if (n % 3 == 0) "other" else "target", n.toString(), 0, checkTime = (n / 4).toLong(),
                    title = "record $n", scopeId = if (n % 2 == 0) "bot" else "another")
            })
            val scope = DashboardRecordScope.Exact("bot")
            val galleries = setOf("target")
            val codes = setOf(DashboardSearchMatchCode.POST_NUMBER)
            val order = checkedPostDashboardComparator("CHECK", false)
            for (q in listOf("", "17")) {
                fun baseline() = dao.getAllPostsForBackupMerge().filter {
                    dashboardIncludesPost(scope, galleries, it) && it.postNum.contains(q)
                }.sortedWith(order).take(100)
                fun candidate() = dao.dashboardPosts(dashboardQuery(DashboardTable.POSTS, scope, galleries, "ALL", "CHECK", false, q, codes, 100))
                val expected = baseline()
                assertEquals(expected, candidate())
                val oldTimes = mutableListOf<Long>()
                val newTimes = mutableListOf<Long>()
                repeat(5) {
                    oldTimes += measureNanoTime { baseline() }
                    newTimes += measureNanoTime { candidate() }
                }
                Log.i("Beta190Perf", "rows=$count q='$q' matches=${expected.size} old_us=${oldTimes.sorted()[2]/1000} new_us=${newTimes.sorted()[2]/1000}")
            }
            val snapshots = mutableListOf<String>()
            val ordered = dao.dashboardPosts(dashboardQuery(DashboardTable.POSTS,scope,galleries,"ALL","CHECK",false,"old title",ALL_DASHBOARD_SEARCH_MATCH_CODES,2))
            val hits = searchDashboardRows(ordered,"old title",{true},order,2,CheckedPost::toDashboardSearchDocument,
                snapshotDocument = { snapshots += it.postNum; DashboardSearchDocument(postTitles = listOf("old title")) },
                inDisplayOrder = true)
            assertEquals(ordered.take(2), hits.map { it.row })
            assertEquals(2, snapshots.size)
        } finally { db.close() }
    }
}
