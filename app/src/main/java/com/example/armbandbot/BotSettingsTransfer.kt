package com.heyheyon.armbandbot

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.UUID

private const val BOT_SETTINGS_EXPORT_VERSION = 1
private val BOT_SETTINGS_APP_VERSION: String
    get() = ARMBANDBOT_APP_VERSION
private const val BOT_SETTINGS_FILE_TYPE = "armbandbot_bot_settings"
internal const val BOT_SETTINGS_MAX_IMPORT_BYTES = 1024 * 1024
private val DEFAULT_URL_WHITELIST = setOf("dcinside.com", "dcinside.kr", "youtube.com", "youtu.be")

internal val EXPORTABLE_STRING_KEYS = listOf(
    JEV_PROMPT, AI_TARGETS, RENEW_IDS, RENEW_REASON, RENEW_GALLERY,
    RUN_SCHEDULE_WINDOWS_JSON_KEY,
    BUMP_RULES_KEY, MOVE_RULES_KEY, "remote_lists_kind", "remote_lists_url",
    "target_urls",
    "search_type",
    "block_process_mode",
    "block_reason_text",
    "kkang_detection_mode",
    "pum_block_process_mode",
    "pum_block_reason_text",
    REPEAT_PROCESS_MODE_KEY, REPEAT_REASON_KEY, RATE_MODE_KEY, RATE_REASON_KEY
) + ORDERED_MULTILINE_SETTING_KEYS.map(::orderedMultilineTextKey) + REMOTE_CHANNEL_EXPORT_STRING_KEYS

internal val EXPORTABLE_BOOLEAN_KEYS = listOf(
    AI_GUEST_ONLY,
    REPEAT_CONTENT_ENABLED_KEY, RATE_ENABLED_KEY, RATE_YUDONG_KEY, RATE_KKANG_KEY, RATE_CUSTOM_KEY, RATE_DELETE_KEY,
    REPEAT_ENABLED_KEY, REPEAT_OBSERVE_KEY, REPEAT_YUDONG_KEY, REPEAT_KKANG_KEY,
    REPEAT_CUSTOM_ACTION_KEY, REPEAT_DELETE_POST_KEY,
    WORD_FILTER_ENABLED_KEY, YUDONG_FILTER_ENABLED_KEY,
    "noti_master", "noti_keyword", "noti_user", "noti_nickname", "noti_yudong", "noti_kkang",
    "noti_url", "noti_image", "noti_voice", "noti_spam", "delete_post_on_block", "delete_only_mode",
    "is_search_mode", "is_user_filter_mode", "is_nickname_filter_mode",
    "is_yudong_post_block", "is_yudong_comment_block", "is_yudong_image_block", "is_yudong_dc_media_block", "is_yudong_voice_block",
    "is_kkang_filter_mode", "is_kkang_post_block", "is_kkang_comment_block", "is_kkang_image_block", "is_kkang_dc_media_block", "is_kkang_voice_block",
    "is_url_filter_mode", "is_image_filter_mode", "is_dccon_filter_mode", "is_voice_filter_mode", "is_spam_code_filter_mode", "is_special_char_filter_mode",
    "is_pum_source_filter_mode", "pum_recheck_every_cycle", ALL_POSTS_RECHECK_KEY,
    "pum_block_all_posts", "pum_use_custom_action_config", "pum_delete_only_mode", "pum_delete_post_on_block",
    "independent_scan_state_enabled", "run_schedule_enabled",
    BUMP_ENABLED_KEY, MOVE_ENABLED_KEY, REMOTE_ENABLED_KEY, RECOMMEND_GUARD_ENABLED, RENEW_ON,
    "bypass_ignore_case_enabled", "bypass_unicode_normalization_enabled",
    "is_debug_mode", "is_expert_mode", "is_snapshot_blocked", "is_snapshot_all"
) + REMOTE_CHANNEL_EXPORT_BOOLEAN_KEYS

internal val EXPORTABLE_INT_KEYS = listOf(
    JEV_REVIEW, JEV_BLOCK, AI_DAILY_LIMIT,
    "gallery_setting_mobile_time_minutes", "gallery_setting_mobile_ips_time_minutes",
    RECOMMEND_GUARD_SECONDS, RECOMMEND_GUARD_COUNT, RENEW_HOURS, RENEW_LEAD, RENEW_INTERVAL,
    RATE_IP_SECONDS_KEY, RATE_IP_COUNT_KEY, RATE_UID_SECONDS_KEY, RATE_UID_COUNT_KEY, RATE_DURATION_KEY,
    REPEAT_WINDOW_KEY, REPEAT_COUNT_KEY, REPEAT_SIMILARITY_KEY, REPEAT_MIN_LENGTH_KEY, REPEAT_DURATION_KEY,
    "block_duration_hours", "kkang_post_min", "kkang_comment_min", "kkang_total_min", "spam_code_length",
    "image_filter_threshold", "scan_page_count", "snapshot_keep_days", "pum_block_duration_hours",
    "run_schedule_start_minute", "run_schedule_end_minute", "remote_lists_interval_minutes"
) + REMOTE_CHANNEL_EXPORT_INT_KEYS

