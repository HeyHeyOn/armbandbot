package com.heyheyon.armbandbot

import androidx.sqlite.db.SimpleSQLiteQuery
import java.io.File

internal enum class DashboardTable(val table: String, val time: String) {
    POSTS("checked_posts", "checkTime"),
    BLOCKS("block_history", "blockTime"),
    HOLDS("hold_history", "holdTime"),
}

/** SQLite filters and orders the inventory before Room materializes the display rows. */
internal fun dashboardQuery(
    table: DashboardTable,
    scope: DashboardRecordScope,
    galleries: Set<String>?,
    type: String,
    sortField: String,
    ascending: Boolean,
    query: String,
    codes: Set<DashboardSearchMatchCode>,
    limit: Int,
): SimpleSQLiteQuery {
    val scopes = when (scope) {
        DashboardRecordScope.All -> null
        is DashboardRecordScope.Exact -> setOf(scope.scopeId)
        is DashboardRecordScope.Selected -> scope.scopeIds
    }
    val conditions = mutableListOf<String>()
    val args = mutableListOf<Any>()
    // Older Android SQLite supports 999 bound variables. The caller repeats the scope check
    // in memory, before taking the limit, for unusually large multi-selections.
    val canBindSelections = (scopes?.size ?: 0) + (galleries?.size ?: 0) <= 990
    fun restrict(column: String, selection: Set<String>?) {
        if (selection == null) return
        if (selection.isEmpty()) {
            conditions.add("0")
        } else if (canBindSelections) {
            conditions.add(column + " IN (" + selection.joinToString(",") { "?" } + ")")
            args.addAll(selection)
        }
    }
    restrict("scopeId", scopes)
    restrict("gallId", galleries)
    if (table != DashboardTable.POSTS && type != "ALL") {
        conditions.add("targetType = ?")
        args.add(type)
    }
    val term = query.trim()
    val numericSearch = codes == setOf(DashboardSearchMatchCode.POST_NUMBER) &&
        term.isNotEmpty() && term.all { it in '0'..'9' }
    if (numericSearch) {
        conditions.add("instr(postNum, ?) > 0")
        args.add(term)
    }
    val sql = buildString {
        append("SELECT * FROM ").append(table.table)
        if (conditions.isNotEmpty()) append(conditions.joinToString(" AND ", " WHERE "))
        append(" ORDER BY ").append(if (sortField == "CREATE") "creationDate" else table.time)
        append(if (ascending) " ASC" else " DESC")
        append(", rowid ASC") // Preserve the old stable sort's insertion-order ties.
        if (canBindSelections && (term.isEmpty() || numericSearch)) {
            append(" LIMIT ?")
            args.add(limit)
        }
    }
    return SimpleSQLiteQuery(sql, args.toTypedArray())
}


/** Candidates arrive in display order. A snapshot lookup may add matches from an older revision. */
internal suspend fun <T, K> dashboardRowsAndMatches(
    candidates: List<T>,
    query: String,
    enabledCodes: Set<DashboardSearchMatchCode>,
    includeRow: (T) -> Boolean,
    comparator: Comparator<T>,
    limit: Int,
    directDocument: (T) -> DashboardSearchDocument,
    snapshotPath: (T) -> String?,
    cache: SnapshotSearchDocumentCache,
    roots: List<File>,
    documentIndex: DashboardRowDocumentIndex,
    rowIdentity: (T) -> K,
): Pair<List<T>, Map<K, List<DashboardSearchMatchCode>>> where K : Any {
    if (query.isBlank()) return candidates.asSequence().filter(includeRow).take(limit).toList() to emptyMap()
    val matches = searchDashboardRows(
        candidates, query, includeRow, comparator, limit, directDocument,
        snapshotDocument = { cache.loadBlocking(snapshotPath(it)) },
        snapshotFreshness = { snapshotSearchFreshnessToken(snapshotPath(it), roots) },
        documentIndex = documentIndex,
        rowIdentity = rowIdentity,
        enabledCodes = enabledCodes,
        inDisplayOrder = true,
        hasSnapshot = { !snapshotPath(it).isNullOrBlank() },
    )
    return matches.map { it.row } to matches.associate { rowIdentity(it.row) to it.matches }
}
