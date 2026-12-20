package com.heyheyon.armbandbot

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heyheyon.armbandbot.ui.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiConnectionSettings(botPref: SharedPreferences, thresholds: AiNumericDraft) {
    val colors = botColors(LocalIsDarkMode.current)
    val textColor = colors.text
    val providerOptions = linkedMapOf(
        JEV_PROVIDER to "Jev (OpenRouter)",
        "gemini_direct" to "Gemini 직접 연결",
        "groq" to "Groq",
        "lm_studio" to "LM Studio (로컬 LLM)",
        "openai_compatible" to "OpenAI 호환 · 주소 입력",
        "custom_openai" to "OpenAI 호환 · 이름과 주소 입력",
    )
    var providerExpanded by remember { mutableStateOf(false) }
    var provider by remember { mutableStateOf(botPref.getString("ai_filter_provider", "openai_compatible") ?: "openai_compatible") }
    var customProviderLabel by remember { mutableStateOf(botPref.getString("ai_filter_provider_custom_label", "") ?: "") }
    var endpoint by remember { mutableStateOf(botPref.getString("ai_filter_endpoint", "") ?: "") }
    var apiKey by remember { mutableStateOf(botPref.getString("ai_filter_api_key", "") ?: "") }
    var model by remember { mutableStateOf(botPref.getString("ai_filter_model", "gpt-4o-mini") ?: "gpt-4o-mini") }
    var useCustomEndpoint by remember { mutableStateOf(botPref.getBoolean("ai_filter_use_custom_endpoint", false)) }
    var useCustomModel by remember { mutableStateOf(botPref.getBoolean("ai_filter_use_custom_model", false)) }
    var prompt by remember { mutableStateOf(botPref.getString("ai_filter_user_prompt", "") ?: "") }
    var systemPrompt by remember { mutableStateOf(botPref.getString("ai_filter_system_prompt", DefaultAiFilterSystemPrompt) ?: DefaultAiFilterSystemPrompt) }
    fun saveString(key: String, value: String) = botPref.edit().putString(key, value).apply()
    val fields = OutlinedTextFieldDefaults.colors(focusedTextColor = colors.text, unfocusedTextColor = colors.text,
        focusedLabelColor = colors.text, unfocusedLabelColor = colors.subText)
    AiSection {
        Text("AI 연결", fontWeight = FontWeight.Bold)
        ExposedDropdownMenuBox(expanded = providerExpanded, onExpandedChange = { providerExpanded = !providerExpanded }) {
            OutlinedTextField(value = providerOptions[provider] ?: provider, onValueChange = {}, maxLines = 2, readOnly = true, label = { Text("AI 제공자") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerExpanded) }, modifier = Modifier.menuAnchor().testTag("ai-provider").fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = textColor, unfocusedTextColor = textColor))
            ExposedDropdownMenu(expanded = providerExpanded, onDismissRequest = { providerExpanded = false }) {
                providerOptions.forEach { (key, label) ->
                    DropdownMenuItem(text = { Text(if (key == JEV_PROVIDER) "$label · 추천" else label) }, onClick = {
                        providerExpanded = false
                        val lastChat = if (provider == JEV_PROVIDER)
                            botPref.getString("ai_filter_previous_chat", null) else provider
                        val edit = botPref.edit()
                        if (key == JEV_PROVIDER && provider != JEV_PROVIDER) {
                            edit.putString("ai_filter_previous_chat", provider)
                        } else if (key != JEV_PROVIDER && lastChat != key) {
                            if (key in setOf("gemini_direct", "groq", "lm_studio")) {
                                useCustomEndpoint = false
                                edit.putBoolean("ai_filter_use_custom_endpoint", false)
                            }
                            if (!useCustomModel) {
                                model = defaultAiFilterModel(key)
                                edit.putString("ai_filter_model", model)
                            }
                        }
                        edit.putString("ai_filter_provider", key).apply()
                        provider = key
                    })
                }
            }
        }
        if (provider == JEV_PROVIDER) {
            JevSettings(botPref, thresholds)
        } else {
            if (provider == "custom_openai") {
                OutlinedTextField(customProviderLabel, { customProviderLabel = it; saveString("ai_filter_provider_custom_label", it) },
                    label = { Text("제공자 표시 이름") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fields)
            }
            val required = provider == "openai_compatible" || provider == "custom_openai"
            val local = provider == "lm_studio"
            if (!required) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (local) "PC 주소 직접 입력" else "API 주소 직접 입력", Modifier.weight(1f))
                    Switch(useCustomEndpoint, {
                        useCustomEndpoint = it
                        botPref.edit().putBoolean("ai_filter_use_custom_endpoint", it).apply()
                    }, colors = modernSwitchColors(colors))
                }
            }
            if (required || useCustomEndpoint) {
                fun useAddress(value: String) {
                    endpoint = value
                    useCustomEndpoint = true
                    botPref.edit().putString("ai_filter_endpoint", value.trim())
                        .putBoolean("ai_filter_use_custom_endpoint", true).apply()
                }
                OutlinedTextField(if (useCustomEndpoint) endpoint else "", ::useAddress,
                    label = { Text(if (required) "API 주소 (필수)" else if (local) "PC IP 또는 API 주소" else "API 주소") },
                    placeholder = { Text(if (local) "192.168.0.10" else "https://…/v1/chat/completions") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true, colors = fields, modifier = Modifier.fillMaxWidth().testTag("ai-endpoint"))
                if (!useCustomEndpoint && endpoint.isNotBlank()) {
                    val host = runCatching { java.net.URI(endpoint).host }.getOrNull()
                    if (!host.isNullOrBlank()) TextButton(onClick = { useAddress(endpoint) }) {
                        Text("저장한 주소 사용 · $host", color = colors.accent)
                    }
                }
            }
            OutlinedTextField(apiKey, { apiKey = it; saveString("ai_filter_api_key", it.trim()) },
                label = { Text(if (local) "API 키 (선택)" else "API 키") }, singleLine = true, colors = fields,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().testTag("ai-api-key"))
            OutlinedTextField(model, { model = it; saveString("ai_filter_model", it.trim()) },
                label = { Text("모델") }, singleLine = true, colors = fields, modifier = Modifier.fillMaxWidth())
        }
    }
    if (provider == JEV_PROVIDER) return
    AiSection {
        Text("판정 기준", fontWeight = FontWeight.Bold)
        OutlinedTextField(prompt, { prompt = it; saveString("ai_filter_user_prompt", it.trim()) },
            label = { Text("사용자 프롬프트") }, minLines = 4, maxLines = 9, modifier = Modifier.fillMaxWidth(), colors = fields)
        AiPolicyExamples(prompt) {
            prompt = it
            saveString("ai_filter_user_prompt", it.trim())
        }
        AiTestButtons(botPref)
        HorizontalDivider(color = colors.divider)
        var expanded by rememberSaveable { mutableStateOf(false) }
        var confirm by remember { mutableStateOf(false) }
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.testTag("ai-system-expand")) {
            Text(if (expanded) "고급 설정 접기" else "고급 설정 · 모델 유지 및 프롬프트", color = colors.accent)
        }
        if (expanded) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("제공자를 바꿔도 모델 유지", Modifier.weight(1f), fontSize = 14.sp)
                Switch(useCustomModel, {
                    useCustomModel = it
                    botPref.edit().putBoolean("ai_filter_use_custom_model", it).apply()
                }, colors = modernSwitchColors(colors))
            }
            OutlinedTextField(systemPrompt, { systemPrompt = it; saveString("ai_filter_system_prompt", it.trim()) },
                label = { Text("시스템 프롬프트") }, minLines = 5, maxLines = 10, modifier = Modifier.fillMaxWidth(), colors = fields)
            TextButton(onClick = { confirm = true }, modifier = Modifier.testTag("ai-reset-request")) {
                Text("기본값 복원", color = colors.accent)
            }
            if (confirm) AlertDialog(onDismissRequest = { confirm = false }, containerColor = colors.dialogBg,
                title = { Text("기본값으로 복원할까요?", color = colors.text) },
                text = { Text("직접 작성한 시스템 프롬프트가 사라집니다. 사용자 프롬프트는 유지됩니다.", color = colors.text) },
                dismissButton = { TextButton(onClick = { confirm = false }) { Text("취소", color = colors.text) } },
                confirmButton = { TextButton(onClick = {
                    systemPrompt = DefaultAiFilterSystemPrompt
                    saveString("ai_filter_system_prompt", systemPrompt)
                    confirm = false
                }, modifier = Modifier.testTag("ai-reset-confirm")) { Text("복원", color = colors.warningRed) } })
        }
    }
}
