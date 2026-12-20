package com.heyheyon.armbandbot

import java.security.MessageDigest

internal val skippedAiPost = AiFilterDecision(AiFilterDecisionType.ALLOW, "검사 제외", "other", 0, "")

internal object AiVerdictCache {
    private data class Entry(val at: Long, val decision: AiFilterDecision)
    private val items = object : LinkedHashMap<String, Entry>(256, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?) = size > 1500
    }

    @Synchronized fun clear() = items.clear()

    @Synchronized fun find(key: String, now: Long): AiFilterDecision? {
        val entry = items[key] ?: return null
        if (now - entry.at in 0 until AiFilterClient.CACHE_TTL_MS) return entry.decision
        items.remove(key)
        return null
    }

    @Synchronized fun save(values: Map<String, AiFilterDecision>, now: Long) {
        values.forEach { (key, value) -> items[key] = Entry(now, value.copy(rawJson = "")) }
    }
}

// Cache only digests and decisions. Do not retain source text, credentials or whole provider responses.
internal fun aiDigest(vararg fields: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    for (value in fields) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        digest.update(bytes.size.toString().toByteArray(Charsets.US_ASCII))
        digest.update(':'.code.toByte())
        digest.update(bytes)
    }
    return String(digest.digest(), Charsets.ISO_8859_1)
}

internal class AiItemPlan(
    request: AiFilterBatchRequest, namespace: String, jev: Boolean, private val now: Long, private val preview: Boolean,
    private val progress: JevProgress? = null,
) {
    private class Item(val key: String, val hit: AiFilterDecision?, val resumed: Boolean)
    private class Row(val post: AiFilterPostInput, val parent: Item?, val comments: Map<String, Item>)
    private fun item(key: String): Item {
        if (preview) return Item(key, null, false)
        val partial = progress?.find(key, now)
        return Item(key, partial ?: AiVerdictCache.find(key, now), partial != null)
    }
    private val rows = request.posts.map { p ->
        val root = aiDigest(namespace, p.postKey.gallType, p.postKey.gallId, p.postNo)
        val parent = aiDigest("post", root, p.title, p.nickname, p.authorIdOrIp, p.body, *p.mediaSources.toTypedArray())
        // Chat models see the parent as context. Jev questions are scoped to one item.
        Row(p, if (p.includePost) item(parent) else null, p.comments.associate { c ->
            c.commentId to item(aiDigest("comment", if (jev) root else parent, c.commentId, c.authorIdOrIp, c.nickname, c.body))
        })
    }
    val hits = rows.sumOf { row ->
        (if (row.parent?.hit != null) 1 else 0) + row.comments.values.count { it.hit != null }
    }
    val missing = AiFilterBatchRequest(rows.mapNotNull { row ->
        val inspect = row.parent != null && row.parent.hit == null
        val comments = row.post.comments.filter { row.comments.getValue(it.commentId).hit == null }
        if (!inspect && comments.isEmpty()) null else row.post.copy(includePost = inspect, comments = comments)
    })

    // p0/c0 identifiers are local to the filtered request, never keys for a future retry.
    fun checkpoint(registry: AiWireRegistry, now: () -> Long): (Map<String, AiFilterDecision>) -> Unit {
        val store = progress ?: return {}
        val byKey = rows.associateBy { it.post.postKey }
        val keys = buildMap {
            for (wire in registry.posts) {
                val row = byKey.getValue(wire.postKey)
                if (wire.post.includePost) put(wire.wirePostId, checkNotNull(row.parent).key)
                wire.post.comments.forEachIndexed { index, comment ->
                    put("${wire.wirePostId}_c$index", row.comments.getValue(comment.commentId).key)
                }
            }
        }
        return { chunk ->
            val at = now()
            chunk.forEach { (id, decision) -> store.put(keys.getValue(id), decision, at) }
        }
    }

    fun merge(result: AiFilterBatchEvaluation, now: Long): AiFilterBatchEvaluation {
        if (result.failureReason != null) return result
        val fresh = result.postDecisions.associateBy { it.postKey }
        if (fresh.size != result.postDecisions.size || fresh.size != missing.posts.size || missing.posts.any { post ->
                val ids = fresh[post.postKey]?.commentDecisions?.map { it.commentId }
                ids == null || ids.size != post.comments.size || ids.toSet() != post.comments.map { it.commentId }.toSet()
            }) return AiFilterBatchEvaluation(failureReason = "AI 판정 누락")
        val additions = mutableMapOf<String, AiFilterDecision>()
        fun Item.resolve(value: AiFilterDecision?): AiFilterDecision {
            val result = hit ?: checkNotNull(value)
            if (hit == null || resumed) additions[key] = result
            return result
        }
        val merged = rows.map { row ->
            val incoming = fresh[row.post.postKey]
            val comments = incoming?.commentDecisions.orEmpty().associate { it.commentId to it.decision }
            AiFilterPostDecision(row.post.postKey, row.parent?.resolve(incoming?.decision) ?: skippedAiPost,
                row.post.comments.map { c ->
                    AiFilterCommentDecision(c.commentId, row.comments.getValue(c.commentId).resolve(comments[c.commentId]))
                })
        }
        if (progress != null) rows.forEach { row ->
            row.parent?.let { progress.remove(it.key) }
            row.comments.values.forEach { progress.remove(it.key) }
        }
        if (!preview && additions.isNotEmpty()) AiVerdictCache.save(additions, now)
        return result.copy(postDecisions = merged)
    }
}
