package com.heyheyon.armbandbot

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heyheyon.armbandbot.ui.LocalIsDarkMode
import com.heyheyon.armbandbot.ui.botColors
import kotlinx.coroutines.*

@Composable
internal fun JevSettings(p: SharedPreferences, numbers: AiNumericDraft) {
    val colors = botColors(LocalIsDarkMode.current)
    var key by remember(p) { mutableStateOf(p.getString(JEV_KEY, "").orEmpty()) }
    var policy by remember(p) { mutableStateOf(p.getString(JEV_PROMPT, "").orEmpty()) }
    val auto = p.getBoolean(JEV_AUTO, false)
    val saved = JevThresholds(numbers.saved[0].toInt(), numbers.saved[1].toInt())
    val uri = LocalUriHandler.current
    var linkFailed by remember { mutableStateOf(false) }
    val fields = OutlinedTextFieldDefaults.colors(focusedTextColor = colors.text, unfocusedTextColor = colors.text,
        focusedLabelColor = colors.text, unfocusedLabelColor = colors.subText)
    Text("OpenRouter Decisions · Jev 1.16", color = colors.text, fontWeight = FontWeight.Bold)
    OutlinedTextField(key, {
        key = it.trim()
        p.edit().putString(JEV_KEY, key).apply()
    }, label = { Text("OpenRouter API 키") }, singleLine = true, colors = fields,
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth().testTag("jev-key"))
    TextButton(onClick = {
        linkFailed = runCatching { uri.openUri("https://openrouter.ai/settings/keys") }.isFailure
    }) { Text("OpenRouter에서 API 키 발급하기 ↗", color = colors.accent) }
    if (linkFailed) Text("브라우저에서 openrouter.ai/settings/keys 를 열어 주세요.", color = colors.subText)
    Text("Jev 전용 키와 기준을 사용합니다. 작성자 ID·IP·닉네임은 별도 항목으로 보내지 않습니다.",
        color = colors.subText, fontSize = 12.sp)
    OutlinedTextField(policy, {
        policy = it
        p.edit().putString(JEV_PROMPT, it.trim()).apply()
    }, label = { Text("위반 기준") }, placeholder = { Text("예) 외부 판매 링크로 구매를 유도하는 광고. 단순 상품 후기는 제외.") },
        minLines = 4, maxLines = 9, colors = fields, modifier = Modifier.fillMaxWidth().testTag("jev-policy"))
    AiPolicyExamples(policy) {
        policy = it
        p.edit().putString(JEV_PROMPT, it.trim()).apply()
    }
    Text("위반 확률 기준", color = colors.text, fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        @Composable fun RowScope.percent(value: String, label: String, tag: String, update: (String) -> Unit) {
            OutlinedTextField(value, { if (it.length <= 3 && it.all { c -> c in '0'..'9' }) update(it) },
                label = { Text(label) }, singleLine = true, colors = fields,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f).testTag(tag))
        }
        percent(numbers.values[0], "보류 (%)", "jev-review") { numbers.set(0, it) }
        percent(numbers.values[1], "차단 (%)", "jev-block") { numbers.set(1, it) }
    }
    if (!numbers.valid) Text("1~100 사이에서 보류 기준을 차단 기준보다 낮게 입력하세요.", color = colors.warningRed)
    AiNumberButtons(p, numbers, "jev-save")
    Text(if (!saved.valid) "확률 기준을 다시 설정하세요."
        else if (auto) "${saved.review}%부터 보류합니다. " + aiActionDetails(p).explain(saved.block)
        else "현재 ${saved.review}% 이상은 모두 보류합니다. 자동 조치는 ‘처리 방식’에서 켤 수 있습니다.",
        color = colors.subText, fontSize = 13.sp)
    if (key.isBlank() || policy.isBlank()) Text("AI를 실행하려면 키와 위반 기준을 입력하세요.", color = colors.subText)
    if (numbers.changed || !saved.valid) Text("올바른 확률 기준을 적용한 뒤 판정 테스트를 할 수 있습니다.",
        color = colors.accent, fontSize = 13.sp, modifier = Modifier.testTag("ai-pending-test"))
    AiTestButtons(p, !numbers.changed && saved.valid)
}

