package com.heyheyon.armbandbot

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heyheyon.armbandbot.ui.LocalIsDarkMode
import com.heyheyon.armbandbot.ui.botColors

internal enum class AiPolicyExample(val label: String, val text: String) {
    ADS("광고·홍보", "구매나 가입을 유도하는 판매 링크, 추천인 코드, 연락처를 올린 경우를 위반으로 봅니다. 단순 후기와 가격 질문, 광고 신고를 위한 인용은 제외합니다."),
    SCAM("사칭·피싱", "운영자나 기관을 사칭해 송금, 비밀번호, 인증번호 입력을 요구하는 경우를 위반으로 봅니다. 피해 예방 안내와 신고 글은 제외합니다."),
    ABUSE("인신공격", "특정인을 직접 지목해 모욕하거나 위협하는 경우를 위반으로 봅니다. 의견에 대한 반박과 단순 불만은 제외합니다."),
    SHORT("짧은 본문", "게시글에서만 본문 글자 수(body_chars)가 10 미만이고 의미 없는 반복 문자로만 구성된 경우를 위반으로 봅니다. 제목과 댓글의 글자 수는 합치지 않습니다. 짧은 질문은 제외합니다."),
}

internal fun appendAiPolicy(original: String, example: String): String {
    val rule = example.trim()
    if (rule.isBlank() || ("\n" + original.trim() + "\n").contains("\n$rule\n")) return original
    return if (original.isBlank()) rule else original.trimEnd() + "\n" + rule
}

@Composable
internal fun AiPolicyExamples(current: String, save: (String) -> Unit) {
    val colors = botColors(LocalIsDarkMode.current)
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().testTag("ai-examples")) {
        Text("위반 기준 예시", color = colors.text)
    }
    if (!open) return
    var selected by remember { mutableStateOf(AiPolicyExample.ADS) }
    val drafts = remember { mutableStateMapOf<AiPolicyExample, String>() }
    val draft = drafts[selected] ?: selected.text
    val combined = appendAiPolicy(current, draft)
    AlertDialog(onDismissRequest = { open = false }, containerColor = colors.dialogBg,
        title = { Text("위반 기준 예시", color = colors.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("예시를 골라 갤러리 규칙에 맞게 수정하세요. 기존 기준 아래에 추가됩니다.",
                    fontSize = 13.sp, color = colors.subText)
                AiPolicyExample.entries.chunked(2).forEach { options ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        options.forEach { option ->
                            FilterChip(selected == option, { selected = option }, label = { Text(option.label, fontSize = 13.sp) },
                                modifier = Modifier.weight(1f).testTag("ai-example-${option.name}"),
                                colors = FilterChipDefaults.filterChipColors(labelColor = colors.text))
                        }
                    }
                }
                OutlinedTextField(draft, { drafts[selected] = it }, minLines = 4, maxLines = 8,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = colors.text, unfocusedTextColor = colors.text),
                    modifier = Modifier.fillMaxWidth().testTag("ai-example-draft"))
                if (draft.isNotBlank() && combined == current) Text("이미 추가한 기준입니다.", color = colors.subText)
            }
        },
        confirmButton = {
            TextButton(enabled = combined != current, onClick = { save(combined); open = false },
                modifier = Modifier.testTag("ai-add-example")) { Text("기준에 추가", color = if (combined != current) colors.text else colors.subText) }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text("취소", color = colors.text) } })
}

internal data class AiSamplePreview(val bytes: Int, val json: String)

internal fun previewAiSample(config: AiFilterConfig, sample: AiFilterBatchRequest): AiSamplePreview {
    val payload = AiFilterClient(config, preview = true).samplePayload(sample)
    val bytes = payload.toString().toByteArray(Charsets.UTF_8).size
    // No URL, request headers or credential fields. Mask accidental literal pastes in the example too.
    val text = payload.toString(2)
    val key = config.apiKey
    return AiSamplePreview(bytes, if (key.isBlank()) text else text
        .replace(org.json.JSONObject.quote(key).drop(1).dropLast(1), "[가림]").replace(key, "[가림]"))
}

@Composable
internal fun AiSamplePreviewButton(config: AiFilterConfig, title: String, body: String, comment: String, busy: Boolean) {
    val colors = botColors(LocalIsDarkMode.current)
    var expanded by remember(config, title, body, comment) { mutableStateOf(false) }
    val hasText = title.isNotBlank() || body.isNotBlank() || comment.isNotBlank()
    val needsPolicy = config.provider == AiFilterProvider.JEV && config.userPrompt.isBlank()
    val canPreview = hasText && !busy && !needsPolicy
    Text("제목 ${title.codePointCount(0, title.length)}자 · 본문 ${body.codePointCount(0, body.length)}자 · 댓글 ${comment.codePointCount(0, comment.length)}자 (공백 포함)",
        color = colors.subText, fontSize = 12.sp, modifier = Modifier.testTag("ai-counts"))
    OutlinedButton(enabled = canPreview, onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth().testTag("ai-preview")) {
        Text(if (expanded) "미리보기 접기" else "전송 내용 미리보기", color = if (canPreview) colors.text else colors.subText)
    }
    Text(if (needsPolicy) "미리보려면 위반 기준을 먼저 입력하세요." else "미리보기는 기기에서만 열리며 API를 호출하지 않습니다.",
        color = colors.subText, fontSize = 12.sp)
    if (expanded && canPreview) {
        val preview = remember(config, title, body, comment) {
            runCatching { previewAiSample(config, aiTestSample(title, body, comment)) }.getOrNull()
        }
        if (preview == null) Text("예문과 모델 설정을 확인하세요.", color = colors.text)
        else {
            Text("테스트 요청 본문 · ${preview.bytes}바이트", color = colors.text, fontSize = 13.sp)
            var raw by remember(preview) { mutableStateOf(false) }
            val included = listOf("제목" to title, "본문" to body, "댓글" to comment)
                .filter { it.second.isNotBlank() }.joinToString(" · ") { it.first }
            Text("입력 항목  $included", color = colors.subText, fontSize = 13.sp)
            TextButton(onClick = { raw = !raw }, modifier = Modifier.testTag("ai-preview-raw")) {
                Text(if (raw) "요청 원문 접기" else "요청 원문 보기 (JSON)", color = colors.accent)
            }
            if (raw) SelectionContainer {
                Text(preview.json, color = colors.text, fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                    lineHeight = 17.sp, modifier = Modifier.testTag("ai-preview-json"))
            }
        }
    }
}
