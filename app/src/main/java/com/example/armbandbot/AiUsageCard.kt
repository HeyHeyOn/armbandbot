package com.heyheyon.armbandbot

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heyheyon.armbandbot.ui.LocalIsDarkMode
import com.heyheyon.armbandbot.ui.botColors
import com.heyheyon.armbandbot.ui.modernSwitchColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiUsageCard(p: SharedPreferences, numbers: AiNumericDraft = rememberAiNumbers(p, AiNumberGroup.LIMIT)) {
    val colors = botColors(LocalIsDarkMode.current)
    var target by remember(p) { mutableStateOf(AiScope.read(p.getString(AI_TARGETS, null))) }
    var guests by remember(p) { mutableStateOf(p.getBoolean(AI_GUEST_ONLY, false)) }
    val saved = numbers.saved.single().toInt()
    val draft = numbers.values.single()
    val unlimited = draft == "0"
    var lastLimit by rememberSaveable { mutableStateOf(if (saved > 0) saved.toString() else "500") }
    val meter = remember(p) { AiUsageMeter(p) }
    var usage by remember(p) { mutableStateOf(meter.snapshot()) }
    DisposableEffect(p) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == AI_USAGE) usage = meter.snapshot()
        }
        p.registerOnSharedPreferenceChangeListener(listener)
        onDispose { p.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(meter) {
        while (true) {
            delay(60_000L)
            usage = meter.snapshot()
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = colors.card), shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("AI 검사 대상", color = colors.text, fontWeight = FontWeight.Bold)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AiScope.entries.forEach { option ->
                    FilterChip(selected = target == option, onClick = {
                        target = option
                        p.edit().putString(AI_TARGETS, option.name).apply()
                    }, label = { Text(option.label, fontSize = 13.sp) },
                        colors = FilterChipDefaults.filterChipColors(labelColor = colors.text,
                            selectedContainerColor = colors.accentContainer, selectedLabelColor = colors.accent),
                        modifier = Modifier.testTag("ai-scope-${option.name}"))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("유동 작성자만 검사", color = colors.text, modifier = Modifier.weight(1f))
                Switch(guests, {
                    guests = it
                    p.edit().putBoolean(AI_GUEST_ONLY, it).apply()
                }, colors = modernSwitchColors(colors), modifier = Modifier.testTag("ai-guests"))
            }
            Text("Jev는 글과 댓글별로 내용과 위반 기준이 같으면 앱을 다시 켜도 이전 판정을 사용합니다. 다른 모델은 최대 5분간 재사용합니다.",
                color = colors.subText, fontSize = 12.sp)
            HorizontalDivider(color = colors.divider)
            Text("AI 사용량", color = colors.text, fontWeight = FontWeight.Bold)
            UsageSummary("오늘", usage.day)
            UsageSummary("이번 달", usage.month)
            Text("판정을 재사용하면 호출하지 않습니다. 토큰과 비용은 제공자가 알려 준 요청만 합산합니다.",
                color = colors.subText, fontSize = 12.sp)
            HorizontalDivider(color = colors.divider)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("하루 호출 무제한", color = colors.text, modifier = Modifier.weight(1f))
                Switch(unlimited, {
                    if (it && numbers.valid) lastLimit = draft
                    numbers.set(0, if (it) "0" else lastLimit)
                }, colors = modernSwitchColors(colors), modifier = Modifier.testTag("ai-unlimited"))
            }
            if (!unlimited) {
                OutlinedTextField(draft, {
                    if (it.length <= 10 && it.all { ch -> ch in '0'..'9' }) numbers.set(0, it.trimStart('0'))
                }, label = { Text("하루 호출 한도 (회)") }, singleLine = true, isError = !numbers.valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = colors.text, unfocusedTextColor = colors.text,
                        focusedLabelColor = colors.text, unfocusedLabelColor = colors.subText),
                    modifier = Modifier.fillMaxWidth().testTag("ai-limit"))
                if (!numbers.valid) Text("1~2,147,483,647 사이의 횟수를 입력하세요.", color = colors.warningRed, fontSize = 12.sp)
            }
            AiNumberButtons(p, numbers, "ai-save-limit")
            val remaining = if (saved == 0) "현재 무제한" else "오늘 ${(saved - usage.day.calls).coerceAtLeast(0)}회 남음"
            Text("$remaining · 분할 요청, 재시도, 테스트도 각각 1회로 셉니다. 한도에 도달하면 기기 시간 기준 자정까지 새 AI 호출을 쉽니다.",
                color = colors.subText, fontSize = 12.sp)
        }
    }
}

@Composable
private fun UsageSummary(label: String, totals: AiTotals) {
    val colors = botColors(LocalIsDarkMode.current)
    fun reported(n: Long, value: String) = when {
        n == 0L -> "미제공"
        n < totals.calls -> "$value (일부 요청만)"
        else -> value
    }
    Column {
        Text(label, color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (totals.calls == 0L && totals.reused == 0L) {
            Text("기록 없음", color = colors.subText, fontSize = 13.sp)
            return@Column
        }
        Text("호출 ${totals.calls}회", color = colors.text, fontSize = 14.sp)
        Text("이전 판정 재사용 ${totals.reused}건", color = colors.text, fontSize = 14.sp)
        if (totals.calls == 0L) return@Column
        val tokens = reported(totals.tokenReports, "%,d".format(totals.tokens))
        val cost = reported(totals.costReports, "USD " + totals.usd.stripTrailingZeros().toPlainString())
        Text("토큰 $tokens  ·  비용 $cost", color = colors.subText, fontSize = 12.sp)
    }
}