@Composable
internal fun AiTestButtons(p: SharedPreferences, ready: Boolean = true) {
    val colors = botColors(LocalIsDarkMode.current)
    var mode by remember(p) { mutableStateOf<Boolean?>(null) }
    Text("예문 미리보기는 무료입니다. AI에 전송하면 이용료가 발생할 수 있으며 실제 제재는 하지 않습니다.",
        color = colors.subText, fontSize = 12.sp)
    OutlinedButton(onClick = { mode = false }, enabled = ready, modifier = Modifier.fillMaxWidth().testTag("ai-sample")) {
        Text("예문 미리보기 및 판정 테스트", color = if (ready) colors.text else colors.subText)
    }
    OutlinedButton(onClick = { mode = true }, modifier = Modifier.fillMaxWidth().testTag("ai-connect")) {
        Text("연결 테스트", color = colors.text)
    }
    mode?.let { connection -> AiTestDialog(p, connection) { mode = null } }
}

@Composable
private fun AiTestDialog(p: SharedPreferences, connection: Boolean, close: () -> Unit) {
    val colors = botColors(LocalIsDarkMode.current)
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val config = remember(p) { readAiClient(p).copy(debugLoggingEnabled = false) }
    val endpoint = remember(config) { AiFilterClient(config).endpointHost() }
    val scroll = rememberScrollState()
    LaunchedEffect(message, busy) {
        if (message.isNotBlank() || busy) {
            withFrameNanos { }
            scroll.scrollTo(scroll.maxValue)
        }
    }
    AlertDialog(onDismissRequest = close, containerColor = colors.dialogBg,
        title = { Text(if (connection) "연결 테스트" else "판정 테스트", color = colors.text) },
        text = {
            Column(Modifier.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(config.model + "\n" + endpoint, color = colors.subText, fontSize = 12.sp)
                Text(if (connection) "고정 예문으로 인증과 응답 형식을 확인합니다."
                    else "실제 검사 대상 설정과 관계없이 저장한 기준과 아래 예문을 전송합니다. 테스트 결과로 글을 삭제하거나 사용자를 차단하지 않습니다.",
                    color = colors.text, fontSize = 13.sp)
                if (!connection) {
                    @Composable fun field(label: String, value: String, tag: String, set: (String) -> Unit) {
                        OutlinedTextField(value, { set(it); message = "" }, label = { Text(label) },
                            enabled = !busy, maxLines = 5, modifier = Modifier.fillMaxWidth().testTag(tag),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = colors.text, unfocusedTextColor = colors.text,
                                focusedLabelColor = colors.text, unfocusedLabelColor = colors.subText))
                    }
                    field("글 제목", title, "ai-title") { title = it }
                    field("본문", body, "ai-body") { body = it }
                    field("댓글 한 개 (선택)", comment, "ai-comment") { comment = it }
                    AiSamplePreviewButton(config, title, body, comment, busy)
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (message.isNotBlank()) Text(message, color = colors.text, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("ai-result"))
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, modifier = Modifier.testTag("ai-run"), onClick = {
                message = when {
                    config.provider != AiFilterProvider.LM_STUDIO && config.apiKey.isBlank() -> "API 키를 입력하세요."
                    config.model.isBlank() -> "모델을 입력하세요."
                    config.provider == AiFilterProvider.OPENAI_COMPATIBLE && config.endpoint.isBlank() -> "API 주소를 입력하세요."
                    !connection && config.provider == AiFilterProvider.JEV && config.userPrompt.isBlank() -> "위반 기준을 입력하세요."
                    !connection && title.isBlank() && body.isBlank() && comment.isBlank() -> "테스트할 예문을 입력하세요."
                    else -> ""
                }
                if (message.isNotEmpty()) return@TextButton
                val sample = if (connection) aiTestSample("연결 확인", "오늘은 맑습니다.", "") else aiTestSample(title, body, comment)
                val testConfig = if (connection) config.copy(userPrompt = "광고를 감지하세요.", systemPrompt = DefaultAiFilterSystemPrompt,
                    thresholds = JevThresholds()) else config
                busy = true
                scope.launch {
                    try {
                        val job = currentCoroutineContext().job
                        val result = runInterruptible(Dispatchers.IO) {
                            AiFilterClient(testConfig, preview = true, meter = AiUsageMeter(p), beforeRequest = { job.ensureActive() }).evaluateBatch(sample)
                        }
                        message = aiTestResult(result, connection, !connection && comment.isNotBlank(), sample.posts.single().includePost)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        message = "테스트에 실패했습니다. 연결 설정을 확인하세요."
                    } finally { busy = false }
                }
            }) { Text(if (busy) "확인 중" else "AI에 전송 (과금 가능)", color = colors.text) }
        },
        dismissButton = { TextButton(onClick = close) { Text("닫기", color = colors.text) } })
}