// Absence means inherit the bot's defaults; writing a fixed value changes future behaviour.
private val INHERITED_ACTION_KEYS = setOf(REPEAT_DURATION_KEY, REPEAT_DELETE_POST_KEY, RATE_DURATION_KEY, RATE_DELETE_KEY)

internal val EXPORTABLE_FLOAT_KEYS = listOf(
    "delay_post_min_sec", "delay_post_max_sec", "delay_page_min_sec",
    "delay_page_max_sec", "delay_cycle_min_sec", "delay_cycle_max_sec"
)

internal val EXPORTABLE_STRING_SET_KEYS = listOf(
    "normal", "bypass", "search_keywords", "user_blacklist", "user_whitelist",
    "nickname_blacklist", "nickname_bypass_blacklist", "nickname_whitelist", "url_whitelist", "block_exempt_post_numbers", "image_alt_blacklist", "dccon_blacklist", "voice_blacklist", "special_char_whitelist"
)

data class BotSettingsExport(
    val schemaVersion: Int = BOT_SETTINGS_CURRENT_SCHEMA_VERSION,
    val exportVersion: Int = BOT_SETTINGS_EXPORT_VERSION,
    val exportedByAppVersion: String = BOT_SETTINGS_APP_VERSION,
    val botName: String,
    val strings: Map<String, String>,
    val booleans: Map<String, Boolean>,
    val ints: Map<String, Int>,
    val floats: Map<String, Float>,
    val stringSets: Map<String, List<String>>
)

fun defaultBotUrlWhitelist(): Set<String> = DEFAULT_URL_WHITELIST

internal fun exportStringSetValues(key: String, storedValues: Set<String>?): List<String> {
    val values = storedValues ?: if (key == "url_whitelist") DEFAULT_URL_WHITELIST else emptySet()
    return values
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
}

fun exportBotSettings(context: Context, botId: String): BotSettingsExport {
    val botPref = context.getSharedPreferences("bot_prefs_$botId", Context.MODE_PRIVATE)
    return exportBotSettings(botPref)
}

internal fun exportBotSettings(botPref: SharedPreferences): BotSettingsExport {
    migrateBotSettingsToCurrentVersion(botPref)
    return BotSettingsExport(
        botName = botPref.getString("bot_name", "이름 없는 봇") ?: "이름 없는 봇",
        strings = EXPORTABLE_STRING_KEYS.associateWithNotNull { key -> botPref.getString(key, null) },
        booleans = EXPORTABLE_BOOLEAN_KEYS.filter { it !in INHERITED_ACTION_KEYS || botPref.contains(it) }
            .associateWith { key -> botPref.getBoolean(key, defaultBooleanValue(key)) },
        ints = EXPORTABLE_INT_KEYS.filter { it !in INHERITED_ACTION_KEYS || botPref.contains(it) }
            .associateWith { key -> botPref.getInt(key, defaultIntValue(key)) },
        floats = EXPORTABLE_FLOAT_KEYS.associateWith { key -> botPref.getFloat(key, defaultFloatValue(key)) },
        stringSets = EXPORTABLE_STRING_SET_KEYS.associateWith { key ->
            exportStringSetValues(key, botPref.getStringSet(key, null))
        }
    )
}

fun writeBotSettingsJson(context: Context, uriString: String, export: BotSettingsExport) {
    val uri = android.net.Uri.parse(uriString)
    val json = export.toJson().toString(2)
    context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
        writer.write(json)
    } ?: error("파일을 열 수 없습니다.")
}

