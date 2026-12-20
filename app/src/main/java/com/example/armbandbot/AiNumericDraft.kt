package com.heyheyon.armbandbot

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heyheyon.armbandbot.ui.LocalIsDarkMode
import com.heyheyon.armbandbot.ui.botColors

/** Only numeric fields are saved in the instance state. Credentials stay outside this holder. */
internal enum class AiNumberGroup(val label: String, val keys: List<String>) {
    THRESHOLDS("Jev 확률 기준", listOf(JEV_REVIEW, JEV_BLOCK)),
    LIMIT("하루 호출 한도", listOf(AI_DAILY_LIMIT)),
    BATCH("묶음 검사", AiBatchField.entries.map { it.pref });

    fun read(p: SharedPreferences): List<String> = when (this) {
        THRESHOLDS -> listOf(p.safeInt(JEV_REVIEW, 70), p.safeInt(JEV_BLOCK, 95))
        LIMIT -> listOf(p.safeInt(AI_DAILY_LIMIT, 0))
        BATCH -> AiBatchField.entries.map { p.safeInt(it.pref, it.initial).coerceIn(it.min, it.max) }
    }.map { it.toString() }

    fun valid(values: List<String>): Boolean = when (this) {
        THRESHOLDS -> JevThresholds(values[0].toIntOrNull() ?: 0, values[1].toIntOrNull() ?: 0).valid
        LIMIT -> values[0] == "0" || (values[0].toIntOrNull() ?: 0) > 0
        BATCH -> AiBatchField.entries.all { it.parse(values[it.ordinal]) != null }
    }
}

internal class AiNumericDraft(val group: AiNumberGroup, initial: List<String>, restored: List<String> = initial) {
    var saved by mutableStateOf(initial)
        private set
    var values by mutableStateOf(restored)
        private set
    val changed get() = saved != values
    val valid get() = group.valid(values)
    // Review and block form one ordered pair. Batch limits are independent.
    fun fieldLabel(index: Int) = if (group == AiNumberGroup.BATCH) AiBatchField.entries[index].label else group.label
    val invalidLabels get() = when (group) {
        AiNumberGroup.BATCH -> AiBatchField.entries.filter { it.parse(values[it.ordinal]) == null }.map { it.label }
        else -> if (valid) emptyList() else listOf(group.label)
    }
    val savableIndices get() = values.indices.filter { i ->
        values[i] != saved[i] && if (group == AiNumberGroup.BATCH) AiBatchField.entries[i].parse(values[i]) != null else valid
    }
    fun set(index: Int, value: String) { values = values.mapIndexed { i, old -> if (index == i) value else old } }
    fun reset() { values = saved }
    fun writeValidChangesOnExit(edit: SharedPreferences.Editor) {
        if (valid) writeTo(edit)
        else if (group == AiNumberGroup.BATCH) {
            savableIndices.forEach { edit.putInt(group.keys[it], values[it].toInt()) }
        }
    }
    fun writeTo(edit: SharedPreferences.Editor) {
        check(valid)
        val normalized = values.map { it.toInt() }
        group.keys.forEachIndexed { i, key -> edit.putInt(key, normalized[i]) }
        saved = normalized.map { it.toString() }
        reset()
    }
}

@Composable
internal fun rememberAiNumbers(p: SharedPreferences, group: AiNumberGroup): AiNumericDraft =
    rememberSaveable(p, group, saver = listSaver<AiNumericDraft, String>(
        save = { it.values }, restore = { AiNumericDraft(group, group.read(p), it) }
    )) { AiNumericDraft(group, group.read(p)) }

@Composable
internal fun AiNumberButtons(p: SharedPreferences, draft: AiNumericDraft, tag: String) {
    if (!draft.changed) return
    val colors = botColors(LocalIsDarkMode.current)
    val focus = LocalFocusManager.current
    Text("적용 전에는 기존 설정을 사용합니다.", color = colors.subText, fontSize = 13.sp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { draft.reset(); focus.clearFocus() },
            modifier = Modifier.weight(1f).testTag("$tag-cancel")) { Text("되돌리기", color = colors.text) }
        Button(onClick = {
            val edit = p.edit()
            draft.writeTo(edit)
            edit.apply()
            focus.clearFocus()
        }, enabled = draft.valid, colors = ButtonDefaults.buttonColors(containerColor = colors.accent,
            contentColor = colors.card, disabledContainerColor = colors.divider, disabledContentColor = colors.subText),
            modifier = Modifier.weight(1f).testTag(tag)) { Text("적용") }
    }
}

@Composable
internal fun AiExitConfirmation(p: SharedPreferences, pending: List<AiNumericDraft>, close: () -> Unit, leave: () -> Unit) {
    val colors = botColors(LocalIsDarkMode.current)
    val invalid = pending.flatMap { it.invalidLabels }
    val accepted = pending.flatMap { draft -> draft.savableIndices.map { draft.fieldLabel(it) } }.distinct()
    val valid = invalid.isEmpty()
    AlertDialog(onDismissRequest = close, containerColor = colors.dialogBg,
        title = { Text("아직 적용하지 않은 설정이 있습니다", color = colors.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (valid) {
                    Text(pending.joinToString(" · ") { it.group.label }, color = colors.accent)
                    Text("변경한 숫자를 모두 적용하고 나갈까요?", color = colors.text)
                } else {
                    Text("수정 필요 · " + invalid.joinToString(", "), color = colors.warningRed,
                        modifier = Modifier.testTag("ai-invalid-labels"))
                    if (accepted.isNotEmpty()) {
                        Text("저장 가능 · " + accepted.joinToString(", "), color = colors.accent,
                            modifier = Modifier.testTag("ai-valid-labels"))
                        Text("일부만 적용하면 수정이 필요한 항목은 기존 값을 유지합니다.", color = colors.text)
                    } else Text("계속 수정하거나 변경을 버리고 나가세요.", color = colors.text)
                }
                TextButton(onClick = leave, modifier = Modifier.testTag("ai-discard-exit")) {
                    Text("변경 버리고 나가기", color = colors.warningRed)
                }
            }
        },
        confirmButton = {
            if (accepted.isNotEmpty()) TextButton(onClick = {
                val edit = p.edit()
                pending.forEach { it.writeValidChangesOnExit(edit) }
                edit.apply()
                leave()
            }, modifier = Modifier.testTag("ai-apply-exit")) { Text(if (valid) "모두 적용하고 나가기" else "저장 가능한 값만 적용하고 나가기", color = colors.accent) }
        },
        dismissButton = { TextButton(onClick = close, modifier = Modifier.testTag("ai-keep-editing")) {
            Text("계속 수정", color = colors.text)
        } })
}
