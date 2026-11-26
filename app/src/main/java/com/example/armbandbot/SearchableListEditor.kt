package com.heyheyon.armbandbot

import android.content.SharedPreferences
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.heyheyon.armbandbot.ui.BotColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal data class ListSearchLine(val text: String, val line: Int, val start: Int)

internal fun localSearchLines(text: String): List<ListSearchLine> = buildList {
    val separators = charArrayOf('\r', '\n')
    var start = 0
    var line = 1
    while (start < text.length) {
        val end = text.indexOfAny(separators, start).let { if (it < 0) text.length else it }
        if (end > start) add(ListSearchLine(text.substring(start, end), line, start))
        start = if (text.getOrNull(end) == '\r' && text.getOrNull(end + 1) == '\n') end + 2 else end + 1
        line++
    }
}

private data class RemoteSearchData(val lines: List<String>, val status: String)

private fun readRemoteSearchData(preferences: SharedPreferences, channel: String): RemoteSearchData {
    ensureRemoteListSettings(preferences)
    fun key(field: String) = remoteListPrefKey(channel, field)
    val entries = cachedRemoteChannelValues(preferences, channel)
    val status = when {
        !preferences.getBoolean(key("enabled"), false) -> "원격 연결 꺼짐"
        entries == null -> "이 원본에서 받은 목록 없음"
        else -> preferences.getString(key("status"), "").orEmpty().ifBlank { "마지막 수신 목록" }
    }
    val source = preferences.getString(key("kind"), null)
    val label = when (source) {
        "GITHUB" -> "GitHub"
        "SHEETS" -> "Google Sheets"
        "JSON" -> "Apps Script"
        else -> "원격"
    }
    return RemoteSearchData(entries.orEmpty(), if (entries == null) status else "$label · $status")
}

@Composable
internal fun SearchableListEditor(
    channel: String,
    preferences: SharedPreferences,
    value: TextFieldValue,
    placeholder: String,
    colors: BotColorScheme,
    onChange: (TextFieldValue) -> Unit,
) {
    var input by remember(channel) { mutableStateOf("") }
    val query = input.trim()
    val focus = remember { FocusRequester() }
    var jump by remember { mutableStateOf(false) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.text, unfocusedTextColor = colors.text,
        focusedLabelColor = colors.text, unfocusedLabelColor = colors.subText,
    )
    Column(Modifier.fillMaxWidth().fillMaxHeight(0.85f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(input, { input = it }, singleLine = true, label = { Text("목록 검색") },
            modifier = Modifier.fillMaxWidth().testTag("list-search-query"), colors = fieldColors)
        if (query.isEmpty()) {
            OutlinedTextField(value, onChange, placeholder = { Text(placeholder) }, colors = fieldColors,
                modifier = Modifier.fillMaxWidth().weight(1f).focusRequester(focus).testTag("list-search-editor"))
            LaunchedEffect(jump) {
                if (jump) {
                    focus.requestFocus()
                    jump = false
                }
            }
        } else {
            val draft = value.text
            var revision by remember(channel, preferences) { mutableIntStateOf(0) }
            DisposableEffect(preferences, channel) {
                val prefix = "remote_channel_${channel}_"
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, name ->
                    if (name == null || name.startsWith(prefix)) revision++
                }
                preferences.registerOnSharedPreferenceChangeListener(listener)
                onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
            }
            val remote by key(channel, preferences, revision) {
                produceState<RemoteSearchData?>(null) {
                    this.value = withContext(Dispatchers.IO) { readRemoteSearchData(preferences, channel) }
                }
            }
            val lines by produceState<List<ListSearchLine>?>(null, draft) {
                this.value = withContext(Dispatchers.Default) { localSearchLines(draft) }
            }
            val local = lines
            val cache = remote
            key(query, draft, revision, cache != null, local != null) {
                val matches by produceState<Pair<List<ListSearchLine>, List<String>>?>(null) {
                    if (local != null && cache != null) {
                        delay(150)
                        this.value = withContext(Dispatchers.Default) {
                            local.filter { it.text.contains(query, ignoreCase = true) } to
                                cache.lines.filter { it.contains(query, ignoreCase = true) }
                        }
                    }
                }
                val result = matches
                if (result == null || cache == null) {
                    Text("검색 중…", color = colors.subText)
                } else {
                    val (editable, readOnly) = result
                    Text("로컬 ${editable.size}개 · 원격 ${readOnly.size}개", color = colors.text)
                    Text(cache.status, color = colors.subText, style = MaterialTheme.typography.bodySmall)
                    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        items(editable) { row ->
                            Column(Modifier.fillMaxWidth().clickable {
                                onChange(value.copy(selection = TextRange(row.start, row.start + row.text.length)))
                                jump = true
                                input = ""
                            }.padding(vertical = 6.dp)) {
                                Text("로컬 · ${row.line}번째 줄", color = colors.subText, style = MaterialTheme.typography.labelSmall)
                                Text(row.text, color = colors.text)
                            }
                        }
                        items(readOnly) { entry ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Text("원격 · 읽기 전용", color = colors.subText, style = MaterialTheme.typography.labelSmall)
                                Text(entry, color = colors.text)
                            }
                        }
                    }
                }
            }
        }
    }
}