fun importBotSettingsAsNewBot(context: Context, uriString: String): String {
    val uri = android.net.Uri.parse(uriString)
    val jsonText = context.contentResolver.openInputStream(uri)?.use(::readBoundedUtf8)
        ?: error("파일을 읽을 수 없습니다.")

    val json = JSONObject(jsonText)
    validateBotSettingsFileType(json)
    val imported = parseAndMigrateBotSettingsExport(json)
    val newBotId = "bot_${UUID.randomUUID()}"
    val botPref = context.getSharedPreferences("bot_prefs_$newBotId", Context.MODE_PRIVATE)
    applyImportedSettings(botPref, imported)
    botPref.edit().putBoolean(BUMP_ENABLED_KEY, false).putBoolean(MOVE_ENABLED_KEY, false).putBoolean(REMOTE_ENABLED_KEY, false).apply()
    migrateBotSettingsToCurrentVersion(botPref)

    val masterPref = context.getSharedPreferences("bot_master", Context.MODE_PRIVATE)
    val botIds = (masterPref.getString("bot_ids_list", "") ?: "")
        .split(",")
        .filter { it.isNotBlank() }
        .toMutableList()
    botIds.add(newBotId)
    masterPref.edit().putString("bot_ids_list", botIds.joinToString(",")).apply()

    return newBotId
}

internal fun readBoundedUtf8(
    input: InputStream,
    maxBytes: Int = BOT_SETTINGS_MAX_IMPORT_BYTES,
): String {
    require(maxBytes > 0) { "설정 가져오기 크기 제한이 올바르지 않습니다." }
    val output = ByteArrayOutputStream(minOf(maxBytes, 8192))
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        require(total <= maxBytes) { "설정 파일은 1 MiB 이하여야 합니다." }
        output.write(buffer, 0, read)
    }
    val decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    return runCatching { decoder.decode(ByteBuffer.wrap(output.toByteArray())).toString() }
        .getOrElse { throw IllegalArgumentException("설정 파일이 올바른 UTF-8이 아닙니다.", it) }
}

private fun applyImportedSettings(botPref: SharedPreferences, imported: BotSettingsExport) {
    val editor = botPref.edit()
    editor.clear()
    prepareImportedSettingsForNewBot(imported).forEach { (key, value) ->
        when (value) {
            is Boolean -> editor.putBoolean(key, value)
            is Int -> editor.putInt(key, value)
            is Float -> editor.putFloat(key, value)
            is String -> editor.putString(key, value)
            is Set<*> -> @Suppress("UNCHECKED_CAST") editor.putStringSet(key, value as Set<String>)
        }
    }
    editor.apply()
}

internal fun prepareImportedSettingsForNewBot(imported: BotSettingsExport): Map<String, Any> {
    val values = buildMap<String, Any?> {
        put("bot_name", imported.botName.trim().ifBlank { "가져온 봇" })
        putAll(imported.strings)
        putAll(imported.booleans)
        putAll(imported.ints)
        putAll(imported.floats)
        imported.stringSets.forEach { (key, value) ->
            put(key, value.map { it.trim() }.filter { it.isNotEmpty() }.toSet())
        }
    }
    return prepareCopiedBotSettingsSnapshot(values, values.getValue("bot_name") as String)
        .toMutableMap()
        .apply {
            this["independent_scan_state_enabled"] = false
            this["is_running"] = false
            this["should_restore_after_restart"] = false
            this[RECOMMEND_GUARD_ENABLED] = false
            this[BUMP_ENABLED_KEY] = false
            this[MOVE_ENABLED_KEY] = false
            this[REMOTE_ENABLED_KEY] = false
        }
}

internal fun BotSettingsExport.toJson(): JSONObject = JSONObject().apply {
    put("type", BOT_SETTINGS_FILE_TYPE)
    put("schemaVersion", schemaVersion)
    put("exportVersion", exportVersion)
    put("exportedByAppVersion", exportedByAppVersion)
    put("appVersion", exportedByAppVersion)
    put("botName", botName)
    put("strings", JSONObject(strings))
    put("booleans", JSONObject(booleans))
    put("ints", JSONObject(ints))
    put("floats", JSONObject(floats.mapValues { it.value.toDouble() }))
    put("stringSets", JSONObject(stringSets.mapValues { JSONArray(it.value) }))
}

private fun validateBotSettingsFileType(json: JSONObject) {
    val type = json.optString("type", "")
    require(type == BOT_SETTINGS_FILE_TYPE) { "완장봇 설정 파일이 아닙니다." }
}

internal fun JSONObject?.toStringMap(keys: List<String>): Map<String, String> =
    keys.mapNotNull { key ->
        val obj = this
        val value = if (obj != null && obj.has(key) && !obj.isNull(key)) {
            val trimmed = obj.optString(key).trim()
            val isOrderedTextKey = ORDERED_MULTILINE_SETTING_KEYS.any {
                orderedMultilineTextKey(it) == key
            }
            trimmed.takeIf { it.isNotEmpty() || isOrderedTextKey }
        } else {
            null
        }
        value?.let { key to it } ?: defaultStringValue(key)?.let { key to it }
    }.toMap()

