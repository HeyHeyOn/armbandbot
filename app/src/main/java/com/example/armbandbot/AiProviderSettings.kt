package com.heyheyon.armbandbot

import android.content.SharedPreferences

internal fun aiSetupMissing(config: AiFilterConfig): List<String> = buildList {
    if (config.provider == AiFilterProvider.OPENAI_COMPATIBLE && config.endpoint.isBlank()) add("API 주소")
    else if (config.endpoint.isNotBlank() && config.provider != AiFilterProvider.LM_STUDIO &&
        runCatching { val u = java.net.URI(config.endpoint); u.scheme?.lowercase() in setOf("https", "http") && !u.host.isNullOrBlank() }.getOrDefault(false).not()
    ) add("올바른 API 주소")
    if (config.apiKey.isBlank() && config.provider != AiFilterProvider.LM_STUDIO) add("API 키")
    if (config.model.isBlank()) add("모델")
    if (config.provider == AiFilterProvider.JEV) {
        if (config.userPrompt.isBlank()) add("위반 기준")
        if (!config.thresholds.valid) add("확률 기준")
    }
}

/** Keep raw server text, keys and URLs out of the activity log. */
internal fun aiFailureLabel(config: AiFilterConfig, reason: String?): String {
    val missing = aiSetupMissing(config)
    if (missing.isNotEmpty()) return "설정 필요 · " + missing.joinToString(", ")
    return when (reason) {
        null -> "일부 판정 누락"
        "HTTP 401", "HTTP 403" -> "인증 실패 · API 키와 접근 권한을 확인하세요"
        "HTTP 402" -> "잔액 또는 결제 설정을 확인하세요"
        "HTTP 404" -> "모델과 API 주소를 확인하세요"
        "HTTP 429" -> "제공자 요청 한도 초과"
        "응답 시간 초과", "네트워크 연결 실패", "AI 응답 파싱 실패", "AI 응답이 비어 있습니다" -> reason
        else -> "호출 또는 응답 오류"
    }
}

/** Used by the running bot and the manual tests. Keep Jev credentials isolated from custom hosts. */
internal fun readAiClient(p: SharedPreferences): AiFilterConfig {
    val provider = when (p.getString("ai_filter_provider", "openai_compatible")?.trim()?.lowercase()) {
        JEV_PROVIDER -> AiFilterProvider.JEV
        "gemini_direct" -> AiFilterProvider.GEMINI_DIRECT
        "groq" -> AiFilterProvider.GROQ
        "lm_studio" -> AiFilterProvider.LM_STUDIO
        else -> AiFilterProvider.OPENAI_COMPATIBLE
    }
    val jev = provider == AiFilterProvider.JEV
    val values = p.all
    fun number(key: String, fallback: Int) = values[key]?.toString()?.toIntOrNull() ?: fallback
    fun text(key: String, fallback: String = "") = p.getString(key, fallback).orEmpty().trim()
    return AiFilterConfig(
        enabled = true, provider = provider,
        scope = AiScope.read(text(AI_TARGETS)),
        guestsOnly = p.getBoolean(AI_GUEST_ONLY, false),
        endpoint = if (!jev && p.getBoolean("ai_filter_use_custom_endpoint", false)) text("ai_filter_endpoint") else "",
        apiKey = text(if (jev) JEV_KEY else "ai_filter_api_key"),
        model = if (jev) JEV_MODEL else text("ai_filter_model", "gpt-4o-mini"),
        userPrompt = text(if (jev) JEV_PROMPT else "ai_filter_user_prompt"),
        systemPrompt = if (jev) "" else text("ai_filter_system_prompt", DefaultAiFilterSystemPrompt),
        reviewMode = jev && !p.getBoolean(JEV_AUTO, false),
        thresholds = if (jev) JevThresholds(number(JEV_REVIEW, 70), number(JEV_BLOCK, 95)) else JevThresholds(),
        timeoutMs = number("ai_filter_timeout_sec", 20).coerceIn(5, 300) * 1000,
        debugLoggingEnabled = p.getBoolean("is_debug_mode", false),
    )
}

internal fun aiTestSample(title: String, body: String, comment: String): AiFilterBatchRequest {
    require(title.isNotBlank() || body.isNotBlank() || comment.isNotBlank())
    val comments = if (comment.isBlank()) emptyList() else listOf(AiFilterCommentInput("1", "", "", comment))
    return AiFilterBatchRequest(listOf(AiFilterPostInput(
        PostKey("M", "preview", "1"), title, "", "", body, emptyList(), comments,
        includePost = title.isNotBlank() || body.isNotBlank(),
    )))
}

@JvmOverloads
internal fun aiTestResult(evaluation: AiFilterBatchEvaluation, connectionOnly: Boolean, hasComment: Boolean, hasPost: Boolean = true): String {
    val failure = evaluation.failureReason
    val post = evaluation.postDecisions.singleOrNull()
    if (failure != null || post == null || post.commentDecisions.size != (if (hasComment) 1 else 0)) {
        return when (failure) {
            "HTTP 401", "HTTP 403" -> "인증 실패 · API 키와 접근 권한을 확인하세요."
            "HTTP 402" -> "잔액 또는 결제 설정을 확인하세요."
            "HTTP 429" -> "요청 한도를 초과했습니다. 잠시 후 다시 시도하세요."
            "HTTP 404" -> "모델과 API 주소를 확인하세요."
            AI_LIMIT_MESSAGE, "응답 시간 초과", "네트워크 연결 실패" -> failure
            else -> if (failure?.matches(Regex("HTTP [0-9]{3}")) == true) "요청 실패 · $failure"
                else "응답을 확인하지 못했습니다. 모델과 응답 형식을 확인하세요."
        }
    }
    if (connectionOnly) return "연결 성공 · 모델 응답 형식 확인 완료"
    fun format(d: AiFilterDecision): String {
        val label = when (d.type) {
            AiFilterDecisionType.ALLOW -> "허용"
            AiFilterDecisionType.REVIEW -> "보류"
            AiFilterDecisionType.BLOCK -> "차단 대상"
        }
        return "$label · ${d.reason.take(100)}"
    }
    return buildString {
        if (hasPost) append("게시글  ").append(format(post.decision))
        post.commentDecisions.forEach {
            if (isNotEmpty()) append("\n")
            append("댓글  ").append(format(it.decision))
        }
    }
}
