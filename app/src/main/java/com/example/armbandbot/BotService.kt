package com.heyheyon.armbandbot

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import org.jsoup.Jsoup
import org.jsoup.Connection
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.LinkedHashMap
import java.util.Locale
import java.util.UUID
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

internal class SchedulePausedException : Exception()

internal suspend fun <T> retrySessionAfterSchedulePause(
    awaitSchedule: suspend () -> Unit,
    action: suspend () -> T,
): T {
    while (true) {
        currentCoroutineContext().ensureActive()
        awaitSchedule()
        try {
            return action()
        } catch (_: SchedulePausedException) {
            // A schedule boundary is not an auth failure: keep this Job and wait
            // using the existing bounded schedule recheck before retrying auth.
        }
    }
}

internal enum class ScheduleCycleOutcome {
    COMPLETED,
    PAUSED_BY_SCHEDULE,
}

internal suspend fun mayStartScheduledRequest(readFreshGate: () -> BotWorkGate): Boolean {
    currentCoroutineContext().ensureActive()
    return readFreshGate().mayStartNetworkOrAction
}

/** Keeps the first [maximum] entries of an already newest-first list. */
internal fun <T> retainNewestEntries(entries: MutableList<T>, maximum: Int) {
    if (maximum < 0) {
        entries.clear()
    } else if (entries.size > maximum) {
        entries.subList(maximum, entries.size).clear()
    }
}

internal fun removeSpamBurstEventsForBot(eventsByKey: MutableMap<String, *>, botId: String) {
    eventsByKey.remove(botId)
    eventsByKey.keys
        .filter { it.startsWith("$botId:") || it.startsWith("${botId}_") }
        .forEach { eventsByKey.remove(it) }
}

internal fun cycleDelayAfterScheduleOutcome(
    outcome: ScheduleCycleOutcome,
    plannedDelayMillis: Long,
): Long? = if (outcome == ScheduleCycleOutcome.PAUSED_BY_SCHEDULE) null else plannedDelayMillis

/** 331: the notification says which post and which rule (e.g. the matched keyword) caused the action. */
internal fun blockNotificationText(summary: String, target: String, detailedReason: String): String {
    val reason = detailedReason.trim().replace(Regex("\\s+"), " ").let { if (it.length > 120) it.take(119) + "…" else it }
    return buildString {
        append(summary)
        if (target.isNotBlank()) append("\n").append(target.trim())
        if (reason.isNotBlank()) append("\n사유: ").append(reason)
    }
}

/** DB tab opened by a moderation notification: 보류 기록 for holds, 차단 상세 기록 otherwise. */
internal fun notificationDbTab(title: String): Int = if (title.contains("보류")) 2 else 1

internal const val NO_PERMISSION_REVALIDATE_DELAY_MS = 3_000L
internal const val UNVERIFIED_MAX_DELAY_MS = 10 * 60_000L

/** Unrecognised list responses wait longer each consecutive cycle (x2, up to 10 minutes) instead of stopping the bot. */
internal fun unverifiedCycleDelay(plannedDelayMillis: Long, consecutiveUnverified: Int): Long {
    if (consecutiveUnverified <= 0) return plannedDelayMillis
    val base = plannedDelayMillis.coerceAtLeast(1_000L)
    val factor = 1L shl (consecutiveUnverified - 1).coerceAtMost(10)
    return (base * factor).coerceAtMost(maxOf(UNVERIFIED_MAX_DELAY_MS, plannedDelayMillis))
}

class BotService : Service() {
    private data class RecommendationPageSample(val cookie: String, val at: Long, val rows: List<RecommendationRow>,
        val result: PageProcessResult, val spacing: BotRequestSpacing? = RuntimeRequestGate.requireCurrent().spacing)
    private val recommendationPages = ConcurrentHashMap<String, LinkedHashMap<String, RecommendationPageSample>>()

    private fun recommendationProtected(config: BotConfig, row: RecommendationRow): Boolean =
        row.key.postNo in config.blockExemptPostNumbers ||
            evaluateUserFilter(config, row.uid.ifBlank { row.ip }, row.nickname).isWhitelistedUser ||
            GlobalBotState.getSavedPost(config.scanScopeId, row.key.gallType, row.key.gallId, row.key.postNo)?.isBlocked == true ||
            GlobalBotState.hasHoldHistory(row.key.gallType, row.key.gallId, row.key.postNo, "POST", row.key.postNo)

    private fun consumeRecommendationPage(botId: String, config: BotConfig, monitor: RecommendationMonitor, sample: RecommendationPageSample) {
        monitor.consume(sample.rows, sample.at) { recommendationProtected(config, it) }
    }

    private suspend fun runRecommendationMonitor(botId: String, p: android.content.SharedPreferences, initialCookie: String) {
        val monitor = RecommendationMonitor(p,
            allowed = { p.getBoolean("is_running", false) && !p.getBoolean("session_login_required", false) &&
                !p.getBoolean("session_webview_fallback_pending", false) && isScheduleActiveNow(botId) },
            scan = { observer ->
                val config = loadBotConfig(botId, snapshotScanPreferences(p))
                val cookie = p.getString("saved_cookie", "").orEmpty().ifBlank { initialCookie }
                require(cookie.isNotBlank()) { "관리 계정으로 로그인해 주세요." }
                for (url in config.targetUrls) {
                    observer.check()
                    val outcome = processTargetUrl(config, botId, cookie, url, mutableMapOf(), "0", "", "0", null, { _, _, _ -> }, observer)
                    check(outcome == UrlProcessOutcome.CONTINUE) { "대상 목록·권한·연결 상태를 확인해 주세요." }
                }
                if (config.isDebugMode) sendLog("[디버그][추천수] 독립 관측 완료", botId)
            },
            release = { match, verify ->
                val cookie = p.getString("saved_cookie", "").orEmpty().ifBlank { initialCookie }
                val verifyCurrent = {
                    verify()
                    check(match.key.gallType to match.key.gallId in configuredAutomationGalleries(p))
                    val config = loadBotConfig(botId, snapshotScanPreferences(p))
                    if (recommendationProtected(config, RecommendationRow(match.key, match.to, "", "", ""))) {
                        throw RecommendationSettingsChanged()
                    }
                }
                val client = RecommendationReleaseClient(cookie,
                    beforeRequest = { verifyCurrent(); RuntimeRequestGate.requireCurrent().beforeRequest(); verifyCurrent() },
                    claim = { key, kind, action -> executeClaimedModerationAction(botId, key.gallType, key.gallId, key.postNo, "POST", key.postNo, kind, action) })
                client.release(match.key, verifyPolicy = verifyCurrent, protected = { document ->
                    val writer = document.selectFirst(".gallview_head .gall_writer")
                    val config = loadBotConfig(botId, snapshotScanPreferences(p))
                    writer == null || document.select(".title_headtext").text().contains(Regex("공지|고정")) ||
                        recommendationProtected(config, RecommendationRow(match.key, match.to,
                            writer.attr("data-uid"), writer.attr("data-ip"), writer.attr("data-nick")))
                })
            }, log = { sendLog(it, botId) })
        monitor.run()
    }

    private val automationRechecks = java.util.concurrent.ConcurrentHashMap<String, AutomationRecheckState>()
    private val remoteListClient = RemoteListClient()
    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private val activeBots = ConcurrentHashMap<String, Job>()
    // Main-thread lifecycle state; includes STOP intents as well as START intents.
    private var latestStartId = 0
    private val runLoopEnteredJobs = ConcurrentHashMap<String, Job>()
    private val aiBatchQueues = ConcurrentHashMap<String, AiBatchQueue>()
    private val aiBatchResults = ConcurrentHashMap<String, ConcurrentHashMap<PostKey, AiBatchResult>>()
    private val aiBatchFailureBackoffUntil = ConcurrentHashMap<String, Long>()
    private val pendingAiPostPlans = ConcurrentHashMap<String, MutableList<AiPostExecutionPlan>>()
    private val pendingAiCommentPlans = ConcurrentHashMap<String, MutableList<AiCommentExecutionPlan>>()
    private val repeatSpamTrackers = ConcurrentHashMap<String, RepeatSpamTracker>()
    private val recentModerationFailures = ConcurrentHashMap<String, Long>()
    private val recentPumResolutionFailures = ConcurrentHashMap<String, Long>()

    private val lastHealthLogAt = ConcurrentHashMap<String, Long>()
    private val runtimeProtectionLastGcAt = ConcurrentHashMap<String, Long>()
    private var wakeLock: PowerManager.WakeLock? = null
    private val autoLoginCooldownMs = 10 * 60 * 1000L
    private val autoLoginMaxAttempts = 3
    private val dcUserAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
    private val healthLogIntervalMs = 60 * 60 * 1000L
    private val runtimeProtectionGcIntervalMs = 6 * 60 * 60 * 1000L
    private val maxAiBatchResultEntriesPerBot = 120
    private val maxPendingAiPlansPerBot = 200

    private val moderationFailureRetrySuppressMs = 10 * 60 * 1000L
    private val pumResolutionFailureLogIntervalMs = 10 * 60 * 1000L


    private data class BotConfig(
        val scanScopeId: String,
        val isDebugMode: Boolean,
        val isExpertMode: Boolean,
        val snapshotKeepDays: Int,
        val isSnapshotBlocked: Boolean,
        val isSnapshotAll: Boolean,

        val blockDurationHours: Int,
        val blockReason: String,
        val deletePostOnBlock: Boolean,
        val deleteOnlyMode: Boolean,
        val blockProcessMode: String,
        val blockExemptPostNumbers: Set<String>,

        val isNotiMaster: Boolean,
        val notiKeyword: Boolean,
        val notiUser: Boolean,
        val notiNickname: Boolean,
        val notiYudong: Boolean,
        val notiKkang: Boolean,
        val notiUrl: Boolean,
        val notiImage: Boolean,
        val notiVoice: Boolean,
        val notiSpam: Boolean,
        val notiAi: Boolean,

        val targetUrls: List<String>,

        val isKkangFilterMode: Boolean,
        val kkangDetectionMode: String,
        val kkangTotalMin: Int,
        val kkangPostMin: Int,
        val kkangCommentMin: Int,
        val isKkangPostBlock: Boolean,
        val isKkangCommentBlock: Boolean,
        val isKkangImageBlock: Boolean,
        val isKkangDcMediaBlock: Boolean,
        val kkangDcMediaActivationRecheckPending: Boolean,
        val isKkangVoiceBlock: Boolean,

        val isSearchMode: Boolean,
        val searchType: String,
        val searchKeywords: List<String>,

        val isUserFilterMode: Boolean,
        val userBlacklist: List<String>,
        val userWhitelist: List<String>,

        val isNicknameFilterMode: Boolean,
        val nicknameBlacklist: List<String>,
        val nicknameBypassBlacklist: List<String>,
        val nicknameWhitelist: List<String>,

        val isYudongPostBlock: Boolean,
        val isYudongCommentBlock: Boolean,
        val isYudongImageBlock: Boolean,
        val isYudongDcMediaBlock: Boolean,
        val yudongDcMediaActivationRecheckPending: Boolean,
        val isYudongVoiceBlock: Boolean,

        val isOverseasIpFilterMode: Boolean,
        val isOverseasIpPostBlock: Boolean,
        val isOverseasIpCommentBlock: Boolean,

        val isGallerySettingRefreshEnabled: Boolean,
        val gallerySettingRefreshIntervalMinutes: Int,
        val gallerySettingProxyUse: Boolean,
        val gallerySettingProxyTimeMinutes: Int,
        val gallerySettingMobileUse: Boolean,
        val gallerySettingMobileTimeMinutes: Int,
        val gallerySettingMobileIpsUse: Boolean,
        val gallerySettingMobileIpsTimeMinutes: Int,
        val gallerySettingImageBlockUse: Boolean,
        val gallerySettingImageBlockTimeMinutes: Int,
        val gallerySettingImageBlockProxy: Boolean,
        val gallerySettingImageBlockMobile: Boolean,
        val gallerySettingImageBlockAll: Boolean,

        val repeatSpam: RepeatSpamSettings,
        val repeatSpamRevision: String,

        val isUrlFilterMode: Boolean,
        val urlWhitelistList: List<String>,

        val isSpamCodeFilterMode: Boolean,
        val spamCodeLength: Int,

        val isSpecialCharFilterMode: Boolean,
        val specialCharWhitelist: Set<String>,

        val isImageFilterMode: Boolean,
        val imageFilterThreshold: Int,
        val imageAltBlacklist: List<String>,
        val isDcconFilterMode: Boolean,
        val dcconBlacklist: List<String>,

        val isVoiceFilterMode: Boolean,
        val voiceBlacklist: List<String>,

        val isPumSourceFilterMode: Boolean,
        val pumBlockAllPosts: Boolean,
        val pumRecheckEveryCycle: Boolean,

        val isAiFilterMode: Boolean,
        val aiFilterProvider: String,
        val aiFilterEndpoint: String,
        val aiFilterApiKey: String,
        val aiFilterModel: String,
        val aiFilterUserPrompt: String,
        val aiFilterSystemPrompt: String,
        val aiFilterBatchMaxPosts: Int,
        val aiFilterBatchMaxWaitSec: Int,
        val aiFilterBatchMaxWeight: Int,
        val aiFilterTimeoutSec: Int,

        val scanPageCount: Int,
        val allPostsRecheckEveryCycle: Boolean,
        val postMinMs: Long,
        val postMaxMs: Long,
        val pageMinMs: Long,
        val pageMaxMs: Long,
        val cycleMinMs: Long,
        val cycleMaxMs: Long,

        val normalWords: Array<String>,
        val bypassWords: Array<String>,
        val bypassIgnoreCaseEnabled: Boolean,
        val bypassUnicodeNormalizationEnabled: Boolean,
        val keywordApplyYudongOnly: Boolean,
        val keywordApplyKkangOnly: Boolean
    )
    private enum class PostModerationAction {
        ALLOW,
        REVIEW_ONLY,
        BLOCK_EXECUTE
    }

    private enum class ModerationFilterSource {
        KEYWORD,
        USER,
        NICKNAME,
        YUDONG,
        KKANG,
        OVERSEAS_IP,
        URL,
        SPAM,
        SPECIAL_CHAR,
        IMAGE,
        DCCON,
        VOICE,
        PUM,
        AI,
        UNKNOWN
    }

    private data class PostAnalysisResult(
        val action: PostModerationAction,
        val isWhitelistedUser: Boolean,
        val isBlacklistedUserId: Boolean,
        val isBlacklistedUserNick: Boolean,
        val nicknameBypassMatch: String? = null,
        val suspiciousUrlInPost: String? = null,
        val spamCodeMatchPost: String? = null,
        val matchedImageAlt: String? = null,
        val matchedDcconToken: String? = null,
        val matchedVoiceIdPost: String? = null,
        val aiDecision: AiFilterDecision? = null,
        val aiReviewReason: String? = null,
        val reviewReason: String? = null,
        val blockReasonPrefix: String? = null,
        val notiType: String? = null,
        val debugDetail: String? = null,
        val filterSource: ModerationFilterSource = ModerationFilterSource.UNKNOWN,
        val kkangEvaluationComplete: Boolean = true,
    )

    private data class CommentAnalysisResult(
        val isBadComment: Boolean,
        val isWhitelistedUser: Boolean,
        val isBlacklistedUserId: Boolean,
        val isBlacklistedUserNick: Boolean,
        val nicknameBypassMatch: String? = null,
        val suspiciousUrlInComment: String? = null,
        val spamCodeMatchComment: String? = null,
        val matchedDcconToken: String? = null,
        val matchedVoiceIdComment: String? = null,
        val blockReasonPrefix: String? = null,
        val notiType: String? = null,
        val debugDetail: String? = null,
        val filterSource: ModerationFilterSource = ModerationFilterSource.UNKNOWN
    )


    private data class UserFilterResult(
        val isBlacklistedUserId: Boolean,
        val isBlacklistedUserNick: Boolean,
        val nicknameBypassMatch: String?,
        val isWhitelistedUser: Boolean
    )

    private data class FilterToggleState(
        val userEnabled: Boolean,
        val nicknameEnabled: Boolean,
        val anyUserFilterEnabled: Boolean,
        val keywordEnabled: Boolean,
        val urlEnabled: Boolean,
        val spamEnabled: Boolean,
        val specialCharEnabled: Boolean,
        val imageEnabled: Boolean,
        val dcconEnabled: Boolean,
        val voiceEnabled: Boolean,
        val yudongPostEnabled: Boolean,
        val yudongCommentEnabled: Boolean,
        val yudongImageEnabled: Boolean,
        val yudongDcMediaEnabled: Boolean,
        val yudongVoiceEnabled: Boolean,
        val anyYudongPostEnabled: Boolean,
        val anyYudongCommentEnabled: Boolean,
        val overseasIpPostEnabled: Boolean,
        val overseasIpCommentEnabled: Boolean,
        val kkangPostEnabled: Boolean,
        val kkangCommentEnabled: Boolean,
        val kkangImageEnabled: Boolean,
        val kkangDcMediaEnabled: Boolean,
        val kkangVoiceEnabled: Boolean,
        val anyKkangPostEnabled: Boolean,
        val anyKkangCommentEnabled: Boolean
    )

    private data class GallerySettingRefreshTarget(
        val gallId: String,
        val gallType: String
    )

    private data class GallerySettingRefreshResult(
        val success: Boolean,
        val message: String
    )

    private data class BlockExecutionResult(
        val blockReason: String?,
        val snapshotPath: String?,
        val success: Boolean,
        val response: String,
        val deletesTarget: Boolean,
        val mode: ModerationActionMode? = null
    )

    private enum class ModerationActionMode {
        BLOCK,
        DELETE_ONLY,
        HOLD
    }

    private data class ModerationActionConfig(
        val mode: ModerationActionMode,
        val blockDurationHours: Int,
        val blockReasonText: String,
        val deletePostOnBlock: Boolean,
        val sourceLabel: String = "default"
    ) {
        val blockDurationValue: String get() = blockDurationHours.toString()
        val deleteFlagValue: String get() = if (mode != ModerationActionMode.HOLD && deletePostOnBlock) "1" else "0"
    }

    private data class ModerationActionOverride(
        val enabled: Boolean,
        val blockDurationHours: Int?,
        val blockReasonText: String?,
        val deletePostOnBlock: Boolean?,
        val deleteOnlyMode: Boolean?,
        val processMode: String?
    )

    private fun readCurrentSchedule(botId: String): BotRunScheduleLoadResult {
        val prefs = getSharedPreferences("bot_prefs_$botId", Context.MODE_PRIVATE)
        return loadBotRunSchedule(prefs)
    }

    private fun isScheduleActiveNow(botId: String): Boolean = evaluateBotWorkGate(
        System.currentTimeMillis(), ZoneId.systemDefault(), readCurrentSchedule(botId)
    ).mayStartNetworkOrAction



    private fun Connection.gatedExecute(): Connection.Response =
        executeGatedJsoup(this, RuntimeRequestGate.requireCurrent()::beforeRequest)

    private fun Connection.gatedGet(): org.jsoup.nodes.Document =
        method(Connection.Method.GET).gatedExecute().parse()

    private suspend fun requireActiveScheduleForRequest(botId: String) {
        val mayStart = mayStartScheduledRequest {
            evaluateBotWorkGate(
                System.currentTimeMillis(),
                ZoneId.systemDefault(),
                readCurrentSchedule(botId),
            )
        }
        if (!mayStart) throw SchedulePausedException()
    }

    private suspend fun awaitActiveSchedule(botId: String, botPref: android.content.SharedPreferences) {
        var waitingLogged = false
        var lastWaitingMessage: String? = null
        while (true) {
            currentCoroutineContext().ensureActive()
            val schedule = readCurrentSchedule(botId)
            val gate = evaluateBotWorkGate(System.currentTimeMillis(), ZoneId.systemDefault(), schedule)
            if (gate.mayStartNetworkOrAction) {
                if (waitingLogged) sendLog("[예약 재개] 작동 시간대에 진입해 검사를 재개합니다.", botId)
                return
            }
            val waitingMessage = if (schedule is BotRunScheduleLoadResult.Error) {
                "[예약 대기] 시간대 설정 오류 · 설정을 수정할 때까지 네트워크 검사와 조치를 대기합니다."
            } else {
                "[예약 대기] 현재 작동 시간대가 아니므로 네트워크 검사와 조치를 대기합니다."
            }
            if (lastWaitingMessage != waitingMessage) {
                waitingLogged = true
                lastWaitingMessage = waitingMessage
                sendLog(waitingMessage, botId)
            }
            delay(gate.recheckDelayMillis.coerceIn(1L, MAX_SCHEDULE_RECHECK_DELAY_MS))
        }
    }

    companion object {
        @Volatile
        private var serviceCreated: Boolean = false

        @Volatile
        private var currentInstance: BotService? = null

        fun isServiceCreated(): Boolean = serviceCreated

        private val databaseWork = DatabaseWorkRegistry()
        internal fun hasUnfinishedDatabaseWork(botId: String? = null): Boolean = databaseWork.hasUnfinishedWork(botId)

        fun hasAllRestorableBotsEnteredRunLoop(context: Context): Boolean {
            val instance = currentInstance ?: return false
            val expectedBotIds = getEligibleRestorableBotIds(context).toSet()
            val enteredBotIds = instance.runLoopEnteredJobs
                .filter { (botId, job) -> instance.activeBots[botId] === job && job.isActive }
                .keys
            return shouldAcknowledgeRestore(
                expectedBotIds = expectedBotIds,
                activeBotIds = enteredBotIds,
            )
        }

        private val URL_REGEX = Regex("(?i)(?:https?://|www\\.)[-a-zA-Z0-9@:%._+~#=]{1,256}\\.[a-zA-Z0-9()]{1,6}\\b(?:[-a-zA-Z0-9()@:%_+.~#?&/=]*)")
        private val SEARCH_PARAM_CLEANER_REGEX = Regex("&s_type=[^&]*|&s_keyword=[^&]*|&search_pos=[^&]*")
    }

