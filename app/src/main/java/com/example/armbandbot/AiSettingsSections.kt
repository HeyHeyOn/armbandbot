package com.heyheyon.armbandbot

import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import com.heyheyon.armbandbot.ui.ModernSettingItem
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heyheyon.armbandbot.ui.LocalIsDarkMode
import com.heyheyon.armbandbot.ui.SettingsDetailHeader
import com.heyheyon.armbandbot.ui.botColors
import com.heyheyon.armbandbot.ui.modernSwitchColors

@Composable
internal fun AiFilterSettingsPanel(botId: String, onEnabledChange: (Boolean) -> Unit = {}, onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val p = remember(botId) { context.getSharedPreferences("bot_prefs_$botId", 0) }
    val colors = botColors(LocalIsDarkMode.current)
    val focus = LocalFocusManager.current
    val holder = rememberSaveableStateHolder()
    var page by rememberSaveable(botId) { mutableIntStateOf(0) }
    var enabled by remember(p) { mutableStateOf(p.getBoolean("is_ai_filter_mode", false)) }
    val thresholds = rememberAiNumbers(p, AiNumberGroup.THRESHOLDS)
    val limit = rememberAiNumbers(p, AiNumberGroup.LIMIT)
    val batch = rememberAiNumbers(p, AiNumberGroup.BATCH)
    var exitDrafts by remember(p) { mutableStateOf(emptyList<AiNumericDraft>()) }
    var missing by remember { mutableStateOf(emptyList<String>()) }
    fun back() {
        // Keep the Jev draft available on switch-back, but never save hidden thresholds.
        val jev = p.getString("ai_filter_provider", null) == JEV_PROVIDER
        val pending = listOfNotNull(thresholds.takeIf { jev }, limit, batch).filter { it.changed }
        if (pending.isEmpty()) onBack() else exitDrafts = pending
    }
    BackHandler { back() }
    if (exitDrafts.isNotEmpty()) AiExitConfirmation(p, exitDrafts, { exitDrafts = emptyList() }, onBack)
    if (missing.isNotEmpty()) AiMissingDialog(missing, { missing = emptyList() }) {
        missing = emptyList()
        focus.clearFocus()
        page = 0
    }
    Column(Modifier.fillMaxSize().background(colors.bg).imePadding()) {
        SettingsDetailHeader("AI 필터", colors, ::back) {
            Text(if (enabled) "켜짐" else "꺼짐", color = if (enabled) colors.success else colors.subText, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            Switch(enabled, {
                if (it) {
                    missing = aiSetupMissing(readAiClient(p))
                    if (missing.isNotEmpty()) return@Switch
                }
                enabled = it
                p.edit().putBoolean("is_ai_filter_mode", it).apply()
                onEnabledChange(it)
            }, colors = modernSwitchColors(colors),
                modifier = Modifier.testTag("ai-master").semantics { contentDescription = "AI 필터 사용" })
        }
        TabRow(page, containerColor = colors.topBar, contentColor = colors.accent,
            divider = { HorizontalDivider(color = colors.divider) }) {
            listOf("연결·기준", "검사·한도", "처리 방식").forEachIndexed { i, label ->
                Tab(page == i, onClick = { focus.clearFocus(); page = i },
                    modifier = Modifier.testTag("ai-tab-$i").heightIn(min = 48.dp),
                    selectedContentColor = colors.accent, unselectedContentColor = colors.subText) {
                    Text(label, fontSize = 14.sp, fontWeight = if (page == i) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(vertical = 12.dp))
                }
            }
        }
        holder.SaveableStateProvider("$botId-$page") {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (page) {
                    0 -> {
                        AiSetupSummary(p, enabled)
                        AiConnectionSettings(p, thresholds)
                    }
                    1 -> {
                        AiUsageCard(p, limit)
                        AiBatchOptions(p, batch)
                    }
                    else -> {
                        AiActionSummary(p, thresholds.changed)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
internal fun AiSection(content: @Composable ColumnScope.() -> Unit) {
    val colors = botColors(LocalIsDarkMode.current)
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card, contentColor = colors.text)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

// Follow the default and legacy delete-only fallbacks used by the moderation service.
internal fun aiConfiguredMode(p: SharedPreferences, custom: Boolean): String {
    val base = when {
        p.getString("block_process_mode", null) == "HOLD" -> "hold"
        p.getString("block_process_mode", null) == "DELETE" || p.getBoolean("delete_only_mode", false) -> "delete"
        else -> "block"
    }
    if (!custom) return base
    return when (p.getString("ai_block_process_mode", null)) {
        "HOLD" -> "hold"
        "DELETE" -> "delete"
        "BLOCK" -> "block"
        else -> if (!p.contains("ai_delete_only_mode")) base
            else if (p.getBoolean("ai_delete_only_mode", false)) "delete" else "block"
    }
}

internal data class AiActionDetails(val custom: Boolean, val mode: String, val duration: Int, val alsoDelete: Boolean) {
    val legacyDuration get() = mode == "block" && duration !in FILTER_BLOCK_DURATION_LABELS
    val label get() = when (mode) {
        "hold" -> "보류"
        "delete" -> "삭제만"
        else -> "${FILTER_BLOCK_DURATION_LABELS[duration] ?: "${duration}시간"} 차단" + if (alsoDelete) " 및 삭제" else ""
    }
    val summary get() = (if (custom) "개별 차단 설정" else "봇 기본") + " · " + label
    fun explain(block: Int): String {
        val result = when (mode) {
            "hold" -> "보류합니다. 자동으로 삭제하거나 차단하지 않습니다."
            "delete" -> "글이나 댓글만 삭제합니다. 작성자는 차단하지 않습니다."
            else -> "작성자를 ${FILTER_BLOCK_DURATION_LABELS[duration] ?: "${duration}시간"} 차단" +
                if (alsoDelete) "하고 글이나 댓글도 삭제합니다." else "합니다. 글이나 댓글은 삭제하지 않습니다."
        }
        return "위반 확률이 $block% 이상이면 $result"
    }
}

internal fun aiActionDetails(p: SharedPreferences): AiActionDetails {
    val custom = p.getBoolean("ai_use_custom_action_config", false)
    val mode = aiConfiguredMode(p, custom)
    val hours = p.safeInt("block_duration_hours", 6)
    val delete = p.getBoolean("delete_post_on_block", true)
    val duration = if (custom) filterDurationOverride("ai", p.safeInt("ai_block_duration_hours", -1)) ?: hours else hours
    val alsoDelete = if (custom) p.getBoolean("ai_delete_post_on_block", delete) else delete
    return AiActionDetails(custom, mode, duration, alsoDelete)
}

internal fun aiActionDescription(p: SharedPreferences): String =
    if (p.getString("ai_filter_provider", null) == JEV_PROVIDER && !p.getBoolean(JEV_AUTO, false))
        "Jev 자동 조치 꺼짐 · 보류만"
    else aiActionDetails(p).summary

@Composable
private fun <T> rememberAiSummary(p: SharedPreferences, read: () -> T): T {
    var value by remember(p) { mutableStateOf(read()) }
    DisposableEffect(p) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, k ->
            if (k == null || k.startsWith("ai_") && k != AI_USAGE) value = read()
        }
        p.registerOnSharedPreferenceChangeListener(listener)
        onDispose { p.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return value
}

@Composable
private fun AiSetupSummary(p: SharedPreferences, enabled: Boolean) {
    val colors = botColors(LocalIsDarkMode.current)
    val (missing, summary) = rememberAiSummary(p) {
        val config = readAiClient(p)
        aiSetupMissing(config) to ((if (config.guestsOnly) "유동 " else "") + config.scope.label + "  ·  " + aiActionDescription(p))
    }
    val paused = enabled && missing.isNotEmpty()
    Surface(color = if (paused) colors.warningRed.copy(alpha = .10f) else colors.accentContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (paused) Text("필터가 켜져 있지만 AI 검사가 멈춰 있습니다.", color = colors.warningRed,
                fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.testTag("ai-paused"))
            Text(if (missing.isEmpty()) "필수 설정 완료" else "설정 필요 · " + missing.joinToString(", "),
                color = if (paused) colors.warningRed else colors.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.testTag("ai-readiness"))
            Text(summary, color = colors.text, fontSize = 13.sp)
        }
    }
}

@Composable
internal fun AiFilterListItem(p: SharedPreferences, enabled: Boolean, changed: (Boolean) -> Unit, open: () -> Unit) {
    val missing = rememberAiSummary(p) { aiSetupMissing(readAiClient(p)) }
    var prompt by remember { mutableStateOf(false) }
    ModernSettingItem("AI 필터", if (missing.isEmpty()) "글과 댓글을 AI로 추가 검사" else "설정 필요 · " + missing.joinToString(", "),
        Icons.Filled.AutoAwesome, botColors(LocalIsDarkMode.current), enabled, {
            if (it && missing.isNotEmpty()) prompt = true
            else {
                p.edit().putBoolean("is_ai_filter_mode", it).apply()
                changed(it)
            }
        }, open)
    if (prompt) AiMissingDialog(missing, { prompt = false }) { prompt = false; open() }
}

@Composable
private fun AiMissingDialog(missing: List<String>, cancel: () -> Unit, setup: () -> Unit) {
    val colors = botColors(LocalIsDarkMode.current)
    AlertDialog(onDismissRequest = cancel, containerColor = colors.dialogBg,
        title = { Text("AI 필터 설정이 필요합니다", color = colors.text) },
        text = { Text("다음 항목을 확인한 뒤 다시 켜 주세요.\n\n" + missing.joinToString(", "), color = colors.text) },
        confirmButton = { TextButton(onClick = setup, modifier = Modifier.testTag("ai-fix-setup")) {
            Text("연결·기준 열기", color = colors.accent)
        } },
        dismissButton = { TextButton(onClick = cancel) { Text("취소", color = colors.text) } })
}

@Composable
private fun AiActionSummary(p: SharedPreferences, thresholdChanges: Boolean) {
    val colors = botColors(LocalIsDarkMode.current)
    val details = rememberAiSummary(p) { aiActionDetails(p) }
    val jev = p.getString("ai_filter_provider", null) == JEV_PROVIDER
    var auto by remember(p) { mutableStateOf(p.getBoolean(JEV_AUTO, false)) }
    var confirm by remember { mutableStateOf(false) }
    fun saveAuto(value: Boolean) {
        auto = value
        p.edit().putBoolean(JEV_AUTO, value).apply()
    }
    val action = if (jev && !auto) "Jev 자동 조치 꺼짐 · 보류만" else details.summary
    AiSection {
        Text("위반 판정 시", fontWeight = FontWeight.Bold)
        Text(action, color = colors.accent, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("ai-effective-action"))
        if ((!jev || auto) && !details.custom && details.legacyDuration) {
            Text("이전 버전의 차단 기간입니다. ‘차단 기본 설정’에서 기간을 다시 선택해 주세요.",
                color = colors.warningRed, fontSize = 13.sp)
        }
        if (jev) {
            val thresholds = readAiClient(p).thresholds
            if (confirm) AlertDialog(
                onDismissRequest = { confirm = false }, containerColor = colors.dialogBg,
                title = { Text("Jev 자동 조치를 켤까요?", color = colors.text) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(details.summary, color = colors.accent, fontWeight = FontWeight.Bold)
                        Text(details.explain(thresholds.block), color = colors.text, modifier = Modifier.testTag("jev-confirm-action"))
                        if (thresholdChanges) Text("아직 적용하지 않은 확률은 반영되지 않습니다.", color = colors.warningRed)
                        if (details.legacyDuration) Text("이전 버전의 차단 기간입니다. 현재 목록에서 기간을 다시 선택해 주세요.", color = colors.warningRed)
                    }
                },
                dismissButton = { TextButton(onClick = { confirm = false }, modifier = Modifier.testTag("jev-cancel")) {
                    Text("취소", color = colors.text)
                } },
                confirmButton = { TextButton(onClick = { confirm = false; saveAuto(true) },
                    modifier = Modifier.testTag("jev-confirm")) { Text("자동 조치 켜기", color = colors.accent) } })

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Jev 자동 조치", modifier = Modifier.weight(1f))
                Switch(auto, {
                    if (it) confirm = true else saveAuto(false)
                }, enabled = auto || thresholds.valid, colors = modernSwitchColors(colors), modifier = Modifier.testTag("jev-auto"))
            }
            Text(if (!thresholds.valid) "연결·기준에서 확률 기준을 확인하세요."
                else if (auto) "${thresholds.review}%부터 보류합니다. " + details.explain(thresholds.block)
                else "위반 확률 ${thresholds.review}% 이상은 모두 보류합니다. 자동 삭제나 차단은 하지 않습니다.",
                color = colors.subText, fontSize = 13.sp)
        }
    }
    if (!jev || auto) FilterActionSettingsSection(p, "ai", "AI 필터", colors,
        enabled = true, customDefault = false, initialMode = aiConfiguredMode(p, true).uppercase())
}

internal enum class AiBatchField(val pref: String, val label: String, val initial: Int, val min: Int, val max: Int = Int.MAX_VALUE) {
    POSTS("ai_filter_batch_max_posts", "최대 글 수", 5, 1),
    WAIT("ai_filter_batch_max_wait_sec", "최대 대기 시간(초)", 5, 1),
    WEIGHT("ai_filter_batch_max_weight", "최대 누적 용량", 20000, 1000),
    TIMEOUT("ai_filter_timeout_sec", "응답 제한 시간(초)", 20, 5, 300);

    fun parse(text: String) = text.toIntOrNull()?.takeIf { it in min..max }
}

@Composable
internal fun AiBatchOptions(p: SharedPreferences, numbers: AiNumericDraft) {
    val colors = botColors(LocalIsDarkMode.current)
    val fields = AiBatchField.entries
    val draft = numbers.values
    AiSection {
        Text("묶음 검사", fontWeight = FontWeight.Bold)
        Text("글 수, 누적 용량, 첫 글의 대기 시간 중 한 가지에 도달하면 전송합니다. 탐색이 끝나면 남은 글도 보냅니다.",
            color = colors.subText, fontSize = 13.sp)
        fields.forEach { field ->
            val index = field.ordinal
            val invalid = field.parse(draft[index]) == null
            OutlinedTextField(draft[index], { raw ->
                if (raw.all { it in '0'..'9' } && raw.length <= 10) numbers.set(index, raw)
            }, singleLine = true, isError = invalid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text(field.label) }, modifier = Modifier.fillMaxWidth().testTag("ai-batch-$index"),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = colors.text, unfocusedTextColor = colors.text,
                    focusedLabelColor = colors.text, unfocusedLabelColor = colors.subText))
            if (invalid) Text(if (field.max == Int.MAX_VALUE) "${field.min} 이상 입력하세요." else "${field.min}~${field.max}초로 입력하세요.",
                color = colors.warningRed, fontSize = 13.sp)
        }
        Text("누적 용량은 제목·본문·댓글 등을 합친 길이입니다. 한 글이 한도를 넘으면 자르지 않고 단독 검사합니다.",
            color = colors.subText, fontSize = 12.sp)
        AiNumberButtons(p, numbers, "ai-batch-apply")
    }
}