internal fun JSONObject?.toBooleanMap(keys: List<String>): Map<String, Boolean> =
    keys.filter { it !in INHERITED_ACTION_KEYS || (this?.has(it) == true && !isNull(it)) }
        .associateWith { key -> this?.optBoolean(key, defaultBooleanValue(key)) ?: defaultBooleanValue(key) }

internal fun JSONObject?.toIntMap(keys: List<String>): Map<String, Int> =
    keys.filter { it !in INHERITED_ACTION_KEYS || (this?.has(it) == true && !isNull(it)) }
        .associateWith { key -> this?.optInt(key, defaultIntValue(key)) ?: defaultIntValue(key) }

internal fun JSONObject?.toFloatMap(keys: List<String>): Map<String, Float> =
    keys.associateWith { key -> (this?.optDouble(key, defaultFloatValue(key).toDouble()) ?: defaultFloatValue(key).toDouble()).toFloat() }

internal fun JSONObject?.toStringListMap(keys: List<String>): Map<String, List<String>> =
    keys.associateWith { key ->
        val array = this?.optJSONArray(key)
        if (array == null) {
            if (key == "url_whitelist") DEFAULT_URL_WHITELIST.toList() else emptyList()
        } else {
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }.distinct()
        }
    }

private inline fun <T> Iterable<String>.associateWithNotNull(valueSelector: (String) -> T?): Map<String, T> =
    buildMap {
        for (key in this@associateWithNotNull) {
            val value = valueSelector(key) ?: continue
            put(key, value)
        }
    }

internal fun defaultBooleanValue(key: String): Boolean = when (key) {
    REPEAT_CONTENT_ENABLED_KEY, RATE_YUDONG_KEY, RATE_KKANG_KEY, RATE_CUSTOM_KEY, RATE_DELETE_KEY,
    REPEAT_YUDONG_KEY, REPEAT_KKANG_KEY, REPEAT_CUSTOM_ACTION_KEY, REPEAT_DELETE_POST_KEY -> true
    WORD_FILTER_ENABLED_KEY, YUDONG_FILTER_ENABLED_KEY -> true
    "noti_master", "noti_keyword", "noti_user", "noti_nickname", "noti_yudong", "noti_kkang",
    "noti_url", "noti_image", "noti_voice", "noti_spam", "delete_post_on_block", "is_snapshot_blocked",
    "pum_delete_post_on_block" -> true
    else -> false
}

internal fun defaultStringValue(key: String): String? = when (key) {
    RATE_MODE_KEY -> "HOLD"
    "pum_block_process_mode" -> "BLOCK"
    else -> null
}

internal fun defaultIntValue(key: String): Int = when (key) {
    RENEW_HOURS -> 744
    RENEW_LEAD -> 1440
    RENEW_INTERVAL -> 360
    AI_DAILY_LIMIT -> 0
    JEV_REVIEW -> 70
    JEV_BLOCK -> 95
    "gallery_setting_mobile_time_minutes" -> 720
    "gallery_setting_mobile_ips_time_minutes" -> 1440
    RATE_IP_SECONDS_KEY, RATE_UID_SECONDS_KEY -> 60
    RATE_IP_COUNT_KEY -> 10
    RATE_UID_COUNT_KEY -> 5
    RATE_DURATION_KEY -> 6
    REPEAT_WINDOW_KEY -> 10
    REPEAT_COUNT_KEY -> 4
    REPEAT_SIMILARITY_KEY -> 85
    REPEAT_MIN_LENGTH_KEY -> REPEAT_DEFAULT_MIN_LENGTH
    REPEAT_DURATION_KEY -> 6
    "block_duration_hours" -> 6
    "kkang_post_min" -> 5
    "kkang_comment_min" -> 10
    "kkang_total_min" -> 15
    "spam_code_length" -> 6
    "image_filter_threshold" -> 80
    "pum_block_duration_hours" -> 6
    "scan_page_count" -> 1
    "snapshot_keep_days" -> 7
    "run_schedule_end_minute" -> 1439
    "run_schedule_start_minute" -> 0
    else -> 0
}

internal fun defaultFloatValue(key: String): Float = when (key) {
    "delay_post_min_sec" -> 1.0f
    "delay_post_max_sec" -> 2.5f
    "delay_page_min_sec" -> 2.0f
    "delay_page_max_sec" -> 4.0f
    "delay_cycle_min_sec" -> 45.0f
    "delay_cycle_max_sec" -> 90.0f
    else -> 0f
}