    private data class ListQueryOptions(
        val recommendOnly: Boolean = false,
        val headId: String? = null
    ) {
        fun toPcParams(isSearchMode: Boolean): Map<String, String> {
            val params = linkedMapOf<String, String>()
            if (recommendOnly) {
                params["exception_mode"] = "recommend"
            }
            if (!isSearchMode && !headId.isNullOrBlank()) {
                params["search_head"] = headId
            }
            return params
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        serviceCreated = true
        currentInstance = this
        ProcessExitDiagnostics.captureLatestHistoricalExit(this)
        ProcessExitDiagnostics.recordLifecycleEvent(this, "service_created")

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WanjangBot::BackgroundLock")
        wakeLock?.acquire()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "bot_channel",
                "차단봇 24시간 감시망",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "봇이 하나 이상 실행 중일 때 표시되는 상시 알림"
                setShowBadge(false)
            }

            getSystemService(NotificationManager::class.java)
                ?.createNotificationChannel(channel)
        }
    }

    private fun sendLog(msg: String, botId: String) {
        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val formattedMsg = "[$timeStr] $msg"

        Log.d("BotService", "[$botId] $formattedMsg")

        // 1) 파일 저장
        appendBotLogToFile(applicationContext, botId, formattedMsg)

        // 2) UI 갱신용 브로드캐스트
        val intent = Intent("BOT_LOG_EVENT")
        intent.putExtra("LOG_MSG", formattedMsg)
        intent.putExtra("BOT_ID", botId)
        intent.setPackage(packageName)
        sendBroadcast(intent)
    }


    private fun acknowledgeRestoreSuccess(botId: String) {
        val expectedBotIds = getEligibleRestorableBotIds(this).toSet()
        val enteredBotIds = runLoopEnteredJobs
            .filter { (enteredBotId, job) -> activeBots[enteredBotId] === job && job.isActive }
            .keys
        if (!shouldAcknowledgeRestore(expectedBotIds, enteredBotIds)) {
            ProcessExitDiagnostics.recordLifecycleEvent(
                this,
                "restore_partial",
                "ackBot=$botId / entered=${enteredBotIds.size} / expected=${expectedBotIds.size}",
            )
            return
        }

        getSharedPreferences("bot_master", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("pending_restore_after_boot", false)
            .apply()
        ProcessExitDiagnostics.recordLifecycleEvent(this, "restore_acknowledged", "botId=$botId")
        AutoRestartReceiver.cancelRecoveryNotification(this)
    }

    private fun markStartupPhase(botId: String, phase: String, detail: String? = null) {
        val pref = getSharedPreferences("bot_prefs_$botId", Context.MODE_PRIVATE)
        pref.edit()
            .putString("last_startup_phase", phase)
            .putString("last_startup_detail", detail ?: "")
            .putLong("last_startup_at", System.currentTimeMillis())
            .apply()
    }

    private fun logBlock(
        botId: String,
        category: String,
        message: String
    ) {
        sendLog("[$category] $message", botId)
    }

    private fun sendBlockNotification(botId: String, botName: String, title: String, message: String, dbTab: Int? = null) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "block_noti_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "차단 발생 알림", NotificationManager.IMPORTANCE_DEFAULT)
            notificationManager.createNotificationChannel(channel)
        }
        val clickIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("TARGET_BOT_ID", botId)
            if (dbTab != null) {
                putExtra("TARGET_ACTION", "OPEN_DB")
                putExtra("TARGET_DB_TAB", dbTab)
            } else putExtra("TARGET_ACTION", "OPEN_BLOCK_LOG")
        }
        val pendingIntent = PendingIntent.getActivity(this, botId.hashCode(), clickIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("[$botName] $title")
            .setContentText(message.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }

    private fun buildForegroundNotification(): android.app.Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, "bot_channel")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("실행 중")
            .setContentText("백그라운드에서 실행 중입니다.")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun scheduleAutoRestart(botId: String? = null) {
        val result = AutoRestartReceiver.scheduleWatchdog(this)
        if (result.scheduled) {
            val detailSuffix = result.detail?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            botId?.let {
                runCatching {
                    when (result.mode) {
                        "inexact_fallback" -> sendLog("[복구 예약] exact alarm 권한이 없어 fallback 알람으로 진행합니다.$detailSuffix", it)
                        else -> sendLog("[복구 예약] watchdog 예약 완료 (${result.mode})$detailSuffix", it)
                    }
                }
            }
            Log.d("BotService", "[복구 예약] watchdog 예약 완료 mode=${result.mode} detail=${result.detail}")
        } else {
            botId?.let {
                val detail = result.detail ?: "unknown"
                markStartupPhase(it, "watchdog_schedule_failed", detail)
                runCatching { sendLog("[시작 보호] watchdog 예약 실패 - 복구 예약 없이 계속 진행합니다. ($detail)", it) }
            }
            Log.e("BotService", "[복구 예약] watchdog 예약 실패 detail=${result.detail}")
        }
    }

    private fun cancelAutoRestart() {
        AutoRestartReceiver.cancelWatchdog(this)
        clearPendingRestoreState(this)
        Log.d("BotService", "[복구 예약] watchdog 예약 취소")
    }

    private fun stopServiceWhenNoActiveBots(botId: String) {
        if (activeBots.isNotEmpty()) return
        // Android also knows about START requests still queued for onStartCommand.
        // An older STOP must not tear down their service or foreground notification.
        if (!stopSelfResult(latestStartId)) return
        sendLog("[복구 점검] 남은 활성 Job 없음, 서비스 종료 절차 진행", botId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            stopForeground(true)
        }
    }

    private fun finalizeBot(
        botId: String,
        botPref: android.content.SharedPreferences,
        botName: String,
        reason: String,
        completedJob: Job,
    ) {
        val removedCurrentJob = removeIfCurrentGeneration(activeBots, botId, completedJob)
        removeIfCurrentGeneration(runLoopEnteredJobs, botId, completedJob)
        if (!removedCurrentJob) {
            Log.d("BotService", "[$botId] 이전 Job 세대 종료를 무시합니다.")
            return
        }
        cleanupRuntimeState(botId, aggressive = true)
        sendLog("[복구 점검] finalizeBot에서 현재 Job 제거 완료", botId)
        sendLog("[$botName] 종료: $reason", botId)
        stopServiceWhenNoActiveBots(botId)
    }

    private fun isDeletedCommentMemo(memo: String): Boolean {
        val visible = extractVisibleTextFromHtmlFragment(memo).trim()
        if (visible.isBlank()) return true
        val compact = visible.replace(" ", "")
        return compact == "해당댓글은삭제되었습니다." ||
            compact == "삭제된댓글입니다." ||
            compact == "삭제되었습니다." ||
            compact.contains("해당댓글은삭제되었습니다")
    }

    private fun formatAiBlockReason(reason: String?): String {
        val normalized = reason.orEmpty().removePrefix("[AI]").trim()
        return if (normalized.isBlank()) "[AI] AI 필터 작동" else "[AI] $normalized"
    }

    private fun cleanupRuntimeState(botId: String, aggressive: Boolean = false) {
        runCatching {
            if (aggressive) {
                aiBatchQueues.remove(botId)
                aiBatchResults.remove(botId)
                pendingAiPostPlans.remove(botId)
                pendingAiCommentPlans.remove(botId)
                repeatSpamTrackers.remove(botId)?.clear()
                if (getSharedPreferences("bot_prefs_$botId", MODE_PRIVATE).getBoolean(REPEAT_ENABLED_KEY, false)) automationRechecks.remove(botId)
                recentModerationFailures.keys.filter { it.startsWith("$botId:") }.forEach { recentModerationFailures.remove(it) }
                recentPumResolutionFailures.keys.filter { it.startsWith("$botId:") }.forEach { recentPumResolutionFailures.remove(it) }
                lastHealthLogAt.remove(botId)
                runtimeProtectionLastGcAt.remove(botId)
                return@runCatching
            }

            aiBatchResults[botId]?.let { results ->
                if (results.size > maxAiBatchResultEntriesPerBot) {
                    results.keys.take(results.size - maxAiBatchResultEntriesPerBot).forEach { results.remove(it) }
                }
            }
            pendingAiPostPlans[botId]?.let { plans ->
                if (plans.size > maxPendingAiPlansPerBot) plans.subList(0, plans.size - maxPendingAiPlansPerBot).clear()
            }
            pendingAiCommentPlans[botId]?.let { plans ->
                if (plans.size > maxPendingAiPlansPerBot) plans.subList(0, plans.size - maxPendingAiPlansPerBot).clear()
            }

        }
    }

    private fun maybeLogRuntimeHealth(botId: String) {
        val now = System.currentTimeMillis()
        val last = lastHealthLogAt[botId] ?: 0L
        if (now - last < healthLogIntervalMs) return
        lastHealthLogAt[botId] = now

        val runtime = Runtime.getRuntime()
        val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        val totalMb = runtime.totalMemory() / (1024 * 1024)
        val maxMb = runtime.maxMemory() / (1024 * 1024)
        val threadCount = Thread.getAllStackTraces().size
        val aiResults = aiBatchResults[botId]?.size ?: 0
        val aiPostPlans = pendingAiPostPlans[botId]?.size ?: 0
        val aiCommentPlans = pendingAiCommentPlans[botId]?.size ?: 0
        val spamEvents = repeatSpamTrackers.values.sumOf { it.size() }
        val inMemoryLogs = GlobalBotState.logs[botId]?.size ?: 0
        sendLog("[헬스] mem=${usedMb}/${totalMb}MB max=${maxMb}MB / threads=$threadCount / activeBots=${activeBots.size} / aiResults=$aiResults / aiPlans=${aiPostPlans + aiCommentPlans} / spamEvents=$spamEvents / logs=$inMemoryLogs", botId)

        val lastGc = runtimeProtectionLastGcAt[botId] ?: 0L
        if (now - lastGc > runtimeProtectionGcIntervalMs && usedMb > maxMb * 0.70) {
            runtimeProtectionLastGcAt[botId] = now
            System.gc()
            sendLog("[헬스] 장시간 운용 보호: 메모리 사용량이 높아 정리 요청을 실행했습니다.", botId)
        }
    }

    private fun cleanupOldSnapshots(keepDays: Int, botId: String) {
        try {
            val snapshotDirs = snapshotDirectoriesForBot(cacheDir, botId)
            val thresholdTime = System.currentTimeMillis() - (keepDays.toLong() * 24 * 60 * 60 * 1000)
            val deletedCount = snapshotDirs.sumOf { directory ->
                deleteTrustedSnapshotDirectoryFiles(cacheDir, directory, thresholdTime)
            }
            if (deletedCount > 0) sendLog("🧹 스냅샷 보관 기간($keepDays 일) 만료로 오래된 캐시 ${deletedCount}개 삭제 완료.", botId)
        } catch (e: Exception) { /* 무시 */ }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        try {
            val notification = buildForegroundNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    1,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(1, notification)
            }
        } catch (e: Exception) {
            val botIdForCrash = intent?.getStringExtra("BOT_ID") ?: "SYSTEM"
            markStartupPhase(botIdForCrash, "startForeground_failed", e.javaClass.simpleName + ": " + (e.message ?: ""))
            runCatching { sendLog("[시작 보호] startForeground 실패: ${e.javaClass.simpleName} / ${e.message ?: "알 수 없는 오류"}", botIdForCrash) }
            stopSelfResult(startId)
            return START_NOT_STICKY
        }

        if (intent == null) {
            sendLog("[복구 점검] null intent로 서비스가 재시작됨. restoreRunningBots() 호출", "SYSTEM")
            restoreRunningBots(this)
            return START_STICKY
        }

        val botId = intent.getStringExtra("BOT_ID") ?: return START_STICKY
        markStartupPhase(botId, "intent_received", "action=${intent.action}")
        val cookie = intent.getStringExtra("COOKIE") ?: ""
        val action = intent.action
        val botPref = getSharedPreferences("bot_prefs_$botId", Context.MODE_PRIVATE)
        migrateBotSettingsToCurrentVersion(botPref)
        val botName = botPref.getString("bot_name", "이름 없는 봇") ?: "이름 없는 봇"
        runCatching {
            val lastPhase = botPref.getString("last_startup_phase", "") ?: ""
            val lastDetail = botPref.getString("last_startup_detail", "") ?: ""
            if (lastPhase.isNotBlank() && lastPhase != "run_loop_entered") {
                sendLog("[시작 진단] 이전 시작 단계: $lastPhase / $lastDetail", botId)
            }
        }

        if (action == "STOP") {
            botPref.edit()
                .putBoolean("should_restore_after_restart", false)
                .putBoolean("is_running", false)
                .apply()

            val stoppedJob = activeBots.remove(botId)
            if (stoppedJob != null) {
                removeIfCurrentGeneration(runLoopEnteredJobs, botId, stoppedJob)
                stoppedJob.cancel()
            }
            cleanupRuntimeState(botId, aggressive = true)

            if (activeBots.isEmpty()) {
                stopServiceWhenNoActiveBots(botId)
            }
            if (!hasRestorableBots(this)) {
                cancelAutoRestart()
            }

            return START_STICKY
        }

        ProcessExitDiagnostics.latestSummary(this)?.let { (exitTimestamp, summary) ->
            val lastReportedTimestamp = botPref.getLong("last_reported_exit_timestamp", 0L)
            if (exitTimestamp > lastReportedTimestamp) {
                sendLog("[종료 진단] 이전 프로세스 종료: $summary", botId)
                botPref.edit()
                    .putLong("last_reported_exit_timestamp", exitTimestamp)
                    .apply()
            }
        }

        val existingJob = activeBots[botId]
        if (existingJob != null && existingJob.isActive && !existingJob.isCancelled) {
            acknowledgeRestoreSuccess(botId)
            sendLog("[복구 점검] 이미 실행 중인 Job이 있어 START를 건너뜁니다.", botId)
            return START_STICKY
        }
        // 취소됐거나 완료된 잡은 정리 후 새 Job 생성
        val staleJob = activeBots.remove(botId)
        if (staleJob != null) {
            removeIfCurrentGeneration(runLoopEnteredJobs, botId, staleJob)
        }

        botPref.edit()
            .putBoolean("is_running", true)
            .putBoolean("should_restore_after_restart", true)
            .remove("gallery_setting_refresh_last_success_at")
            .remove("gallery_setting_refresh_last_attempt_at")
            .apply()

        sendLog("[갤러리 설정 갱신] 봇 시작으로 마지막 갱신 시각을 초기화했습니다.", botId)
        sendLog("[복구 점검] 새 Job 생성을 시작합니다.", botId)
        markStartupPhase(botId, "job_creating")
        scheduleAutoRestart(botId)

        val job = serviceScope.launch(start = CoroutineStart.LAZY) {
            try {
                val spacing = BotRequestSpacing(enabled = { botPref.getBoolean(RECOMMEND_GUARD_ENABLED, false) })
                val gate = RuntimeRequestGate(currentCoroutineContext().job, spacing) { isScheduleActiveNow(botId) }
                withContext(RuntimeRequestGate.context.asContextElement(gate)) {
                    runBotLoop(botId, botName, cookie, botPref)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                markStartupPhase(botId, "run_loop_crash", e.javaClass.simpleName + ": " + (e.message ?: ""))
                Log.e("BotService", "[$botId] runBotLoop 치명적 오류", e)
                sendLog("[치명적 오류] ${e.javaClass.simpleName} / ${e.message ?: "알 수 없는 오류"}", botId)
            } finally {
                val completedJob = coroutineContext[Job]
                if (completedJob != null) {
                    withContext(NonCancellable + Dispatchers.Main.immediate) {
                        finalizeBot(botId, botPref, botName, "봇 루프 종료", completedJob)
                    }
                } else {
                    ProcessExitDiagnostics.recordLifecycleEvent(
                        this@BotService,
                        "bot_job_identity_missing",
                        "botId=$botId",
                    )
                }
            }
        }

        val started = GlobalBotState.withDatabaseMaintenanceLock {
            databaseWork.register(job, botId)
            activeBots[botId] = job
            job.start()
        }
        if (started && job.isActive && !job.isCancelled) {
            sendLog("[복구 점검] activeBots에 Job 등록 및 시작 완료", botId)
        } else {
            removeIfCurrentGeneration(activeBots, botId, job)
            removeIfCurrentGeneration(runLoopEnteredJobs, botId, job)
            ProcessExitDiagnostics.recordLifecycleEvent(this, "bot_job_start_failed", "botId=$botId")
            scheduleAutoRestart(botId)
            sendLog("[복구 점검] Job이 활성화되지 않아 복구 대기를 유지합니다.", botId)
        }
        return START_STICKY
    }

    private fun String.removeCommentAndTrim() = this.substringBefore("#").trim()

    private fun resolveGalleryInfo(rawUrl: String): ParsedTargetUrl? {
        val gallery = parseManagedGalleryUrl(rawUrl) ?: return null
        val queryParams = parseQueryParams(rawUrl.trim())
        return ParsedTargetUrl(
            gallId = gallery.second,
            gallType = gallery.first,
            listQueryOptions = ListQueryOptions(
                recommendOnly = queryParams["recommend"] == "1" || queryParams["exception_mode"].equals("recommend", ignoreCase = true),
                headId = queryParams["headid"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: queryParams["search_head"]?.trim()?.takeIf { it.isNotBlank() }
            )
        )
    }

    private fun buildStableListUrl(parsed: ParsedTargetUrl, isSearchMode: Boolean = false): String {
        val baseUrl = when (parsed.gallType) {
            "MI" -> "https://gall.dcinside.com/mini/board/lists/"
            else -> "https://gall.dcinside.com/mgallery/board/lists/"
        }
        val params = linkedMapOf<String, String>()
        params["id"] = parsed.gallId
        params.putAll(parsed.listQueryOptions.toPcParams(isSearchMode))
        return buildUrlWithParams(baseUrl, params)
    }

    private fun convertToPcUrl(rawUrl: String): String {
        val parsed = resolveGalleryInfo(rawUrl) ?: return rawUrl.trim()
        return buildStableListUrl(parsed)
    }

    private fun parseTargetUrl(rawUrl: String): ParsedTargetUrl? {
        return resolveGalleryInfo(rawUrl)
    }

    private fun parseQueryParams(url: String): Map<String, String> {
        val query = try {
            URI(url).rawQuery
        } catch (_: Exception) {
            null
        } ?: return emptyMap()

        return query.split("&")
            .mapNotNull { part ->
                if (part.isBlank()) return@mapNotNull null
                val pieces = part.split("=", limit = 2)
                val key = URLDecoder.decode(pieces[0], Charsets.UTF_8.name())
                val value = URLDecoder.decode(pieces.getOrElse(1) { "" }, Charsets.UTF_8.name())
                key to value
            }
            .toMap()
    }

    private fun buildUrlWithParams(baseUrl: String, params: Map<String, String>): String {
        val baseWithoutQuery = baseUrl.substringBefore("?")
        val query = params.entries.joinToString("&") { (key, value) ->
            "${java.net.URLEncoder.encode(key, "UTF-8")}=${java.net.URLEncoder.encode(value, "UTF-8")}"
        }
        return if (query.isBlank()) baseWithoutQuery else "$baseWithoutQuery?$query"
    }

    private fun buildSearchPageUrl(cleanBaseUrl: String, searchType: String, keyword: String, page: Int, searchPos: String? = null): String {
        val params = LinkedHashMap(parseQueryParams(cleanBaseUrl))
        params["page"] = page.toString()
        params["s_type"] = searchType
        params["s_keyword"] = keyword
        if (searchPos.isNullOrBlank()) params.remove("search_pos") else params["search_pos"] = searchPos
        return buildUrlWithParams(cleanBaseUrl, params)
    }

    private fun resolveAbsoluteUrl(baseUrl: String, href: String): String? {
        if (href.isBlank() || href.startsWith("javascript:", ignoreCase = true)) return null
        return try {
            URI(baseUrl).resolve(href).toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun normalizeSearchUrlForTraversal(candidateUrl: String, cleanBaseUrl: String, searchType: String, keyword: String): String {
        val params = LinkedHashMap(parseQueryParams(candidateUrl))
        params["page"] = params["page"]?.takeIf { it.isNotBlank() } ?: "1"
        params["s_type"] = searchType
        params["s_keyword"] = keyword
        if (params["search_pos"].isNullOrBlank()) params.remove("search_pos")
        return buildUrlWithParams(cleanBaseUrl, params)
    }

    private fun extractSearchNavigation(document: org.jsoup.nodes.Document, cleanBaseUrl: String, searchType: String, keyword: String): SearchNavigation {
        val currentPageUrl = normalizeSearchUrlForTraversal(document.location(), cleanBaseUrl, searchType, keyword)
        val currentParams = parseQueryParams(currentPageUrl)
        val currentPage = currentParams["page"]?.toIntOrNull() ?: 1
        val currentSearchPos = currentParams["search_pos"].orEmpty()

        val pagingLinks = document.select(".bottom_paging_box a[href]")
            .mapNotNull { anchor ->
                val resolved = resolveAbsoluteUrl(document.location(), anchor.attr("href")) ?: return@mapNotNull null
                val normalized = normalizeSearchUrlForTraversal(resolved, cleanBaseUrl, searchType, keyword)
                val params = parseQueryParams(normalized)
                SearchLinkCandidate(anchor.text().trim(), normalized, params["page"]?.toIntOrNull(), params["search_pos"].orEmpty())
            }
            .distinctBy { it.url }

        val nextPageUrl = pagingLinks
            .filter { it.page != null && it.page > currentPage && it.searchPos == currentSearchPos }
            .minByOrNull { it.page ?: Int.MAX_VALUE }
            ?.url

        val nextSearchChunkUrl = pagingLinks.firstOrNull { it.text.contains("다음 검색") }?.url
            ?: pagingLinks.firstOrNull { it.page == 1 && it.searchPos.isNotBlank() && it.searchPos != currentSearchPos }?.url

        return SearchNavigation(currentPageUrl, currentSearchPos, nextPageUrl, nextSearchChunkUrl)
    }

    /** Sanitized page facts for the log: no cookies, query values or body text. */
    private fun describeUnverifiedPage(document: org.jsoup.nodes.Document): String {
        val location = runCatching { java.net.URI(document.location()) }.getOrNull()
        val page = location?.let { "${it.host.orEmpty()}${it.path.orEmpty()}" }.orEmpty().ifBlank { "알 수 없음" }
        val bodyLength = document.body()?.text()?.length ?: 0
        val title = document.title().take(40).ifBlank { "없음" }
        return "주소=$page / 제목=$title / 본문 ${bodyLength}자 / 글 행 ${document.select(".ub-content").size}개"
    }
    private fun buildSnapshotUrl(gallType: String, gallId: String, postNum: String): String {
        return when (gallType) {
            "M" -> "https://gall.dcinside.com/mgallery/board/view/?id=$gallId&no=$postNum"
            "MI" -> "https://gall.dcinside.com/mini/board/view/?id=$gallId&no=$postNum"
            else -> "https://gall.dcinside.com/board/view/?id=$gallId&no=$postNum"
        }
    }

    private suspend fun isSessionValid(cookie: String, botId: String): Boolean {
        if (cookie.isBlank()) return false
        return try {
            requireActiveScheduleForRequest(botId)
            val sessionCheckDoc = Jsoup.connect("https://m.dcinside.com/")
                .userAgent(dcUserAgent)
                .header("Cookie", cookie)
                .gatedGet()

            val bodyText = sessionCheckDoc.text()
            when {
                DcLoginHeuristics.isPasswordChangeCampaign(bodyText) -> false
                DcLoginHeuristics.isFinalLoggedInPage(bodyText, cookie) -> true
                isConfirmedLoginPage(sessionCheckDoc, "https://m.dcinside.com/") -> false
                else -> false
            }
        } catch (paused: SchedulePausedException) {
            throw paused
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            true
        }
    }

    private fun mergeCookieStrings(vararg cookieSources: String?): String {
        val ordered = LinkedHashMap<String, String>()
        cookieSources.filterNotNull().forEach { source ->
            source.split(';')
                .map { it.trim() }
                .filter { it.contains('=') }
                .forEach { part ->
                    val index = part.indexOf('=')
                    if (index > 0) {
                        val key = part.substring(0, index).trim()
                        val value = part.substring(index + 1).trim()
                        if (key.isNotEmpty() && value.isNotEmpty()) {
                            ordered[key] = value
                        }
                    }
                }
        }
        return ordered.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun Map<String, String>.toCookieHeader(): String {
        return entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun canAttemptAutoLogin(botPref: android.content.SharedPreferences): Pair<Boolean, String?> {
        val autoLoginEnabled = botPref.getBoolean("auto_login_enabled", false)
        if (!autoLoginEnabled) return false to "자동 로그인이 꺼져 있습니다."

        val loginId = botPref.getString("auto_login_id", "")?.trim().orEmpty()
        val loginPw = botPref.getString("auto_login_pw", "")?.trim().orEmpty()
        if (loginId.isBlank() || loginPw.isBlank()) {
            return false to "저장된 자동 로그인 계정 정보가 없습니다."
        }

        val lastFailureAt = botPref.getLong("auto_login_last_failure_at", 0L)
        val failureCount = botPref.getInt("auto_login_failure_count", 0)
        val now = System.currentTimeMillis()
        if (failureCount >= autoLoginMaxAttempts && now - lastFailureAt < autoLoginCooldownMs) {
            val remainSec = ((autoLoginCooldownMs - (now - lastFailureAt)).coerceAtLeast(0L) / 1000L)
            return false to "자동 로그인 쿨다운 중입니다. ${remainSec}초 후 다시 시도합니다."
        }

        return true to null
    }

    private fun recordAutoLoginFailure(botPref: android.content.SharedPreferences) {
        val now = System.currentTimeMillis()
        val lastFailureAt = botPref.getLong("auto_login_last_failure_at", 0L)
        val nextCount = if (now - lastFailureAt > autoLoginCooldownMs) 1 else botPref.getInt("auto_login_failure_count", 0) + 1
        botPref.edit()
            .putInt("auto_login_failure_count", nextCount)
            .putLong("auto_login_last_failure_at", now)
            .apply()
    }

    private fun resetAutoLoginFailureState(botPref: android.content.SharedPreferences) {
        botPref.edit()
            .putInt("auto_login_failure_count", 0)
            .putLong("auto_login_last_failure_at", 0L)
            .apply()
    }

    private suspend fun performAutoLogin(loginId: String, loginPw: String, botId: String): String? {
        botId?.let { sendLog("[자동 로그인][1/3] 로그인 페이지 요청 시작", it) }
        requireActiveScheduleForRequest(botId)
        val loginPageResponse = Jsoup.connect("https://sign.dcinside.com/login")
            .userAgent(dcUserAgent)
            .method(Connection.Method.GET)
            .gatedExecute()

        val loginDocument = loginPageResponse.parse()
        val loginForm = loginDocument.selectFirst("form[action*=member_check]")
        if (loginForm == null) {
            botId?.let { sendLog("[자동 로그인 실패][1/3] 로그인 form(action=member_check)을 찾지 못했습니다.", it) }
            return null
        }

        val actionUrl = loginForm.absUrl("action").ifBlank { "https://sign.dcinside.com/login/member_check" }
        val formData = linkedMapOf<String, String>()
        loginForm.select("input[name]").forEach { input ->
            val name = input.attr("name")
            if (name.isNotBlank()) {
                formData[name] = input.attr("value")
            }
        }
        formData["user_id"] = loginId
        formData["pw"] = loginPw

        botId?.let { sendLog("[자동 로그인][2/3] member_check 로그인 제출", it) }
        requireActiveScheduleForRequest(botId)
        val loginResponse = Jsoup.connect(actionUrl)
            .userAgent(dcUserAgent)
            .referrer(loginPageResponse.url().toString())
            .header("Origin", "https://sign.dcinside.com")
            .cookies(loginPageResponse.cookies())
            .apply {
                formData.forEach { (key, value) -> data(key, value) }
            }
            .method(Connection.Method.POST)
            .followRedirects(true)
            .ignoreContentType(true)
            .gatedExecute()

        val mergedCookie = mergeCookieStrings(
            loginPageResponse.cookies().toCookieHeader(),
            loginResponse.cookies().toCookieHeader()
        )

        if (mergedCookie.isBlank()) {
            botId?.let { sendLog("[자동 로그인 실패][3/3] 병합된 쿠키가 비어 있습니다.", it) }
            return null
        }

        val sessionValid = isSessionValid(mergedCookie, botId)
        if (!sessionValid) {
            botId?.let { sendLog("[자동 로그인 실패][3/3] 로그인 제출 후에도 유효 세션 검증에 실패했습니다.", it) }
            return null
        }

        botId?.let { sendLog("[자동 로그인 성공][3/3] 유효 세션 확보 완료", it) }
        return mergedCookie
    }

    private fun persistRecoveredSession(
        botPref: android.content.SharedPreferences,
        cookie: String,
        currentCookie: String = ""
    ): String {
        val mergedCookie = mergeCookieStrings(cookie)
        botPref.edit()
            .putString("saved_cookie", mergedCookie)
            .putBoolean("session_login_required", false)
            .putBoolean("session_webview_fallback_pending", false)
            .apply()
        resetAutoLoginFailureState(botPref)
        return mergedCookie
    }

    private fun notifySessionRecoveryRequired(
        botId: String,
        botPref: android.content.SharedPreferences,
        reason: String,
        requireWebViewFallback: Boolean
    ) {
        botPref.edit()
            .putBoolean("session_login_required", true)
            .putBoolean("session_webview_fallback_pending", requireWebViewFallback)
            .putString("session_recovery_reason", reason)
            .apply()

        val sessionExpiredIntent = Intent("BOT_SESSION_EXPIRED").apply {
            putExtra("BOT_ID", botId)
            putExtra("RECOVERY_REASON", reason)
            putExtra("REQUIRE_WEBVIEW_FALLBACK", requireWebViewFallback)
            setPackage(applicationContext.packageName)
        }
        sendBroadcast(sessionExpiredIntent)
    }

    private suspend fun tryRecoverSession(
        botId: String,
        botPref: android.content.SharedPreferences,
        reason: String,
        currentCookie: String
    ): String? {
        val (canAttempt, blockedReason) = canAttemptAutoLogin(botPref)
        if (!canAttempt) {
            sendLog("[자동 로그인 건너뜀] $blockedReason", botId)
            notifySessionRecoveryRequired(
                botId = botId,
                botPref = botPref,
                reason = blockedReason ?: reason,
                requireWebViewFallback = true
            )
            return null
        }

        val loginId = botPref.getString("auto_login_id", "")?.trim().orEmpty()
        val loginPw = botPref.getString("auto_login_pw", "")?.trim().orEmpty()

        return try {
            sendLog("[자동 로그인] $reason → 재로그인 시도", botId)
            sendLog("[자동 로그인 진단] enabled=${botPref.getBoolean("auto_login_enabled", false)} / hasId=${loginId.isNotBlank()} / hasPw=${loginPw.isNotBlank()} / hasCurrentCookie=${currentCookie.isNotBlank()}", botId)
            val refreshedCookie = performAutoLogin(loginId, loginPw, botId)
            if (refreshedCookie.isNullOrBlank()) {
                recordAutoLoginFailure(botPref)
                sendLog("[자동 로그인 실패] 로그인 응답은 받았지만 유효 세션을 확보하지 못했습니다. WebView 로그인으로 전환합니다.", botId)
                notifySessionRecoveryRequired(
                    botId = botId,
                    botPref = botPref,
                    reason = "$reason / 자동 로그인 실패",
                    requireWebViewFallback = true
                )
                null
            } else {
                val mergedCookie = persistRecoveredSession(
                    botPref = botPref,
                    cookie = refreshedCookie,
                    currentCookie = currentCookie
                )
                sendLog("[자동 로그인 성공] 새 세션을 저장했고 작업을 재개합니다.", botId)
                mergedCookie
            }
        } catch (paused: SchedulePausedException) {
            throw paused
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            recordAutoLoginFailure(botPref)
            sendLog("[자동 로그인 오류] ${e.message ?: "알 수 없는 오류"}", botId)
            notifySessionRecoveryRequired(
                botId = botId,
                botPref = botPref,
                reason = "$reason / 자동 로그인 오류",
                requireWebViewFallback = true
            )
            null
        }
    }

    private fun getSuspiciousUrl(text: String, whitelist: List<String>): String? {
        val matches = URL_REGEX.findAll(text)
        for (match in matches) {
            var urlString = match.value.lowercase()
            if (!urlString.startsWith("http")) urlString = "http://$urlString"
            val hostMatch = Regex("https?://(?:www\\.)?([^/:]+)").find(urlString)
            val host = hostMatch?.groupValues?.get(1)
            if (host != null) {
                val isSafe = whitelist.any { safeDomain -> host == safeDomain || host.endsWith(".$safeDomain") }
                if (!isSafe) return match.value
            } else return match.value
        }
        return null
    }

    private fun getAltSimilarity(postAlt: String, blackAlt: String): Int {
        if (blackAlt.isEmpty()) return 0
        var matchCount = 0
        val minLen = Math.min(postAlt.length, blackAlt.length)
        for (i in 0 until minLen) { if (postAlt[i] == blackAlt[i]) matchCount++ else break }
        return ((matchCount.toDouble() / blackAlt.length) * 100).toInt()
    }

    private suspend fun CoroutineScope.runBotLoop(
        botId: String,
        botName: String,
        cookie: String,
        botPref: android.content.SharedPreferences
    ) {
        var currentCookie = cookie.ifBlank { botPref.getString("saved_cookie", "") ?: "" }
        GlobalBotState.initDb(this@BotService)
        sendLog("[복구 점검] runBotLoop 시작 완료", botId)
        val currentJob = RuntimeRequestGate.requireCurrent().owner
        if (activeBots[botId] !== currentJob) {
            throw CancellationException("교체된 봇 Job 세대입니다.")
        }
        markStartupPhase(botId, "run_loop_entered")
        runLoopEnteredJobs[botId] = currentJob
        acknowledgeRestoreSuccess(botId)
        val scanScopeId = resolveScanScopeId(
            botId = botId,
            independent = botPref.getBoolean("independent_scan_state_enabled", false),
        )

        val recommendationJob = launch {
            val parentGate = RuntimeRequestGate.requireCurrent()
            val sideGate = RuntimeRequestGate(currentCoroutineContext().job, parentGate.spacing) {
                isScheduleActiveNow(botId) && botPref.getBoolean("is_running", false) && botPref.getBoolean(RECOMMEND_GUARD_ENABLED, false)
            }
            withContext(RuntimeRequestGate.context.asContextElement(sideGate)) {
                runRecommendationMonitor(botId, botPref, cookie)
            }
        }
        var consecutiveUnverifiedCycles = 0
        try {
        while (isActive) {
            awaitActiveSchedule(botId, botPref)
            try {
                remoteListClient.sync(botPref, beforeRequest = { RuntimeRequestGate.requireCurrent().beforeRequest() })
            } catch (_: SchedulePausedException) {
                continue
            }
            val scanPreferences = snapshotScanPreferences(botPref)
            automationRechecks.getOrPut(botId) { AutomationRecheckState() }.update(automationPolicyRevision(scanPreferences))
            val config = loadBotConfig(botId, scanPreferences).copy(scanScopeId = scanScopeId)
            repeatSpamTrackers.getOrPut(botId) { RepeatSpamTracker() }.updatePolicy(config.repeatSpamRevision, config.repeatSpam)
            val blockDuration = config.blockDurationHours.toString()
            val blockReason = config.blockReason
            val delChk = if (config.deletePostOnBlock) "1" else "0"

            cleanupOldSnapshots(config.snapshotKeepDays, botId)
            cleanupRuntimeState(botId)
            maybeLogRuntimeHealth(botId)

            val isNotiMaster = config.isNotiMaster
            val notiSettings = mapOf(
                "keyword" to config.notiKeyword,
                "user" to config.notiUser,
                "nickname" to config.notiNickname,
                "yudong" to config.notiYudong,
                "kkang" to config.notiKkang,
                "url" to config.notiUrl,
                "image" to config.notiImage,
                "voice" to config.notiVoice,
                "spam" to config.notiSpam,
                "ai" to config.notiAi
            )

            fun notifyIfEnabled(type: String, title: String, content: String) {
                if (isNotiMaster && notiSettings[type] == true) {
                    sendBlockNotification(botId, botName, title, content, dbTab = notificationDbTab(title))
                }
            }

            val urlList = config.targetUrls

            if (urlList.isEmpty()) {
                sendLog("[$botName] 대상 URL이 없어 대기합니다.", botId)
                delay(10000)
                continue
            }

            sendLog("[백그라운드] $botName 사이클 시작!", botId)
            if (config.isDebugMode) {
                sendLog("[디버그][사이클] 대상 URL 목록 (${urlList.size}개): ${urlList.joinToString(", ")}", botId)
            }

            if (config.isDebugMode) {
                sendLog("[세션 진단] runBotLoop 시작 / hasCookie=${currentCookie.isNotBlank()} / cookieLength=${currentCookie.length}", botId)
            }
            awaitActiveSchedule(botId, botPref)
            if (!retrySessionAfterSchedulePause(
                    awaitSchedule = { awaitActiveSchedule(botId, botPref) },
                    action = { isSessionValid(currentCookie, botId) },
                )) {
                val recoveredCookie = retrySessionAfterSchedulePause(
                    awaitSchedule = { awaitActiveSchedule(botId, botPref) },
                    action = {
                        tryRecoverSession(
                            botId = botId,
                            botPref = botPref,
                            reason = "세션 만료 감지",
                            currentCookie = currentCookie
                        )
                    },
                )
                if (recoveredCookie != null) {
                    currentCookie = recoveredCookie
                    sendLog("[세션 진단] 세션 복구 성공. 같은 사이클에서 검사를 계속합니다.", botId)
                } else {
                    sendLog("[세션 진단] 시작 직후 세션 복구 실패. 즉시 종료 대신 WebView 로그인 대기 상태로 전환합니다.", botId)
                    botPref.edit()
                        .putBoolean("should_restore_after_restart", false)
                        .putBoolean("is_running", false)
                        .apply()
                    sendLog("🚨 로그인 세션이 만료되었고 자동 복구에 실패했습니다. WebView 로그인 대기로 전환합니다.", botId)
                    notifySessionRecoveryRequired(
                        botId = botId,
                        botPref = botPref,
                        reason = "세션 만료 감지",
                        requireWebViewFallback = true
                    )
                    delay(500)
                    break
                }
            }

            try {
                automationRunner(botId, currentCookie).runDueBumps()
                maybeRefreshGallerySettings(
                    botId = botId,
                    botPref = botPref,
                    config = config,
                    cookie = currentCookie,
                    urlList = urlList
                )
            } catch (paused: SchedulePausedException) {
                continue
            } catch (cancelled: CancellationException) {
                throw cancelled
            }

            // PUM source inspection is a base moderation capability. Resolver state and its
            // normalized-source cache intentionally live for one scan cycle only.
            val pumSourceResolver = PumSourceResolver(
                http = UrlConnectionPumHttpClient(),
                beforeRequest = RuntimeRequestGate.requireCurrent()::beforeRequest,
                cookies = { currentCookie },
                userAgent = dcUserAgent,
            )

            val gallogCache = mutableMapOf<String, Pair<Int, Int>>()
            val pageMinMs = config.pageMinMs
            val pageMaxMs = config.pageMaxMs
            val cycleMinMs = config.cycleMinMs
            val cycleMaxMs = config.cycleMaxMs

            var completedAllTargets = true
            var unverifiedCycle = false
            var scheduleCycleOutcome = ScheduleCycleOutcome.COMPLETED
            for ((urlIndex, rawUrl) in urlList.withIndex()) {
                if (!isActive) {
                    completedAllTargets = false
                    break
                }
                if (config.isDebugMode) {
                    sendLog("[디버그][사이클] URL 처리 시작 (${urlIndex + 1}/${urlList.size}): $rawUrl", botId)
                }

                val processOutcome = processTargetUrl(
                    config = config,
                    botId = botId,
                    cookie = currentCookie,
                    rawUrl = rawUrl,
                    gallogCache = gallogCache,
                    blockDuration = blockDuration,
                    blockReason = blockReason,
                    delChk = delChk,
                    pumSourceResolver = pumSourceResolver,
                    notifyIfEnabled = ::notifyIfEnabled
                )

                when (processOutcome) {
                    UrlProcessOutcome.CONTINUE -> Unit
                    UrlProcessOutcome.INCOMPLETE -> completedAllTargets = false
                    UrlProcessOutcome.PAUSED_BY_SCHEDULE -> {
                        completedAllTargets = false
                        scheduleCycleOutcome = ScheduleCycleOutcome.PAUSED_BY_SCHEDULE
                        break
                    }
                    UrlProcessOutcome.LOGIN_REQUIRED -> {
                        val recoveredCookie = retrySessionAfterSchedulePause(
                            awaitSchedule = { awaitActiveSchedule(botId, botPref) },
                            action = {
                                tryRecoverSession(
                                    botId = botId,
                                    botPref = botPref,
                                    reason = "페이지 접근 중 로그인 필요 판정",
                                    currentCookie = currentCookie
                                )
                            },
                        )
                        if (recoveredCookie != null) {
                            currentCookie = recoveredCookie
                            completedAllTargets = false
                            break
                        }
                        botPref.edit()
                            .putBoolean("should_restore_after_restart", false)
                            .putBoolean("is_running", false)
                            .apply()
                        sendLog("[인증 복구 실패] 로그인 필요 상태가 반복되어 WebView 로그인 대기로 전환합니다.", botId)
                        notifySessionRecoveryRequired(
                            botId = botId,
                            botPref = botPref,
                            reason = "페이지 접근 중 로그인 필요 반복",
                            requireWebViewFallback = true
                        )
                        return
                    }
                    UrlProcessOutcome.NO_PERMISSION -> {
                        botPref.edit()
                            .putBoolean("should_restore_after_restart", false)
                            .putBoolean("is_running", false)
                            .putBoolean("session_login_required", false)
                            .putBoolean("session_webview_fallback_pending", false)
                            .putString("session_recovery_reason", "매니저 권한 없음")
                            .apply()
                        sendLog("[권한 없음] 다시 확인해도 매니저 권한이 없다는 응답이 와서 작업을 중단합니다.", botId)
                        return
                    }
                    UrlProcessOutcome.UNVERIFIED -> {
                        completedAllTargets = false
                        unverifiedCycle = true
                        break
                    }
                }

                if (urlIndex < urlList.size - 1) {
                    delay(randomDelay(pageMinMs, pageMaxMs))
                }
            }
            if (completedAllTargets && isActive && config.yudongDcMediaActivationRecheckPending) {
                botPref.edit().putBoolean("yudong_dc_media_recheck_pending", false).apply()
                if (config.isDebugMode) {
                    sendLog("[디버그][유동 디시 동영상] 활성화 후 기존 목록 1회 재검사 완료", botId)
                }
            }
            if (completedAllTargets && isActive && config.kkangDcMediaActivationRecheckPending) {
                botPref.edit().putBoolean("kkang_dc_media_recheck_pending", false).apply()
                if (config.isDebugMode) {
                    sendLog("[디버그][깡계 디시 동영상] 활성화 후 기존 목록 1회 재검사 완료", botId)
                }
            }
            GlobalBotState.saveDb(this@BotService)
            cleanupRuntimeState(botId)
            maybeLogRuntimeHealth(botId)
            consecutiveUnverifiedCycles = if (unverifiedCycle) consecutiveUnverifiedCycles + 1 else 0
            val randomCycleDelay = unverifiedCycleDelay(randomDelay(cycleMinMs, cycleMaxMs), consecutiveUnverifiedCycles)
            val cycleDelay = cycleDelayAfterScheduleOutcome(scheduleCycleOutcome, randomCycleDelay)
            if (cycleDelay == null) continue
            if (unverifiedCycle) {
                sendLog("[확인 실패] 목록 응답을 확인하지 못해 이번 사이클은 삭제·차단 없이 넘어갑니다 (연속 ${consecutiveUnverifiedCycles}회). " +
                    "${String.format(Locale.US, "%.1f", cycleDelay / 1000f)}초 뒤 다시 확인합니다.", botId)
            } else {
                sendLog("[$botName] 사이클 완료! ${String.format("%.1f", cycleDelay / 1000f)}초 대기.", botId)
            }
            delay(cycleDelay)
        }
        } finally {
            withContext(NonCancellable) { recommendationJob.cancelAndJoin() }
            recommendationPages.remove(botId)
        }
    }

    private suspend fun processPage(
        config: BotConfig,
        botId: String,
        cookie: String,
        gallType: String,
        gallId: String,
        pageUrl: String,
        ciTokenFallbackAllowed: Boolean = true,
        searchBaseUrl: String? = null,
        searchKeyword: String? = null,
        gallogCache: MutableMap<String, Pair<Int, Int>>,
        blockDuration: String,
        blockReason: String,
        delChk: String,
        pumSourceResolver: PumSourceResolver?,
        notifyIfEnabled: (String, String, String) -> Unit,
        recommendationOnly: RecommendationMonitor? = null,
    ): PageProcessResult {
        if (config.isDebugMode) {
            sendLog("[디버그][페이지] 처리 URL 접근 시작: $pageUrl", botId)
        }
        recommendationOnly?.check()
        if (recommendationOnly != null) {
            val cached = synchronized(recommendationPages) { recommendationPages[botId]?.get(pageUrl) }
            if (cached != null && cached.cookie == cookie && cached.spacing === RuntimeRequestGate.requireCurrent().spacing && android.os.SystemClock.elapsedRealtime() - cached.at in 0..5_000) {
                consumeRecommendationPage(botId, config, recommendationOnly, cached)
                return cached.result
            }
        }
        requireActiveScheduleForRequest(botId)
        val pageFetchStartedAt = System.currentTimeMillis()
        val document = try {
            Jsoup.connect(pageUrl)
                .userAgent("Mozilla/5.0")
                .header("Cookie", cookie)
                .timeout(15_000)
                .gatedGet()
        } catch (e: Exception) {
            val elapsedMs = System.currentTimeMillis() - pageFetchStartedAt
            sendLog("[오류][페이지] 목록 fetch 실패 / ${e.javaClass.simpleName} / ${e.message ?: "원인 불명"} / ${elapsedMs}ms / url=$pageUrl", botId)
            throw e
        }
        if (config.isDebugMode) {
            sendLog("[디버그][성능] 페이지 fetch / ${System.currentTimeMillis() - pageFetchStartedAt}ms / url=$pageUrl", botId)
        }
        val managerPermissionStatus = evaluateManagerPermission(document, pageUrl)
        if (config.isDebugMode) {
            sendLog("[디버그][페이지] 매니저 권한 상태: ${managerPermissionStatus.logLabel}", botId)
        }
        if (managerPermissionStatus == ManagerPermissionStatus.UNVERIFIED) {
            sendLog("[확인 실패] 목록 응답에서 관리 권한을 확인하지 못했습니다 / ${describeUnverifiedPage(document)}", botId)
        }
        if (managerPermissionStatus == ManagerPermissionStatus.LOGIN_REQUIRED || managerPermissionStatus == ManagerPermissionStatus.NO_PERMISSION ||
            managerPermissionStatus == ManagerPermissionStatus.UNVERIFIED) {
            return PageProcessResult("", true, "", managerPermissionStatus = managerPermissionStatus)
        }

        if (getSharedPreferences("bot_prefs_$botId", MODE_PRIVATE).getBoolean(RECOMMEND_GUARD_ENABLED, false)) {
            val navigation = if (ciTokenFallbackAllowed && searchBaseUrl != null && searchKeyword != null)
                extractSearchNavigation(document, searchBaseUrl, config.searchType, searchKeyword) else null
            val rows = parseRecommendationRows(document, gallType, gallId)
            val sample = RecommendationPageSample(cookie, android.os.SystemClock.elapsedRealtime(), rows,
                PageProcessResult(rows.firstOrNull()?.key?.postNo.orEmpty(), rows.isEmpty(), navigation?.currentSearchPos.orEmpty(),
                    nextPageUrl = navigation?.nextPageUrl, nextSearchChunkUrl = navigation?.nextSearchChunkUrl, currentPageUrl = navigation?.currentPageUrl))
            if (managerPermissionStatus == ManagerPermissionStatus.CONFIRMED) {
                synchronized(recommendationPages) {
                    val cache = recommendationPages.getOrPut(botId) { LinkedHashMap() }
                    cache[pageUrl] = sample
                    while (cache.size > 16) cache.remove(cache.keys.first())
                }
            }
            if (recommendationOnly != null) {
                check(managerPermissionStatus == ManagerPermissionStatus.CONFIRMED) { "목록 관리 권한을 확인할 수 없습니다." }
                consumeRecommendationPage(botId, config, recommendationOnly, sample)
                return sample.result
            }
        }
        recommendationOnly?.check()
        val ciToken = document.select("input[name=ci_t]").attr("value")
        val postRows = document.select(".ub-content")
        if (config.isDebugMode) {
            sendLog("[디버그][페이지] 게시글 행 수: ${postRows.size}", botId)
        }

        var firstPostNumOfThisPage = ""
        var isPageEmpty = true
        var activationRecheckComplete = true

        for (confirmedOnly in listOf(false, true)) {
            for (row in postRows) {
                val hasDcMediaListMarker = DcMediaDetection.hasListMarker(row)
                val titleElement = row.selectFirst(".gall_tit a:not(.reply_numbox)")
                if (titleElement == null) {
                    if (shouldMarkDcMediaActivationRowIncomplete(
                            config.yudongDcMediaActivationRecheckPending || config.kkangDcMediaActivationRecheckPending,
                            hasDcMediaListMarker,
                            rowParsed = false,
                        )) activationRecheckComplete = false
                    continue
                }
                val text = titleElement.text()
                val link = titleElement.attr("href")
                val postNumStr = Regex("no=([0-9]+)").find(link)?.groupValues?.get(1)
                val postNumber = postNumStr?.toIntOrNull()
                if (text.isBlank() || postNumStr == null || postNumber == null || postNumber <= 0) {
                    if (shouldMarkDcMediaActivationRowIncomplete(
                            config.yudongDcMediaActivationRecheckPending || config.kkangDcMediaActivationRecheckPending,
                            hasDcMediaListMarker,
                            rowParsed = false,
                        )) activationRecheckComplete = false
                    continue
                }
                // Newest-first scanning may confirm a group at its oldest row. Finish that page's
                // exact pending rows before the next cycle, using the normal fetch/protection/claim gates.
                if (confirmedOnly && repeatSpamTrackers[botId]?.needsRecheck(
                        PostKey(gallType, gallId, postNumStr), System.currentTimeMillis()) != true) continue
                isPageEmpty = false
                val writerElement = row.selectFirst(".gall_writer")
                val postWriterHtml = writerElement?.outerHtml() ?: ""
                val postUid = writerElement?.attr("data-uid") ?: ""
                val postIp = writerElement?.attr("data-ip") ?: ""
                val postNick = writerElement?.attr("data-nick") ?: ""
                val postAuthor = postUid.ifEmpty { postIp }
                val postDisplayAuthor = if (postAuthor.isNotEmpty()) "$postNick($postAuthor)" else postNick
                val dateElement = row.selectFirst(".gall_date")
                val rawPostDate = dateElement?.attr("title")?.takeIf { it.isNotBlank() } ?: dateElement?.text() ?: ""
                val postDate = normalizeCreationDate(rawPostDate)
                if (firstPostNumOfThisPage.isEmpty()) firstPostNumOfThisPage = postNumStr
                val replyBox = row.selectFirst(".reply_numbox")
                val currentCommentCount = replyBox?.text()?.split("/")?.firstOrNull()?.replace(Regex("[^0-9]"), "")?.toIntOrNull() ?: 0
                val savedPost = GlobalBotState.getSavedPost(config.scanScopeId, gallType, gallId, postNumStr)
                val savedCommentCount = savedPost?.commentCount ?: -1
                val savedTitle = savedPost?.title
                val hasPumListMarker = PumParser.hasListMarker(titleElement)
                val snapshotBackfillRequired = savedPost != null && config.isExpertMode && config.isSnapshotAll &&
                    savedPost.snapshotPath?.takeIf { it.isNotBlank() }?.let { File(it).isFile } != true
                val interruptedAiRetry = aiBatchQueues[botId]?.needsInterruptedRetry(
                    PostKey(gallType, gallId, postNumStr)
                ) == true
                val automationRecheck = automationRechecks[botId]?.needs(PostKey(gallType, gallId, postNumStr)) == true ||
                    repeatSpamTrackers[botId]?.needsRecheck(PostKey(gallType, gallId, postNumStr), System.currentTimeMillis()) == true
                if (!automationRecheck && !interruptedAiRetry && !shouldRecheckPost(
                        savedCommentCount = savedCommentCount,
                        currentCommentCount = currentCommentCount,
                        savedTitle = savedTitle,
                        currentTitle = text,
                        isPumSourceFilterMode = config.isPumSourceFilterMode,
                        pumBlockAllPosts = config.pumBlockAllPosts,
                        pumRecheckEveryCycle = config.pumRecheckEveryCycle,
                        hasPumListMarker = hasPumListMarker,
                        snapshotBackfillRequired = snapshotBackfillRequired,
                        yudongDcMediaActivationRecheckPending = config.yudongDcMediaActivationRecheckPending,
                        kkangDcMediaActivationRecheckPending = config.kkangDcMediaActivationRecheckPending,
                        hasDcMediaListMarker = hasDcMediaListMarker,
                        allPostsRecheckEveryCycle = config.allPostsRecheckEveryCycle,
                    )) {
                    if (config.isDebugMode) sendLog("[디버그][페이지] 번호: $postNumStr / 댓글 수와 제목 변경 없음 (댓글 저장: $savedCommentCount, 현재: $currentCommentCount) → 건너뜀", botId)
                    continue
                }
                val rowUnchanged = savedPost != null &&
                    savedCommentCount == currentCommentCount &&
                    savedTitle?.trim().orEmpty() == text.trim() &&
                    !snapshotBackfillRequired
                val pumBlockAllAction = if (config.pumBlockAllPosts && hasPumListMarker) {
                    val prefs = getSharedPreferences("bot_prefs_$botId", Context.MODE_PRIVATE)
                    resolveModerationActionConfig(
                        baseConfig = resolveDefaultModerationActionConfig(config),
                        override = loadModerationActionOverride(prefs, "pum"),
                        sourceLabel = "pum_override",
                    )
                } else {
                    null
                }
                val yudongDcMediaAction = if (
                    config.yudongDcMediaActivationRecheckPending && hasDcMediaListMarker && postUid.isBlank()
                ) {
                    val prefs = getSharedPreferences("bot_prefs_$botId", Context.MODE_PRIVATE)
                    resolveModerationActionConfig(
                        baseConfig = resolveDefaultModerationActionConfig(config),
                        override = loadModerationActionOverride(prefs, "yudong"),
                        sourceLabel = "yudong_override",
                    )
                } else {
                    null
                }
                if (shouldSkipYudongDcMediaHoldPreflight(
                        activationRecheckPending = config.yudongDcMediaActivationRecheckPending,
                        hasDcMediaListMarker = hasDcMediaListMarker,
                        rowUnchanged = rowUnchanged,
                        effectiveActionIsHold = yudongDcMediaAction?.mode == ModerationActionMode.HOLD,
                        alreadyHeld = yudongDcMediaAction?.mode == ModerationActionMode.HOLD &&
                            GlobalBotState.hasHoldHistory(gallType, gallId, postNumStr, "POST", postNumStr),
                        otherForcedRecheck = config.allPostsRecheckEveryCycle || automationRecheck || interruptedAiRetry || (hasPumListMarker && (config.pumBlockAllPosts || config.pumRecheckEveryCycle)),
                    )) {
                    if (config.isDebugMode) {
                        sendLog("[디버그][유동 디시 동영상][보류중복] 변경 없는 게시글의 기존 보류 기록 확인 → 상세 fetch 건너뜀 / 번호: $postNumStr", botId)
                    }
                    continue
                }
                if (shouldSkipPumHoldPreflight(
                        isPumSourceFilterMode = config.isPumSourceFilterMode,
                        pumBlockAllPosts = config.pumBlockAllPosts,
                        hasPumListMarker = hasPumListMarker,
                        rowUnchanged = rowUnchanged,
                        effectiveActionIsHold = pumBlockAllAction?.mode == ModerationActionMode.HOLD,
                        alreadyHeld = pumBlockAllAction?.mode == ModerationActionMode.HOLD &&
                            GlobalBotState.hasHoldHistory(gallType, gallId, postNumStr, "POST", postNumStr),
                        otherForcedRecheck = config.allPostsRecheckEveryCycle || automationRecheck || interruptedAiRetry || ((config.yudongDcMediaActivationRecheckPending || config.kkangDcMediaActivationRecheckPending) && hasDcMediaListMarker),
                    )) {
                    if (config.isDebugMode) {
                        sendLog("[디버그][PUM][보류중복] 변경 없는 펌 게시글의 기존 보류 기록 확인 → 상세 fetch 건너뜀 / 번호: $postNumStr", botId)
                    }
                    continue
                }
                if (config.isDebugMode) {
                    val titleChanged = savedCommentCount != -1 && savedTitle?.trim().orEmpty() != text.trim()
                    val reason = when {
                        savedCommentCount == -1 -> "신규 글"
                        config.allPostsRecheckEveryCycle -> "모든 게시물 매 사이클 검사"
                        savedCommentCount != currentCommentCount && titleChanged -> "댓글 수/제목 변경"
                        savedCommentCount != currentCommentCount -> "댓글 수 변경"
                        titleChanged -> "제목 변경"
                        automationRecheck -> "필터·자동화 설정 재검사"
                        snapshotBackfillRequired -> "전체 스냅샷 파일 누락 재생성"
                        config.yudongDcMediaActivationRecheckPending && hasDcMediaListMarker -> "유동 디시 동영상 필터 활성화 1회 재검사"
                        config.kkangDcMediaActivationRecheckPending && hasDcMediaListMarker -> "깡계 디시 동영상 필터 활성화 1회 재검사"
                        config.pumBlockAllPosts && hasPumListMarker -> "펌 게시글 모두 차단 확인"
                        config.pumRecheckEveryCycle && hasPumListMarker -> "목록 펌 글 매 주기 재확인"
                        else -> "변경 감지"
                    }
                    sendLog("[디버그][페이지] 번호: $postNumStr / $reason (댓글 저장: $savedCommentCount, 현재: $currentCommentCount) → 재확인 진행", botId)
                }
                try {
                    requireActiveScheduleForRequest(botId)
                    val postHandled = processSinglePost(config, botId, cookie, gallType, gallId, postNumStr, postNumber, text, postUid, postAuthor, postNick, postDisplayAuthor, postDate, currentCommentCount, ciToken, gallogCache, blockDuration, blockReason, delChk, postWriterHtml, pumSourceResolver, notifyIfEnabled)
                    RuntimeRequestGate.requireCurrent().check()
                    if (postHandled) automationRechecks[botId]?.mark(PostKey(gallType, gallId, postNumStr))
                    if ((config.yudongDcMediaActivationRecheckPending || config.kkangDcMediaActivationRecheckPending) && hasDcMediaListMarker && !postHandled) {
                        activationRecheckComplete = false
                    }
                } catch (paused: SchedulePausedException) {
                    throw paused
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    if (DeletedPostHandling.isDeletedOrUnavailablePost(e)) {
                        RuntimeRequestGate.requireCurrent().check()
                        automationRechecks[botId]?.mark(PostKey(gallType, gallId, postNumStr))
                        GlobalBotState.savePost(
                    scopeId = config.scanScopeId,
                            gallType = gallType,
                            gallId = gallId,
                            postNum = postNumStr,
                            commentCount = currentCommentCount,
                            title = text,
                            author = postDisplayAuthor,
                            isBlocked = false,
                            blockReason = null,
                            snapshotPath = null,
                            creationDate = postDate
                        )
                        if (config.isDebugMode) {
                            sendLog("[디버그][삭제/접근불가 글] 번호: $postNumStr / 상세 404 → 댓글 수 기준 저장 후 재처리 억제", botId)
                        }
                    } else {
                        if ((config.yudongDcMediaActivationRecheckPending || config.kkangDcMediaActivationRecheckPending) && hasDcMediaListMarker) {
                            activationRecheckComplete = false
                        }
                        sendLog("[처리 오류] 번호: $postNumStr / ${e.javaClass.simpleName}: ${e.message ?: "원인 불명"}", botId)
                    }
                }
                delay(randomDelay(config.postMinMs, config.postMaxMs))
            }

        }

        val searchNavigation = if (ciTokenFallbackAllowed && searchBaseUrl != null && searchKeyword != null) {
            extractSearchNavigation(document, searchBaseUrl, config.searchType, searchKeyword)
        } else null

        return PageProcessResult(
            firstPostNumOfThisPage = firstPostNumOfThisPage,
            isPageEmpty = isPageEmpty,
            hiddenSearchPos = searchNavigation?.currentSearchPos.orEmpty(),
            nextPageUrl = searchNavigation?.nextPageUrl,
            nextSearchChunkUrl = searchNavigation?.nextSearchChunkUrl,
            currentPageUrl = searchNavigation?.currentPageUrl,
            activationRecheckComplete = activationRecheckComplete,
        )
    }

    private suspend fun revalidateSearchLoginRequirement(
        botId: String,
        cookie: String,
        stableListUrl: String,
        trigger: String = "\uAC80\uC0C9 \uD398\uC774\uC9C0 \uB85C\uADF8\uC778 \uD544\uC694 \uD310\uC815"
    ): ManagerPermissionStatus {
        return try {
            val verifyUrl = if (stableListUrl.contains("page=")) stableListUrl else "$stableListUrl&page=1"
            requireActiveScheduleForRequest(botId)
            val verifyDocument = Jsoup.connect(verifyUrl)
                .userAgent("Mozilla/5.0")
                .header("Cookie", cookie)
                .gatedGet()
            val verifyStatus = evaluateManagerPermission(verifyDocument, verifyUrl)
            sendLog("[\uC778\uC99D \uC7AC\uAC80\uC99D] $trigger ? \uC77C\uBC18 \uBAA9\uB85D \uD655\uC778 \uACB0\uACFC: ${verifyStatus.logLabel}", botId)
            verifyStatus
        } catch (paused: SchedulePausedException) {
            throw paused
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            sendLog("[\uC778\uC99D \uC7AC\uAC80\uC99D] \uC77C\uBC18 \uBAA9\uB85D \uD655\uC778 \uC2E4\uD328: ${e.message ?: "\uC54C \uC218 \uC5C6\uB294 \uC624\uB958"}", botId)
            ManagerPermissionStatus.UNVERIFIED
        }
    }

    private suspend fun processTargetUrl(
        config: BotConfig,
        botId: String,
        cookie: String,
        rawUrl: String,
        gallogCache: MutableMap<String, Pair<Int, Int>>,
        blockDuration: String,
        blockReason: String,
        delChk: String,
        pumSourceResolver: PumSourceResolver?,
        notifyIfEnabled: (String, String, String) -> Unit,
        recommendationOnly: RecommendationMonitor? = null,
    ): UrlProcessOutcome {
        currentCoroutineContext().ensureActive()
        if (!isScheduleActiveNow(botId)) return UrlProcessOutcome.PAUSED_BY_SCHEDULE
        val parsedTarget = parseTargetUrl(rawUrl) ?: return if (shouldMarkDcMediaActivationTargetIncomplete(
                config.yudongDcMediaActivationRecheckPending,
                config.kkangDcMediaActivationRecheckPending,
                activationRecheckComplete = false,
            )) {
            UrlProcessOutcome.INCOMPLETE
        } else {
            UrlProcessOutcome.CONTINUE
        }
        val gallId = parsedTarget.gallId
        val gallType = parsedTarget.gallType

        val stableListUrl = buildStableListUrl(parsedTarget, config.isSearchMode)
        var cleanBaseUrl = stableListUrl.replace(Regex("([?&])page=[0-9]+"), "")
            .replace(Regex("[?&]$"), "")
        if (config.isSearchMode) cleanBaseUrl = cleanBaseUrl.replace(SEARCH_PARAM_CLEANER_REGEX, "")

        val activeKeywords = if (config.isSearchMode && config.searchKeywords.isNotEmpty()) config.searchKeywords else listOf("")
        var activationRecheckComplete = true

        for ((keywordIndex, keyword) in activeKeywords.withIndex()) {
            currentCoroutineContext().ensureActive()
            if (!isScheduleActiveNow(botId)) return UrlProcessOutcome.PAUSED_BY_SCHEDULE
            val pageMatch = Regex("[?&]page=([0-9]+)").find(rawUrl)
            var currentPage = pageMatch?.groupValues?.get(1)?.toIntOrNull() ?: 1
            var currentSearchPos = parseQueryParams(rawUrl)["search_pos"].orEmpty()
            var logicalPageCount = 0
            var previousPageFirstPostNum = ""
            var currentPageUrl = if (config.isSearchMode) buildSearchPageUrl(cleanBaseUrl, config.searchType, keyword, currentPage, currentSearchPos.ifBlank { null }) else "$cleanBaseUrl&page=$currentPage"
            val visitedSearchUrls = mutableSetOf<String>()

            while (logicalPageCount < config.scanPageCount && currentCoroutineContext().isActive) {
                if (!isScheduleActiveNow(botId)) return UrlProcessOutcome.PAUSED_BY_SCHEDULE
                val pageUrl = if (config.isSearchMode) normalizeSearchUrlForTraversal(currentPageUrl, cleanBaseUrl, config.searchType, keyword) else currentPageUrl
                if (config.isSearchMode && !visitedSearchUrls.add(pageUrl)) break
                try {
                    val pageResult = processPage(
                        config = config,
                        botId = botId,
                        cookie = cookie,
                        gallType = gallType,
                        gallId = gallId,
                        pageUrl = pageUrl,
                        ciTokenFallbackAllowed = config.isSearchMode,
                        searchBaseUrl = if (config.isSearchMode) cleanBaseUrl else null,
                        searchKeyword = if (config.isSearchMode) keyword else null,
                        gallogCache = gallogCache,
                        blockDuration = blockDuration,
                        blockReason = blockReason,
                        delChk = delChk,
                        pumSourceResolver = pumSourceResolver,
                        notifyIfEnabled = notifyIfEnabled,
                        recommendationOnly = recommendationOnly,
                    )
                    if (!pageResult.activationRecheckComplete) {
                        activationRecheckComplete = false
                    }
                    when (pageResult.managerPermissionStatus) {
                        ManagerPermissionStatus.LOGIN_REQUIRED -> {
                            if (!config.isSearchMode) return UrlProcessOutcome.LOGIN_REQUIRED

                            val stableListStatus = revalidateSearchLoginRequirement(
                                botId = botId,
                                cookie = cookie,
                                stableListUrl = stableListUrl
                            )
                            when (stableListStatus) {
                                ManagerPermissionStatus.LOGIN_REQUIRED -> return UrlProcessOutcome.LOGIN_REQUIRED
                                ManagerPermissionStatus.NO_PERMISSION -> return UrlProcessOutcome.NO_PERMISSION
                                ManagerPermissionStatus.UNVERIFIED -> return UrlProcessOutcome.UNVERIFIED
                                ManagerPermissionStatus.AMBIGUOUS, ManagerPermissionStatus.CONFIRMED -> {
                                    activationRecheckComplete = false
                                    sendLog("[인증 예외] 검색 페이지에서만 로그인 필요로 보여 이번 키워드 스캔은 건너뜁니다.", botId)
                                    break
                                }
                            }
                        }
                        ManagerPermissionStatus.NO_PERMISSION -> {
                            // Stop only when a fresh request to the plain list repeats the explicit denial.
                            delay(NO_PERMISSION_REVALIDATE_DELAY_MS)
                            return when (revalidateSearchLoginRequirement(botId, cookie, stableListUrl, "권한 없음 판정")) {
                                ManagerPermissionStatus.NO_PERMISSION -> UrlProcessOutcome.NO_PERMISSION
                                ManagerPermissionStatus.LOGIN_REQUIRED -> UrlProcessOutcome.LOGIN_REQUIRED
                                else -> UrlProcessOutcome.UNVERIFIED
                            }
                        }
                        ManagerPermissionStatus.UNVERIFIED -> return UrlProcessOutcome.UNVERIFIED
                        ManagerPermissionStatus.AMBIGUOUS, ManagerPermissionStatus.CONFIRMED -> Unit
                    }

                    val shouldAdvanceChunk = config.isSearchMode && (pageResult.isPageEmpty || (logicalPageCount > 0 && pageResult.firstPostNumOfThisPage == previousPageFirstPostNum))
                    if (shouldAdvanceChunk) {
                        val nextChunkUrl = pageResult.nextSearchChunkUrl
                        if (nextChunkUrl.isNullOrBlank()) break
                        currentPageUrl = nextChunkUrl
                        currentPage = parseQueryParams(nextChunkUrl)["page"]?.toIntOrNull() ?: 1
                        currentSearchPos = parseQueryParams(nextChunkUrl)["search_pos"].orEmpty()
                        previousPageFirstPostNum = ""
                    } else {
                        previousPageFirstPostNum = pageResult.firstPostNumOfThisPage
                        if (config.isSearchMode) {
                            val nextPageUrl = pageResult.nextPageUrl ?: pageResult.nextSearchChunkUrl
                            if (nextPageUrl.isNullOrBlank()) break
                            currentPageUrl = nextPageUrl
                            currentPage = parseQueryParams(nextPageUrl)["page"]?.toIntOrNull() ?: (currentPage + 1)
                            currentSearchPos = parseQueryParams(nextPageUrl)["search_pos"].orEmpty()
                        }
                    }
                } catch (changed: RecommendationSettingsChanged) {
                    throw changed
                } catch (paused: SchedulePausedException) {
                    return UrlProcessOutcome.PAUSED_BY_SCHEDULE
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    activationRecheckComplete = false
                    sendLog("[$currentPage 페이지] 처리 실패. / ${e.javaClass.simpleName} / ${e.message ?: "원인 불명"}", botId)
                }

                logicalPageCount++
                if (!config.isSearchMode) {
                    currentPage++
                    currentPageUrl = "$cleanBaseUrl&page=$currentPage"
                }
                if (recommendationOnly == null && logicalPageCount < config.scanPageCount) delay(randomDelay(config.pageMinMs, config.pageMaxMs))
            }

            if (recommendationOnly == null && config.isSearchMode && keywordIndex < activeKeywords.size - 1) delay(randomDelay(config.pageMinMs, config.pageMaxMs))
        }
        if (recommendationOnly != null && !activationRecheckComplete) return UrlProcessOutcome.INCOMPLETE
        return if (shouldMarkDcMediaActivationTargetIncomplete(
                config.yudongDcMediaActivationRecheckPending,
                config.kkangDcMediaActivationRecheckPending,
                activationRecheckComplete,
            )) {
            UrlProcessOutcome.INCOMPLETE
        } else {
            UrlProcessOutcome.CONTINUE
        }
    }

    private fun captureBlockSnapshot(
        botId: String,
        gallType: String,
        gallId: String,
        postNumStr: String,
        cookie: String,
        pumResolution: PumResolution? = null,
    ): String? {
        val html = buildSnapshotHtml(
            botId = botId,
            gallType = gallType,
            gallId = gallId,
            postNumStr = postNumStr,
            cookie = cookie,
            debugLabel = "차단 증거 스냅샷"
        ) ?: return null

        return try {
            val config = loadBotConfig(botId, getSharedPreferences("bot_prefs_$botId", MODE_PRIVATE))
            saveSnapshotFromDocCommon(
                config = config,
                botId = botId,
                gallId = gallId,
                postNumStr = postNumStr,
                liveDoc = Jsoup.parse(html, buildSnapshotUrl(gallType, gallId, postNumStr)),
                comments = null,
                blockedCommentNo = null,
                blockedTs = System.currentTimeMillis().toString(),
                pumResolution = pumResolution,
            )
        } catch (e: Exception) {
            Log.e("BotService", "[$botId] block snapshot save failed", e)
            sendLog("[경고] 차단 증거 스냅샷 파일 저장 실패: ${e.javaClass.simpleName} / ${e.message ?: "원인 불명"}", botId)
            null
        }
    }

    private fun captureCommentBlockSnapshot(
        botId: String,
        gallType: String,
        gallId: String,
        postNumStr: String,
        commentNo: String,
        cookie: String,
        comments: List<AiFilterCommentInput>,
        pumResolution: PumResolution? = null,
    ): String? {
        return try {
            val config = loadBotConfig(botId, getSharedPreferences("bot_prefs_$botId", MODE_PRIVATE))
            if (!config.isExpertMode) return null

            val pcPostDetailUrl = if (gallType == "M") {
                "https://gall.dcinside.com/mgallery/board/view/?id=$gallId&no=$postNumStr"
            } else {
                "https://gall.dcinside.com/mini/board/view/?id=$gallId&no=$postNumStr"
            }

            if (!isScheduleActiveNow(botId)) throw SchedulePausedException()
            val postDoc = Jsoup.connect(pcPostDetailUrl)
                .userAgent("Mozilla/5.0")
                .header("Cookie", cookie)
                .gatedGet()

            val esnoToken = postDoc.select("input[id=e_s_n_o]").attr("value")
            val commentApiUrl = "https://gall.dcinside.com/board/comment/"
            if (!isScheduleActiveNow(botId)) throw SchedulePausedException()
            val commentResponse = Jsoup.connect(commentApiUrl)
                .userAgent("Mozilla/5.0")
                .header("Cookie", cookie)
                .header("Referer", pcPostDetailUrl)
                .header("X-Requested-With", "XMLHttpRequest")
                .data("id", gallId)
                .data("no", postNumStr)
                .data("cmt_id", gallId)
                .data("cmt_no", postNumStr)
                .data("e_s_n_o", esnoToken)
                .data("comment_page", "1")
                .data("sort", "D")
                .data("_GALLTYPE_", gallType)
                .ignoreContentType(true)
                .method(org.jsoup.Connection.Method.POST)
                .gatedExecute()

            val commentsJson = filterDcUserComments(
                JSONObject(commentResponse.body()).optJSONArray("comments"),
                botId = botId,
                debugMode = config.isDebugMode,
                contextLabel = "댓글 스냅샷 재조회"
            ) ?: JSONArray()
            if (commentsJson.length() == 0 && comments.isNotEmpty()) {
                comments.forEach { cmt ->
                    commentsJson.put(JSONObject().apply {
                        put("no", cmt.commentId)
                        put("name", cmt.nickname)
                        put("memo", cmt.body)
                        put("ip", cmt.authorIdOrIp)
                        put("user_id", "")
                        put("reg_date", "")
                        put("depth", 0)
                        put("vr_player_tag", "")
                    })
                }
            }

            saveSnapshotFromDocCommon(
                config = config,
                botId = botId,
                gallId = gallId,
                postNumStr = postNumStr,
                liveDoc = postDoc,
                comments = commentsJson,
                blockedCommentNo = commentNo,
                blockedTs = System.currentTimeMillis().toString(),
                pumResolution = pumResolution,
            )
        } catch (paused: SchedulePausedException) {
            throw paused
        } catch (e: Exception) {
            if (e is CancellationException || e is SchedulePausedException) throw e
            Log.e("BotService", "[$botId] comment block snapshot save failed", e)
            sendLog("[오류] AI 댓글 차단 스냅샷 저장 실패: ${e.javaClass.simpleName} / ${e.message ?: "원인 불명"}", botId)
            null
        }
    }

    private fun saveSnapshotFromDocCommon(
        config: BotConfig,
        botId: String,
        gallId: String,
        postNumStr: String,
        liveDoc: org.jsoup.nodes.Document,
        comments: JSONArray? = null,
        blockedCommentNo: String? = null,
        blockedTs: String? = null,
        existingSnapshotPath: String? = null,
        pumResolution: PumResolution? = null,
    ): String? {
            if (!config.isExpertMode) return null
            val doc = PumSnapshot.withStaticCard(liveDoc, pumResolution)
            sendLog("[디버그] postDoc 스냅샷 저장 시도: $postNumStr", botId)

            // 1. 광고/네비/헤더/푸터/사이드바 등 불필요 요소 제거
            doc.select(
                "header.header, nav.nav, footer.dcfoot, .adv-group, .adv-groupno, .adv-groupin, .ad-md, .pwlink, .con-search-box, .outside-search-box, .view-btm-con, .reco-search, #singoPopup, #blockLayer, #voice_share, #sns_share, #bottom_listwrap, .section.right_content, .right_content, .stickyunit"
            ).remove()
            doc.head().append("<meta name=\"referrer\" content=\"unsafe-url\">")

            // 2. 모든 script 제거 (JS 간섭 방지)
            doc.select("script").remove()

            // 3. 댓글창 + 댓글창 이후 불필요 요소 제거
            // 기준 앵커: #jquery_jplayer (댓글창 바로 앞 요소) 또는 .view_comment
            val commentParent = doc.selectFirst(".view_content_wrap, article.gallview_contents, .gallview_contents")
            val commentAnchor = doc.selectFirst(".view_comment, #focus_cmt")
            val jplayer = doc.getElementById("jquery_jplayer")

            // jplayer 제거
            jplayer?.remove()

            // 댓글창 이후 형제 요소 제거 (글쓰기 버튼 영역 등)
            if (commentAnchor != null) {
                var next = commentAnchor.nextElementSibling()
                while (next != null) {
                    val toRemove = next
                    next = next.nextElementSibling()
                    toRemove.remove()
                }
                commentAnchor.remove()
            } else {
                doc.select(".view_comment, #focus_cmt, .view_bottom_btnbox").remove()
            }

            // 4. commentsArray로 실제 DC 렌더링 구조로 댓글 블록 생성 후 body 끝에 append
            run {
                // 차단된 댓글 강조 + 기타 최소 보정 스타일만 head에 삽입
                doc.head().append("""<style>
.view_comment{display:block!important}
.comment_wrap.show{display:block!important}
.comment_box{display:block!important}
.cmt_list{display:block!important}
.cmt_list li.ub-content{display:block!important}
.reply.show{display:block!important}
.reply_list{display:block!important}
.reply_list li.ub-content{display:block!important}
/* 차단 강조는 스냅샷 뷰어에서만 표시 */
.voice_wrap iframe{max-width:100%}
img.written_dccon{max-width:80px;max-height:80px}
</style>""")

                // 실제 DC 구조로 view_comment 블록 생성
                // 구조: div.view_comment#focus_cmt > div.comment_wrap.show > div.comment_box > ul.cmt_list
                // 상위댓글: ul.cmt_list > li.ub-content > div.cmt_info.clear
                // 답글: ul.cmt_list 다음 li > div.reply.show > div.reply_box > ul.reply_list > li.ub-content > div.reply_info.clear
                val viewCommentDiv = org.jsoup.nodes.Element("div")
                viewCommentDiv.addClass("view_comment")
                viewCommentDiv.attr("id", "focus_cmt")
                viewCommentDiv.attr("style", "display:block")

                val commentWrap = org.jsoup.nodes.Element("div")
                commentWrap.addClass("comment_wrap show")
                commentWrap.attr("style", "display:block")

                val countDiv = org.jsoup.nodes.Element("div")
                countDiv.addClass("comment_count")
                val numBox = org.jsoup.nodes.Element("div")
                numBox.addClass("fl num_box")
                numBox.html("전체 댓글 <em class=\"font_red\">${comments?.length() ?: 0}</em>개")
                countDiv.appendChild(numBox)
                commentWrap.appendChild(countDiv)

                val commentBox = org.jsoup.nodes.Element("div")
                commentBox.addClass("comment_box")
                commentBox.attr("style", "display:block")

                val cmtList = org.jsoup.nodes.Element("ul")
                cmtList.addClass("cmt_list add")
                cmtList.attr("style", "display:block")

                // 헬퍼: 닉네임 span 생성
                fun makeNickSpan(nick: String, uid: String, ip: String): org.jsoup.nodes.Element {
                    val writerSpan = org.jsoup.nodes.Element("span")
                    writerSpan.addClass("gall_writer ub-writer")
                    writerSpan.attr("data-nick", nick)
                    writerSpan.attr("data-uid", uid)
                    writerSpan.attr("data-ip", ip)
                    val nickSpan = org.jsoup.nodes.Element("span")
                    nickSpan.addClass("nickname")
                    val nickEm = org.jsoup.nodes.Element("em")
                    nickEm.text(nick)
                    nickSpan.appendChild(nickEm)
                    if (ip.isNotEmpty()) {
                        val ipSpan = org.jsoup.nodes.Element("span")
                        ipSpan.addClass("ip")
                        ipSpan.text("($ip)")
                        nickSpan.appendChild(ipSpan)
                    } else if (uid.isNotEmpty()) {
                        val ipSpan = org.jsoup.nodes.Element("span")
                        ipSpan.addClass("ip")
                        ipSpan.text("($uid)")
                        nickSpan.appendChild(ipSpan)
                    }
                    writerSpan.appendChild(nickSpan)
                    return writerSpan
                }

                // 헬퍼: 텍스트+디시콘+보이스리플 콘텐츠 div 생성 (cmt_txtbox)
                fun makeTxtBox(memo: String, vrPlayerTag: String, isBlocked: Boolean, isReply: Boolean): org.jsoup.nodes.Element {
                    val txtBox = org.jsoup.nodes.Element("div")
                    txtBox.addClass("clear cmt_txtbox" + if (isReply) " btn_re_reply_write_all" else "")

                    val memoDoc = org.jsoup.Jsoup.parseBodyFragment(memo)
                    val isVoiceReple = memo.contains("voice/player") || vrPlayerTag.contains("voice/player")

                    if (isVoiceReple) {
                        // 보이스리플: voice_wrap > iframe
                        val vrIframes = if (vrPlayerTag.isNotEmpty())
                            org.jsoup.Jsoup.parseBodyFragment(vrPlayerTag).select("iframe[src*=voice]")
                        else
                            memoDoc.select("iframe[src*=voice]")
                        if (vrIframes.isNotEmpty()) {
                            val voiceWrap = org.jsoup.nodes.Element("div")
                            voiceWrap.addClass("voice_wrap")
                            vrIframes.forEach { iframe ->
                                val src = iframe.attr("src").let { if (it.startsWith("//")) "https:$it" else it }
                                val iframeEl = org.jsoup.nodes.Element("iframe")
                                iframeEl.attr("src", src)
                                iframeEl.attr("width", "280px")
                                iframeEl.attr("height", "54px")
                                iframeEl.attr("frameborder", "0")
                                iframeEl.attr("scrolling", "no")
                                voiceWrap.appendChild(iframeEl)
                            }
                            txtBox.appendChild(voiceWrap)
                        }
                    }

                    // 디시콘 처리 (img.written_dccon 또는 video.written_dccon → img로 변환)
                    val dcconEls = memoDoc.select("img.written_dccon, img[src*=dccon.php], video.written_dccon")
                    if (dcconEls.isNotEmpty()) {
                        val mentionEl = memoDoc.select("a.mention").first()
                        if (mentionEl != null) {
                            val mentionA = org.jsoup.nodes.Element("a")
                            mentionA.addClass("mention deco")
                            mentionA.attr("href", "javascript:;")
                            mentionA.text(mentionEl.text())
                            txtBox.appendChild(mentionA)
                        }
                        val dcconWrap = org.jsoup.nodes.Element("div")
                        dcconWrap.addClass("comment_dccon clear")
                        val dcconImgWrap = org.jsoup.nodes.Element("div")
                        dcconImgWrap.addClass("coment_dccon_img")
                        dcconEls.forEach { el ->
                            val rawSrc = el.attr("src").ifEmpty { el.attr("data-src") }
                            if (rawSrc.isNotEmpty()) {
                                val src = if (rawSrc.startsWith("//")) "https:$rawSrc" else rawSrc
                                val img = org.jsoup.nodes.Element("img")
                                img.addClass("written_dccon")
                                img.attr("src", src)
                                val alt = el.attr("conalt").ifEmpty { el.attr("alt") }
                                img.attr("alt", alt)
                                img.attr("title", alt)
                                dcconImgWrap.appendChild(img)
                            }
                        }
                        dcconWrap.appendChild(dcconImgWrap)
                        txtBox.appendChild(dcconWrap)
                    } else if (!isVoiceReple) {
                        // 일반 텍스트
                        val mentionEls = memoDoc.select("a.mention")
                        val mentionTexts = mentionEls.map { el ->
                            val t = el.text().trim()
                            if (t.startsWith("@")) t else "@$t"
                        }
                        mentionEls.remove()
                        memoDoc.select("img, video, iframe").remove()
                        val bodyText = memoDoc.body()?.html()?.trim() ?: ""
                        val pEl = org.jsoup.nodes.Element("p")
                        pEl.addClass("usertxt ub-word")
                        if (mentionTexts.isNotEmpty()) {
                            val mentionA = org.jsoup.nodes.Element("a")
                            mentionA.addClass("mention")
                            mentionA.attr("href", "javascript:;")
                            mentionA.text(mentionTexts.joinToString(" "))
                            pEl.appendChild(mentionA)
                            if (bodyText.isNotEmpty()) pEl.append(" $bodyText")
                        } else {
                            pEl.html(bodyText)
                        }
                        // 차단 표시는 HTML에 넣지 않음 (뷰어에서만 표시)
                        txtBox.appendChild(pEl)
                    }
                    return txtBox
                }

                if (comments != null && comments.length() > 0) {
                    var i = 0
                    while (i < comments.length()) {
                        val cmt = comments.getJSONObject(i)
                        val depth = cmt.optInt("depth", 0)
                        if (depth != 0) { i++; continue } // 상위 댓글만 여기서 처리

                        val nick = cmt.optString("name", "")
                        val uid = cmt.optString("user_id", "")
                        val ip = cmt.optString("ip", "")
                        val date = cmt.optString("reg_date", "")
                        val memo = cmt.optString("memo", "")
                        val vrPlayerTag = cmt.optString("vr_player_tag", "")
                        val no = cmt.optString("no", "")
                        val isBlocked = blockedCommentNo != null && no == blockedCommentNo

                        // li.ub-content > div.cmt_info.clear
                        val li = org.jsoup.nodes.Element("li")
                        li.addClass("ub-content")
                        // 차단 강조 HTML 표시 제거
                        li.attr("id", "comment_li_$no")
                        li.attr("style", "display:block")

                        val cmt_info = org.jsoup.nodes.Element("div")
                        cmt_info.addClass("cmt_info clear")
                        cmt_info.attr("data-no", no)

                        val addbox = org.jsoup.nodes.Element("div")
                        addbox.addClass("addbox")

                        val nickbox = org.jsoup.nodes.Element("div")
                        nickbox.addClass("cmt_nickbox")
                        nickbox.appendChild(makeNickSpan(nick, uid, ip))
                        addbox.appendChild(nickbox)
                        addbox.appendChild(makeTxtBox(memo, vrPlayerTag, isBlocked, false))
                        cmt_info.appendChild(addbox)

                        val frDiv = org.jsoup.nodes.Element("div")
                        frDiv.addClass("fr clear")
                        val dateSpan = org.jsoup.nodes.Element("span")
                        dateSpan.addClass("date_time")
                        dateSpan.text(date)
                        frDiv.appendChild(dateSpan)
                        cmt_info.appendChild(frDiv)
                        li.appendChild(cmt_info)
                        cmtList.appendChild(li)

                        // 이 댓글에 속한 답글 수집 (다음 depth==1 댓글들)
                        val replies = mutableListOf<org.json.JSONObject>()
                        var j = i + 1
                        while (j < comments.length() && comments.getJSONObject(j).optInt("depth", 0) == 1) {
                            replies.add(comments.getJSONObject(j))
                            j++
                        }

                        if (replies.isNotEmpty()) {
                            // li > div.reply.show > div.reply_box > ul.reply_list
                            val replyOuterLi = org.jsoup.nodes.Element("li")
                            replyOuterLi.attr("style", "display:block")
                            val replyDiv = org.jsoup.nodes.Element("div")
                            replyDiv.addClass("reply show")
                            replyDiv.attr("style", "display:block")
                            val replyBox = org.jsoup.nodes.Element("div")
                            replyBox.addClass("reply_box")
                            val replyList = org.jsoup.nodes.Element("ul")
                            replyList.addClass("reply_list")
                            replyList.attr("id", "reply_list_$no")
                            replyList.attr("style", "display:block")

                            replies.forEach { rep ->
                                val rNick = rep.optString("name", "")
                                val rUid = rep.optString("user_id", "")
                                val rIp = rep.optString("ip", "")
                                val rDate = rep.optString("reg_date", "")
                                val rMemo = rep.optString("memo", "")
                                val rVrTag = rep.optString("vr_player_tag", "")
                                val rNo = rep.optString("no", "")
                                val rBlocked = blockedCommentNo != null && rNo == blockedCommentNo

                                val rLi = org.jsoup.nodes.Element("li")
                                rLi.addClass("ub-content")
                                // 차단 강조 HTML 표시 제거
                                rLi.attr("id", "reply_li_$rNo")
                                rLi.attr("style", "display:block")

                                val repInfo = org.jsoup.nodes.Element("div")
                                repInfo.addClass("reply_info clear")
                                repInfo.attr("data-no", rNo)

                                val rAddbox = org.jsoup.nodes.Element("div")
                                rAddbox.addClass("addbox")
                                val rNickbox = org.jsoup.nodes.Element("div")
                                rNickbox.addClass("cmt_nickbox")
                                rNickbox.appendChild(makeNickSpan(rNick, rUid, rIp))
                                rAddbox.appendChild(rNickbox)
                                rAddbox.appendChild(makeTxtBox(rMemo, rVrTag, rBlocked, true))
                                repInfo.appendChild(rAddbox)

                                val rFr = org.jsoup.nodes.Element("div")
                                rFr.addClass("fr clear")
                                val rDate2 = org.jsoup.nodes.Element("span")
                                rDate2.addClass("date_time")
                                rDate2.text(rDate)
                                rFr.appendChild(rDate2)
                                repInfo.appendChild(rFr)
                                rLi.appendChild(repInfo)
                                replyList.appendChild(rLi)
                            }
                            replyBox.appendChild(replyList)
                            replyDiv.appendChild(replyBox)
                            replyOuterLi.appendChild(replyDiv)
                            cmtList.appendChild(replyOuterLi)
                            i = j
                        } else {
                            i++
                        }
                    }
                }

                commentBox.appendChild(cmtList)
                commentWrap.appendChild(commentBox)
                viewCommentDiv.appendChild(commentWrap)

                // 원본 댓글창 위치(view_content_wrap 내부)에 삽입, 없으면 body 끝
                if (commentParent != null) {
                    commentParent.appendChild(viewCommentDiv)
                } else {
                    doc.body()?.appendChild(viewCommentDiv)
                }
            }

            // 6. Final inert cleanup runs after generated comments are appended, for every snapshot.
            PumSnapshot.removeExecutableBehavior(doc)

            // 7. Preserve DC's original page DOM and styles; only the unnecessary shell was pruned above.
            return try {
                val cacheDir = snapshotDirectoryForScope(this@BotService.cacheDir, botId, config.scanScopeId)
                if (!cacheDir.exists()) cacheDir.mkdirs()

                val html = doc.html()

                if (blockedTs != null) {
                    val blockedFile = File(cacheDir, "${gallId}_${postNumStr}_blocked_${blockedTs}.html")
                    blockedFile.writeText(html)
                    blockedFile.absolutePath
                } else {
                    val initialFile = File(cacheDir, "${gallId}_${postNumStr}_initial.html")
                    val latestFile = File(cacheDir, "${gallId}_${postNumStr}_latest.html")
                    saveGeneralSnapshotPreservingExistingInitial(
                        initialFile = initialFile,
                        latestFile = latestFile,
                        existingSnapshotPath = existingSnapshotPath,
                        html = html,
                        allowedSnapshotRoots = listOf(this@BotService.cacheDir, this@BotService.filesDir),
                        relocateToRequestedDirectory = true,
                    )
                }
            } catch (e: Exception) {
                Log.e("BotService", "[$botId] snapshot save failed", e)
                sendLog("[경고] 스냅샷 파일 저장 실패: ${e.javaClass.simpleName} / ${e.message ?: "원인 불명"}", botId)
                null
            }
    }

    private fun buildSnapshotHtml(
        botId: String,
        gallType: String,
        gallId: String,
        postNumStr: String,
        cookie: String,
        debugLabel: String = "스냅샷",
        existingDoc: org.jsoup.nodes.Document? = null
    ): String? {
        return try {
            val snapshotDoc = if (existingDoc != null) {
                existingDoc.clone()
            } else {
                val snapshotUrl = buildSnapshotUrl(gallType, gallId, postNumStr)
                sendLog("[디버그] $debugLabel 시도 URL: $snapshotUrl", botId)
                if (!isScheduleActiveNow(botId)) throw SchedulePausedException()
                Jsoup.connect(snapshotUrl)
                    .userAgent(dcUserAgent)
                    .header("Cookie", cookie)
                    .gatedGet()
            }

            val redirectScript = snapshotDoc.select("script").eachText().joinToString("\n")
            val hasRealContent = snapshotDoc.select(".write_div, .view_content_wrap, .view_content, .cmt_list, #comment_box").isNotEmpty()
            if (!hasRealContent && redirectScript.contains("m.dcinside.com")) {
                sendLog("[오류] $debugLabel 실패: 모바일 리다이렉트 HTML이 반환되어 스냅샷 저장을 중단합니다.", botId)
                return null
            }

            snapshotDoc.select(
                "header.header, nav.nav, footer.footer, .adv-group, .adv-groupno, .adv-groupin, .ad-md, .pwlink, .con-search-box, .outside-search-box, .view-btm-con, .reco-search, #singoPopup, #blockLayer, #voice_share, #sns_share"
            ).remove()

            snapshotDoc.head().append("<meta name=\"referrer\" content=\"unsafe-url\">")
            snapshotDoc.html()
        } catch (paused: SchedulePausedException) {
            throw paused
        } catch (e: Exception) {
            if (e is CancellationException || e is SchedulePausedException) throw e
            Log.e("BotService", "[$botId] snapshot html build failed", e)
            sendLog("[경고] $debugLabel 생성 실패: ${e.javaClass.simpleName} / ${e.message ?: "원인 불명"}", botId)
            null
        }
    }

    private fun updateLastCheckedNumber(botId: String, postNumber: Int) {
        synchronized(GlobalBotState) {
            val currentLast = GlobalBotState.lastCheckedNumbers[botId] ?: 0
            if (postNumber > currentLast) GlobalBotState.lastCheckedNumbers[botId] = postNumber
        }
    }

    private suspend fun processSinglePost(
        config: BotConfig,
        botId: String,
        cookie: String,
        gallType: String,
        gallId: String,
        postNumStr: String,
        postNumber: Int,
        text: String,
        postUid: String,
        postAuthor: String,
        postNick: String,
        postDisplayAuthor: String,
        postDate: String,
        currentCommentCount: Int,
        ciToken: String,
        gallogCache: MutableMap<String, Pair<Int, Int>>,
        blockDuration: String,
        blockReason: String,
        delChk: String,
        postWriterHtml: String,
        pumSourceResolver: PumSourceResolver?,
        notifyIfEnabled: (String, String, String) -> Unit
    ): Boolean {
        if (config.isDebugMode) {
            sendLog("[디버그][게시글] 게시글 상세 접근 시작: 번호 $postNumStr", botId)
        }
        if (!config.isSearchMode) {
            updateLastCheckedNumber(botId, postNumber)
        }

        val pcPostDetailUrl =
            if (gallType == "M") {
                "https://gall.dcinside.com/mgallery/board/view/?id=$gallId&no=$postNumStr"
            } else {
                "https://gall.dcinside.com/mini/board/view/?id=$gallId&no=$postNumStr"
            }

        requireActiveScheduleForRequest(botId)
        val detailFetchStartedAt = System.currentTimeMillis()
        val postDoc = Jsoup.connect(pcPostDetailUrl)
            .userAgent("Mozilla/5.0")
            .header("Cookie", cookie)
            .gatedGet()

        val contentText = postDoc.select(".write_div").text()
        val postRawHtml = postDoc.select(".write_div").outerHtml()
        val hasDcMovie = DcMediaDetection.hasAttachedMovie(postDoc)
        val postImageAlts = extractNonDcconImageAltsFromPost(postDoc)

        val freshCiToken = postDoc.select("input[name=ci_t]").attr("value")
        val esnoToken = postDoc.select("input[id=e_s_n_o]").attr("value")
        val tokenToUse = if (freshCiToken.isNotEmpty()) freshCiToken else ciToken
        if (config.isDebugMode) {
            sendLog("[디버그][성능] 상세 fetch / 글번호: $postNumStr / ${System.currentTimeMillis() - detailFetchStartedAt}ms", botId)
        }

        requireActiveScheduleForRequest(botId)
        val commentFetchStartedAt = System.currentTimeMillis()
        val commentApiUrl = "https://gall.dcinside.com/board/comment/"
        val commentResponse = Jsoup.connect(commentApiUrl)
            .userAgent("Mozilla/5.0")
            .header("Cookie", cookie)
            .header("Referer", pcPostDetailUrl)
            .header("X-Requested-With", "XMLHttpRequest")
            .data("id", gallId)
            .data("no", postNumStr)
            .data("cmt_id", gallId)
            .data("cmt_no", postNumStr)
            .data("e_s_n_o", esnoToken)
            .data("comment_page", "1")
            .data("sort", "D")
            .data("_GALLTYPE_", gallType)
            .ignoreContentType(true)
            .method(org.jsoup.Connection.Method.POST)
            .gatedExecute()
        val rawCommentsArray = org.json.JSONObject(commentResponse.body()).optJSONArray("comments")
        val commentsArray = filterDcUserComments(
            rawCommentsArray,
            botId = botId,
            debugMode = config.isDebugMode,
            contextLabel = "게시글 $postNumStr"
        )
        if (config.isDebugMode) {
            sendLog("[디버그][게시글] 번호: $postNumStr / 댓글 수 (API): ${rawCommentsArray?.length() ?: 0} / 검사 대상: ${commentsArray?.length() ?: 0}", botId)
            sendLog("[디버그][성능] 댓글 fetch / 글번호: $postNumStr / ${System.currentTimeMillis() - commentFetchStartedAt}ms", botId)
        }
        val postKey = PostKey(gallType = gallType, gallId = gallId, postNo = postNumStr)
        val legacyPostText = "$text $contentText"
        val pumParse = parsePumStructure(
            shouldInspect = true,
            parse = { PumParser.parseDetail(postDoc) },
            onFailure = { logPumParseFailure(botId, postKey) },
        )
        val pumDetection = pumParse.detection
        var pumResolutionAttempted = false
        var cachedPumResolution: PumResolution? = null
        fun resolvePumSourceOnce(): PumResolution? {
            if (pumDetection?.isPum != true) return null
            if (!pumResolutionAttempted) {
                pumResolutionAttempted = true
                cachedPumResolution = runCatching {
                    checkNotNull(pumSourceResolver) { "PUM resolver missing for snapshot/filter scan cycle" }
                        .resolve(postDoc, pcPostDetailUrl)
                }.getOrElse {
                    if (it is SchedulePausedException || it is CancellationException) throw it
                    PumResolution(PumSourceStatus.TEMPORARY_FAILURE)
                }
                cachedPumResolution
                    ?.takeIf { it.status != PumSourceStatus.RESOLVED }
                    ?.let { resolution -> logPumResolutionFailure(botId, postKey, resolution.status) }
            }
            return cachedPumResolution
        }
        fun buildPumModeration(resolveSource: Boolean): PumModerationContent {
            if (pumDetection?.isPum != true || !resolveSource) {
                return PumModerationContent(postKey, legacyPostText)
            }
            return PumModerationContent.resolve(
                enabled = true,
                detection = pumDetection,
                originalPostKey = postKey,
                originalContent = legacyPostText,
                originalImageAlts = postImageAlts,
                originalRawHtml = postRawHtml,
                originalMediaSources = postImageAlts,
            ) {
                resolvePumSourceOnce() ?: PumResolution(PumSourceStatus.TEMPORARY_FAILURE)
            }
        }
        var pumModeration = buildPumModeration(resolveSource = false)
        val postProcessStartedAt = System.currentTimeMillis()
        val botPrefs = getSharedPreferences("bot_prefs_$botId", Context.MODE_PRIVATE)
        val overrideCache = mutableMapOf<String, ModerationActionOverride>()
        fun getActionOverride(prefix: String): ModerationActionOverride {
            return overrideCache.getOrPut(prefix) {
                loadModerationActionOverride(botPrefs, prefix)
            }
        }
        val postDao = GlobalBotState.getDb()?.postDao()

        if (config.blockExemptPostNumbers.contains(postNumStr)) {
            pendingAiPostPlans[botId]?.removeAll { it.postKey == postKey }
            pendingAiCommentPlans[botId]?.removeAll { it.postKey == postKey }
            aiBatchResults[botId]?.remove(postKey)
            repeatSpamTrackers[botId]?.forget(postKey)
            if (config.isDebugMode) {
                sendLog("[디버그][차단 예외 글] 번호: $postNumStr / 게시글과 댓글 차단 검사 건너뜀", botId)
            }
            val exemptSnapshotPath = if (config.isExpertMode && config.isSnapshotAll && GlobalBotState.tryLockGeneralSnapshot(config.scanScopeId, botId, gallType, gallId, postNumStr)) {
                try {
                    val snapshotStartedAt = System.currentTimeMillis()
                    val result = saveSnapshotFromDocCommon(
                        config = config,
                        botId = botId,
                        gallId = gallId,
                        postNumStr = postNumStr,
                        liveDoc = postDoc,
                        comments = commentsArray,
                        existingSnapshotPath = GlobalBotState.getSavedPost(config.scanScopeId, gallType, gallId, postNumStr)?.snapshotPath,
                        pumResolution = PumSnapshotSourcePolicy.resolve(
                            blockAllActive = false,
                            resolver = ::resolvePumSourceOnce,
                        ),
                    )
                    if (!result.isNullOrBlank()) {
                        sendLog("[스냅샷][전체] 저장 완료: $result", botId)
                    } else {
                        sendLog("[스냅샷][전체] 저장 실패 또는 경로 없음", botId)
                    }
                    if (config.isDebugMode) {
                        sendLog("[디버그][성능] 차단 예외 글 스냅샷 저장 / 글번호: $postNumStr / ${System.currentTimeMillis() - snapshotStartedAt}ms", botId)
                    }
                    result
                } finally {
                    GlobalBotState.unlockGeneralSnapshot(config.scanScopeId, botId, gallType, gallId, postNumStr)
                }
            } else {
                null
            }
            GlobalBotState.savePost(
                scopeId = config.scanScopeId,
                gallType = gallType,
                gallId = gallId,
                postNum = postNumStr,
                commentCount = currentCommentCount,
                title = text,
                author = postDisplayAuthor,
                isBlocked = false,
                blockReason = null,
                snapshotPath = exemptSnapshotPath,
                creationDate = postDate
            )
            if (config.isDebugMode) {
                sendLog("[디버그][성능] 차단 예외 글 처리 / 글번호: $postNumStr / ${System.currentTimeMillis() - postProcessStartedAt}ms", botId)
            }
            return true
        }

        val aiPostPlans = pendingAiPostPlans.getOrPut(botId) { mutableListOf() }
        val aiPostPlanKeys = aiPostPlans.mapTo(mutableSetOf()) { it.postKey }
        val aiCommentPlans = pendingAiCommentPlans.getOrPut(botId) { mutableListOf() }
        val aiCommentPlanKeys = aiCommentPlans.mapTo(mutableSetOf()) { it.postKey to it.commentNo }

        val outerAnalysis = analyzePost(
            config = config,
            botId = botId,
            postAuthor = postAuthor,
            postNick = postNick,
            postUid = postUid,
            postTitle = text,
            postText = legacyPostText,
            postImageAlts = postImageAlts,
            hasDcMovie = hasDcMovie,
            postRawHtml = postRawHtml,
            postWriterHtml = postWriterHtml,
            gallogCache = gallogCache,
            tokenToUse = tokenToUse,
            cookie = cookie
        )
        val structuralState = pumParse.structuralState
        val effectivePumStructuralState = if (outerAnalysis.isWhitelistedUser) {
            PumStructuralState.SKIPPED
        } else {
            structuralState
        }
        var sourceAnalysis: PostAnalysisResult? = null
        if (effectivePumStructuralState == PumStructuralState.DETECTED) {
            pumModeration = buildPumModeration(resolveSource = true)
            sourceAnalysis = pumModeration.resolvedSourceOnly?.let { source ->
                if (config.isDebugMode) {
                    sendLog("[PUM_SOURCE][디버그] source-only 필터 분석 시작 / target=${postKey.gallType}/${postKey.gallId}/${postKey.postNo}", botId)
                }
                analyzePost(
                    config = config,
                    botId = botId,
                    postAuthor = postAuthor,
                    postNick = postNick,
                    postUid = postUid,
                    postTitle = "",
                    postText = source.text,
                    postImageAlts = source.imageAlts,
                    hasDcMovie = false,
                    postRawHtml = source.rawHtml,
                    postWriterHtml = postWriterHtml,
                    gallogCache = gallogCache,
                    tokenToUse = tokenToUse,
                    cookie = cookie,
                    contentOnly = true,
                )
            }
        }
        val pumDecision = PumFilterPolicy.decide(
            masterEnabled = true,
            structuralState = effectivePumStructuralState,
            blockAllPumPosts = config.pumBlockAllPosts,
            outerBlocked = outerAnalysis.action == PostModerationAction.BLOCK_EXECUTE,
            sourceFilter = sourceAnalysis?.let {
                PumSourceFilterState.Resolved(it.action == PostModerationAction.BLOCK_EXECUTE)
            } ?: PumSourceFilterState.NotResolved,
        )
        fun resolvePumSourceForSnapshot(): PumResolution? = PumSnapshotSourcePolicy.resolve(
            blockAllActive = false,
            resolver = ::resolvePumSourceOnce,
        )
        val runtimeRoute = PumRuntimeRouting.route(
            origin = pumDecision.origin,
            targetPostKey = postKey,
            outerFilterSource = outerAnalysis.filterSource.name.lowercase(Locale.ROOT),
            outerReason = outerAnalysis.debugDetail,
            sourceReason = sourceAnalysis?.debugDetail,
            sourceFilterSource = sourceAnalysis?.filterSource?.name?.lowercase(Locale.ROOT),
        )
        check(runtimeRoute.targetPostKey == postKey)
        var postAnalysis = when (pumDecision.origin) {
            PumFilterOrigin.OUTER_FILTER, PumFilterOrigin.ALLOW -> outerAnalysis
            PumFilterOrigin.PUM_BLOCK_ALL -> outerAnalysis.copy(
                action = PostModerationAction.BLOCK_EXECUTE,
                blockReasonPrefix = runtimeRoute.reason,
                notiType = runtimeRoute.notificationType,
                debugDetail = runtimeRoute.reason,
                filterSource = ModerationFilterSource.PUM,
            )
            PumFilterOrigin.PUM_SOURCE_FILTER -> checkNotNull(sourceAnalysis).copy(
                isWhitelistedUser = false,
                isBlacklistedUserId = outerAnalysis.isBlacklistedUserId,
                isBlacklistedUserNick = outerAnalysis.isBlacklistedUserNick,
            )
        }
        val shouldRunAiStage = PostAiStagePolicy.shouldRun(
            aiEnabled = config.isAiFilterMode,
            localOrigin = pumDecision.origin,
            whitelisted = outerAnalysis.isWhitelistedUser,
        )
        // AI needs the typed outer+source body independently of local-filter routing. Resolve through
        // the same per-cycle lazy cache, but only when AI will actually consume source evidence.
        if (shouldRunAiStage &&
            structuralState == PumStructuralState.DETECTED && !pumModeration.hasResolvedSource
        ) {
            pumModeration = buildPumModeration(resolveSource = true)
        }
        if (!shouldRunAiStage) {
            // A local/PUM winner terminates routing for this post. Remove any AI work retained from
            // an earlier pass so it cannot be consumed later as a competing blocking origin.
            aiBatchQueues[botId]?.remove(postKey)
            aiBatchResults[botId]?.remove(postKey)
            aiPostPlans.removeAll { it.postKey == postKey }
            aiPostPlanKeys.remove(postKey)
            aiCommentPlans.removeAll { it.postKey == postKey }
            aiCommentPlanKeys.removeAll { it.first == postKey }
        }
        if (config.isDebugMode && pumModeration.hasResolvedSource) {
            sendLog("[PUM_SOURCE] status=RESOLVED target=${postKey.gallType}/${postKey.gallId}/${postKey.postNo}", botId)
        }
        if (config.isDebugMode) {
            if (postAnalysis.action == PostModerationAction.BLOCK_EXECUTE) {
                sendLog("[디버그][게시글] 번호: $postNumStr / 분석 결과: 차단 대상 → ${postAnalysis.debugDetail}", botId)
            } else {
                sendLog("[디버그][게시글] 번호: $postNumStr / 분석 결과: 정상${if (postAnalysis.isWhitelistedUser) " (화이트리스트 통과)" else ""}", botId)
            }
        }
        val repeatTracker = repeatSpamTrackers[botId]
        val repeatSettings = config.repeatSpam
        val rateSettings = repeatSettings.postingRate
        val spamEligible = repeatSettings.enabled && postDoc.select(".write_div").isNotEmpty() &&
            !outerAnalysis.isWhitelistedUser && when {
                postUid.isBlank() -> postAuthor.isNotBlank()
                !(repeatSettings.contentEnabled && repeatSettings.kkang) && !(rateSettings.enabled && rateSettings.kkang) -> false
                else -> isKkangByConfiguredMode(config, postUid, isDcNewNicknameMarked(postWriterHtml),
                    gallogCache, tokenToUse, cookie, botId, "도배 대상 깡계 판정").isKkang
            }
        val repeatEligible = spamEligible && repeatSettings.contentEnabled &&
            (if (postUid.isBlank()) repeatSettings.yudong else repeatSettings.kkang)
        val rateEligible = spamEligible && rateSettings.enabled &&
            (if (postUid.isBlank()) rateSettings.yudong else rateSettings.kkang)
        val repeatMatch = repeatTracker?.observe(
            RepeatSpamPost(postKey, if (postAuthor.isBlank()) "" else (if (postUid.isBlank()) "ip:" else "uid:") + postAuthor,
                parseRepeatCreationDateMillis(postDate) ?: Long.MIN_VALUE, postDoc.select(".title_subject").text().ifBlank { text }, contentText),
            repeatEligible, System.currentTimeMillis(), postingRateEligible = rateEligible,
        )

        val isBlacklistedUserId = postAnalysis.isBlacklistedUserId
        val isBlacklistedUserNick = postAnalysis.isBlacklistedUserNick
        val suspiciousUrlInPost = postAnalysis.suspiciousUrlInPost
        val spamCodeMatchPost = postAnalysis.spamCodeMatchPost
        val matchedImageAlt = postAnalysis.matchedImageAlt
        val matchedVoiceIdPost = postAnalysis.matchedVoiceIdPost
        val currentAiComments = buildList {
            if (commentsArray != null) {
                for (i in 0 until commentsArray.length()) {
                    val commentObj = commentsArray.optJSONObject(i) ?: continue
                    val commentNo = commentObj.optString("no", "").trim()
                    if (commentNo.isBlank()) continue
                    val commentMemo = commentObj.optString("memo", "")
                    if (isDeletedCommentMemo(commentMemo)) continue
                    add(
                        AiFilterCommentInput(
                            commentId = commentNo,
                            authorIdOrIp = commentObj.optString("user_id", "").ifEmpty { commentObj.optString("ip", "") },
                            nickname = commentObj.optString("name", ""),
                            body = commentMemo,
                        )
                    )
                }
            }
        }
        val currentAiPostInput = AiFilterPostInput(
            postKey = postKey,
            title = text,
            authorIdOrIp = postAuthor,
            nickname = postNick,
            body = pumModeration.aiBody,
            mediaSources = (pumModeration.outerOriginal.mediaSources +
                pumModeration.resolvedSourceOnly?.mediaSources.orEmpty()).distinct(),
            comments = currentAiComments,
        )
        val stalePostPlans = aiPostPlans.filter { it.postKey == postKey && !it.matches(currentAiPostInput) }
        stalePostPlans.forEach {
            aiPostPlans.remove(it)
            aiPostPlanKeys.remove(it.postKey)
        }
        val staleCommentPlans = aiCommentPlans.filter { it.postKey == postKey && !it.matches(currentAiPostInput) }
        staleCommentPlans.forEach {
            aiCommentPlans.remove(it)
            aiCommentPlanKeys.remove(it.postKey to it.commentNo)
        }
        var aiDecision = postAnalysis.aiDecision.takeIf { shouldRunAiStage }
        var aiReviewReason = postAnalysis.aiReviewReason.takeIf { shouldRunAiStage }
        var blockReasonPrefix = postAnalysis.blockReasonPrefix
        var notiType = postAnalysis.notiType

        val cachedAiBatchResult = if (shouldRunAiStage) aiBatchResults[botId]?.remove(postKey) else null
        var consumedAiBatchResult = cachedAiBatchResult
            ?.takeIf { it.matches(postKey, currentAiPostInput) }
        val cachedAiPostDecision = consumedAiBatchResult?.decision
        if (cachedAiBatchResult != null && cachedAiPostDecision == null && config.isDebugMode && botId.isNotEmpty()) {
            sendLog("[AI 배치] 입력 변경으로 오래된 결과 폐기 / 글번호: $postNumStr", botId)
        }
        if (cachedAiPostDecision != null) {
            val application = applyAiPostDecision(cachedAiPostDecision)
            aiDecision = application.decision
            application.reviewReason?.let { aiReviewReason = it }
            application.blockReasonPrefix?.let { blockReasonPrefix = it }
            application.notificationType?.let { notiType = it }
            if (config.isDebugMode && botId.isNotEmpty()) {
                sendLog("[AI 결과][게시글] 번호: $postNumStr / decision=${aiDecision?.type} / reason=${aiDecision?.reason ?: "없음"} / category=${aiDecision?.category ?: "other"} / confidence=${aiDecision?.confidence ?: 0}", botId)
                cachedAiPostDecision.commentDecisions.forEach { commentDecision ->
                    sendLog("[AI 결과][댓글] 글번호: $postNumStr / comment=${commentDecision.commentId} / decision=${commentDecision.decision.type} / reason=${commentDecision.decision.reason} / category=${commentDecision.decision.category} / confidence=${commentDecision.decision.confidence}", botId)
                }
            }
            if (aiDecision?.type == AiFilterDecisionType.BLOCK && aiPostPlanKeys.add(postKey)) {
                aiPostPlans += AiPostExecutionPlan(
                    postKey = postKey,
                    reason = aiDecision?.reason ?: "AI 판단 사유 없음",
                    category = aiDecision?.category ?: "other",
                    confidence = aiDecision?.confidence ?: 0,
                    inputFingerprint = AiInputFingerprint.from(currentAiPostInput),
                )
            }
            cachedAiPostDecision.commentDecisions
                .filter { it.decision.type == AiFilterDecisionType.BLOCK }
                .forEach { commentDecision ->
                    val commentKey = postKey to commentDecision.commentId
                    if (aiCommentPlanKeys.add(commentKey)) {
                        aiCommentPlans += AiCommentExecutionPlan(
                            postKey = postKey,
                            commentNo = commentDecision.commentId,
                            reason = commentDecision.decision.reason,
                            category = commentDecision.decision.category,
                            confidence = commentDecision.decision.confidence,
                            inputFingerprint = AiInputFingerprint.from(currentAiPostInput),
                        )
                    }
                }
            if (aiDecision?.type == AiFilterDecisionType.REVIEW) {
                aiReviewReason = aiDecision?.reason
                blockReasonPrefix = "AI 필터 검토 필요"
                notiType = "ai"
            }
        }

        if (shouldRunAiStage) {
            if (config.isDebugMode && botId.isNotEmpty()) {
                sendLog("[AI 배치] AI 필터 활성 / 글 번호: $postNumStr / 댓글 수: ${commentsArray?.length() ?: 0}", botId)
            }
            val aiStageAttempt = AiOuterStageAttempt()
            runAiOuterStage(aiStageAttempt) {
                val queue = aiBatchQueues.getOrPut(botId) {
                    AiBatchQueue(
                        maxPosts = config.aiFilterBatchMaxPosts.coerceAtLeast(1),
                        maxWaitMs = config.aiFilterBatchMaxWaitSec.coerceAtLeast(1) * 1000L,
                        maxWeight = config.aiFilterBatchMaxWeight.coerceAtLeast(1000),
                    )
                }

                val queueItem = AiBatchQueueItem(
                    postKey = postKey,
                    postInput = currentAiPostInput
                )
                queue.addOrReplace(queueItem)

                if (config.isDebugMode && botId.isNotEmpty()) {
                    sendLog("[AI 배치] 후보 적재 / 글 번호: $postNumStr / 추정 용량: ${queueItem.estimatedWeight}", botId)
                }

                val isOversizeSingle = queueItem.estimatedWeight >= config.aiFilterBatchMaxWeight.coerceAtLeast(1000)
                val shouldFlushNow = queue.shouldFlush()
                val aiBackoffUntil = aiBatchFailureBackoffUntil[botId] ?: 0L
                val nowForAiBackoff = System.currentTimeMillis()
                val aiBackoffActive = nowForAiBackoff < aiBackoffUntil
                if (config.isDebugMode && botId.isNotEmpty()) {
                    sendLog("[AI 배치] flush 판정 / 글 번호: $postNumStr / oversize=$isOversizeSingle / shouldFlush=$shouldFlushNow / backoff=$aiBackoffActive", botId)
                }

                if ((isOversizeSingle || shouldFlushNow) && aiBackoffActive) {
                    val remainSec = ((aiBackoffUntil - nowForAiBackoff).coerceAtLeast(0L) / 1000L)
                    if (botId.isNotEmpty() && config.isDebugMode) {
                        sendLog("[AI 배치] 이전 호출 실패로 ${remainSec}초 뒤 재시도합니다.", botId)
                    }
                } else if (isOversizeSingle || shouldFlushNow) {
                    val flushItems = aiStageAttempt.drain(queue, queueItem.postKey.takeIf { isOversizeSingle })
                    val aiProviderName = when {
                        config.aiFilterProvider.equals("gemini_direct", ignoreCase = true) -> "GEMINI_DIRECT"
                        config.aiFilterProvider.equals("groq", ignoreCase = true) -> "GROQ"
                        config.aiFilterProvider.equals("lm_studio", ignoreCase = true) -> "LM_STUDIO"
                        else -> "OPENAI_COMPATIBLE"
                    }
                    val aiEndpointHost = runCatching {
                        java.net.URI(config.aiFilterEndpoint).host ?: "default"
                    }.getOrElse { if (config.aiFilterEndpoint.isBlank()) "default" else "invalid" }
                    val aiUrlHasKey = aiProviderName == "GEMINI_DIRECT" && config.aiFilterEndpoint.isBlank()
                    val aiKeyLen = config.aiFilterApiKey.length
                    if (config.isDebugMode && botId.isNotEmpty()) {
                        sendLog("AISTAMP:b8103ef [AI 배치] 호출 시작 / 묶음 ${flushItems.size}건 / postNos=${flushItems.joinToString(",") { it.postNo }} / provider=$aiProviderName / endpointHost=$aiEndpointHost / urlHasKey=$aiUrlHasKey / keyLen=$aiKeyLen", botId)
                    }
                    requireActiveScheduleForRequest(botId)
                    val aiBatchEvaluation = AiFilterClient(
                        beforeRequest = RuntimeRequestGate.requireCurrent()::beforeRequest,
                        config = AiFilterConfig(
                            enabled = true,
                            provider = when {
                                config.aiFilterProvider.equals("gemini_direct", ignoreCase = true) -> AiFilterProvider.GEMINI_DIRECT
                                config.aiFilterProvider.equals("groq", ignoreCase = true) -> AiFilterProvider.GROQ
                                config.aiFilterProvider.equals("lm_studio", ignoreCase = true) -> AiFilterProvider.LM_STUDIO
                                else -> AiFilterProvider.OPENAI_COMPATIBLE
                            },
                            endpoint = config.aiFilterEndpoint,
                            apiKey = config.aiFilterApiKey,
                            model = config.aiFilterModel,
                            userPrompt = config.aiFilterUserPrompt,
                            systemPrompt = config.aiFilterSystemPrompt,
                            reviewMode = false,
                            timeoutMs = config.aiFilterTimeoutSec.coerceAtLeast(5) * 1000,
                            debugLoggingEnabled = config.isDebugMode,
                        ),
                        logger = { if (botId.isNotEmpty()) sendLog("[AI 배치] $it", botId) }
                    ).evaluateBatch(
                        AiFilterBatchRequest(posts = flushItems.map { it.postInput })
                    )

                    if (aiBatchEvaluation.failureReason != null) {
                        flushItems.forEach { queue.addOrReplace(it) }
                        val backoffMs = 60_000L
                        aiBatchFailureBackoffUntil[botId] = System.currentTimeMillis() + backoffMs
                        if (botId.isNotEmpty()) {
                            if (config.isDebugMode) {
                                sendLog("AIFAILSTAMP:b8103ef [AI 배치] AI 배치 호출 실패: ${aiBatchEvaluation.failureReason.take(500)} / provider=$aiProviderName / endpointHost=$aiEndpointHost / urlHasKey=$aiUrlHasKey / keyLen=$aiKeyLen", botId)
                            } else {
                                sendLog("[AI 배치] AI 배치 호출 실패: ${aiBatchEvaluation.failureReason.take(500)}", botId)
                            }
                            sendLog("[AI 배치] 검사 실패로 묶음 ${flushItems.size}건 재큐, ${backoffMs / 1000}초 뒤 재시도", botId)
                        }
                    } else {
                        aiBatchFailureBackoffUntil.remove(botId)
                    }

                    val resultCache = aiBatchResults.getOrPut(botId) { ConcurrentHashMap() }
                    aiBatchEvaluation.postDecisions.forEach { decision ->
                        val evaluatedInput = flushItems.firstOrNull { it.postKey == decision.postKey }?.postInput
                            ?: return@forEach
                        resultCache[decision.postKey] = AiBatchResult.forInput(decision, evaluatedInput)

                        if (decision.decision.type == AiFilterDecisionType.BLOCK && aiPostPlanKeys.add(decision.postKey)) {
                            aiPostPlans += AiPostExecutionPlan(
                                postKey = decision.postKey,
                                reason = decision.decision.reason,
                                category = decision.decision.category,
                                confidence = decision.decision.confidence,
                                inputFingerprint = AiInputFingerprint.from(evaluatedInput),
                            )
                            if (botId.isNotEmpty() && config.isDebugMode) {
                                sendLog("[AI 배치][즉시집행 복구] 글 실행계획 추가 / 글번호: ${decision.postNo} / reason=${decision.decision.reason} / category=${decision.decision.category} / confidence=${decision.decision.confidence}", botId)
                            }
                        }

                        decision.commentDecisions
                            .filter { it.decision.type == AiFilterDecisionType.BLOCK }
                            .forEach { commentDecision ->
                                val commentKey = decision.postKey to commentDecision.commentId
                                if (aiCommentPlanKeys.add(commentKey)) {
                                    aiCommentPlans += AiCommentExecutionPlan(
                                        postKey = decision.postKey,
                                        commentNo = commentDecision.commentId,
                                        reason = commentDecision.decision.reason,
                                        category = commentDecision.decision.category,
                                        confidence = commentDecision.decision.confidence,
                                        inputFingerprint = AiInputFingerprint.from(evaluatedInput),
                                    )
                                    if (botId.isNotEmpty() && config.isDebugMode) {
                                        sendLog("[AI 배치][즉시집행 복구] 댓글 실행계획 추가 / 글번호: ${decision.postNo} / comment=${commentDecision.commentId} / reason=${commentDecision.decision.reason} / category=${commentDecision.decision.category} / confidence=${commentDecision.decision.confidence}", botId)
                                    }
                                }
                            }
                    }

                    // Bound results for every post, including the current one, are consumed by the
                    // fingerprint-checked normal scan path below. Never moderate another post from
                    // the queued snapshot that happened to be flushed while processing this post.
                    val immediatePostExecutions = emptyList<AiFilterPostDecision>()
                    immediatePostExecutions.forEach { decision ->
                        val targetInput = flushItems.firstOrNull { it.postKey == decision.postKey }?.postInput
                        if (targetInput == null) {
                            if (config.isDebugMode && botId.isNotEmpty()) {
                                sendLog("[AI 배치][즉시집행 복구] 글 즉시집행 입력 누락 / 글번호: ${decision.postNo}", botId)
                            }
                            return@forEach
                        }
                        if (config.isDebugMode && botId.isNotEmpty()) {
                            sendLog("[AI 배치][즉시집행 복구] 글 즉시집행 시작 / 글번호: ${decision.postNo} / reason=${decision.decision.reason} / confidence=${decision.decision.confidence}", botId)
                        }
                        requireActiveScheduleForRequest(botId)
                        runCatching {
                            val targetKey = decision.postKey
                            val immediatePostDetailUrl = if (targetKey.gallType == "M") {
                                "https://gall.dcinside.com/mgallery/board/view/?id=${targetKey.gallId}&no=${targetKey.postNo}"
                            } else {
                                "https://gall.dcinside.com/mini/board/view/?id=${targetKey.gallId}&no=${targetKey.postNo}"
                            }
                            if (!isScheduleActiveNow(botId)) throw SchedulePausedException()
                            val immediatePostDoc = Jsoup.connect(immediatePostDetailUrl)
                                .userAgent(dcUserAgent)
                                .header("Cookie", cookie)
                                .gatedGet()
                            val resolvedPostDate = extractCreationDateFromPostDoc(immediatePostDoc)
                            val aiPrefs = botPrefs
                            val aiOverride = getActionOverride(PumRuntimeRouting.AI_ACTION_OVERRIDE_PREFIX)
                            val baseConfig = resolveDefaultModerationActionConfig(config)
                            val resolvedConfig = resolveModerationActionConfig(
                                baseConfig = baseConfig,
                                override = aiOverride,
                                sourceLabel = "ai_override"
                            )
                            if (config.isDebugMode) {
                                logModerationActionResolution(botId, "ai_post_immediate", aiOverride, resolvedConfig)
                            }
                            val executionResult = handleBadPost(
                                config = config,
                                botId = botId,
                                gallType = targetKey.gallType,
                                gallId = targetKey.gallId,
                                postNumStr = targetKey.postNo,
                                postAuthor = targetInput.authorIdOrIp,
                                postNick = targetInput.nickname,
                                postDisplayAuthor = if (targetInput.authorIdOrIp.isNotBlank()) "${targetInput.nickname}(${targetInput.authorIdOrIp})" else targetInput.nickname,
                                postTitle = targetInput.title,
                                postDate = resolvedPostDate,
                                cookie = cookie,
                                pcPostDetailUrl = immediatePostDetailUrl,
                                tokenToUse = tokenToUse,
                                actionConfig = resolvedConfig,
                                isBlacklistedUserId = false,
                                isBlacklistedUserNick = false,
                                blockReasonPrefix = "AI 필터 차단",
                                notiType = "ai",
                                matchedVoiceIdPost = null,
                                matchedImageAlt = null,
                                matchedDcconToken = null,
                                aiDecision = decision.decision,
                                aiReviewReason = null,
                                suspiciousUrlInPost = null,
                                spamCodeMatchPost = null,
                                notifyIfEnabled = notifyIfEnabled,
                                debugDetail = decision.decision.reason,
                                saveSnapshotFn = {
                                    if (config.isDebugMode && botId.isNotEmpty()) {
                                        sendLog("[AI 배치][즉시집행 복구] 글 즉시집행 스냅샷 시도 / 글번호: ${decision.postNo}", botId)
                                    }
                                    saveSnapshotFromDocCommon(
                                        config = config,
                                        botId = botId,
                                        gallId = targetKey.gallId,
                                        postNumStr = targetKey.postNo,
                                        liveDoc = immediatePostDoc,
                                        comments = null,
                                        blockedCommentNo = null,
                                        blockedTs = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date()),
                                        pumResolution = matchingPumResolution(
                                            targetKey,
                                            postKey,
                                            resolvePumSourceForSnapshot(),
                                        ),
                                    )
                                },
                            )
                            if (!AiExecutionPolicy.shouldRetry(executionResult.success, executionResult.response)) {
                                aiPostPlans.removeAll { it.postKey == decision.postKey }
                                pendingAiPostPlans[botId] = aiPostPlans
                                resultCache.remove(decision.postKey)
                            } else if (config.isDebugMode && botId.isNotEmpty()) {
                                sendLog("[AI 배치][재시도] 글 즉시집행 실패로 계획과 결과 유지 / 글번호: ${decision.postNo}", botId)
                            }
                        }.onFailure {
                            if (it is SchedulePausedException) throw it
                            if (config.isDebugMode && botId.isNotEmpty()) {
                                sendLog("[AI 배치][즉시집행 복구] 글 즉시집행 실패 / 글번호: ${decision.postNo} / error=${it.message ?: "원인 불명"}", botId)
                            }
                        }
                    }

                    val immediateCommentExecutions = emptyList<AiFilterPostDecision>()
                    immediateCommentExecutions.forEach { postDecision ->
                        val targetInput = flushItems.firstOrNull { it.postKey == postDecision.postKey }?.postInput
                        if (targetInput == null) {
                            if (config.isDebugMode && botId.isNotEmpty()) {
                                sendLog("[AI 배치][즉시집행 복구] 댓글 즉시집행 입력 누락 / 글번호: ${postDecision.postNo}", botId)
                            }
                            return@forEach
                        }
                        postDecision.commentDecisions
                            .filter { it.decision.type == AiFilterDecisionType.BLOCK }
                            .forEach { commentDecision ->
                                val targetComment = targetInput.comments.firstOrNull { it.commentId == commentDecision.commentId }
                                if (targetComment == null) {
                                    if (config.isDebugMode && botId.isNotEmpty()) {
                                        sendLog("[AI 배치][즉시집행 복구] 댓글 즉시집행 대상 누락 / 글번호: ${postDecision.postNo} / comment=${commentDecision.commentId}", botId)
                                    }
                                    return@forEach
                                }
                                if (config.isDebugMode && botId.isNotEmpty()) {
                                    sendLog("[AI 배치][즉시집행 복구] 댓글 즉시집행 시작 / 글번호: ${postDecision.postNo} / comment=${commentDecision.commentId} / reason=${commentDecision.decision.reason} / confidence=${commentDecision.decision.confidence}", botId)
                                }
                                requireActiveScheduleForRequest(botId)
                                runCatching {
                                    val targetKey = postDecision.postKey
                                    val immediateCommentPostDetailUrl = if (targetKey.gallType == "M") {
                                        "https://gall.dcinside.com/mgallery/board/view/?id=${targetKey.gallId}&no=${targetKey.postNo}"
                                    } else {
                                        "https://gall.dcinside.com/mini/board/view/?id=${targetKey.gallId}&no=${targetKey.postNo}"
                                    }
                                    if (!isScheduleActiveNow(botId)) throw SchedulePausedException()
                                    val immediateCommentPostDoc = Jsoup.connect(immediateCommentPostDetailUrl)
                                        .userAgent(dcUserAgent)
                                        .header("Cookie", cookie)
                                        .gatedGet()
                                    val esnoToken = immediateCommentPostDoc.select("input[id=e_s_n_o]").attr("value")
                                    requireActiveScheduleForRequest(botId)
                                    val commentApiResponse = Jsoup.connect("https://gall.dcinside.com/board/comment/")
                                        .userAgent(dcUserAgent)
                                        .header("Cookie", cookie)
                                        .header("Referer", immediateCommentPostDetailUrl)
                                        .header("X-Requested-With", "XMLHttpRequest")
                                        .data("id", targetKey.gallId)
                                        .data("no", targetKey.postNo)
                                        .data("cmt_id", targetKey.gallId)
                                        .data("cmt_no", targetKey.postNo)
                                        .data("e_s_n_o", esnoToken)
                                        .data("comment_page", "1")
                                        .data("sort", "D")
                                        .data("_GALLTYPE_", targetKey.gallType)
                                        .ignoreContentType(true)
                                        .method(org.jsoup.Connection.Method.POST)
                                        .gatedExecute()
                                    val resolvedCommentDate = runCatching {
                                        val commentsJson = JSONObject(commentApiResponse.body()).optJSONArray("comments") ?: JSONArray()
                                        var date = ""
                                        for (i in 0 until commentsJson.length()) {
                                            val obj = commentsJson.optJSONObject(i) ?: continue
                                            if (obj.optString("no", "") == commentDecision.commentId) {
                                                date = normalizeCreationDate(obj.optString("reg_date", obj.optString("date", "")))
                                                break
                                            }
                                        }
                                        date
                                    }.getOrDefault("")
                                    val aiPrefs = getSharedPreferences("bot_prefs_$botId", Context.MODE_PRIVATE)
                                    val aiOverride = loadModerationActionOverride(aiPrefs, "ai")
                                    val baseConfig = resolveDefaultModerationActionConfig(config)
                                    val resolvedConfig = resolveModerationActionConfig(
                                        baseConfig = baseConfig,
                                        override = aiOverride,
                                        sourceLabel = "ai_override"
                                    )
                                    if (config.isDebugMode) {
                                        logModerationActionResolution(botId, "ai_comment_immediate", aiOverride, resolvedConfig)
                                    }
                                    val executionResult = handleBadComment(
                                        config = config,
                                        botId = botId,
                                        gallType = targetKey.gallType,
                                        gallId = targetKey.gallId,
                                        postNumStr = targetKey.postNo,
                                        commentNo = commentDecision.commentId,
                                        cmtDisplayAuthor = if (targetComment.authorIdOrIp.isNotBlank()) "${targetComment.nickname}(${targetComment.authorIdOrIp})" else targetComment.nickname,
                                        cmtNick = targetComment.nickname,
                                        commentMemo = targetComment.body,
                                        commentDate = resolvedCommentDate,
                                        cookie = cookie,
                                        pcPostDetailUrl = immediateCommentPostDetailUrl,
                                        tokenToUse = tokenToUse,
                                        actionConfig = resolvedConfig,
                                        isBlacklistedCmtUserId = false,
                                        isBlacklistedCmtUserNick = false,
                                        blockReasonPrefixCmt = "AI 댓글 차단",
                                        notiTypeCmt = "ai",
                                        matchedDcconToken = null,
                                        matchedVoiceIdComment = null,
                                        suspiciousUrlInComment = null,
                                        spamCodeMatchComment = null,
                                        notifyIfEnabled = notifyIfEnabled,
                                        debugDetail = commentDecision.decision.reason,
                                        saveSnapshotFn = {
                                            if (config.isDebugMode && botId.isNotEmpty()) {
                                                sendLog("[AI 배치][즉시집행 복구] 댓글 즉시집행 스냅샷 시도 / 글번호: ${postDecision.postNo} / comment=${commentDecision.commentId}", botId)
                                            }
                                            captureCommentBlockSnapshot(
                                                botId = botId,
                                                gallType = targetKey.gallType,
                                                gallId = targetKey.gallId,
                                                postNumStr = targetKey.postNo,
                                                commentNo = commentDecision.commentId,
                                                cookie = cookie,
                                                comments = targetInput.comments,
                                                pumResolution = matchingPumResolution(
                                                    targetKey,
                                                    postKey,
                                                    resolvePumSourceForSnapshot(),
                                                ),
                                            )
                                        }
                                    )
                                    if (!AiExecutionPolicy.shouldRetry(executionResult.success, executionResult.response)) {
                                        aiCommentPlans.removeAll { it.postKey == postDecision.postKey && it.commentNo == commentDecision.commentId }
                                        pendingAiCommentPlans[botId] = aiCommentPlans
                                        resultCache.computeIfPresent(postDecision.postKey) { _, result ->
                                            result.withoutComment(commentDecision.commentId)
                                        }
                                    } else if (config.isDebugMode && botId.isNotEmpty()) {
                                        sendLog("[AI 배치][재시도] 댓글 즉시집행 실패로 계획 유지 / 글번호: ${postDecision.postNo} / comment=${commentDecision.commentId}", botId)
                                    }
                                }.onFailure {
                                    if (it is SchedulePausedException) throw it
                                    if (config.isDebugMode && botId.isNotEmpty()) {
                                        sendLog("[AI 배치][즉시집행 복구] 댓글 즉시집행 실패 / 글번호: ${postDecision.postNo} / comment=${commentDecision.commentId} / error=${it.message ?: "원인 불명"}", botId)
                                    }
                                }
                            }
                    }

                    flushItems.forEach { flushedItem ->
                        val flushedDecision = resultCache[flushedItem.postKey] ?: return@forEach
                        if (botId.isNotEmpty() && config.isDebugMode && flushedItem.postKey != postKey) {
                            sendLog("[AI 배치][즉시집행 복구] 대기 결과 유지 / 글번호: ${flushedItem.postNo} / postDecision=${flushedDecision.decision.decision.type} / commentDecisions=${flushedDecision.decision.commentDecisions.size}", botId)
                        }
                    }

                    val batchResult = resultCache.remove(postKey)
                    val batchPostDecision = batchResult
                        ?.takeIf {
                            AiImmediateExecutionPolicy.shouldExecute(
                                result = it,
                                currentPostKey = postKey,
                                currentInput = currentAiPostInput,
                            )
                        }
                        ?.decision
                    if (batchPostDecision != null) {
                        consumedAiBatchResult = batchResult
                        val application = applyAiPostDecision(batchPostDecision)
                        aiDecision = application.decision
                        application.reviewReason?.let { aiReviewReason = it }
                        application.blockReasonPrefix?.let { blockReasonPrefix = it }
                        application.notificationType?.let { notiType = it }
                    }
                    if (batchPostDecision != null && config.isDebugMode && botId.isNotEmpty()) {
                        sendLog("[AI 결과][게시글] 번호: $postNumStr / decision=${batchPostDecision.decision.type} / reason=${batchPostDecision.decision.reason} / category=${batchPostDecision.decision.category} / confidence=${batchPostDecision.decision.confidence}", botId)
                        batchPostDecision.commentDecisions.forEach { commentDecision ->
                            sendLog("[AI 결과][댓글] 글번호: $postNumStr / comment=${commentDecision.commentId} / decision=${commentDecision.decision.type} / reason=${commentDecision.decision.reason} / category=${commentDecision.decision.category} / confidence=${commentDecision.decision.confidence}", botId)
                        }
                    }

                    if (config.isDebugMode && botId.isNotEmpty()) {
                        val postBlockCount = aiBatchEvaluation.postDecisions.count { it.decision.type == AiFilterDecisionType.BLOCK }
                        val postReviewCount = aiBatchEvaluation.postDecisions.count { it.decision.type == AiFilterDecisionType.REVIEW }
                        val commentBlockCount = aiBatchEvaluation.postDecisions.sumOf { decision -> decision.commentDecisions.count { it.decision.type == AiFilterDecisionType.BLOCK } }
                        val commentReviewCount = aiBatchEvaluation.postDecisions.sumOf { decision -> decision.commentDecisions.count { it.decision.type == AiFilterDecisionType.REVIEW } }
                        val currentPostAiCommentPlans = aiCommentPlans.filter { it.postKey == postKey }
                        sendLog("[AI 배치] 검사 완료 / 묶음 ${flushItems.size}건 / post(block=${postBlockCount}, review=${postReviewCount}) / comment(block=${commentBlockCount}, review=${commentReviewCount}) / 글 AI 차단 후보 ${aiPostPlans.size}건 / 현재 글 댓글 AI 차단 후보 ${currentPostAiCommentPlans.size}건", botId)
                    }
                }
            }.onFailure {
                if (botId.isNotEmpty()) {
                    val msg = it.message ?: "원인 불명"
                    sendLog("[AI 배치] 댓글 검사 실패: $msg", botId)
                    if (msg.contains("HTTP 503") || msg.contains("HTTP 429") || msg.contains("HTTP 500") || msg.contains("HTTP 502") || msg.contains("HTTP 504")) {
                        sendLog("[AI 배치] 일시적 서버 오류로 판단되어 다음 사이클에서 재시도합니다.", botId)
                    }
                }
            }
        }

        var dbBlockReason: String? = null
        var dbSnapshotPath: String? = null
        var isPostBlocked = false
        var moderationFailed = false
        var deletedCommentCount = 0

        val aiPostExecutionPlan = if (shouldRunAiStage) {
            aiPostPlans.firstOrNull { it.postKey == postKey }
        } else {
            null
        }
        if (aiPostExecutionPlan != null) {
            aiPostPlans.remove(aiPostExecutionPlan)
            aiPostPlanKeys.remove(aiPostExecutionPlan.postKey)
            if (config.isDebugMode && botId.isNotEmpty()) {
                sendLog("[AI 배치][사이클후처리] 글 실행계획 소비 / 글번호: ${aiPostExecutionPlan.postNo} / reason=${aiPostExecutionPlan.reason}", botId)
            }
        }
        if (postAnalysis.action != PostModerationAction.BLOCK_EXECUTE) {
            when {
                aiPostExecutionPlan != null -> {
                    isPostBlocked = true
                    blockReasonPrefix = "AI 필터 차단"
                    notiType = "ai"
                    if (aiDecision == null) {
                        aiDecision = AiFilterDecision(
                            type = AiFilterDecisionType.BLOCK,
                            reason = aiPostExecutionPlan.reason,
                            category = aiPostExecutionPlan.category,
                            confidence = aiPostExecutionPlan.confidence,
                            rawJson = ""
                        )
                    }
                }
                aiDecision?.type == AiFilterDecisionType.BLOCK -> {
                    isPostBlocked = true
                    blockReasonPrefix = "AI 필터 차단"
                    notiType = "ai"
                }
                aiDecision?.type == AiFilterDecisionType.REVIEW -> {
                    if (aiReviewReason.isNullOrBlank()) aiReviewReason = aiDecision?.reason
                    if (blockReasonPrefix.isNullOrBlank()) blockReasonPrefix = "AI 필터 검토 필요"
                    if (notiType.isNullOrBlank()) notiType = "ai"
                }
            }
        }

        fun saveSnapshotFromDoc(doc: org.jsoup.nodes.Document, comments: org.json.JSONArray? = null, blockedCommentNo: String? = null, blockedTs: String? = null): String? {
            val snapshotStartedAt = System.currentTimeMillis()
            val result = saveSnapshotFromDocCommon(
                config = config,
                botId = botId,
                gallId = gallId,
                postNumStr = postNumStr,
                liveDoc = doc,
                comments = comments,
                blockedCommentNo = blockedCommentNo,
                blockedTs = blockedTs,
                existingSnapshotPath = if (blockedTs == null) {
                    GlobalBotState.getSavedPost(config.scanScopeId, gallType, gallId, postNumStr)?.snapshotPath
                } else {
                    null
                },
                pumResolution = resolvePumSourceForSnapshot(),
            )
            if (config.isDebugMode && SnapshotLogPolicy.shouldLogPerformance(blockedTs, blockedCommentNo)) {
                sendLog("[디버그][성능] 스냅샷 저장 / 글번호: $postNumStr / ${System.currentTimeMillis() - snapshotStartedAt}ms", botId)
            }
            return result
        }

        fun fetchLatestCommentsArray(): org.json.JSONArray? {
            return runCatching {
                if (!isScheduleActiveNow(botId)) throw SchedulePausedException()
                val latestResponse = Jsoup.connect("https://gall.dcinside.com/board/comment/")
                    .userAgent("Mozilla/5.0")
                    .header("Cookie", cookie)
                    .header("Referer", pcPostDetailUrl)
                    .header("X-Requested-With", "XMLHttpRequest")
                    .data("id", gallId)
                    .data("no", postNumStr)
                    .data("cmt_id", gallId)
                    .data("cmt_no", postNumStr)
                    .data("e_s_n_o", esnoToken)
                    .data("comment_page", "1")
                    .data("sort", "D")
                    .data("_GALLTYPE_", gallType)
                    .ignoreContentType(true)
                    .method(org.jsoup.Connection.Method.POST)
                    .gatedExecute()
                filterDcUserComments(
                    org.json.JSONObject(latestResponse.body()).optJSONArray("comments"),
                    botId = botId,
                    debugMode = config.isDebugMode,
                    contextLabel = "최신 댓글 스냅샷 재조회"
                )
            }.onFailure {
                if (it is SchedulePausedException) throw it
                sendLog("[스냅샷][전체] 최신 댓글 재조회 실패: ${it.javaClass.simpleName} / ${it.message ?: "원인 불명"}", botId)
            }.getOrNull()
        }

        if (config.isExpertMode && config.isSnapshotAll) {
            if (GlobalBotState.tryLockGeneralSnapshot(config.scanScopeId, botId, gallType, gallId, postNumStr)) {
                try {
                    val generalSnapshotPath = saveSnapshotFromDoc(postDoc, commentsArray)
                    if (!generalSnapshotPath.isNullOrBlank()) {
                        dbSnapshotPath = generalSnapshotPath
                        GlobalBotState.updateSnapshotPath(
                            config.scanScopeId, gallType, gallId, postNumStr, generalSnapshotPath,
                        )
                        sendLog("[스냅샷][전체] 저장 완료: $generalSnapshotPath", botId)
                    } else {
                        sendLog("[스냅샷][전체] 저장 실패 또는 경로 없음", botId)
                    }
                } finally {
                    GlobalBotState.unlockGeneralSnapshot(config.scanScopeId, botId, gallType, gallId, postNumStr)
                }
            }
        }

        val moderationWinner = ModerationWinnerPolicy.decide(
            localOrigin = pumDecision.origin,
            aiOutcome = when (aiDecision?.type) {
                AiFilterDecisionType.BLOCK -> AiStageOutcome.BLOCK
                AiFilterDecisionType.ALLOW, AiFilterDecisionType.REVIEW -> AiStageOutcome.ALLOW
                null -> if (shouldRunAiStage) AiStageOutcome.ERROR else AiStageOutcome.SKIPPED
            },
        )
        val baseActionConfig = resolveDefaultModerationActionConfig(config)
        val repeatActionConfig = repeatMatch?.let { resolveRepeatSpamActionConfig(baseActionConfig, botPrefs, it.reason, it.kind) }
        val repeatAction = repeatMatch.takeIf {
            shouldApplyRepeatSpamAction(it != null, repeatActionConfig?.mode == ModerationActionMode.HOLD, moderationWinner != ModerationWinner.ALLOW)
        }
        if (repeatAction != null || moderationWinner != ModerationWinner.ALLOW) {
            if (config.isDebugMode && !postAnalysis.debugDetail.isNullOrBlank()) {
                sendLog("[디버그][게시글 차단 상세] 번호: $postNumStr / ${postAnalysis.debugDetail}", botId)
            }
            val actionPrefix = PumRuntimeRouting.actionPrefix(moderationWinner, runtimeRoute)
            val routedActionConfig = if (repeatAction != null) checkNotNull(repeatActionConfig) else actionPrefix?.let { prefix ->
                resolveModerationActionConfig(
                    baseConfig = baseActionConfig,
                    override = getActionOverride(prefix),
                    sourceLabel = "${prefix}_override",
                )
            } ?: baseActionConfig

            val postBlockResult = handleBadPost(
                config = config,
                botId = botId,
                gallType = gallType,
                gallId = gallId,
                postNumStr = postNumStr,
                postAuthor = postAuthor,
                postNick = postNick,
                postDisplayAuthor = postDisplayAuthor,
                postTitle = text,
                postDate = postDate,
                cookie = cookie,
                pcPostDetailUrl = pcPostDetailUrl,
                tokenToUse = tokenToUse,
                actionConfig = routedActionConfig,
                isBlacklistedUserId = repeatAction == null && isBlacklistedUserId,
                isBlacklistedUserNick = repeatAction == null && isBlacklistedUserNick,
                blockReasonPrefix = repeatAction?.label ?: blockReasonPrefix,
                notiType = if (repeatAction != null) "spam" else notiType,
                matchedVoiceIdPost = matchedVoiceIdPost,
                matchedImageAlt = matchedImageAlt,
                matchedDcconToken = postAnalysis.matchedDcconToken,
                aiDecision = aiDecision.takeIf { repeatAction == null && moderationWinner == ModerationWinner.AI },
                aiReviewReason = aiReviewReason.takeIf { repeatAction == null && moderationWinner == ModerationWinner.AI },
                suspiciousUrlInPost = suspiciousUrlInPost,
                spamCodeMatchPost = spamCodeMatchPost,
                notifyIfEnabled = notifyIfEnabled,
                debugDetail = repeatAction?.reason ?: postAnalysis.debugDetail,
                beforeAction = if (repeatAction == null) null else ({
                    repeatSpamPolicyRevision(snapshotScanPreferences(getSharedPreferences("bot_prefs_$botId", MODE_PRIVATE))) == config.repeatSpamRevision &&
                        repeatTracker?.canAct(postKey, System.currentTimeMillis(), repeatAction.kind) == true
                }),
                saveSnapshotFn = {
                    val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    saveSnapshotFromDoc(postDoc, commentsArray, blockedTs = ts)
                }
            )

            if (repeatMatch != null && postBlockResult.success &&
                (isModerationActionSuccess(postBlockResult.response) || postBlockResult.response.contains("duplicate_hold"))) {
                repeatTracker?.complete(postKey, repeatMatch.kind, allKinds = routedActionConfig.mode != ModerationActionMode.HOLD)
                if (repeatAction != null) sendLog("[도배 방지] ${when (routedActionConfig.mode) { ModerationActionMode.HOLD -> "감지 기록(보류)"; ModerationActionMode.DELETE_ONLY -> "삭제"; ModerationActionMode.BLOCK -> "차단" }} 완료 / ${repeatAction.reason}", botId)
            }

            if (!AiExecutionPolicy.shouldRetry(postBlockResult.success, postBlockResult.response)) {
                if (postBlockResult.mode != ModerationActionMode.HOLD) {
                    isPostBlocked = true
                }
                dbBlockReason = postBlockResult.blockReason
            } else {
                moderationFailed = true
                if (aiPostExecutionPlan != null) {
                    consumedAiBatchResult?.let { result ->
                        aiBatchResults.getOrPut(botId) { ConcurrentHashMap() }[postKey] = result
                    }
                }
                if (aiPostExecutionPlan != null && aiPostPlans.none { it.postKey == aiPostExecutionPlan.postKey }) {
                    aiPostPlans.add(aiPostExecutionPlan)
                    aiPostPlanKeys.add(aiPostExecutionPlan.postKey)
                    if (config.isDebugMode && botId.isNotEmpty()) {
                        sendLog("[AI 배치][재시도] 글 차단 실패로 실행계획 복원 / 글번호: ${aiPostExecutionPlan.postNo}", botId)
                    }
                }
            }
        } else if (postAnalysis.action == PostModerationAction.REVIEW_ONLY || aiDecision?.type == AiFilterDecisionType.REVIEW) {
            val reviewReason = formatAiBlockReason(aiReviewReason ?: postAnalysis.reviewReason ?: postAnalysis.aiReviewReason ?: "AI 검토 필요")
            sendLog("[AI 검토] 번호: $postNumStr / $reviewReason", botId)
            if (config.isNotiMaster) {
                sendBlockNotification(botId, botName = botId, title = "AI 검토 필요", message = "글 번호 $postNumStr / $reviewReason")
            }
            GlobalBotState.saveBlockHistory(
                actorBotId = botId,
                    scopeId = config.scanScopeId,
                gallType = gallType,
                gallId = gallId,
                postNum = postNumStr,
                targetType = "POST_REVIEW",
                targetNo = postNumStr,
                targetAuthor = postDisplayAuthor,
                targetContent = text,
                blockReason = reviewReason,
                snapshotPath = null,
                creationDate = postDate
            )
        } else {
            var badCommentCount = 0

            if (commentsArray != null) {
                for (i in 0 until commentsArray.length()) {
                    val commentObj = commentsArray.getJSONObject(i)
                    val commentMemo = commentObj.optString("memo", "")
                    val commentNo = commentObj.optString("no", "")
                    val cmtUid = commentObj.optString("user_id", "")
                    val cmtIp = commentObj.optString("ip", "")
                    val cmtNick = commentObj.optString("name", "")
                    val cmtAuthor = cmtUid.ifEmpty { cmtIp }
                    val cmtDisplayAuthor = if (cmtAuthor.isNotEmpty()) "$cmtNick($cmtAuthor)" else cmtNick
                    val rawCommentDate = commentObj.optString("reg_date", commentObj.optString("date", ""))
                    val commentDate = normalizeCreationDate(rawCommentDate)

                    val commentAnalysis = analyzeComment(
                        config = config,
                        botId = botId,
                        cmtAuthor = cmtAuthor,
                        cmtNick = cmtNick,
                        cmtUid = cmtUid,
                        cmtGallogIconHtml = commentObj.optString("gallog_icon", ""),
                        commentMemo = commentMemo,
                        gallogCache = gallogCache,
                        tokenToUse = tokenToUse,
                        cookie = cookie
                    )
                    if (config.isDebugMode) {
                        if (commentAnalysis.isBadComment) {
                            sendLog("[디버그][댓글] 작성자: $cmtDisplayAuthor / 분석 결과: 차단 대상 → ${commentAnalysis.debugDetail}", botId)
                        } else {
                            sendLog("[디버그][댓글] 작성자: $cmtDisplayAuthor / 분석 결과: 정상${if (commentAnalysis.isWhitelistedUser) " (화이트리스트 통과)" else ""}", botId)
                        }
                    }

                    val aiCommentPlan = aiCommentPlans.firstOrNull { it.postKey == postKey && it.commentNo == commentNo }
                    if (aiCommentPlan != null) {
                        aiCommentPlans.remove(aiCommentPlan)
                        aiCommentPlanKeys.remove(aiCommentPlan.postKey to aiCommentPlan.commentNo)
                        if (config.isDebugMode && botId.isNotEmpty()) {
                            sendLog("[AI 배치][사이클후처리] 댓글 실행계획 소비 / 글번호: ${aiCommentPlan.postNo} / comment=${aiCommentPlan.commentNo} / reason=${aiCommentPlan.reason}", botId)
                        }
                    }
                    // A queued AI decision is consumed above. The current author's protection
                    // still applies if the decision came from an earlier inspection.
                    if (commentAnalysis.isWhitelistedUser) {
                        if (aiCommentPlan != null) {
                            consumedAiBatchResult = consumedAiBatchResult?.withoutComment(commentNo)
                            aiBatchResults[botId]?.computeIfPresent(postKey) { _, result -> result.withoutComment(commentNo) }
                        }
                        continue
                    }
                    val isBlacklistedCmtUserId = commentAnalysis.isBlacklistedUserId
                    val isBlacklistedCmtUserNick = commentAnalysis.isBlacklistedUserNick
                    val matchedVoiceIdComment = commentAnalysis.matchedVoiceIdComment
                    val suspiciousUrlInComment = commentAnalysis.suspiciousUrlInComment
                    val spamCodeMatchComment = commentAnalysis.spamCodeMatchComment
                    val blockReasonPrefixCmt = aiCommentPlan?.let { "AI 댓글 차단" } ?: commentAnalysis.blockReasonPrefix
                    val notiTypeCmt = aiCommentPlan?.let { "ai" } ?: commentAnalysis.notiType

                    if (commentAnalysis.isBadComment || aiCommentPlan != null) {
                        if (config.isDebugMode && aiCommentPlan != null) {
                            sendLog("[AI 댓글 실행후보] 글번호: $postNumStr / comment=$commentNo / reason=${aiCommentPlan.reason} / category=${aiCommentPlan.category} / confidence=${aiCommentPlan.confidence}", botId)
                        }
                        if (config.isDebugMode) {
                            val detail = aiCommentPlan?.let { "AI BLOCK (${it.category}/${it.confidence}) ${it.reason}" } ?: commentAnalysis.debugDetail
                            if (!detail.isNullOrBlank()) {
                                sendLog(
                                    "[디버그][댓글 차단 상세] 번호: $postNumStr / 작성자: $cmtDisplayAuthor / $detail",
                                    botId
                                )
                            }
                        }

                        val commentBlockResult = handleBadComment(
                            config = config,
                            botId = botId,
                            gallType = gallType,
                            gallId = gallId,
                            postNumStr = postNumStr,
                            commentNo = commentNo,
                            cmtDisplayAuthor = cmtDisplayAuthor,
                            cmtNick = cmtNick,
                            commentMemo = commentMemo,
                            commentDate = commentDate,
                            cookie = cookie,
                            pcPostDetailUrl = pcPostDetailUrl,
                            tokenToUse = tokenToUse,
                            actionConfig = when {
                                aiCommentPlan != null -> {
                                    val aiPrefs = getSharedPreferences("bot_prefs_$botId", Context.MODE_PRIVATE)
                                    val aiOverride = loadModerationActionOverride(aiPrefs, "ai")
                                    val baseConfig = resolveDefaultModerationActionConfig(config)
                                    val resolvedConfig = resolveModerationActionConfig(
                                        baseConfig = baseConfig,
                                        override = aiOverride,
                                        sourceLabel = "ai_override"
                                    )
                                    if (config.isDebugMode) {
                                        val aiDeleteOnlyRaw = if (aiPrefs.contains("ai_delete_only_mode")) aiPrefs.getBoolean("ai_delete_only_mode", false).toString() else "<missing>"
                                        val aiDurationRaw = if (aiPrefs.contains("ai_block_duration_hours")) aiPrefs.getInt("ai_block_duration_hours", -1).toString() else "<missing>"
                                        val aiDeletePostRaw = if (aiPrefs.contains("ai_delete_post_on_block")) aiPrefs.getBoolean("ai_delete_post_on_block", false).toString() else "<missing>"
                                        val aiReasonRaw = aiPrefs.getString("ai_block_reason_text", null) ?: "<null>"
                                        sendLog(
                                            "[디버그][AI설정읽기] ai_comment / botId=$botId / enabledRaw=${aiPrefs.getBoolean("ai_use_custom_action_config", false)} / deleteOnlyRaw=$aiDeleteOnlyRaw / durationRaw=$aiDurationRaw / deletePostRaw=$aiDeletePostRaw / reasonRaw=$aiReasonRaw / base=${baseConfig.sourceLabel}:${baseConfig.mode.name}:${baseConfig.blockDurationHours}:${baseConfig.deletePostOnBlock}:${baseConfig.blockReasonText}",
                                            botId
                                        )
                                        logModerationActionResolution(botId, "ai_comment", aiOverride, resolvedConfig)
                                    }
                                    resolvedConfig
                                }
                                else -> when (commentAnalysis.filterSource) {
                                ModerationFilterSource.KEYWORD -> resolveModerationActionConfig(
                                    baseConfig = resolveDefaultModerationActionConfig(config),
                                    override = getActionOverride("keyword"),
                                    sourceLabel = "keyword_override"
                                )
                                ModerationFilterSource.USER -> resolveModerationActionConfig(
                                    baseConfig = resolveDefaultModerationActionConfig(config),
                                    override = getActionOverride("user"),
                                    sourceLabel = "user_override"
                                )
                                ModerationFilterSource.NICKNAME -> resolveModerationActionConfig(
                                    baseConfig = resolveDefaultModerationActionConfig(config),
                                    override = getActionOverride("nickname"),
                                    sourceLabel = "nickname_override"
                                )
                                ModerationFilterSource.URL -> resolveModerationActionConfig(
                                    baseConfig = resolveDefaultModerationActionConfig(config),
                                    override = getActionOverride("url"),
                                    sourceLabel = "url_override"
                                )
                                ModerationFilterSource.VOICE -> resolveModerationActionConfig(
                                    baseConfig = resolveDefaultModerationActionConfig(config),
                                    override = getActionOverride("voice"),
                                    sourceLabel = "voice_override"
                                )
                                ModerationFilterSource.IMAGE -> resolveModerationActionConfig(
                                    baseConfig = resolveDefaultModerationActionConfig(config),
                                    override = getActionOverride("image"),
                                    sourceLabel = "image_override"
                                )
                                ModerationFilterSource.DCCON -> resolveModerationActionConfig(
                                    baseConfig = resolveDefaultModerationActionConfig(config),
                                    override = getActionOverride("dccon"),
                                    sourceLabel = "dccon_override"
                                )
                                ModerationFilterSource.SPAM -> resolveModerationActionConfig(
                                    baseConfig = resolveDefaultModerationActionConfig(config),
                                    override = getActionOverride("spam"),
                                    sourceLabel = "spam_override"
                                )
                                ModerationFilterSource.YUDONG -> resolveModerationActionConfig(
                                    baseConfig = resolveDefaultModerationActionConfig(config),
                                    override = getActionOverride("yudong"),
                                    sourceLabel = "yudong_override"
                                )
                                ModerationFilterSource.KKANG -> resolveModerationActionConfig(
                                    baseConfig = resolveDefaultModerationActionConfig(config),
                                    override = getActionOverride("kkang"),
                                    sourceLabel = "kkang_override"
                                )
                                ModerationFilterSource.OVERSEAS_IP -> resolveModerationActionConfig(
                                    baseConfig = resolveDefaultModerationActionConfig(config),
                                    override = getActionOverride("overseas_ip"),
                                    sourceLabel = "overseas_ip_override"
                                )
                                else -> resolveDefaultModerationActionConfig(config)
                            }
                            },
                            isBlacklistedCmtUserId = isBlacklistedCmtUserId,
                            isBlacklistedCmtUserNick = isBlacklistedCmtUserNick,
                            blockReasonPrefixCmt = blockReasonPrefixCmt,
                            notiTypeCmt = notiTypeCmt,
                            matchedDcconToken = commentAnalysis.matchedDcconToken,
                            matchedVoiceIdComment = matchedVoiceIdComment,
                            suspiciousUrlInComment = suspiciousUrlInComment,
                            spamCodeMatchComment = spamCodeMatchComment,
                            notifyIfEnabled = notifyIfEnabled,
                            debugDetail = aiCommentPlan?.reason ?: commentAnalysis.debugDetail,
                            saveSnapshotFn = {
                                val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                                saveSnapshotFromDoc(postDoc, commentsArray, blockedCommentNo = commentNo, blockedTs = ts)
                            }
                        )

                        if (!AiExecutionPolicy.shouldRetry(commentBlockResult.success, commentBlockResult.response)) {
                            if (aiCommentPlan != null) {
                                consumedAiBatchResult = consumedAiBatchResult?.withoutComment(aiCommentPlan.commentNo)
                                consumedAiBatchResult?.let { prunedResult ->
                                    aiBatchResults[botId]?.computeIfPresent(postKey) { _, _ -> prunedResult }
                                }
                            }
                            dbBlockReason = commentBlockResult.blockReason
                            if (commentBlockResult.mode != ModerationActionMode.HOLD) {
                                isPostBlocked = true
                                badCommentCount++
                            }
                            if (commentBlockResult.deletesTarget) {
                                deletedCommentCount++
                            }
                        } else {
                            moderationFailed = true
                            if (aiCommentPlan != null) {
                                consumedAiBatchResult?.let { result ->
                                    aiBatchResults.getOrPut(botId) { ConcurrentHashMap() }[postKey] = result
                                }
                            }
                            if (aiCommentPlan != null && aiCommentPlans.none { it.postKey == aiCommentPlan.postKey && it.commentNo == aiCommentPlan.commentNo }) {
                                aiCommentPlans.add(aiCommentPlan)
                                aiCommentPlanKeys.add(aiCommentPlan.postKey to aiCommentPlan.commentNo)
                                if (config.isDebugMode && botId.isNotEmpty()) {
                                    sendLog("[AI 배치][재시도] 댓글 차단 실패로 실행계획 복원 / 글번호: ${aiCommentPlan.postNo} / comment=${aiCommentPlan.commentNo}", botId)
                                }
                            }
                        }
                    }
                }
            }

            if (badCommentCount > 0) {
                if (delChk == "1") {
                    sendLog("악플 ${badCommentCount}개 삭제 및 차단 완료!", botId)
                } else {
                    sendLog("악플 ${badCommentCount}개 차단 완료!", botId)
                }
            }
        }

        if (moderationFailed) {
            if (config.isDebugMode) {
                sendLog("[디버그][재시도] 차단/삭제 실패가 있어 DB 검사 완료 상태를 갱신하지 않음 / 글번호: $postNumStr", botId)
            }
            return false
        }

        val automationMoveCompleted = automationRunner(botId, cookie).maybeMove(
            postKey, legacyPostText,
            postAnalysis.isWhitelistedUser || config.userWhitelist.contains(postAuthor) || config.nicknameWhitelist.contains(postNick),
            config.blockExemptPostNumbers.contains(postNumStr),
            isPostBlocked || postAnalysis.action != PostModerationAction.ALLOW || aiPostPlans.any { it.postKey == postKey } || aiReviewReason != null,
        )
        if (!automationMoveCompleted) return false
        val adjustedCommentCount = (currentCommentCount - deletedCommentCount).coerceAtLeast(0)
        if (deletedCommentCount > 0 && config.isExpertMode && config.isSnapshotAll) {
            val latestCommentsArray = fetchLatestCommentsArray()
            if (GlobalBotState.tryLockGeneralSnapshot(config.scanScopeId, botId, gallType, gallId, postNumStr)) {
                try {
                    val refreshedSnapshotPath = saveSnapshotFromDoc(postDoc, latestCommentsArray ?: org.json.JSONArray())
                    if (!refreshedSnapshotPath.isNullOrBlank()) {
                        dbSnapshotPath = refreshedSnapshotPath
                        sendLog("[스냅샷][전체] 댓글 삭제 반영 저장 완료: $refreshedSnapshotPath", botId)
                    } else {
                        sendLog("[스냅샷][전체] 댓글 삭제 반영 저장 실패 또는 경로 없음", botId)
                    }
                } finally {
                    GlobalBotState.unlockGeneralSnapshot(config.scanScopeId, botId, gallType, gallId, postNumStr)
                }
            }
        }

        GlobalBotState.savePost(
                scopeId = config.scanScopeId,
            gallType = gallType,
            gallId = gallId,
            postNum = postNumStr,
            commentCount = adjustedCommentCount,
            title = text,
            author = postDisplayAuthor,
            isBlocked = isPostBlocked,
            blockReason = dbBlockReason,
            snapshotPath = dbSnapshotPath,
            creationDate = postDate
        )
        if (config.isDebugMode) {
            sendLog("[디버그][성능] 게시글 처리 전체 / 글번호: $postNumStr / ${System.currentTimeMillis() - postProcessStartedAt}ms", botId)
        }
        val keepKkangDcMediaActivationPending = shouldKeepKkangDcMediaActivationPending(
            activationRecheckPending = config.kkangDcMediaActivationRecheckPending,
            hasDcMediaListMarker = hasDcMovie,
            kkangEvaluationComplete = outerAnalysis.kkangEvaluationComplete,
            moderationActionTaken = postAnalysis.action != PostModerationAction.ALLOW || isPostBlocked,
        )
        if (keepKkangDcMediaActivationPending && config.isDebugMode) {
            sendLog("[디버그][깡계 디시 동영상][재시도] 갤로그 판정 실패로 활성화 재검사를 다음 사이클에 유지 / 글번호: $postNumStr", botId)
        }
        return !keepKkangDcMediaActivationPending
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        ProcessExitDiagnostics.recordLifecycleEvent(this, "task_removed")
        if (hasRestorableBots(this)) {
            scheduleAutoRestart()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        ProcessExitDiagnostics.recordLifecycleEvent(this, "service_destroyed")
        serviceCreated = false
        if (currentInstance === this) {
            currentInstance = null
        }
        runLoopEnteredJobs.clear()
        super.onDestroy()
        serviceScope.cancel()

        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }

        if (hasRestorableBots(this)) {
            scheduleAutoRestart()
        } else {
            cancelAutoRestart()
        }
    }

    private fun buildSpamCodeRegex(config: BotConfig): Regex? {
        if (!config.isSpamCodeFilterMode || config.spamCodeLength <= 0) {
            return null
        }

        val codeChar = "[A-Z0-9]"
        val digitChar = "[0-9]"
        val separator = "[^a-zA-Z0-9가-힣]*"
        val excludeAllDigits =
            "(?!(?:$digitChar$separator){${config.spamCodeLength - 1}}$digitChar(?![a-zA-Z0-9]))"

        return Regex(
            "(?<![a-zA-Z0-9])$excludeAllDigits(?:$codeChar$separator){${config.spamCodeLength - 1}}$codeChar(?![a-zA-Z0-9])"
        )
    }

    private fun visibleIpv4Prefix(authorIdOrIp: String): String? {
        val parts = authorIdOrIp.trim().split('.')
        if (parts.size < 2) return null
        val first = parts[0].toIntOrNull() ?: return null
        val second = parts[1].toIntOrNull() ?: return null
        if (first !in 0..255 || second !in 0..255) return null
        return "$first.$second"
    }

    private fun isOverseasVisibleIpv4(authorIdOrIp: String): Boolean {
        val prefix = visibleIpv4Prefix(authorIdOrIp) ?: return false
        return !KoreanIpv4Prefixes.prefixes.contains(prefix)
    }

    private fun evaluateUserFilter(
        config: BotConfig,
        author: String,
        nick: String
    ): UserFilterResult {
        val isWhitelistedUser =
            (config.isUserFilterMode && config.userWhitelist.contains(author)) ||
                    (config.isNicknameFilterMode && config.nicknameWhitelist.contains(nick))

        if (isWhitelistedUser) return UserFilterResult(false, false, null, true)

        val isBlacklistedUserId = config.isUserFilterMode && config.userBlacklist.contains(author)
        val isBlacklistedUserNick =
            config.isNicknameFilterMode &&
                    ModerationTextRules.isExactNicknameBlacklisted(nick, config.nicknameBlacklist)

        val nicknameBypassMatch =
            if (config.isNicknameFilterMode) {
                ModerationTextRules.findNicknameBypassMatch(
                    nickname = nick,
                    blockedNicknames = config.nicknameBypassBlacklist,
                    whitelistedNicknames = config.nicknameWhitelist
                )
            } else {
                null
            }

        return UserFilterResult(
            isBlacklistedUserId = isBlacklistedUserId,
            isBlacklistedUserNick = isBlacklistedUserNick,
            nicknameBypassMatch = nicknameBypassMatch,
            isWhitelistedUser = isWhitelistedUser
        )
    }

    private fun isDcconElement(element: org.jsoup.nodes.Element): Boolean {
        val src = element.attr("src")
        return element.hasClass("written_dccon") ||
                src.contains("dccon.php", ignoreCase = true) ||
                element.hasAttr("conalt") ||
                element.hasAttr("data-dcconoverstatus")
    }

    private fun extractNonDcconImageAltsFromPost(postDoc: org.jsoup.nodes.Document): List<String> {
        return postDoc.select(".write_div img")
            .filterNot { isDcconElement(it) }
            .mapNotNull { it.attr("alt") }
            .filter { it.isNotBlank() }
    }

    private fun extractVisibleTextFromHtmlFragment(rawHtml: String): String {
        if (rawHtml.isBlank()) return ""
        return Jsoup.parseBodyFragment(rawHtml).body().text()
    }

    private fun getGallogStats(
        userId: String,
        gallogCache: MutableMap<String, Pair<Int, Int>>,
        tokenToUse: String,
        cookie: String,
        logTag: String,
        botId: String = "",
        isDebugMode: Boolean = false
    ): GallogStats {
        if (userId.isBlank()) {
            return GallogStats(postCount = 0, commentCount = 0)
        }

        gallogCache[userId]?.let { cached ->
            if (isDebugMode && botId.isNotEmpty()) {
                sendLog("[디버그][갤로그] userId: $userId / 캐시 결과 사용 → 글: ${cached.first}, 댓글: ${cached.second}", botId)
            }
            return GallogStats(
                postCount = cached.first,
                commentCount = cached.second
            )
        }

        return try {
            if (!isScheduleActiveNow(botId)) throw SchedulePausedException()
            val res = Jsoup.connect("https://gall.dcinside.com/api/gallog_user_layer/gallog_content_reple/")
                .userAgent("Mozilla/5.0")
                .header("Cookie", cookie)
                .header("X-Requested-With", "XMLHttpRequest")
                .data("ci_t", tokenToUse)
                .data("user_id", userId)
                .method(org.jsoup.Connection.Method.POST)
                .ignoreContentType(true)
                .gatedExecute()

            val counts = parseGallogCounts(res.body())
            if (counts == null) {
                if (isDebugMode && botId.isNotEmpty()) {
                    sendLog("[디버그][갤로그] userId: $userId / API 응답 형식 오류 → 다음 검사에서 재시도", botId)
                }
                GallogStats(postCount = 100, commentCount = 100, lookupSucceeded = false)
            } else {
                val (postCount, commentCount) = counts
                gallogCache[userId] = counts

                if (isDebugMode && botId.isNotEmpty()) {
                    sendLog("[디버그][갤로그] userId: $userId / API 결과 → 글: $postCount, 댓글: $commentCount", botId)
                }

                GallogStats(
                    postCount = postCount,
                    commentCount = commentCount
                )
            }
        } catch (paused: SchedulePausedException) {
            throw paused
        } catch (e: Exception) {
            if (e is CancellationException || e is SchedulePausedException) throw e
            Log.e("BotService", logTag, e)
            GallogStats(postCount = 100, commentCount = 100, lookupSucceeded = false)
        }
    }

    private fun randomDelay(minMs: Long, maxMs: Long): Long {
        return if (minMs < maxMs) {
            Random.nextLong(minMs, maxMs)
        } else {
            minMs
        }
    }
    private fun normalizeCreationDate(raw: String): String {
        val value = raw.trim()
        if (value.isBlank()) return ""

        val fullDashPattern = Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}""")
        if (fullDashPattern.matches(value)) return value

        val mdDotPattern = Regex("""(\d{2})\.(\d{2}) (\d{2}:\d{2}:\d{2})""")
        val mdMatch = mdDotPattern.matchEntire(value)
        if (mdMatch != null) {
            val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())
            val month = mdMatch.groupValues[1]
            val day = mdMatch.groupValues[2]
            val time = mdMatch.groupValues[3]
            return "$year-$month-$day $time"
        }

        val ymdDotPattern = Regex("""(\d{4})\.(\d{2})\.(\d{2}) (\d{2}:\d{2}:\d{2})""")
        val ymdMatch = ymdDotPattern.matchEntire(value)
        if (ymdMatch != null) {
            val year = ymdMatch.groupValues[1]
            val month = ymdMatch.groupValues[2]
            val day = ymdMatch.groupValues[3]
            val time = ymdMatch.groupValues[4]
            return "$year-$month-$day $time"
        }

        return value
    }

    private fun extractCreationDateFromPostDoc(doc: org.jsoup.nodes.Document): String {
        val raw = doc.selectFirst(".gall_writer .gall_date")?.attr("title")?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst(".gall_writer .gall_date")?.text()
            ?: ""
        return normalizeCreationDate(raw)
    }
    private fun botPrefCompatProcessMode(config: BotConfig): String {
        return when {
            config.blockProcessMode == "HOLD" -> "HOLD"
            config.blockProcessMode == "DELETE" || config.deleteOnlyMode -> "DELETE"
            else -> "BLOCK"
        }
    }

    private fun resolveDefaultModerationActionConfig(config: BotConfig): ModerationActionConfig {
        return ModerationActionConfig(
            mode = when (botPrefCompatProcessMode(config)) {
                "HOLD" -> ModerationActionMode.HOLD
                "DELETE" -> ModerationActionMode.DELETE_ONLY
                else -> ModerationActionMode.BLOCK
            },
            blockDurationHours = config.blockDurationHours,
            blockReasonText = config.blockReason,
            deletePostOnBlock = config.deletePostOnBlock,
            sourceLabel = when (botPrefCompatProcessMode(config)) {
                "HOLD" -> "default_hold"
                "DELETE" -> "default_delete_only"
                else -> "default"
            }
        )
    }

    private fun loadModerationActionOverride(
        botPref: android.content.SharedPreferences,
        prefix: String
    ): ModerationActionOverride {
        val isPum = prefix == "pum"
        val rawDuration = if (!isPum && botPref.contains("${prefix}_block_duration_hours")) {
            botPref.getInt("${prefix}_block_duration_hours", 6)
        } else {
            null
        }
        val deleteOnlyMode = if (isPum) {
            botPref.all["pum_delete_only_mode"] as? Boolean
        } else if (botPref.contains("${prefix}_delete_only_mode")) {
            botPref.getBoolean("${prefix}_delete_only_mode", false)
        } else {
            null
        }
        val rawProcessMode = if (isPum) null else botPref.getString("${prefix}_block_process_mode", null)
        val normalizedPum = if (isPum) {
            normalizePumSettings(
                processMode = botPref.all["pum_block_process_mode"],
                blockDurationHours = botPref.all["pum_block_duration_hours"],
                legacyDeleteOnly = deleteOnlyMode == true,
                processModePresent = botPref.contains("pum_block_process_mode"),
            )
        } else {
            null
        }
        return ModerationActionOverride(
            enabled = botPref.getBoolean("${prefix}_use_custom_action_config", false),
            blockDurationHours = normalizedPum?.blockDurationHours ?: rawDuration,
            blockReasonText = botPref.getString("${prefix}_block_reason_text", null),
            deletePostOnBlock = if (botPref.contains("${prefix}_delete_post_on_block")) botPref.getBoolean("${prefix}_delete_post_on_block", true) else null,
            deleteOnlyMode = deleteOnlyMode,
            processMode = normalizedPum?.processMode ?: rawProcessMode,
        )
    }

    /**
     * Repeat spam follows its own 개별 차단 설정 like every other filter. Missing keys keep the pre-1.7.0-beta2
     * behaviour (custom on, DELETE or HOLD for observe-only) instead of falling back to a possibly BLOCK default.
     * Delete/hold records keep the detailed match reason; a block shows the user-facing reason.
     */
    private fun resolveRepeatSpamActionConfig(
        baseConfig: ModerationActionConfig,
        botPref: android.content.SharedPreferences,
        matchReason: String,
        kind: SpamMatchKind = SpamMatchKind.CONTENT,
    ): ModerationActionConfig {
        val isRate = kind == SpamMatchKind.POSTING_RATE
        val prefix = if (isRate) RATE_ACTION_PREFIX else REPEAT_ACTION_PREFIX
        val custom = if (isRate) botPref.getBoolean(RATE_CUSTOM_KEY, true) else repeatUsesCustomAction(botPref)
        val mode = if (isRate) postingRateCustomMode(botPref) else repeatCustomProcessMode(botPref)
        val override = loadModerationActionOverride(botPref, prefix)
            .copy(enabled = custom, processMode = if (custom) mode else null)
        val resolved = resolveModerationActionConfig(baseConfig, override, prefix)
        return if (resolved.mode == ModerationActionMode.BLOCK) resolved.copy(sourceLabel = prefix)
        else resolved.copy(blockReasonText = matchReason, sourceLabel = prefix)
    }

    private fun resolveModerationActionConfig(
        baseConfig: ModerationActionConfig,
        override: ModerationActionOverride,
        sourceLabel: String
    ): ModerationActionConfig {
        if (!override.enabled) return baseConfig

        val resolvedMode = when (override.processMode) {
            "HOLD" -> ModerationActionMode.HOLD
            "DELETE" -> ModerationActionMode.DELETE_ONLY
            "BLOCK" -> ModerationActionMode.BLOCK
            else -> override.deleteOnlyMode?.let { if (it) ModerationActionMode.DELETE_ONLY else ModerationActionMode.BLOCK }
                ?: baseConfig.mode
        }
        return ModerationActionConfig(
            mode = resolvedMode,
            blockDurationHours = override.blockDurationHours ?: baseConfig.blockDurationHours,
            blockReasonText = override.blockReasonText?.takeIf { it.isNotBlank() } ?: baseConfig.blockReasonText,
            deletePostOnBlock = override.deletePostOnBlock ?: baseConfig.deletePostOnBlock,
            sourceLabel = sourceLabel
        )
    }

    private fun logModerationActionResolution(
        botId: String,
        label: String,
        override: ModerationActionOverride,
        resolvedConfig: ModerationActionConfig
    ) {
        sendLog(
            "[디버그][처리정책] $label / enabled=${override.enabled} / processMode=${override.processMode} / deleteOnly=${override.deleteOnlyMode} / duration=${override.blockDurationHours} / deletePostOnBlock=${override.deletePostOnBlock} / reason=${override.blockReasonText ?: ""} / resolved=${resolvedConfig.sourceLabel}:${resolvedConfig.mode.name}:${resolvedConfig.blockDurationHours}:${resolvedConfig.deletePostOnBlock}:${resolvedConfig.blockReasonText}",
            botId
        )
    }

    private fun isDcNewNicknameMarked(rawHtml: String): Boolean {
        return rawHtml.contains("newnik.gif", ignoreCase = true) ||
            rawHtml.contains("fix_newnik.gif", ignoreCase = true)
    }

    private fun isKkangByConfiguredMode(
        config: BotConfig,
        uid: String,
        dcNewNicknameMarked: Boolean,
        gallogCache: MutableMap<String, Pair<Int, Int>>,
        tokenToUse: String,
        cookie: String,
        botId: String,
        logTag: String
    ): KkangEvaluation {
        if (uid.isBlank()) return KkangEvaluation(false, "UID 없음")
        if (config.kkangDetectionMode == "dc_mark") {
            return KkangEvaluation(
                dcNewNicknameMarked,
                "신규 고정닉 표시=${if (dcNewNicknameMarked) "감지" else "없음"}",
            )
        }
        val gallogStats = getGallogStats(
            userId = uid,
            gallogCache = gallogCache,
            tokenToUse = tokenToUse,
            cookie = cookie,
            logTag = logTag,
            botId = botId,
            isDebugMode = config.isDebugMode
        )
        val pCount = gallogStats.postCount
        val cCount = gallogStats.commentCount
        if (!gallogStats.lookupSucceeded) {
            return KkangEvaluation(false, "갤로그 조회 실패", complete = false)
        }
        return if (config.kkangDetectionMode == "total") {
            val total = pCount + cCount
            KkangEvaluation(total < config.kkangTotalMin, "글댓합=$total/${config.kkangTotalMin}")
        } else {
            KkangEvaluation(
                pCount < config.kkangPostMin || cCount < config.kkangCommentMin,
                "글=$pCount/${config.kkangPostMin}, 댓글=$cCount/${config.kkangCommentMin}",
            )
        }
    }

    private fun executeModerationAction(
        actionConfig: ModerationActionConfig,
        cookie: String,
        pcPostDetailUrl: String,
        tokenToUse: String,
        gallId: String,
        targetNo: String,
        parentPostNo: String,
        gallType: String
    ): String {
        return when (actionConfig.mode) {
            ModerationActionMode.HOLD -> "{\"result\":\"success\",\"mode\":\"hold\"}"

            ModerationActionMode.BLOCK -> executeBlockRequest(
                cookie = cookie,
                pcPostDetailUrl = pcPostDetailUrl,
                tokenToUse = tokenToUse,
                gallId = gallId,
                targetNo = targetNo,
                parentPostNo = parentPostNo,
                blockDuration = actionConfig.blockDurationValue,
                blockReasonText = actionConfig.blockReasonText,
                delChk = actionConfig.deleteFlagValue,
                gallType = gallType
            )

            ModerationActionMode.DELETE_ONLY -> {
                if (parentPostNo.isBlank()) {
                    executeDeletePostRequest(
                        cookie = cookie,
                        listRefererUrl = buildStableListUrl(
                            ParsedTargetUrl(gallId = gallId, gallType = gallType, listQueryOptions = ListQueryOptions()),
                            isSearchMode = false
                        ),
                        gallId = gallId,
                        targetNo = targetNo,
                        gallType = gallType
                    )
                } else {
                    executeDeleteCommentRequest(
                        cookie = cookie,
                        pcPostDetailUrl = pcPostDetailUrl,
                        tokenToUse = tokenToUse,
                        gallId = gallId,
                        postNo = parentPostNo,
                        commentNo = targetNo,
                        gallType = gallType
                    )
                }
            }
        }
    }

    private fun automationRunner(botId: String, cookie: String): PostAutomationRunner = PostAutomationRunner(
        this, botId, getSharedPreferences("bot_prefs_$botId", Context.MODE_PRIVATE), cookie,
        claim = { key, kind, action -> executeClaimedModerationAction(botId, key.gallType, key.gallId, key.postNo, "POST", key.postNo, kind, action) },
        log = { message -> sendLog(message, botId) },
    )

    private fun executeClaimedModerationAction(
        botId: String,
        gallType: String,
        gallId: String,
        postNum: String,
        targetType: String,
        targetNo: String,
        actionKind: String,
        execute: () -> String,
    ): String {
        RuntimeRequestGate.requireCurrent().check()
        if (!isScheduleActiveNow(botId)) {
            return "{\"result\":\"skipped\",\"reason\":\"inactive_schedule\"}"
        }
        if (!requiresModerationClaim(actionKind)) {
            return execute()
        }
        val claimedAt = System.currentTimeMillis()
        val claim = ModerationActionClaim(
            gallType = gallType,
            gallId = gallId,
            postNum = postNum,
            targetType = targetType,
            targetNo = targetNo,
            actionKind = actionKind,
            actorBotId = botId,
            ownerToken = UUID.randomUUID().toString(),
            status = ClaimStatus.PENDING.name,
            claimedAt = claimedAt,
        )
        RuntimeRequestGate.requireCurrent().check()
        if (!GlobalBotState.acquireModerationClaim(
                claim = claim,
                now = claimedAt,
                leaseMs = MODERATION_CLAIM_LEASE_MS,
                failureCooldownMs = moderationFailureRetrySuppressMs,
            )
        ) {
            return "{\"result\":\"skipped\",\"reason\":\"moderation_claim_unavailable\"}"
        }
        if (!isScheduleActiveNow(botId)) {
            finalizeModerationClaimOrLog(claim, ClaimStatus.FAILED)
            return "{\"result\":\"skipped\",\"reason\":\"inactive_schedule\"}"
        }
        return try {
            RuntimeRequestGate.requireCurrent().check()
            val response = execute()
            val status = classifyModerationClaimStatus(response)
            finalizeModerationClaimOrLog(claim, status)
            response
        } catch (cancelled: CancellationException) {
            finalizeModerationClaimOrLog(claim, ClaimStatus.UNKNOWN)
            throw cancelled
        } catch (failure: Exception) {
            finalizeModerationClaimOrLog(claim, ClaimStatus.UNKNOWN)
            throw failure
        }
    }

    private fun finalizeModerationClaimOrLog(claim: ModerationActionClaim, status: ClaimStatus) {
        if (!GlobalBotState.finalizeModerationClaim(claim, status, System.currentTimeMillis())) {
            logModerationClaimFinalizeFailure(claim, status)
        }
    }

    private fun logModerationClaimFinalizeFailure(claim: ModerationActionClaim, status: ClaimStatus) {
        Log.w(
            "BotService",
            "[claim finalize CAS miss] bot=${claim.actorBotId.take(64)} " +
                "key=${claim.gallType.take(8)}/${claim.gallId.take(64)}/${claim.postNum.take(32)}/" +
                "${claim.targetType.take(16)}/${claim.targetNo.take(32)}/${claim.actionKind.take(32)} " +
                "status=${status.name}",
        )
    }

    private fun persistModerationHistoryOrLog(botId: String, persist: () -> Unit) {
        try {
            persist()
        } catch (failure: Exception) {
            Log.e("BotService", "[durable history write failed] bot=${botId.take(64)}", failure)
        }
    }

    private fun sanitizeAllowedInt(value: Int, allowed: List<Int>, fallback: Int): Int {
        return if (value in allowed) value else fallback
    }

    private suspend fun maybeRefreshGallerySettings(
        botId: String,
        botPref: android.content.SharedPreferences,
        config: BotConfig,
        cookie: String,
        urlList: List<String>
    ) {
        if (!config.isGallerySettingRefreshEnabled) return

        val hasAnyRestriction = config.gallerySettingProxyUse ||
            config.gallerySettingMobileUse ||
            config.gallerySettingMobileIpsUse ||
            config.gallerySettingImageBlockUse
        if (!hasAnyRestriction) {
            if (config.isDebugMode) sendLog("[갤러리 설정 갱신] 켜진 갱신 대상이 없어 건너뜁니다.", botId)
            return
        }

        val now = System.currentTimeMillis()
        val intervalMs = config.gallerySettingRefreshIntervalMinutes * 60_000L
        val retryIntervalMs = 5 * 60_000L
        val lastSuccessAt = botPref.getLong("gallery_setting_refresh_last_success_at", 0L)
        val lastAttemptAt = botPref.getLong("gallery_setting_refresh_last_attempt_at", 0L)
        if (now - lastSuccessAt < intervalMs) return
        if (now - lastAttemptAt < retryIntervalMs) return

        val targets = urlList.mapNotNull { parseTargetUrl(it) }
            .map { GallerySettingRefreshTarget(it.gallId, it.gallType) }
            .distinct()

        if (targets.isEmpty()) {
            sendLog("[갤러리 설정 갱신] 대상 갤러리 정보를 읽지 못해 건너뜁니다.", botId)
            return
        }

        botPref.edit().putLong("gallery_setting_refresh_last_attempt_at", now).apply()
        var allSuccess = true
        val messages = mutableListOf<String>()

        for (target in targets) {
            requireActiveScheduleForRequest(botId)
            val result = try {
                executeGallerySettingRefresh(botId, cookie, config, target)
            } catch (paused: SchedulePausedException) {
                throw paused
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                GallerySettingRefreshResult(false, "${e.javaClass.simpleName}: ${e.message ?: "알 수 없는 오류"}")
            }
            if (!result.success) allSuccess = false
            messages += "${target.gallId}/${target.gallType}: ${result.message}"
        }

        if (allSuccess) {
            botPref.edit().putLong("gallery_setting_refresh_last_success_at", now).apply()
            sendLog("[갤러리 설정 갱신] 성공 - ${messages.joinToString(" / ")}", botId)
        } else {
            sendLog("[갤러리 설정 갱신] 실패 - ${messages.joinToString(" / ")}", botId)
        }
    }

    private suspend fun executeGallerySettingRefresh(
        botId: String,
        cookie: String,
        config: BotConfig,
        target: GallerySettingRefreshTarget
    ): GallerySettingRefreshResult {
        val referer = when (target.gallType) {
            "MI" -> "https://gall.dcinside.com/mini/management/gallery?id=${target.gallId}"
            else -> "https://gall.dcinside.com/mgallery/management/gallery?id=${target.gallId}"
        }

        val (ciToken, ciTokenSource, requestCookie) = resolveGallerySettingCiToken(botId, cookie, referer)
        if (ciToken.isBlank()) {
            return GallerySettingRefreshResult(false, "ci_t 토큰 없음($ciTokenSource)")
        }

        val connection = Jsoup.connect("https://gall.dcinside.com/ajax/managements_ajax/update_ipblock")
            .userAgent(dcUserAgent)
            .header("Cookie", requestCookie)
            .header("Referer", referer)
            .header("Origin", "https://gall.dcinside.com")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            .data("ci_t", ciToken)
            .data("gallery_id", target.gallId)
            .data("_GALLTYPE_", target.gallType)
            .data("proxy_use", if (config.gallerySettingProxyUse) "1" else "0")
            .data("proxy_time", config.gallerySettingProxyTimeMinutes.toString())
            .data("mobile_use", if (config.gallerySettingMobileUse) "1" else "0")
            .data("mobile_time", if (config.gallerySettingMobileUse) config.gallerySettingMobileTimeMinutes.toString() else "")
            .data("mobile_ips_use", if (config.gallerySettingMobileIpsUse) "1" else "0")
            .data("mobile_ips_time", if (config.gallerySettingMobileIpsUse) config.gallerySettingMobileIpsTimeMinutes.toString() else "")
            .data("img_block_use", if (config.gallerySettingImageBlockUse) "1" else "-1")
            .data("img_block_time", if (config.gallerySettingImageBlockUse) config.gallerySettingImageBlockTimeMinutes.toString() else "")
            .ignoreContentType(true)
            .method(Connection.Method.POST)

        if (config.gallerySettingImageBlockUse) {
            if (config.gallerySettingImageBlockProxy) connection.data("img_block[]", "P")
            if (config.gallerySettingImageBlockMobile) connection.data("img_block[]", "M")
            if (config.gallerySettingImageBlockAll) connection.data("img_block[]", "A")
        }

        requireActiveScheduleForRequest(botId)
        val responseBody = connection.gatedExecute().body()
        val result = runCatching { JSONObject(responseBody).optString("result") }.getOrDefault("")
        return if (result == "success") {
            GallerySettingRefreshResult(true, "success(token=$ciTokenSource)")
        } else {
            GallerySettingRefreshResult(false, "token=$ciTokenSource / ${responseBody.take(300)}")
        }
    }

    private suspend fun resolveGallerySettingCiToken(botId: String, cookie: String, managementUrl: String): Triple<String, String, String> {
        val savedCookieToken = extractCookieValue(cookie, "ci_c") ?: ""
        var requestCookie = cookie
        var statusInfo = "page=not_requested"
        var pageHasCiInput = false
        var responseCookieToken = ""

        try {
            requireActiveScheduleForRequest(botId)
            val response = Jsoup.connect(managementUrl)
                .userAgent(dcUserAgent)
                .header("Cookie", cookie)
                .header("Referer", managementUrl)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .followRedirects(true)
                .ignoreHttpErrors(true)
                .gatedExecute()

            statusInfo = "pageStatus=${response.statusCode()}"
            responseCookieToken = response.cookies()["ci_c"].orEmpty().trim()
            if (responseCookieToken.isNotBlank()) {
                requestCookie = mergeCookieHeader(cookie, "ci_c", responseCookieToken)
            }

            val pageToken = response.parse()
                .select("input[name=ci_t]")
                .attr("value")
                .trim()
            pageHasCiInput = pageToken.isNotBlank()
            if (pageToken.isNotBlank()) {
                return Triple(pageToken, "management_page/$statusInfo", requestCookie)
            }
        } catch (paused: SchedulePausedException) {
            throw paused
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            statusInfo = "pageError=${e.javaClass.simpleName}"
        }

        if (responseCookieToken.isNotBlank()) {
            return Triple(responseCookieToken, "management_set_cookie/$statusInfo/input=$pageHasCiInput", requestCookie)
        }

        if (savedCookieToken.isNotBlank()) {
            return Triple(savedCookieToken, "saved_cookie_ci_c/$statusInfo/input=$pageHasCiInput", requestCookie)
        }

        return Triple("", "$statusInfo/input=$pageHasCiInput/setCookie=false/savedCookie=false", requestCookie)
    }

    private fun mergeCookieHeader(cookieHeader: String, key: String, value: String): String {
        val parts = cookieHeader
            .split(';')
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("$key=") }
            .toMutableList()
        parts += "$key=$value"
        return parts.joinToString("; ")
    }

    private fun loadBotConfig(botId: String, botPref: android.content.SharedPreferences): BotConfig {
        fun safePrefString(key: String, defaultValue: String): String = (botPref.all[key] as? String) ?: defaultValue
        fun safePrefInt(key: String, defaultValue: Int): Int = when (val value = botPref.all[key]) {
            is Int -> value
            is String -> value.toIntOrNull() ?: defaultValue
            is Long -> value.toInt()
            is Float -> value.toInt()
            is Double -> value.toInt()
            else -> defaultValue
        }
        fun safePrefFloat(key: String, defaultValue: Float): Float = when (val value = botPref.all[key]) {
            is Float -> value
            is Int -> value.toFloat()
            is Long -> value.toFloat()
            is Double -> value.toFloat()
            is String -> value.toFloatOrNull() ?: defaultValue
            else -> defaultValue
        }
        val remoteLists = effectiveRemoteLists(botPref)
        fun orderedMultilineValues(key: String): List<String> =
            mergeRemoteList(loadOrderedMultilineValues(botPref, key), remoteLists, key)

        val rawUrlsText = safePrefString("target_urls", "")
        val targetUrls = rawUrlsText
            .split("\n")
            .map { it.removeCommentAndTrim() }
            .filter { it.isNotEmpty() }
            .map { convertToPcUrl(it) }

        val postMinMs = (safePrefFloat("delay_post_min_sec", 1.0f) * 1000).toLong()
        val postMaxMs = maxOf((safePrefFloat("delay_post_max_sec", 2.5f) * 1000).toLong(), postMinMs + 1L)

        val pageMinMs = (safePrefFloat("delay_page_min_sec", 2.0f) * 1000).toLong()
        val pageMaxMs = maxOf((safePrefFloat("delay_page_max_sec", 4.0f) * 1000).toLong(), pageMinMs + 1L)

        val cycleMinMs = (safePrefFloat("delay_cycle_min_sec", 45.0f) * 1000).toLong()
        val cycleMaxMs = maxOf((safePrefFloat("delay_cycle_max_sec", 90.0f) * 1000).toLong(), cycleMinMs + 1L)

        return BotConfig(
            scanScopeId = resolveScanScopeId(
                botId = botId,
                independent = botPref.getBoolean("independent_scan_state_enabled", false),
            ),
            isDebugMode = botPref.getBoolean("is_debug_mode", false),
            isExpertMode = botPref.getBoolean("is_expert_mode", false),
            snapshotKeepDays = safePrefInt("snapshot_keep_days", 7),
            isSnapshotBlocked = botPref.getBoolean("is_snapshot_blocked", true),
            isSnapshotAll = botPref.getBoolean("is_snapshot_all", false),

            blockDurationHours = safePrefInt("block_duration_hours", 6),
            blockReason = botPref.getString("block_reason_text", "커뮤니티 규칙 위반") ?: "커뮤니티 규칙 위반",
            blockProcessMode = botPref.getString("block_process_mode", null)
                ?: if (botPref.getBoolean("delete_only_mode", false)) "DELETE" else "BLOCK",
            deletePostOnBlock = botPref.getBoolean("delete_post_on_block", true),
            deleteOnlyMode = botPref.getBoolean("delete_only_mode", false),
            blockExemptPostNumbers = orderedMultilineValues("block_exempt_post_numbers").toSet(),

            isNotiMaster = botPref.getBoolean("noti_master", true),
            notiKeyword = botPref.getBoolean("noti_keyword", true),
            notiUser = botPref.getBoolean("noti_user", true),
            notiNickname = botPref.getBoolean("noti_nickname", true),
            notiYudong = botPref.getBoolean("noti_yudong", true),
            notiKkang = botPref.getBoolean("noti_kkang", true),
            notiUrl = botPref.getBoolean("noti_url", true),
            notiImage = botPref.getBoolean("noti_image", true),
            notiVoice = botPref.getBoolean("noti_voice", true),
            notiSpam = botPref.getBoolean("noti_spam", true),
            notiAi = botPref.getBoolean("noti_ai", true),

            targetUrls = targetUrls,

            isKkangFilterMode = botPref.getBoolean("is_kkang_filter_mode", false),
            kkangDetectionMode = safePrefString("kkang_detection_mode", "separate").takeIf { it in setOf("total", "separate", "dc_mark") } ?: "separate",
            kkangTotalMin = safePrefInt("kkang_total_min", 15),
            kkangPostMin = safePrefInt("kkang_post_min", 5),
            kkangCommentMin = safePrefInt("kkang_comment_min", 10),
            isKkangPostBlock = botPref.getBoolean("is_kkang_post_block", false),
            isKkangCommentBlock = botPref.getBoolean("is_kkang_comment_block", false),
            isKkangImageBlock = botPref.getBoolean("is_kkang_image_block", false),
            isKkangDcMediaBlock = botPref.getBoolean("is_kkang_dc_media_block", false),
            kkangDcMediaActivationRecheckPending = botPref.getBoolean("is_kkang_filter_mode", false) &&
                botPref.getBoolean("is_kkang_dc_media_block", false) &&
                botPref.getBoolean("kkang_dc_media_recheck_pending", true),
            isKkangVoiceBlock = botPref.getBoolean("is_kkang_voice_block", false),

            isSearchMode = botPref.getBoolean("is_search_mode", false),
            searchType = botPref.getString("search_type", "search_subject_memo") ?: "search_subject_memo",
            searchKeywords = orderedMultilineValues("search_keywords"),

            isUserFilterMode = botPref.getBoolean("is_user_filter_mode", false),
            userBlacklist = orderedMultilineValues("user_blacklist"),
            userWhitelist = orderedMultilineValues("user_whitelist"),

            isNicknameFilterMode = botPref.getBoolean("is_nickname_filter_mode", false),
            nicknameBlacklist = orderedMultilineValues("nickname_blacklist"),
            nicknameBypassBlacklist = orderedMultilineValues("nickname_bypass_blacklist"),
            nicknameWhitelist = orderedMultilineValues("nickname_whitelist"),

            isYudongPostBlock = activeYudongFilterOption(botPref, "is_yudong_post_block"),
            isYudongCommentBlock = activeYudongFilterOption(botPref, "is_yudong_comment_block"),
            isYudongImageBlock = activeYudongFilterOption(botPref, "is_yudong_image_block"),
            isYudongDcMediaBlock = activeYudongFilterOption(botPref, "is_yudong_dc_media_block"),
            yudongDcMediaActivationRecheckPending = activeYudongFilterOption(botPref, "is_yudong_dc_media_block") &&
                botPref.getBoolean("yudong_dc_media_recheck_pending", true),
            isYudongVoiceBlock = activeYudongFilterOption(botPref, "is_yudong_voice_block"),

            isOverseasIpFilterMode = botPref.getBoolean("is_overseas_ip_filter_mode", false),
            isOverseasIpPostBlock = botPref.getBoolean("is_overseas_ip_post_block", true),
            isOverseasIpCommentBlock = botPref.getBoolean("is_overseas_ip_comment_block", true),

            isGallerySettingRefreshEnabled = botPref.getBoolean("gallery_setting_refresh_enabled", false),
            gallerySettingRefreshIntervalMinutes = sanitizeAllowedInt(safePrefInt("gallery_setting_refresh_interval_minutes", 30), listOf(5, 10, 30, 60, 180, 360), 30),
            gallerySettingProxyUse = botPref.getBoolean("gallery_setting_proxy_use", false),
            gallerySettingProxyTimeMinutes = sanitizeAllowedInt(safePrefInt("gallery_setting_proxy_time_minutes", 2880), listOf(60, 360, 1440, 2880), 2880),
            gallerySettingMobileUse = botPref.getBoolean("gallery_setting_mobile_use", false),
            gallerySettingMobileTimeMinutes = galleryMobileRestrictionMinutes(safePrefInt("gallery_setting_mobile_time_minutes", 720)),
            gallerySettingMobileIpsUse = botPref.getBoolean("gallery_setting_mobile_ips_use", false),
            gallerySettingMobileIpsTimeMinutes = galleryMobileIpRangeRestrictionMinutes(safePrefInt("gallery_setting_mobile_ips_time_minutes", 1440)),
            gallerySettingImageBlockUse = botPref.getBoolean("gallery_setting_image_block_use", false),
            gallerySettingImageBlockTimeMinutes = sanitizeAllowedInt(safePrefInt("gallery_setting_image_block_time_minutes", 2880), listOf(60, 360, 1440, 2880), 2880),
            gallerySettingImageBlockProxy = botPref.getBoolean("gallery_setting_image_block_proxy", true),
            gallerySettingImageBlockMobile = botPref.getBoolean("gallery_setting_image_block_mobile", false),
            gallerySettingImageBlockAll = botPref.getBoolean("gallery_setting_image_block_all", false),

            repeatSpam = repeatSpamSettings(botPref),
            repeatSpamRevision = repeatSpamPolicyRevision(botPref),

            isUrlFilterMode = botPref.getBoolean("is_url_filter_mode", false),
            urlWhitelistList = orderedMultilineValues("url_whitelist").map(String::lowercase),

            isSpamCodeFilterMode = botPref.getBoolean("is_spam_code_filter_mode", false),
            spamCodeLength = safePrefInt("spam_code_length", 6),

            isSpecialCharFilterMode = botPref.getBoolean("is_special_char_filter_mode", false),
            specialCharWhitelist = botPref.getStringSet("special_char_whitelist", setOf())
                ?.flatMap { it.removeCommentAndTrim().map { ch -> ch.toString() } }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: emptySet(),

            isImageFilterMode = botPref.getBoolean("is_image_filter_mode", false),
            imageFilterThreshold = safePrefInt("image_filter_threshold", 80),
            imageAltBlacklist = botPref.getStringSet("image_alt_blacklist", setOf())
                ?.map { it.removeCommentAndTrim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList(),
            isDcconFilterMode = botPref.getBoolean("is_dccon_filter_mode", false),
            dcconBlacklist = botPref.getStringSet("dccon_blacklist", setOf())
                ?.map { it.removeCommentAndTrim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList(),

            isVoiceFilterMode = botPref.getBoolean("is_voice_filter_mode", false),
            voiceBlacklist = orderedMultilineValues("voice_blacklist"),

            isPumSourceFilterMode = botPref.getBoolean("is_pum_source_filter_mode", false),
            pumBlockAllPosts = botPref.getBoolean("pum_block_all_posts", false),
            pumRecheckEveryCycle = botPref.getBoolean("pum_recheck_every_cycle", false),

            isAiFilterMode = botPref.getBoolean("is_ai_filter_mode", false),
            aiFilterProvider = botPref.getString("ai_filter_provider", "openai_compatible")?.trim().orEmpty(),
            aiFilterEndpoint = if (botPref.getBoolean("ai_filter_use_custom_endpoint", false)) {
                botPref.getString("ai_filter_endpoint", "")?.trim().orEmpty()
            } else {
                ""
            },
            aiFilterApiKey = botPref.getString("ai_filter_api_key", "")?.trim().orEmpty(),
            aiFilterModel = botPref.getString("ai_filter_model", "gpt-4o-mini")?.trim().orEmpty(),
            aiFilterUserPrompt = botPref.getString("ai_filter_user_prompt", "")?.trim().orEmpty(),
            aiFilterSystemPrompt = botPref.getString("ai_filter_system_prompt", DefaultAiFilterSystemPrompt)?.trim().orEmpty(),
            aiFilterBatchMaxPosts = safePrefInt("ai_filter_batch_max_posts", 5),
            aiFilterBatchMaxWaitSec = safePrefInt("ai_filter_batch_max_wait_sec", 5),
            aiFilterBatchMaxWeight = safePrefInt("ai_filter_batch_max_weight", 20000),
            aiFilterTimeoutSec = safePrefInt("ai_filter_timeout_sec", 20),

            scanPageCount = safePrefInt("scan_page_count", 1),
            allPostsRecheckEveryCycle = botPref.getBoolean(ALL_POSTS_RECHECK_KEY, false),
            postMinMs = postMinMs,
            postMaxMs = postMaxMs,
            pageMinMs = pageMinMs,
            pageMaxMs = pageMaxMs,
            cycleMinMs = cycleMinMs,
            cycleMaxMs = cycleMaxMs,

            normalWords = activeWordFilterValues(botPref, orderedMultilineValues("normal")).toTypedArray(),

            bypassWords = activeWordFilterValues(botPref, orderedMultilineValues("bypass")).toTypedArray(),
            bypassIgnoreCaseEnabled = botPref.getBoolean("bypass_ignore_case_enabled", false),
            bypassUnicodeNormalizationEnabled = botPref.getBoolean("bypass_unicode_normalization_enabled", false),
            keywordApplyYudongOnly = botPref.getBoolean("keyword_apply_yudong_only", false),
            keywordApplyKkangOnly = botPref.getBoolean("keyword_apply_kkang_only", false)
        )
    }
    private fun logPumResolutionFailure(
        botId: String,
        target: PostKey,
        status: PumSourceStatus,
    ) {
        val now = System.currentTimeMillis()
        val rateLimitKey = "$botId:${status.name}"
        val shouldLog = synchronized(recentPumResolutionFailures) {
            val previous = recentPumResolutionFailures[rateLimitKey]
            if (previous != null && now - previous < pumResolutionFailureLogIntervalMs) {
                false
            } else {
                recentPumResolutionFailures[rateLimitKey] = now
                true
            }
        }
        if (shouldLog) {
            // Deliberately exclude source URLs, response content, cookies, and request parameters.
            sendLog(
                "[PUM_SOURCE] status=${status.name} fallback=ORDINARY_MODERATION target=${target.gallType}/${target.gallId}/${target.postNo}",
                botId,
            )
        }
    }

    private fun logPumParseFailure(botId: String, target: PostKey) {
        val now = System.currentTimeMillis()
        val rateLimitKey = "$botId:PARSE_FAILED"
        val shouldLog = synchronized(recentPumResolutionFailures) {
            val previous = recentPumResolutionFailures[rateLimitKey]
            if (previous != null && now - previous < pumResolutionFailureLogIntervalMs) {
                false
            } else {
                recentPumResolutionFailures[rateLimitKey] = now
                true
            }
        }
        if (shouldLog) {
            sendLog(
                "[PUM_SOURCE] status=PARSE_FAILED fallback=OUTER_ONLY target=${target.gallType}/${target.gallId}/${target.postNo}",
                botId,
            )
        }
    }

    private fun isKeywordTargetAllowed(
        config: BotConfig,
        botId: String,
        uid: String,
        dcNewNicknameMarked: Boolean,
        gallogCache: MutableMap<String, Pair<Int, Int>>,
        tokenToUse: String,
        cookie: String,
        isComment: Boolean
    ): Boolean {
        val yudongOnly = config.keywordApplyYudongOnly
        val kkangOnly = config.keywordApplyKkangOnly
        if (!yudongOnly && !kkangOnly) return true

        val isYudong = uid.isBlank()
        if (yudongOnly && isYudong) return true
        if (!kkangOnly || isYudong) {
            if (config.isDebugMode && botId.isNotEmpty()) {
                sendLog("[디버그][금지어 대상] ${if (isComment) "댓글" else "게시글"} 대상 제한 불일치 / uid=${if (uid.isBlank()) "유동" else "회원"} / 유동만=$yudongOnly / 깡계만=$kkangOnly", botId)
            }
            return false
        }

        val (isKkang, kkangDetail) = isKkangByConfiguredMode(
            config = config,
            uid = uid,
            dcNewNicknameMarked = dcNewNicknameMarked,
            gallogCache = gallogCache,
            tokenToUse = tokenToUse,
            cookie = cookie,
            botId = botId,
            logTag = if (isComment) "댓글 금지어 대상 깡계 gallog 조회 실패" else "게시글 금지어 대상 깡계 gallog 조회 실패"
        )
        if (config.isDebugMode && botId.isNotEmpty()) {
            sendLog("[디버그][금지어 대상] ${if (isComment) "댓글" else "게시글"} 깡계 판정 / $kkangDetail / 결과=${if (isKkang) "통과" else "불통과"}", botId)
        }
        return isKkang
    }

    private fun analyzePost(
        config: BotConfig,
        botId: String = "",
        postAuthor: String,
        postNick: String,
        postUid: String,
        postTitle: String,
        postText: String,
        postImageAlts: List<String>,
        hasDcMovie: Boolean,
        postRawHtml: String,
        postWriterHtml: String,
        gallogCache: MutableMap<String, Pair<Int, Int>>,
        tokenToUse: String,
        cookie: String,
        contentOnly: Boolean = false,
    ): PostAnalysisResult {
        val toggles = buildFilterToggleState(config)
        val userFilter = if (!contentOnly && toggles.anyUserFilterEnabled) {
            evaluateUserFilter(config, postAuthor, postNick)
        } else {
            UserFilterResult(
                isBlacklistedUserId = false,
                isBlacklistedUserNick = false,
                nicknameBypassMatch = null,
                isWhitelistedUser = false
            )
        }
        val isBlacklistedUserId = userFilter.isBlacklistedUserId
        val isBlacklistedUserNick = userFilter.isBlacklistedUserNick || userFilter.nicknameBypassMatch != null
        val nicknameBypassMatch = userFilter.nicknameBypassMatch
        val isWhitelistedUser = userFilter.isWhitelistedUser

        if (config.isDebugMode && botId.isNotEmpty() && toggles.anyUserFilterEnabled) {
            sendLog("[디버그][필터/유저] 작성자: $postAuthor / 닉: $postNick → 블랙(ID): $isBlacklistedUserId, 블랙(닉): $isBlacklistedUserNick, 화이트: $isWhitelistedUser", botId)
        }

        var shouldBlockExecute = isBlacklistedUserId || isBlacklistedUserNick
        var shouldReviewOnly = false
        var suspiciousUrlInPost: String? = null
        var spamCodeMatchPost: String? = null
        var matchedImageAlt: String? = null
        var matchedDcconToken: String? = null
        var matchedVoiceIdPost: String? = null
        var aiDecision: AiFilterDecision? = null
        var aiReviewReason: String? = null
        var blockReasonPrefix: String? = null
        var notiType: String? = null
        var debugDetail: String? = null
        var filterSource = ModerationFilterSource.UNKNOWN
        var kkangEvaluationComplete = true

        if (isBlacklistedUserId) {
            debugDetail = "ID/IP 블랙리스트 일치 ($postAuthor)"
            filterSource = ModerationFilterSource.USER
        } else if (isBlacklistedUserNick) {
            debugDetail = if (nicknameBypassMatch != null) {
                "닉네임 우회 블랙리스트 일치 ($nicknameBypassMatch → $postNick)"
            } else {
                "닉네임 블랙리스트 일치 ($postNick)"
            }
            filterSource = ModerationFilterSource.NICKNAME
        }

        val spamCodeRegex = if (toggles.spamEnabled) buildSpamCodeRegex(config) else null

        if (isWhitelistedUser && config.isDebugMode && botId.isNotEmpty()) {
            sendLog("[디버그][필터/화이트] 화이트리스트 유저 → 이후 모든 필터 통과", botId)
        }

        if (!shouldBlockExecute && !isWhitelistedUser) {
            if (!contentOnly && toggles.overseasIpPostEnabled && postUid.isBlank() && isOverseasVisibleIpv4(postAuthor)) {
                blockReasonPrefix = "해외 IP 게시글 차단"
                notiType = "user"
                debugDetail = "해외 IP 대역 감지: $postAuthor"
                filterSource = ModerationFilterSource.OVERSEAS_IP
                shouldBlockExecute = true
            }
        }

        if (!shouldBlockExecute && !isWhitelistedUser) {
            val shouldCheckYudong = !contentOnly && toggles.anyYudongPostEnabled
            val isYudong = if (shouldCheckYudong) postUid.isEmpty() else false
            if (config.isDebugMode && botId.isNotEmpty() && shouldCheckYudong) {
                sendLog("[디버그][필터/유동] 유동 여부: $isYudong", botId)
            }

            if (isYudong) {
                if (toggles.yudongPostEnabled) {
                    blockReasonPrefix = "유동 게시글 금지"
                    notiType = "yudong"
                    debugDetail = "유동 작성자 감지"
                    filterSource = ModerationFilterSource.YUDONG
                } else if (toggles.yudongImageEnabled && postImageAlts.isNotEmpty()) {
                    blockReasonPrefix = "유동 이미지 첨부 금지"
                    notiType = "yudong"
                    debugDetail = "유동 작성자 + 이미지 첨부 감지"
                    filterSource = ModerationFilterSource.YUDONG
                } else if (shouldBlockYudongDcMedia(toggles.yudongDcMediaEnabled, postUid, hasDcMovie, contentOnly)) {
                    blockReasonPrefix = "유동 디시 동영상 첨부 금지"
                    notiType = "yudong"
                    debugDetail = "유동 작성자 + 디시 동영상 첨부 감지"
                    filterSource = ModerationFilterSource.YUDONG
                } else if (
                    toggles.yudongVoiceEnabled &&
                    (postRawHtml.contains("btn-voice") || postRawHtml.contains("voice/player"))
                ) {
                    blockReasonPrefix = "유동 보이스 첨부 금지"
                    notiType = "yudong"
                    debugDetail = "유동 작성자 + 보이스 첨부 감지"
                    filterSource = ModerationFilterSource.YUDONG
                }
            } else if (!contentOnly && toggles.anyKkangPostEnabled) {
                val kkangEvaluation = isKkangByConfiguredMode(
                    config = config,
                    uid = postUid,
                    dcNewNicknameMarked = isDcNewNicknameMarked(postWriterHtml),
                    gallogCache = gallogCache,
                    tokenToUse = tokenToUse,
                    cookie = cookie,
                    botId = botId,
                    logTag = "깡계 판별용 gallog 조회 실패"
                )
                val isKkang = kkangEvaluation.isKkang
                val kkangDetail = kkangEvaluation.detail
                kkangEvaluationComplete = kkangEvaluation.complete

                if (isKkang) {
                    if (toggles.kkangPostEnabled) {
                        blockReasonPrefix = "깡계 게시글 금지"
                        notiType = "kkang"
                        debugDetail = "깡계 기준 감지: $kkangDetail"
                        filterSource = ModerationFilterSource.KKANG
                    } else if (toggles.kkangImageEnabled && postImageAlts.isNotEmpty()) {
                        blockReasonPrefix = "깡계 이미지 첨부 금지"
                        notiType = "kkang"
                        debugDetail = "깡계 기준 감지 + 이미지 첨부: $kkangDetail"
                        filterSource = ModerationFilterSource.KKANG
                    } else if (shouldBlockKkangDcMedia(toggles.kkangDcMediaEnabled, isKkang, hasDcMovie, contentOnly)) {
                        blockReasonPrefix = "깡계 디시 동영상 첨부 금지"
                        notiType = "kkang"
                        debugDetail = "깡계 기준 감지 + 디시 동영상 첨부: $kkangDetail"
                        filterSource = ModerationFilterSource.KKANG
                    } else if (
                        toggles.kkangVoiceEnabled &&
                        (postRawHtml.contains("btn-voice") || postRawHtml.contains("voice/player"))
                    ) {
                        blockReasonPrefix = "깡계 보이스 첨부 금지"
                        notiType = "kkang"
                        debugDetail = "깡계 기준 감지 + 보이스 첨부: $kkangDetail"
                        filterSource = ModerationFilterSource.KKANG
                    }
                }
            }

            if (blockReasonPrefix != null) {
                shouldBlockExecute = true
            } else {
                val matchedNormalWord =
                    if (toggles.keywordEnabled) config.normalWords.firstOrNull { postText.contains(it, ignoreCase = true) } else null

                val matchedBypassWord =
                    if (toggles.keywordEnabled) config.bypassWords.firstOrNull {
                        ModerationTextRules.matchesBypassKeyword(
                            text = postText,
                            keyword = it,
                            ignoreLatinCase = config.bypassIgnoreCaseEnabled,
                            normalizeUnicode = config.bypassUnicodeNormalizationEnabled
                        )
                    } else null

                suspiciousUrlInPost =
                    if (toggles.urlEnabled) getSuspiciousUrl(postText, config.urlWhitelistList) else null

                spamCodeMatchPost = spamCodeRegex?.find(postText)?.value
                val specialCharMatchPost =
                    if (toggles.specialCharEnabled) ModerationTextRules.findDisallowedSpecialCharacter(postText, config.specialCharWhitelist) else null

                if (config.isDebugMode && botId.isNotEmpty()) {
                    if (toggles.keywordEnabled) {
                        sendLog("[디버그][필터/keyword] 일반금지어: ${matchedNormalWord ?: "없음"} / 우회금지어: ${matchedBypassWord ?: "없음"}", botId)
                    }
                    if (toggles.urlEnabled) {
                        sendLog("[디버그][필터/url] 의심 URL: ${suspiciousUrlInPost ?: "없음"}", botId)
                    }
                    if (toggles.spamEnabled) {
                        sendLog("[디버그][필터/spam] 스팸코드: ${spamCodeMatchPost ?: "없음"}", botId)
                    }
                    if (toggles.specialCharEnabled) {
                        sendLog("[디버그][필터/special] 특수문자: ${specialCharMatchPost ?: "없음"}", botId)
                    }
                }

                val keywordMatched = matchedNormalWord != null || matchedBypassWord != null
                val keywordTargetAllowed = if (keywordMatched) {
                    KeywordAudiencePolicy.shouldApply(contentOnly = contentOnly) {
                        isKeywordTargetAllowed(
                            config = config,
                            botId = botId,
                            uid = postUid,
                            dcNewNicknameMarked = isDcNewNicknameMarked(postWriterHtml),
                            gallogCache = gallogCache,
                            tokenToUse = tokenToUse,
                            cookie = cookie,
                            isComment = false
                        )
                    }
                } else {
                    false
                }

                shouldBlockExecute =
                    (keywordMatched && keywordTargetAllowed) ||
                            (suspiciousUrlInPost != null) ||
                            (spamCodeMatchPost != null) ||
                            (specialCharMatchPost != null)

                if (matchedNormalWord != null && keywordTargetAllowed) {
                    debugDetail = "일반 금지어 감지 ($matchedNormalWord)"
                    filterSource = ModerationFilterSource.KEYWORD
                } else if (matchedBypassWord != null && keywordTargetAllowed) {
                    debugDetail = "우회 금지어 감지 ($matchedBypassWord)"
                    filterSource = ModerationFilterSource.KEYWORD
                } else if (keywordMatched && config.isDebugMode && botId.isNotEmpty()) {
                    sendLog("[디버그][금지어 대상] 게시글 금지어 감지됨 but 적용 대상 제한으로 통과", botId)
                }

                if (filterSource == ModerationFilterSource.UNKNOWN && suspiciousUrlInPost != null) {
                    debugDetail = "허용되지 않은 URL 감지 ($suspiciousUrlInPost)"
                    filterSource = ModerationFilterSource.URL
                } else if (filterSource == ModerationFilterSource.UNKNOWN && spamCodeMatchPost != null) {
                    debugDetail = "스팸코드 감지 ($spamCodeMatchPost)"
                    filterSource = ModerationFilterSource.SPAM
                } else if (filterSource == ModerationFilterSource.UNKNOWN && specialCharMatchPost != null) {
                    blockReasonPrefix = "특수문자 필터"
                    notiType = "spam"
                    debugDetail = "허용되지 않은 특수문자 감지 ($specialCharMatchPost)"
                    filterSource = ModerationFilterSource.SPECIAL_CHAR
                }

                if (!shouldBlockExecute && toggles.dcconEnabled) {
                    val matchedDccon = DcconFilter.findBlockedDccon(postRawHtml, config.dcconBlacklist)
                    if (matchedDccon != null) {
                        shouldBlockExecute = true
                        matchedDcconToken = matchedDccon.ref.token
                        val label = matchedDccon.ref.label?.takeIf { it.isNotBlank() }?.let { ", label='$it'" } ?: ""
                        debugDetail = "금지 디시콘 감지 (token=${matchedDccon.ref.token.take(24)}$label)"
                        filterSource = ModerationFilterSource.DCCON
                    }
                    if (config.isDebugMode && botId.isNotEmpty()) {
                        sendLog("[디버그][필터/dccon] 디시콘 필터: ${if (matchedDcconToken != null) "차단 (token=${matchedDcconToken!!.take(24)})" else "통과"}", botId)
                    }
                }

                if (!shouldBlockExecute && toggles.imageEnabled) {
                    for (postAlt in postImageAlts) {
                        for (blackAlt in config.imageAltBlacklist) {
                            if (getAltSimilarity(postAlt, blackAlt) >= config.imageFilterThreshold) {
                                shouldBlockExecute = true
                                matchedImageAlt = postAlt
                                debugDetail = "이미지 alt 유사도 차단 (감지='$postAlt', 기준='$blackAlt', 임계치=${config.imageFilterThreshold})"
                                filterSource = ModerationFilterSource.IMAGE
                                break
                            }
                        }
                        if (shouldBlockExecute) break
                    }
                    if (config.isDebugMode && botId.isNotEmpty()) {
                        sendLog("[디버그][필터/image] 이미지 필터: ${if (matchedImageAlt != null) "차단 (alt=$matchedImageAlt)" else "통과"}", botId)
                    }
                }

                if (!shouldBlockExecute && toggles.voiceEnabled) {
                    for (vid in config.voiceBlacklist) {
                        if (postRawHtml.contains(vid)) {
                            shouldBlockExecute = true
                            matchedVoiceIdPost = vid
                            debugDetail = "금지 보이스 ID 감지 ($vid)"
                            filterSource = ModerationFilterSource.VOICE
                            break
                        }
                    }
                    if (config.isDebugMode && botId.isNotEmpty()) {
                        sendLog("[디버그][필터/voice] 보이스 필터: ${if (matchedVoiceIdPost != null) "차단 (id=$matchedVoiceIdPost)" else "통과"}", botId)
                    }
                }

                // AI 2차 판단은 processSinglePost()의 배치 큐 경로에서만 처리한다.
            }
        }

        val action = when {
            shouldBlockExecute -> PostModerationAction.BLOCK_EXECUTE
            shouldReviewOnly -> PostModerationAction.REVIEW_ONLY
            else -> PostModerationAction.ALLOW
        }

        return PostAnalysisResult(
            action = action,
            isWhitelistedUser = isWhitelistedUser,
            isBlacklistedUserId = isBlacklistedUserId,
            isBlacklistedUserNick = isBlacklistedUserNick,
            suspiciousUrlInPost = suspiciousUrlInPost,
            spamCodeMatchPost = spamCodeMatchPost,
            matchedImageAlt = matchedImageAlt,
            matchedDcconToken = matchedDcconToken,
            matchedVoiceIdPost = matchedVoiceIdPost,
            aiDecision = aiDecision,
            aiReviewReason = aiReviewReason,
            reviewReason = if (action == PostModerationAction.REVIEW_ONLY) (debugDetail ?: aiReviewReason ?: blockReasonPrefix) else null,
            blockReasonPrefix = blockReasonPrefix,
            notiType = notiType,
            debugDetail = debugDetail,
            filterSource = filterSource,
            kkangEvaluationComplete = kkangEvaluationComplete,
        )
    }

    private fun analyzeComment(
        config: BotConfig,
        botId: String = "",
        cmtAuthor: String,
        cmtNick: String,
        cmtUid: String,
        cmtGallogIconHtml: String,
        commentMemo: String,
        gallogCache: MutableMap<String, Pair<Int, Int>>,
        tokenToUse: String,
        cookie: String
    ): CommentAnalysisResult {
        val toggles = buildFilterToggleState(config)
        val userFilter = if (toggles.anyUserFilterEnabled) {
            evaluateUserFilter(config, cmtAuthor, cmtNick)
        } else {
            UserFilterResult(
                isBlacklistedUserId = false,
                isBlacklistedUserNick = false,
                nicknameBypassMatch = null,
                isWhitelistedUser = false
            )
        }
        val isBlacklistedUserId = userFilter.isBlacklistedUserId
        val isBlacklistedUserNick = userFilter.isBlacklistedUserNick || userFilter.nicknameBypassMatch != null
        val nicknameBypassMatch = userFilter.nicknameBypassMatch
        val isWhitelistedUser = userFilter.isWhitelistedUser

        if (config.isDebugMode && botId.isNotEmpty() && toggles.anyUserFilterEnabled) {
            sendLog("[디버그][필터/유저] 댓글 작성자: $cmtAuthor / 닉: $cmtNick → 블랙(ID): $isBlacklistedUserId, 블랙(닉): $isBlacklistedUserNick, 화이트: $isWhitelistedUser", botId)
        }

        var isBadComment = isBlacklistedUserId || isBlacklistedUserNick
        var suspiciousUrlInComment: String? = null
        var spamCodeMatchComment: String? = null
        var matchedDcconToken: String? = null
        var matchedVoiceIdComment: String? = null
        var blockReasonPrefix: String? = null
        var notiType: String? = null
        var debugDetail: String? = null
        var filterSource = ModerationFilterSource.UNKNOWN
        if (isBlacklistedUserId) {
            debugDetail = "댓글 작성자 ID/IP 블랙리스트 일치 ($cmtAuthor)"
            filterSource = ModerationFilterSource.USER
        } else if (isBlacklistedUserNick) {
            debugDetail = if (nicknameBypassMatch != null) {
                "댓글 작성자 닉네임 우회 블랙리스트 일치 ($nicknameBypassMatch → $cmtNick)"
            } else {
                "댓글 작성자 닉네임 블랙리스트 일치 ($cmtNick)"
            }
            filterSource = ModerationFilterSource.NICKNAME
        }

        val spamCodeRegex = if (toggles.spamEnabled) buildSpamCodeRegex(config) else null
        val commentVisibleText = CommentModerationText.extract(commentMemo)

        if (isWhitelistedUser && config.isDebugMode && botId.isNotEmpty()) {
            sendLog("[디버그][필터/화이트] 화이트리스트 댓글 작성자 → 이후 모든 필터 통과", botId)
        }

        if (!isBadComment && !isWhitelistedUser) {
            if (toggles.overseasIpCommentEnabled && cmtUid.isBlank() && isOverseasVisibleIpv4(cmtAuthor)) {
                blockReasonPrefix = "해외 IP 댓글 차단"
                notiType = "user"
                debugDetail = "해외 IP 대역 감지: $cmtAuthor"
                filterSource = ModerationFilterSource.OVERSEAS_IP
                isBadComment = true
            }
        }

        if (!isBadComment && !isWhitelistedUser) {
            val shouldCheckYudongComment = toggles.anyYudongCommentEnabled
            val isYudongComment = if (shouldCheckYudongComment) cmtUid.isEmpty() else false
            if (config.isDebugMode && botId.isNotEmpty() && shouldCheckYudongComment) {
                sendLog("[디버그][필터/유동] 댓글 유동 여부: $isYudongComment", botId)
            }

            if (isYudongComment) {
                if (toggles.yudongCommentEnabled) {
                    blockReasonPrefix = "유동 댓글 작성 금지"
                    notiType = "yudong"
                    debugDetail = "유동 댓글 작성자 감지"
                    filterSource = ModerationFilterSource.YUDONG
                } else if (
                    toggles.yudongVoiceEnabled &&
                    (commentMemo.contains("voice_wrap") || commentMemo.contains("voice/player"))
                ) {
                    blockReasonPrefix = "유동 보이스 첨부 금지"
                    notiType = "yudong"
                    debugDetail = "유동 댓글 작성자 + 보이스 첨부 감지"
                    filterSource = ModerationFilterSource.YUDONG
                }
            } else if (toggles.anyKkangCommentEnabled) {
                val (isKkang, kkangDetail) = isKkangByConfiguredMode(
                    config = config,
                    uid = cmtUid,
                    dcNewNicknameMarked = isDcNewNicknameMarked(cmtGallogIconHtml),
                    gallogCache = gallogCache,
                    tokenToUse = tokenToUse,
                    cookie = cookie,
                    botId = botId,
                    logTag = "댓글 깡계 판별용 gallog 조회 실패"
                )

                if (isKkang) {
                    if (toggles.kkangCommentEnabled) {
                        blockReasonPrefix = "깡계 댓글 금지"
                        notiType = "kkang"
                        debugDetail = "깡계 댓글 기준 감지: $kkangDetail"
                        filterSource = ModerationFilterSource.KKANG
                    } else if (
                        toggles.kkangVoiceEnabled &&
                        (commentMemo.contains("voice_wrap") || commentMemo.contains("voice/player"))
                    ) {
                        blockReasonPrefix = "깡계 보이스 첨부 금지"
                        notiType = "kkang"
                        debugDetail = "깡계 기준 감지 + 댓글 보이스 첨부: $kkangDetail"
                        filterSource = ModerationFilterSource.KKANG
                    }
                }
            }

            if (blockReasonPrefix != null) {
                isBadComment = true
            } else {
                val matchedNormalWord =
                    if (toggles.keywordEnabled) config.normalWords.firstOrNull { commentVisibleText.contains(it, ignoreCase = true) } else null

                val matchedBypassWord =
                    if (toggles.keywordEnabled) config.bypassWords.firstOrNull {
                        ModerationTextRules.matchesBypassKeyword(
                            text = commentVisibleText,
                            keyword = it,
                            ignoreLatinCase = config.bypassIgnoreCaseEnabled,
                            normalizeUnicode = config.bypassUnicodeNormalizationEnabled
                        )
                    } else null

                suspiciousUrlInComment =
                    if (toggles.urlEnabled) getSuspiciousUrl(commentVisibleText, config.urlWhitelistList) else null

                spamCodeMatchComment = spamCodeRegex?.find(commentVisibleText)?.value
                val specialCharMatchComment =
                    if (toggles.specialCharEnabled) ModerationTextRules.findDisallowedSpecialCharacter(commentVisibleText, config.specialCharWhitelist) else null

                if (config.isDebugMode && botId.isNotEmpty()) {
                    if (toggles.keywordEnabled) {
                        sendLog("[디버그][필터/keyword] 댓글 일반금지어: ${matchedNormalWord ?: "없음"} / 우회금지어: ${matchedBypassWord ?: "없음"}", botId)
                    }
                    if (toggles.urlEnabled) {
                        sendLog("[디버그][필터/url] 댓글 의심 URL: ${suspiciousUrlInComment ?: "없음"}", botId)
                    }
                    if (toggles.spamEnabled) {
                        sendLog("[디버그][필터/spam] 댓글 스팸코드: ${spamCodeMatchComment ?: "없음"}", botId)
                    }
                    if (toggles.specialCharEnabled) {
                        sendLog("[디버그][필터/special] 댓글 특수문자: ${specialCharMatchComment ?: "없음"}", botId)
                    }
                }

                val keywordMatched = matchedNormalWord != null || matchedBypassWord != null
                val keywordTargetAllowed = if (keywordMatched) {
                    isKeywordTargetAllowed(
                        config = config,
                        botId = botId,
                        uid = cmtUid,
                        dcNewNicknameMarked = isDcNewNicknameMarked(cmtGallogIconHtml),
                        gallogCache = gallogCache,
                        tokenToUse = tokenToUse,
                        cookie = cookie,
                        isComment = true
                    )
                } else {
                    false
                }

                isBadComment =
                    (keywordMatched && keywordTargetAllowed) ||
                            (suspiciousUrlInComment != null) ||
                            (spamCodeMatchComment != null) ||
                            (specialCharMatchComment != null)

                if (matchedNormalWord != null && keywordTargetAllowed) {
                    debugDetail = "댓글 일반 금지어 감지 ($matchedNormalWord)"
                    filterSource = ModerationFilterSource.KEYWORD
                } else if (matchedBypassWord != null && keywordTargetAllowed) {
                    debugDetail = "댓글 우회 금지어 감지 ($matchedBypassWord)"
                    filterSource = ModerationFilterSource.KEYWORD
                } else if (keywordMatched && config.isDebugMode && botId.isNotEmpty()) {
                    sendLog("[디버그][금지어 대상] 댓글 금지어 감지됨 but 적용 대상 제한으로 통과", botId)
                }

                if (filterSource == ModerationFilterSource.UNKNOWN && suspiciousUrlInComment != null) {
                    debugDetail = "댓글 허용되지 않은 URL 감지 ($suspiciousUrlInComment)"
                    filterSource = ModerationFilterSource.URL
                } else if (filterSource == ModerationFilterSource.UNKNOWN && spamCodeMatchComment != null) {
                    debugDetail = "댓글 스팸코드 감지 ($spamCodeMatchComment)"
                    filterSource = ModerationFilterSource.SPAM
                } else if (filterSource == ModerationFilterSource.UNKNOWN && specialCharMatchComment != null) {
                    blockReasonPrefix = "특수문자 필터"
                    notiType = "spam"
                    debugDetail = "댓글 허용되지 않은 특수문자 감지 ($specialCharMatchComment)"
                    filterSource = ModerationFilterSource.SPECIAL_CHAR
                }

                if (!isBadComment && toggles.dcconEnabled) {
                    val matchedDccon = DcconFilter.findBlockedDccon(commentMemo, config.dcconBlacklist)
                    if (matchedDccon != null) {
                        isBadComment = true
                        matchedDcconToken = matchedDccon.ref.token
                        val label = matchedDccon.ref.label?.takeIf { it.isNotBlank() }?.let { ", label='$it'" } ?: ""
                        debugDetail = "댓글 금지 디시콘 감지 (token=${matchedDccon.ref.token.take(24)}$label)"
                        filterSource = ModerationFilterSource.DCCON
                    }
                    if (config.isDebugMode && botId.isNotEmpty()) {
                        sendLog("[디버그][필터/dccon] 댓글 디시콘 필터: ${if (matchedDcconToken != null) "차단 (token=${matchedDcconToken!!.take(24)})" else "통과"}", botId)
                    }
                }

                if (!isBadComment && toggles.voiceEnabled) {
                    for (vid in config.voiceBlacklist) {
                        if (commentMemo.contains(vid)) {
                            isBadComment = true
                            matchedVoiceIdComment = vid
                            debugDetail = "댓글 금지 보이스 ID 감지 ($vid)"
                            filterSource = ModerationFilterSource.VOICE
                            break
                        }
                    }
                    if (config.isDebugMode && botId.isNotEmpty()) {
                        sendLog("[디버그][필터/voice] 댓글 보이스 필터: ${if (matchedVoiceIdComment != null) "차단 (id=$matchedVoiceIdComment)" else "통과"}", botId)
                    }
                }
            }
        }

        return CommentAnalysisResult(
            isBadComment = isBadComment,
            isWhitelistedUser = isWhitelistedUser,
            isBlacklistedUserId = isBlacklistedUserId,
            isBlacklistedUserNick = isBlacklistedUserNick,
            suspiciousUrlInComment = suspiciousUrlInComment,
            spamCodeMatchComment = spamCodeMatchComment,
            matchedDcconToken = matchedDcconToken,
            matchedVoiceIdComment = matchedVoiceIdComment,
            blockReasonPrefix = blockReasonPrefix,
            notiType = notiType,
            debugDetail = debugDetail,
            filterSource = filterSource
        )
    }

    private fun buildFilterToggleState(config: BotConfig): FilterToggleState {
        val userEnabled = config.isUserFilterMode
        val nicknameEnabled = config.isNicknameFilterMode
        val anyUserFilterEnabled = userEnabled || nicknameEnabled
        val keywordEnabled = config.normalWords.isNotEmpty() || config.bypassWords.isNotEmpty()
        val urlEnabled = config.isUrlFilterMode
        val spamEnabled = config.isSpamCodeFilterMode
        val specialCharEnabled = config.isSpecialCharFilterMode
        val imageEnabled = config.isImageFilterMode
        val dcconEnabled = config.isDcconFilterMode && config.dcconBlacklist.isNotEmpty()
        val voiceEnabled = config.isVoiceFilterMode
        val yudongPostEnabled = config.isYudongPostBlock
        val yudongCommentEnabled = config.isYudongCommentBlock
        val yudongImageEnabled = config.isYudongImageBlock
        val yudongDcMediaEnabled = config.isYudongDcMediaBlock
        val yudongVoiceEnabled = config.isYudongVoiceBlock
        val anyYudongPostEnabled = yudongPostEnabled || yudongImageEnabled || yudongDcMediaEnabled || yudongVoiceEnabled
        val anyYudongCommentEnabled = yudongCommentEnabled || yudongVoiceEnabled
        val overseasIpPostEnabled = config.isOverseasIpFilterMode && config.isOverseasIpPostBlock
        val overseasIpCommentEnabled = config.isOverseasIpFilterMode && config.isOverseasIpCommentBlock
        val kkangPostEnabled = config.isKkangFilterMode && config.isKkangPostBlock
        val kkangCommentEnabled = config.isKkangFilterMode && config.isKkangCommentBlock
        val kkangImageEnabled = config.isKkangFilterMode && config.isKkangImageBlock
        val kkangDcMediaEnabled = config.isKkangFilterMode && config.isKkangDcMediaBlock
        val kkangVoiceEnabled = config.isKkangFilterMode && config.isKkangVoiceBlock
        val anyKkangPostEnabled = kkangPostEnabled || kkangImageEnabled || kkangDcMediaEnabled || kkangVoiceEnabled
        val anyKkangCommentEnabled = kkangCommentEnabled || kkangVoiceEnabled

        return FilterToggleState(
            userEnabled = userEnabled,
            nicknameEnabled = nicknameEnabled,
            anyUserFilterEnabled = anyUserFilterEnabled,
            keywordEnabled = keywordEnabled,
            urlEnabled = urlEnabled,
            spamEnabled = spamEnabled,
            specialCharEnabled = specialCharEnabled,
            imageEnabled = imageEnabled,
            dcconEnabled = dcconEnabled,
            voiceEnabled = voiceEnabled,
            yudongPostEnabled = yudongPostEnabled,
            yudongCommentEnabled = yudongCommentEnabled,
            yudongImageEnabled = yudongImageEnabled,
            yudongDcMediaEnabled = yudongDcMediaEnabled,
            yudongVoiceEnabled = yudongVoiceEnabled,
            anyYudongPostEnabled = anyYudongPostEnabled,
            anyYudongCommentEnabled = anyYudongCommentEnabled,
            overseasIpPostEnabled = overseasIpPostEnabled,
            overseasIpCommentEnabled = overseasIpCommentEnabled,
            kkangPostEnabled = kkangPostEnabled,
            kkangCommentEnabled = kkangCommentEnabled,
            kkangImageEnabled = kkangImageEnabled,
            kkangDcMediaEnabled = kkangDcMediaEnabled,
            kkangVoiceEnabled = kkangVoiceEnabled,
            anyKkangPostEnabled = anyKkangPostEnabled,
            anyKkangCommentEnabled = anyKkangCommentEnabled
        )
    }

    private fun handleBadPost(
        config: BotConfig,
        botId: String,
        gallType: String,
        gallId: String,
        postNumStr: String,
        postAuthor: String,
        postNick: String,
        postDisplayAuthor: String,
        postTitle: String,
        postDate: String,
        cookie: String,
        pcPostDetailUrl: String,
        tokenToUse: String,
        actionConfig: ModerationActionConfig,
        isBlacklistedUserId: Boolean,
        isBlacklistedUserNick: Boolean,
        blockReasonPrefix: String?,
        notiType: String?,
        matchedVoiceIdPost: String?,
        matchedImageAlt: String?,
        matchedDcconToken: String?,
        aiDecision: AiFilterDecision?,
        aiReviewReason: String?,
        suspiciousUrlInPost: String?,
        spamCodeMatchPost: String?,
        notifyIfEnabled: (String, String, String) -> Unit,
        debugDetail: String?,
        saveSnapshotFn: (() -> String?)? = null,
        beforeAction: (() -> Boolean)? = null,
    ): BlockExecutionResult {
        var dbSnapshotPath: String? = null
        var blockHistorySnapshotPath: String? = null

        val presentation = buildPostBlockPresentation(
            postNumStr = postNumStr,
            postAuthor = postAuthor,
            postNick = postNick,
            postDisplayAuthor = postDisplayAuthor,
            isBlacklistedUserId = isBlacklistedUserId,
            isBlacklistedUserNick = isBlacklistedUserNick,
            blockReasonPrefix = blockReasonPrefix,
            notiType = notiType,
            matchedVoiceIdPost = matchedVoiceIdPost,
            matchedImageAlt = matchedImageAlt,
            matchedDcconToken = matchedDcconToken,
            aiDecision = aiDecision,
            aiReviewReason = aiReviewReason,
            suspiciousUrlInPost = suspiciousUrlInPost,
            spamCodeMatchPost = spamCodeMatchPost,
            debugDetail = debugDetail
        )

        val dbBlockReason = presentation.detailedBlockReason

        if (actionConfig.mode == ModerationActionMode.HOLD && GlobalBotState.hasHoldHistory(gallType, gallId, postNumStr, "POST", postNumStr)) {
            if (config.isDebugMode) sendLog("[디버그][보류중복] 게시글 보류 기록이 이미 있어 건너뜀 → 번호: $postNumStr", botId)
            return BlockExecutionResult(
                blockReason = dbBlockReason,
                snapshotPath = null,
                success = true,
                response = "{\"result\":\"skipped\",\"reason\":\"duplicate_hold\"}",
                deletesTarget = false,
                mode = ModerationActionMode.HOLD
            )
        }

        if (config.isExpertMode && config.isSnapshotBlocked) {
            if (saveSnapshotFn != null && GlobalBotState.tryLockBlockSnapshot(config.scanScopeId, botId, gallType, gallId, postNumStr)) {
                try {
                    val path = saveSnapshotFn()
                    if (path != null) {
                        blockHistorySnapshotPath = path
                        dbSnapshotPath = path
                    }
                } finally {
                    GlobalBotState.unlockBlockSnapshot(config.scanScopeId, botId, gallType, gallId, postNumStr)
                }
            }
        }

        if (config.isDebugMode) {
            val requestLabel = when (actionConfig.mode) { ModerationActionMode.DELETE_ONLY -> "삭제요청"; ModerationActionMode.HOLD -> "보류처리"; else -> "차단요청" }
            sendLog("[디버그][$requestLabel] 게시글 처리 시작 → 번호: $postNumStr / 사유: ${dbBlockReason ?: actionConfig.blockReasonText} / 정책: ${actionConfig.sourceLabel}", botId)
        }
        val failureKey = moderationFailureKey(botId, gallType, gallId, postNumStr, "POST", postNumStr, actionConfig)
        if (shouldSuppressModerationRetry(failureKey)) {
            if (config.isDebugMode) sendLog("[디버그][처리 재시도 보류] 최근 실패한 게시글 처리 재시도를 잠시 건너뜀 → 번호: $postNumStr / 정책: ${actionConfig.sourceLabel}", botId)
            return BlockExecutionResult(
                blockReason = null,
                snapshotPath = null,
                success = true,
                response = "{\"result\":\"skipped\",\"reason\":\"recent_failure_throttle\"}",
                deletesTarget = false,
                mode = actionConfig.mode
            )
        }
        val actionResponse = executeClaimedModerationAction(
            botId = botId,
            gallType = gallType,
            gallId = gallId,
            postNum = postNumStr,
            targetType = "POST",
            targetNo = postNumStr,
            actionKind = moderationClaimActionKind(actionConfig.mode.name, "POST", actionConfig.deletePostOnBlock),
        ) {
            if (beforeAction?.invoke() == false) "{\"result\":\"skipped\",\"reason\":\"repeat_policy_changed\"}" else executeModerationAction(
                actionConfig = actionConfig,
                cookie = cookie,
                pcPostDetailUrl = pcPostDetailUrl,
                tokenToUse = tokenToUse,
                gallId = gallId,
                targetNo = postNumStr,
                parentPostNo = "",
                gallType = gallType
            )
        }
        val actionSucceeded = isModerationActionSuccess(actionResponse)
        if (!actionSucceeded) rememberModerationFailure(failureKey)
        if (config.isDebugMode) {
            val modeLabel = when (actionConfig.mode) { ModerationActionMode.DELETE_ONLY -> "삭제요청"; ModerationActionMode.HOLD -> "보류처리"; else -> "차단요청" }
            sendLog("[디버그][$modeLabel] 게시글 처리 ${if (actionSucceeded) "성공" else "실패"} → 번호: $postNumStr / 응답: ${actionResponse.take(300)}", botId)
        }

        if (actionSucceeded) {
            val actionLabel = when (actionConfig.mode) {
                ModerationActionMode.HOLD -> "보류"
                ModerationActionMode.DELETE_ONLY -> "삭제"
                else -> "차단"
            }
            val processingLogCategory = if (presentation.notificationType == "ai") {
                "AI 필터 $actionLabel 처리"
            } else {
                presentation.logCategory.replace("차단", actionLabel)
            }
            val processingNotificationTitle = if (presentation.notificationType == "ai") {
                "AI 필터 $actionLabel 처리됨"
            } else {
                presentation.notificationTitle.replace("차단됨", "${actionLabel} 처리됨")
            }
            val processingNotificationMessage = if (presentation.notificationType == "ai") {
                "AI 필터로 게시글을 ${actionLabel} 처리했습니다."
            } else {
                presentation.notificationMessage
                    .replace("차단되었습니다", "${actionLabel} 처리되었습니다")
                    .replace("차단했습니다", "${actionLabel} 처리했습니다")
            }
            logBlock(botId, processingLogCategory, presentation.logMessage)
            notifyIfEnabled(
                presentation.notificationType,
                processingNotificationTitle,
                blockNotificationText(processingNotificationMessage, presentation.logMessage, presentation.detailedBlockReason)
            )

            if (actionConfig.mode == ModerationActionMode.HOLD) {
                persistModerationHistoryOrLog(botId) {
                    GlobalBotState.saveHoldHistory(
                        actorBotId = botId,
                    scopeId = config.scanScopeId,
                        gallType = gallType,
                        gallId = gallId,
                        postNum = postNumStr,
                        targetType = "POST",
                    targetNo = postNumStr,
                    targetAuthor = postDisplayAuthor,
                    targetContent = postTitle,
                    holdReason = dbBlockReason,
                    snapshotPath = blockHistorySnapshotPath,
                    creationDate = postDate
                )
                }
            } else {
                persistModerationHistoryOrLog(botId) {
                    GlobalBotState.saveBlockHistory(
                    actorBotId = botId,
                    scopeId = config.scanScopeId,
                    gallType = gallType,
                    gallId = gallId,
                    postNum = postNumStr,
                    targetType = "POST",
                    targetNo = postNumStr,
                    targetAuthor = postDisplayAuthor,
                    targetContent = postTitle,
                    blockReason = "[$actionLabel] $dbBlockReason",
                    snapshotPath = blockHistorySnapshotPath,
                    creationDate = postDate
                )
                }
            }
        } else {
            val modeLabel = when (actionConfig.mode) { ModerationActionMode.DELETE_ONLY -> "삭제"; ModerationActionMode.HOLD -> "보류"; else -> "차단" }
            sendLog("[$modeLabel 실패] 게시글 번호: $postNumStr / 정책: ${actionConfig.sourceLabel} / 응답: ${moderationResponseForLog(actionResponse)}", botId)
        }

        return BlockExecutionResult(
            blockReason = if (actionSucceeded) dbBlockReason else null,
            snapshotPath = if (actionSucceeded) dbSnapshotPath else null,
            success = actionSucceeded,
            response = actionResponse,
            deletesTarget = actionConfig.mode == ModerationActionMode.DELETE_ONLY || (actionConfig.mode != ModerationActionMode.HOLD && actionConfig.deletePostOnBlock),
            mode = actionConfig.mode
        )
    }


    private data class PageProcessResult(
        val firstPostNumOfThisPage: String,
        val isPageEmpty: Boolean,
        val hiddenSearchPos: String,
        val nextPageUrl: String? = null,
        val nextSearchChunkUrl: String? = null,
        val currentPageUrl: String? = null,
        val managerPermissionStatus: ManagerPermissionStatus = ManagerPermissionStatus.CONFIRMED,
        val activationRecheckComplete: Boolean = true,
    )

    private data class SearchNavigation(
        val currentPageUrl: String,
        val currentSearchPos: String,
        val nextPageUrl: String?,
        val nextSearchChunkUrl: String?
    )

    private data class SearchLinkCandidate(
        val text: String,
        val url: String,
        val page: Int?,
        val searchPos: String
    )

    private data class ParsedTargetUrl(
        val gallId: String,
        val gallType: String,
        val listQueryOptions: ListQueryOptions = ListQueryOptions()
    )

    private data class GallogStats(
        val postCount: Int,
        val commentCount: Int,
        val lookupSucceeded: Boolean = true,
    )

    private data class KkangEvaluation(
        val isKkang: Boolean,
        val detail: String,
        val complete: Boolean = true,
    )

    private enum class UrlProcessOutcome {
        CONTINUE,
        INCOMPLETE,
        PAUSED_BY_SCHEDULE,
        LOGIN_REQUIRED,
        NO_PERMISSION,
        /** The list response could not be recognised; skip this cycle instead of assuming missing rights. */
        UNVERIFIED
    }

    private data class BlockPresentation(
        val blockReason: String,
        val detailedBlockReason: String,
        val logCategory: String,
        val logMessage: String,
        val notificationType: String,
        val notificationTitle: String,
        val notificationMessage: String
    )

    private fun handleBadComment(
        config: BotConfig,
        botId: String,
        gallType: String,
        gallId: String,
        postNumStr: String,
        commentNo: String,
        cmtDisplayAuthor: String,
        cmtNick: String,
        commentMemo: String,
        commentDate: String,
        cookie: String,
        pcPostDetailUrl: String,
        tokenToUse: String,
        actionConfig: ModerationActionConfig,
        isBlacklistedCmtUserId: Boolean,
        isBlacklistedCmtUserNick: Boolean,
        blockReasonPrefixCmt: String?,
        notiTypeCmt: String?,
        matchedDcconToken: String?,
        matchedVoiceIdComment: String?,
        suspiciousUrlInComment: String?,
        spamCodeMatchComment: String?,
        notifyIfEnabled: (String, String, String) -> Unit,
        debugDetail: String?,
        saveSnapshotFn: (() -> String?)? = null,
    ): BlockExecutionResult {
        var dbSnapshotPath: String? = null
        var blockHistorySnapshotPath: String? = null

        val presentation = buildCommentBlockPresentation(
            cmtDisplayAuthor = cmtDisplayAuthor,
            cmtNick = cmtNick,
            isBlacklistedCmtUserId = isBlacklistedCmtUserId,
            isBlacklistedCmtUserNick = isBlacklistedCmtUserNick,
            blockReasonPrefixCmt = blockReasonPrefixCmt,
            notiTypeCmt = notiTypeCmt,
            matchedDcconToken = matchedDcconToken,
            matchedVoiceIdComment = matchedVoiceIdComment,
            suspiciousUrlInComment = suspiciousUrlInComment,
            spamCodeMatchComment = spamCodeMatchComment,
            debugDetail = debugDetail
        )

        val dbBlockReason = presentation.detailedBlockReason

        if (config.isExpertMode && config.isSnapshotBlocked) {
            if (saveSnapshotFn != null && GlobalBotState.tryLockBlockSnapshot(config.scanScopeId, botId, gallType, gallId, postNumStr)) {
                try {
                    val path = saveSnapshotFn()
                    if (path != null) {
                        blockHistorySnapshotPath = path
                        dbSnapshotPath = path
                    }
                } finally {
                    GlobalBotState.unlockBlockSnapshot(config.scanScopeId, botId, gallType, gallId, postNumStr)
                }
            }
        }

        if (!isValidDcCommentNo(commentNo)) {
            sendLog("[댓글 처리 건너뜀] 유효하지 않은 댓글 번호: $commentNo (게시글: $postNumStr) / 정책: ${actionConfig.sourceLabel}", botId)
            return BlockExecutionResult(
                blockReason = null,
                snapshotPath = null,
                success = true,
                response = "{\"result\":\"skipped\",\"reason\":\"invalid_comment_no\"}",
                deletesTarget = false,
                mode = actionConfig.mode
            )
        }

        if (actionConfig.mode == ModerationActionMode.HOLD && GlobalBotState.hasHoldHistory(gallType, gallId, postNumStr, "COMMENT", commentNo)) {
            if (config.isDebugMode) sendLog("[디버그][보류중복] 댓글 보류 기록이 이미 있어 건너뜀 → 번호: $commentNo (게시글: $postNumStr)", botId)
            return BlockExecutionResult(
                blockReason = dbBlockReason,
                snapshotPath = null,
                success = true,
                response = "{\"result\":\"skipped\",\"reason\":\"duplicate_hold\"}",
                deletesTarget = false,
                mode = ModerationActionMode.HOLD
            )
        }

        if (config.isDebugMode) {
            val requestLabel = when (actionConfig.mode) { ModerationActionMode.DELETE_ONLY -> "삭제요청"; ModerationActionMode.HOLD -> "보류처리"; else -> "차단요청" }
            sendLog("[디버그][$requestLabel] 댓글 처리 시작 → 번호: $commentNo (게시글: $postNumStr) / 사유: ${dbBlockReason ?: actionConfig.blockReasonText} / 정책: ${actionConfig.sourceLabel}", botId)
        }
        val failureKey = moderationFailureKey(botId, gallType, gallId, postNumStr, "COMMENT", commentNo, actionConfig)
        if (shouldSuppressModerationRetry(failureKey)) {
            if (config.isDebugMode) sendLog("[디버그][처리 재시도 보류] 최근 실패한 댓글 처리 재시도를 잠시 건너뜀 → 번호: $commentNo (게시글: $postNumStr) / 정책: ${actionConfig.sourceLabel}", botId)
            return BlockExecutionResult(
                blockReason = null,
                snapshotPath = null,
                success = true,
                response = "{\"result\":\"skipped\",\"reason\":\"recent_failure_throttle\"}",
                deletesTarget = false,
                mode = actionConfig.mode
            )
        }
        val actionResponse = executeClaimedModerationAction(
            botId = botId,
            gallType = gallType,
            gallId = gallId,
            postNum = postNumStr,
            targetType = "COMMENT",
            targetNo = commentNo,
            actionKind = moderationClaimActionKind(actionConfig.mode.name, "COMMENT", actionConfig.deletePostOnBlock),
        ) {
            executeModerationAction(
                actionConfig = actionConfig,
                cookie = cookie,
                pcPostDetailUrl = pcPostDetailUrl,
                tokenToUse = tokenToUse,
                gallId = gallId,
                targetNo = commentNo,
                parentPostNo = postNumStr,
                gallType = gallType
            )
        }
        val actionSucceeded = isModerationActionSuccess(actionResponse)
        if (!actionSucceeded) rememberModerationFailure(failureKey)
        if (config.isDebugMode) {
            val modeLabel = when (actionConfig.mode) { ModerationActionMode.DELETE_ONLY -> "삭제요청"; ModerationActionMode.HOLD -> "보류처리"; else -> "차단요청" }
            sendLog("[디버그][$modeLabel] 댓글 처리 ${if (actionSucceeded) "성공" else "실패"} → 번호: $commentNo / 응답: ${actionResponse.take(300)}", botId)
        }

        if (actionSucceeded) {
            val actionLabel = when (actionConfig.mode) {
                ModerationActionMode.HOLD -> "보류"
                ModerationActionMode.DELETE_ONLY -> "삭제"
                else -> "차단"
            }
            val processingLogCategory = if (presentation.notificationType == "ai") {
                "AI 필터 $actionLabel 처리"
            } else {
                presentation.logCategory.replace("차단", actionLabel)
            }
            val processingNotificationTitle = if (presentation.notificationType == "ai") {
                "AI 필터 $actionLabel 처리됨"
            } else {
                presentation.notificationTitle.replace("차단됨", "${actionLabel} 처리됨")
            }
            val processingNotificationMessage = if (presentation.notificationType == "ai") {
                "AI 필터로 댓글을 ${actionLabel} 처리했습니다."
            } else {
                presentation.notificationMessage
                    .replace("차단되었습니다", "${actionLabel} 처리되었습니다")
                    .replace("차단했습니다", "${actionLabel} 처리했습니다")
            }
            logBlock(botId, processingLogCategory, presentation.logMessage)
            notifyIfEnabled(
                presentation.notificationType,
                processingNotificationTitle,
                blockNotificationText(processingNotificationMessage, presentation.logMessage, presentation.detailedBlockReason)
            )

            if (actionConfig.mode == ModerationActionMode.HOLD) {
                persistModerationHistoryOrLog(botId) {
                    GlobalBotState.saveHoldHistory(
                    actorBotId = botId,
                    scopeId = config.scanScopeId,
                    gallType = gallType,
                    gallId = gallId,
                    postNum = postNumStr,
                    targetType = "COMMENT",
                    targetNo = commentNo,
                    targetAuthor = cmtDisplayAuthor,
                    targetContent = commentMemo,
                    holdReason = dbBlockReason,
                    snapshotPath = blockHistorySnapshotPath,
                    creationDate = commentDate
                )
                }
            } else {
                persistModerationHistoryOrLog(botId) {
                    GlobalBotState.saveBlockHistory(
                    actorBotId = botId,
                    scopeId = config.scanScopeId,
                    gallType = gallType,
                    gallId = gallId,
                    postNum = postNumStr,
                    targetType = "COMMENT",
                    targetNo = commentNo,
                    targetAuthor = cmtDisplayAuthor,
                    targetContent = commentMemo,
                    blockReason = "[$actionLabel] $dbBlockReason",
                    snapshotPath = blockHistorySnapshotPath,
                    creationDate = commentDate
                )
                }
            }
        } else {
            val modeLabel = when (actionConfig.mode) { ModerationActionMode.DELETE_ONLY -> "삭제"; ModerationActionMode.HOLD -> "보류"; else -> "차단" }
            sendLog("[$modeLabel 실패] 댓글 번호: $commentNo (게시글: $postNumStr) / 정책: ${actionConfig.sourceLabel} / 응답: ${moderationResponseForLog(actionResponse)}", botId)
        }

        return BlockExecutionResult(
            blockReason = if (actionSucceeded) dbBlockReason else null,
            snapshotPath = if (actionSucceeded) dbSnapshotPath else null,
            success = actionSucceeded,
            response = actionResponse,
            deletesTarget = actionConfig.mode == ModerationActionMode.DELETE_ONLY || (actionConfig.mode != ModerationActionMode.HOLD && actionConfig.deletePostOnBlock),
            mode = actionConfig.mode
        )
    }

    private fun isModerationActionSuccess(response: String): Boolean {
        return classifyModerationClaimStatus(response) == ClaimStatus.SUCCEEDED
    }

    private fun filterDcUserComments(
        comments: JSONArray?,
        botId: String,
        debugMode: Boolean,
        contextLabel: String
    ): JSONArray? {
        if (comments == null) return null
        val filtered = JSONArray()
        var systemExcludedCount = 0
        var deletedExcludedCount = 0
        for (i in 0 until comments.length()) {
            val comment = comments.optJSONObject(i) ?: continue
            if (isDcSystemComment(comment)) {
                systemExcludedCount++
                continue
            }
            if (isDcDeletedComment(comment)) {
                deletedExcludedCount++
                continue
            }
            filtered.put(comment)
        }
        val excludedCount = systemExcludedCount + deletedExcludedCount
        if (excludedCount > 0 && debugMode) {
            sendLog("[디버그][댓글 제외] $contextLabel / 시스템 ${systemExcludedCount}개, 삭제 흔적 ${deletedExcludedCount}개 제외 / 검사 대상 ${filtered.length()}개", botId)
        }
        return filtered
    }

    private fun isDcDeletedComment(comment: JSONObject): Boolean {
        val deletedYn = comment.optString("del_yn", "").trim()
        val deleteType = comment.optString("is_delete", "0").trim()
        return deletedYn.equals("Y", ignoreCase = true) ||
            (deleteType.isNotBlank() && deleteType != "0")
    }

    private fun isDcSystemComment(comment: JSONObject): Boolean {
        val no = comment.optString("no", "").trim()
        val nickType = comment.optString("nicktype", "").trim()
        val gallogIcon = comment.optString("gallog_icon", "")
        val replyWrite = comment.optString("reply_w", "").trim()
        val userId = comment.optString("user_id", "").trim()
        val ip = comment.optString("ip", "").trim()
        val regDate = comment.optString("reg_date", "").trim()
        return nickType.equals("COMMENT_BOY", ignoreCase = true) ||
            no == "0" ||
            gallogIcon.contains("cmtboy", ignoreCase = true) ||
            (replyWrite.equals("N", ignoreCase = true) && userId.isBlank() && ip.isBlank() && regDate.isBlank())
    }

    private fun isValidDcCommentNo(commentNo: String): Boolean {
        val normalized = commentNo.trim()
        return normalized.isNotBlank() && normalized != "0" && normalized.all { it.isDigit() }
    }

    private fun moderationFailureKey(
        botId: String,
        gallType: String,
        gallId: String,
        postNo: String,
        targetType: String,
        targetNo: String,
        actionConfig: ModerationActionConfig
    ): String = listOf(botId, gallType, gallId, postNo, targetType, targetNo, actionConfig.mode.name, actionConfig.sourceLabel).joinToString(":")

    private fun shouldSuppressModerationRetry(key: String): Boolean {
        val now = System.currentTimeMillis()
        val lastFailedAt = recentModerationFailures[key] ?: return false
        if (now - lastFailedAt <= moderationFailureRetrySuppressMs) return true
        recentModerationFailures.remove(key)
        return false
    }

    private fun rememberModerationFailure(key: String) {
        recentModerationFailures[key] = System.currentTimeMillis()
        if (recentModerationFailures.size > 500) {
            val cutoff = System.currentTimeMillis() - moderationFailureRetrySuppressMs
            recentModerationFailures.entries.removeIf { it.value < cutoff }
        }
    }

    private fun moderationResponseForLog(response: String): String {
        val trimmed = response.trim()
        return runCatching {
            val json = JSONObject(trimmed)
            val result = json.optString("result", "").ifBlank { "unknown" }
            val msg = json.optString("msg", json.optString("message", ""))
            buildString {
                append("result=").append(result)
                if (msg.isNotBlank()) append(" / msg=").append(msg)
                val code = json.optString("code", "")
                if (code.isNotBlank()) append(" / code=").append(code)
            }.ifBlank { trimmed.take(300) }
        }.getOrElse { trimmed.take(300) }
    }

    private fun executeBlockRequest(
        cookie: String,
        pcPostDetailUrl: String,
        tokenToUse: String,
        gallId: String,
        targetNo: String,
        parentPostNo: String,
        blockDuration: String,
        blockReasonText: String,
        delChk: String,
        gallType: String
    ): String {
        val blockUrl = when (gallType) {
            "M" -> "https://gall.dcinside.com/ajax/minor_manager_board_ajax/update_avoid_list"
            "MI" -> "https://gall.dcinside.com/ajax/mini_manager_board_ajax/update_avoid_list"
            else -> "https://gall.dcinside.com/ajax/manager_board_ajax/update_avoid_list"
        }

        return Jsoup.connect(blockUrl)
            .timeout(MODERATION_REQUEST_TIMEOUT_MS)
            .userAgent("Mozilla/5.0")
            .header("Cookie", cookie)
            .header("Referer", pcPostDetailUrl)
            .header("X-Requested-With", "XMLHttpRequest")
            .data("ci_t", tokenToUse)
            .data("id", gallId)
            .data("nos[]", targetNo)
            .data("parent", parentPostNo)
            .data("avoid_hour", blockDuration)
            .data("avoid_reason", "0")
            .data("avoid_reason_txt", blockReasonText)
            .data("del_chk", delChk)
            .data("_GALLTYPE_", gallType)
            .data("avoid_type_chk", "1")
            .ignoreContentType(true)
            .method(org.jsoup.Connection.Method.POST)
            .gatedExecute()
            .body()
    }

    private fun executeDeleteCommentRequest(
        cookie: String,
        pcPostDetailUrl: String,
        tokenToUse: String,
        gallId: String,
        postNo: String,
        commentNo: String,
        gallType: String
    ): String {
        val deleteUrl = when (gallType) {
            "M" -> "https://gall.dcinside.com/ajax/minor_manager_board_ajax/delete_comment"
            "MI" -> "https://gall.dcinside.com/ajax/mini_manager_board_ajax/delete_comment"
            else -> "https://gall.dcinside.com/ajax/manager_board_ajax/delete_comment"
        }

        return Jsoup.connect(deleteUrl)
            .timeout(MODERATION_REQUEST_TIMEOUT_MS)
            .userAgent(dcUserAgent)
            .header("Cookie", cookie)
            .header("Referer", pcPostDetailUrl)
            .header("X-Requested-With", "XMLHttpRequest")
            .data("ci_t", tokenToUse)
            .data("id", gallId)
            .data("_GALLTYPE_", gallType)
            .data("pno", postNo)
            .data("cmt_nos[]", commentNo)
            .ignoreContentType(true)
            .method(org.jsoup.Connection.Method.POST)
            .gatedExecute()
            .body()
    }

    private fun executeDeletePostRequest(
        cookie: String,
        listRefererUrl: String,
        gallId: String,
        targetNo: String,
        gallType: String,
        botId: String? = null,
        isDebugMode: Boolean = false
    ): String {
        val deleteUrl = when (gallType) {
            "M" -> "https://gall.dcinside.com/ajax/minor_manager_board_ajax/delete_list"
            "MI" -> "https://gall.dcinside.com/ajax/mini_manager_board_ajax/delete_list"
            else -> "https://gall.dcinside.com/ajax/manager_board_ajax/delete_list"
        }
        val ciToken = extractCookieValue(cookie, "ci_c") ?: ""

        if (isDebugMode && botId != null) {
            sendLog(
                "[디버그][삭제] 게시글 삭제 요청 / gallType=$gallType / gallId=$gallId / 글번호=$targetNo / url=$deleteUrl / referer=$listRefererUrl / ci_t=${if (ciToken.isNotBlank()) "present" else "blank"}",
                botId
            )
        }

        return Jsoup.connect(deleteUrl)
            .timeout(MODERATION_REQUEST_TIMEOUT_MS)
            .userAgent(dcUserAgent)
            .header("Cookie", cookie)
            .header("Referer", listRefererUrl)
            .header("Origin", "https://gall.dcinside.com")
            .header("X-Requested-With", "XMLHttpRequest")
            .data("ci_t", ciToken)
            .data("id", gallId)
            .data("nos[]", targetNo)
            .data("_GALLTYPE_", gallType)
            .ignoreContentType(true)
            .method(org.jsoup.Connection.Method.POST)
            .gatedExecute()
            .body()
    }

    private fun extractCookieValue(cookieHeader: String, key: String): String? {
        return cookieHeader
            .split(';')
            .map { it.trim() }
            .firstOrNull { it.startsWith("$key=") }
            ?.substringAfter('=', "")
            ?.takeIf { it.isNotBlank() }
    }

    private fun buildPostBlockPresentation(
        postNumStr: String,
        postAuthor: String,
        postNick: String,
        postDisplayAuthor: String,
        isBlacklistedUserId: Boolean,
        isBlacklistedUserNick: Boolean,
        blockReasonPrefix: String?,
        notiType: String?,
        matchedVoiceIdPost: String?,
        matchedImageAlt: String?,
        matchedDcconToken: String?,
        aiDecision: AiFilterDecision?,
        aiReviewReason: String?,
        suspiciousUrlInPost: String?,
        spamCodeMatchPost: String?,
        debugDetail: String?,
    ): BlockPresentation {
        return when {
            isBlacklistedUserId -> BlockPresentation(
                blockReason = "ID 블랙리스트 ($postAuthor)",
                detailedBlockReason = "ID/IP 블랙리스트 일치 ($postAuthor)",
                logCategory = "ID/IP 필터 차단!",
                logMessage = "번호: $postNumStr (작성자: $postDisplayAuthor)",
                notificationType = "user",
                notificationTitle = "유저 차단됨",
                notificationMessage = "ID/IP 블랙리스트에 의해 게시글이 차단되었습니다."
            )

            isBlacklistedUserNick -> BlockPresentation(
                blockReason = "닉네임 블랙리스트 ($postNick)",
                detailedBlockReason = "닉네임 블랙리스트 일치 ($postNick)",
                logCategory = "닉네임 필터 차단!",
                logMessage = "번호: $postNumStr (작성자: $postDisplayAuthor)",
                notificationType = "nickname",
                notificationTitle = "닉네임 차단됨",
                notificationMessage = "닉네임 블랙리스트에 의해 게시글이 차단되었습니다."
            )

            aiDecision != null || aiReviewReason != null -> BlockPresentation(
                blockReason = if (aiDecision?.type == AiFilterDecisionType.BLOCK) "AI 필터 작동" else "AI 필터 검토 필요",
                detailedBlockReason = formatAiBlockReason(debugDetail ?: aiReviewReason ?: aiDecision?.reason ?: "AI 필터 검토 필요"),
                logCategory = if (aiDecision?.type == AiFilterDecisionType.BLOCK) "AI 필터 작동" else "AI 필터 검토",
                logMessage = "번호: $postNumStr",
                notificationType = "ai",
                notificationTitle = if (aiDecision?.type == AiFilterDecisionType.BLOCK) "AI 필터 작동" else "AI 검토 필요",
                notificationMessage = if (aiDecision?.type == AiFilterDecisionType.BLOCK) {
                    "AI 필터로 게시글을 차단했습니다."
                } else {
                    aiReviewReason ?: aiDecision?.reason ?: "AI 필터가 검토 대상으로 분류했습니다."
                }
            )

            blockReasonPrefix != null -> BlockPresentation(
                blockReason = blockReasonPrefix,
                detailedBlockReason = debugDetail ?: blockReasonPrefix,
                logCategory = "$blockReasonPrefix 차단!",
                logMessage = "번호: $postNumStr",
                notificationType = notiType ?: "keyword",
                notificationTitle = if (blockReasonPrefix == "특수문자 필터") "특수문자 차단됨" else "${notiType ?: "keyword"} 차단됨",
                notificationMessage = "$blockReasonPrefix 사유로 게시글이 차단되었습니다."
            )

            matchedDcconToken != null -> BlockPresentation(
                blockReason = "금지 디시콘 첨부",
                detailedBlockReason = "금지 디시콘 감지 (${matchedDcconToken.take(48)})",
                logCategory = "디시콘 필터 차단!",
                logMessage = "번호: $postNumStr / token: ${matchedDcconToken.take(48)}",
                notificationType = "image",
                notificationTitle = "디시콘 차단됨",
                notificationMessage = "금지된 디시콘이 포함된 게시글이 차단되었습니다."
            )

            matchedVoiceIdPost != null -> BlockPresentation(
                blockReason = "금지 보플 첨부",
                detailedBlockReason = "금지 보이스 ID 감지 ($matchedVoiceIdPost)",
                logCategory = "보이스 필터 차단!",
                logMessage = "번호: $postNumStr",
                notificationType = "voice",
                notificationTitle = "보이스 차단됨",
                notificationMessage = "금지된 보플이 포함된 게시글이 차단되었습니다."
            )

            matchedImageAlt != null -> BlockPresentation(
                blockReason = "금지 이미지 첨부",
                detailedBlockReason = "금지 이미지 alt 감지 ($matchedImageAlt)",
                logCategory = "이미지 필터 차단!",
                logMessage = "번호: $postNumStr",
                notificationType = "image",
                notificationTitle = "이미지 차단됨",
                notificationMessage = "금지된 이미지가 포함된 게시글이 차단되었습니다."
            )

            suspiciousUrlInPost != null -> BlockPresentation(
                blockReason = "외부 URL 차단",
                detailedBlockReason = "허용되지 않은 URL 감지 ($suspiciousUrlInPost)",
                logCategory = "URL 필터 차단!",
                logMessage = "번호: $postNumStr / URL: $suspiciousUrlInPost",
                notificationType = "url",
                notificationTitle = "URL 차단됨",
                notificationMessage = "허용되지 않은 링크가 포함된 게시글이 차단되었습니다."
            )

            spamCodeMatchPost != null -> BlockPresentation(
                blockReason = "스팸코드 감지",
                detailedBlockReason = "스팸코드 감지값 ($spamCodeMatchPost)",
                logCategory = "스팸코드 필터 차단!",
                logMessage = "번호: $postNumStr",
                notificationType = "spam",
                notificationTitle = "스팸코드 차단됨",
                notificationMessage = "난독화 스팸코드가 감지되어 게시글이 차단되었습니다."
            )

            else -> BlockPresentation(
                blockReason = "금지어 포함",
                detailedBlockReason = debugDetail ?: "금지어 감지",
                logCategory = "금지어 필터 차단!",
                logMessage = "번호: $postNumStr",
                notificationType = "keyword",
                notificationTitle = "금지어 차단됨",
                notificationMessage = "금지어가 포함된 게시글이 차단되었습니다."
            )
        }
    }

    private fun buildCommentBlockPresentation(
        cmtDisplayAuthor: String,
        cmtNick: String,
        isBlacklistedCmtUserId: Boolean,
        isBlacklistedCmtUserNick: Boolean,
        blockReasonPrefixCmt: String?,
        notiTypeCmt: String?,
        matchedDcconToken: String?,
        matchedVoiceIdComment: String?,
        suspiciousUrlInComment: String?,
        spamCodeMatchComment: String?,
        debugDetail: String?
    ): BlockPresentation {
        return when {
            isBlacklistedCmtUserId -> BlockPresentation(
                blockReason = "악플(ID/IP 차단)",
                detailedBlockReason = "댓글 작성자 ID/IP 블랙리스트 일치 ($cmtDisplayAuthor)",
                logCategory = "ID/IP 필터 댓글 차단",
                logMessage = "작성자: $cmtDisplayAuthor",
                notificationType = "user",
                notificationTitle = "유저 차단됨",
                notificationMessage = "ID/IP 블랙리스트에 의해 댓글이 차단되었습니다."
            )

            isBlacklistedCmtUserNick -> BlockPresentation(
                blockReason = "악플(닉네임 차단)",
                detailedBlockReason = "댓글 작성자 닉네임 블랙리스트 일치 ($cmtNick)",
                logCategory = "닉네임 필터 댓글 차단",
                logMessage = "작성자: $cmtDisplayAuthor",
                notificationType = "nickname",
                notificationTitle = "닉네임 차단됨",
                notificationMessage = "닉네임 블랙리스트에 의해 댓글이 차단되었습니다."
            )

            notiTypeCmt == "ai" -> BlockPresentation(
                blockReason = "AI 필터 작동",
                detailedBlockReason = formatAiBlockReason(debugDetail ?: blockReasonPrefixCmt ?: "AI 필터 작동"),
                logCategory = "AI 필터 작동",
                logMessage = "작성자: $cmtDisplayAuthor",
                notificationType = "ai",
                notificationTitle = "AI 필터 작동",
                notificationMessage = "AI 필터로 댓글을 차단했습니다."
            )

            blockReasonPrefixCmt != null -> BlockPresentation(
                blockReason = "악플($blockReasonPrefixCmt)",
                detailedBlockReason = debugDetail ?: blockReasonPrefixCmt,
                logCategory = "$blockReasonPrefixCmt 차단!",
                logMessage = "작성자: $cmtDisplayAuthor",
                notificationType = notiTypeCmt ?: "keyword",
                notificationTitle = if (blockReasonPrefixCmt == "특수문자 필터") "특수문자 차단됨" else "${notiTypeCmt ?: "keyword"} 차단됨",
                notificationMessage = "$blockReasonPrefixCmt 사유로 댓글이 차단되었습니다."
            )

            matchedVoiceIdComment != null -> BlockPresentation(
                blockReason = "악플(보이스 첨부)",
                detailedBlockReason = "댓글 금지 보이스 ID 감지 ($matchedVoiceIdComment)",
                logCategory = "보이스 필터 댓글 차단!",
                logMessage = "작성자: $cmtDisplayAuthor",
                notificationType = "voice",
                notificationTitle = "보이스 차단됨",
                notificationMessage = "금지된 보플이 포함된 댓글이 차단되었습니다."
            )

            suspiciousUrlInComment != null -> BlockPresentation(
                blockReason = "악플(URL 차단)",
                detailedBlockReason = "댓글 허용되지 않은 URL 감지 ($suspiciousUrlInComment)",
                logCategory = "URL 필터 댓글 차단!",
                logMessage = "작성자: $cmtDisplayAuthor / URL: $suspiciousUrlInComment",
                notificationType = "url",
                notificationTitle = "URL 차단됨",
                notificationMessage = "허용되지 않은 링크가 포함된 댓글이 차단되었습니다."
            )

            spamCodeMatchComment != null -> BlockPresentation(
                blockReason = "악플(스팸코드)",
                detailedBlockReason = "댓글 스팸코드 감지값 ($spamCodeMatchComment)",
                logCategory = "스팸코드 필터 댓글 차단!",
                logMessage = "작성자: $cmtDisplayAuthor",
                notificationType = "spam",
                notificationTitle = "스팸코드 차단됨",
                notificationMessage = "난독화 스팸코드가 포함된 댓글이 차단되었습니다."
            )

            else -> BlockPresentation(
                blockReason = "악플(금지어)",
                detailedBlockReason = debugDetail ?: "댓글 금지어 감지",
                logCategory = "금지어 필터 댓글 차단!",
                logMessage = "작성자: $cmtDisplayAuthor",
                notificationType = "keyword",
                notificationTitle = "금지어 차단됨",
                notificationMessage = "금지어가 포함된 댓글이 차단되었습니다."
            )
        }
    }
}
