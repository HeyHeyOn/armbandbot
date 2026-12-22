package com.heyheyon.armbandbot

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull

internal data class AiScanSettings(
    val client: AiFilterConfig,
    val maxPosts: Int,
    val maxWaitMs: Long,
    val maxWeight: Int,
    val guard: Map<String, *> = emptyMap<String, Any>(),
)

/** One running bot owns this state. Replacement workers start only after cancelAndJoin. */
internal class AiScanLogState {
    private var lastFailure: String? = null

    fun changedTo(failure: String?): Boolean {
        if (lastFailure == failure) return false
        lastFailure = failure
        return true
    }
}

/** Only the scan loop applies results. The child coroutine never touches the gallery or the DB. */
internal class AiScanPipeline(
    val settings: AiScanSettings,
    private val evaluate: (AiFilterBatchRequest) -> AiFilterBatchEvaluation,
    private val checkActive: () -> Unit,
    private val log: (String) -> Unit,
    private val retryMs: Long = 60_000,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    val logState: AiScanLogState = AiScanLogState(),
) {
    private class Pending(
        val item: AiBatchQueueItem,
        val listTitle: String,
        val commentCount: Int,
        val apply: suspend (AiBatchResult) -> Boolean,
    ) {
        var result: AiBatchResult? = null
        var retryAt = 0L
    }

    private val queue = AiBatchQueue(settings.maxPosts, settings.maxWaitMs, settings.maxWeight)
    private val work = Channel<Unit>(Channel.CONFLATED)
    private val ready = Channel<Unit>(Channel.CONFLATED)
    private val pending = linkedMapOf<PostKey, Pending>()
    private var revision = 0L
    private var forceThrough = 0L

    @Synchronized
    fun isPending(key: PostKey, title: String, count: Int): Boolean {
        val entry = pending[key] ?: return false
        return entry.listTitle == title && entry.commentCount == count
    }

    @Synchronized
    fun forget(key: PostKey) {
        pending.remove(key)
        queue.remove(key)
    }

    @Synchronized
    fun submit(input: AiFilterPostInput, title: String, count: Int, apply: suspend (AiBatchResult) -> Boolean): Boolean {
        val key = input.postKey
        val previous = pending[key]
        if (previous?.item?.postInput == input && isPending(key, title, count)) return true
        // Refuse backpressure without marking this post checked. The next scan can pick it up.
        val item = AiBatchQueueItem(key, input, previous?.item?.createdAtMs ?: clock(), ++revision)
        if (previous == null && pending.size >= 120) return false
        val otherWeight = pending.values.sumOf { it.item.estimatedWeight.toLong() } - (previous?.item?.estimatedWeight ?: 0)
        if (otherWeight > 0 && otherWeight + item.estimatedWeight > 1_000_000L) {
            // Never let a stale, smaller revision survive rejection of its replacement.
            if (previous != null) forget(key)
            return false
        }
        pending[key] = Pending(item, title, count, apply)
        queue.addOrReplace(item)
        work.trySend(Unit)
        return true
    }

    @Synchronized
    fun finishCycle() {
        forceThrough = revision
        work.trySend(Unit)
    }

    private fun current(item: AiBatchQueueItem) = pending[item.postKey]?.takeIf { it.item.revision == item.revision }

    @Synchronized
    private fun nextWait(): Long {
        if (queue.isEmpty()) return Long.MAX_VALUE
        if (pending.values.any { it.item.revision <= forceThrough && it.result == null }) return 0
        return queue.waitMillis(clock())
    }

    private suspend fun waitFor(signal: Channel<Unit>, ms: Long) {
        if (ms == Long.MAX_VALUE) signal.receive() else withTimeoutOrNull(ms) { signal.receive() }
    }

    suspend fun run() {
        while (currentCoroutineContext().isActive) {
            val wait = nextWait()
            if (wait > 0) {
                waitFor(work, wait)
                continue
            }
            val attempt = AiOuterStageAttempt()
            val batch = synchronized(this) { attempt.drain(queue) }
            if (batch.isEmpty()) continue
            try {
                val evaluation = runAiOuterStage(attempt) {
                    checkActive()
                    runInterruptible { evaluate(AiFilterBatchRequest(batch.map { it.postInput })) }.also { checkActive() }
                }.getOrElse { AiFilterBatchEvaluation(failureReason = it.javaClass.simpleName) }
                val decisions = evaluation.postDecisions.associateBy { it.postKey }
                val failed = evaluation.failureReason != null || evaluation.postDecisions.size != batch.size ||
                    batch.any { item ->
                        val actual = decisions[item.postKey]?.commentDecisions?.map { it.commentId }
                        actual == null || actual.size != item.postInput.comments.size ||
                            actual.toSet() != item.postInput.comments.map { it.commentId }.toSet()
                    }
                val results = if (failed) emptyMap() else batch.associate { item ->
                    item.postKey to AiBatchResult.forInput(decisions.getValue(item.postKey), item.postInput)
                }
                synchronized(this) {
                    for (item in batch) {
                        val entry = current(item) ?: continue
                        if (failed) queue.addOrReplace(item)
                        else entry.result = results.getValue(item.postKey)
                    }
                }
                if (failed) {
                    val failure = if (evaluation.failureReason == AI_LIMIT_MESSAGE) AI_LIMIT_MESSAGE
                        else aiFailureLabel(settings.client, evaluation.failureReason)
                    if (logState.changedTo(failure)) {
                        log(if (failure == AI_LIMIT_MESSAGE) failure
                            else "AI 검사 실패 · $failure · ${retryMs / 1000}초 후 재시도")
                    }
                    delay(retryMs)
                } else {
                    if (logState.changedTo(null)) log("AI 검사 재개")
                    ready.trySend(Unit)
                    if (settings.client.debugLoggingEnabled) log("AI 검사 완료 · 게시글 ${batch.size}건")
                }
            } catch (_: SchedulePausedException) {
                // runAiOuterStage restored the captured queue, including the original deadlines.
                synchronized(this) {
                    batch.filter { pending[it.postKey] == null }.forEach { queue.remove(it.postKey) }
                }
                delay(1000)
            }
        }
    }

    /** Wake the scan owner during its ordinary delay. Never interrupt a moderation action on timeout. */
    suspend fun processReady(waitMs: Long = 0) {
        val end = clock() + waitMs
        do {
            currentCoroutineContext().ensureActive()
            val now = clock()
            val entry = synchronized(this) {
                pending.values.firstOrNull { it.result != null && it.retryAt <= now }
            }
            if (entry != null) {
                val completed = try {
                    entry.apply(checkNotNull(entry.result))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: SchedulePausedException) {
                    throw e
                } catch (denied: ScanDenied) {
                    // Keep the evaluated entry. The owner resumes it after the shared scan pause.
                    throw denied
                } catch (e: Exception) {
                    log("AI 원문 재확인 실패 · ${entry.item.postNo} · ${e.javaClass.simpleName}")
                    false
                }
                synchronized(this) {
                    if (current(entry.item) === entry) {
                        if (completed) pending.remove(entry.item.postKey)
                        else entry.retryAt = clock() + retryMs
                    }
                }
            } else {
                val nextRetry = synchronized(this) {
                    pending.values.filter { it.result != null }.minOfOrNull { it.retryAt } ?: end
                }
                val remaining = minOf(end, nextRetry) - clock()
                if (remaining <= 0) return
                waitFor(ready, remaining)
            }
        } while (clock() < end)
    }
}

internal fun AiFilterPostDecision.requiresFollowUp(): Boolean =
    decision.type != AiFilterDecisionType.ALLOW || commentDecisions.any { it.decision.type != AiFilterDecisionType.ALLOW }
