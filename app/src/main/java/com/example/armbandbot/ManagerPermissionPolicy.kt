package com.heyheyon.armbandbot

/**
 * List-page classification for the bot loop. Pure functions of the fetched document so the
 * permission decisions can be tested without a running service.
 */
internal enum class ManagerPermissionStatus(val logLabel: String) {
    CONFIRMED("\uC788\uC74C"),
    AMBIGUOUS("\uBD88\uBA85\uD655"),
    LOGIN_REQUIRED("\uB85C\uADF8\uC778 \uD544\uC694"),
    NO_PERMISSION("\uC5C6\uC74C"),
    UNVERIFIED("확인 실패")
}

internal fun isSearchPageUrl(url: String): Boolean {
    if (url.isBlank()) return false
    val lowered = url.lowercase()
    return lowered.contains("s_type=") || lowered.contains("s_keyword=") || lowered.contains("search_pos=")
}

internal fun isConfirmedLoginPage(document: org.jsoup.nodes.Document, requestedUrl: String? = null): Boolean {
    val location = document.location().lowercase()
    val requested = requestedUrl.orEmpty().lowercase()
    val bodyText = document.body()?.text().orEmpty().replace(Regex("\\s+"), " ")
    val loginFormExists = document.select("form[action*=login], input[name=user_id], input[name=pw], input[type=password]").isNotEmpty()
    val explicitLoginPhrases = listOf(
        "로그인이 필요합니다",
        "로그인 후 이용",
        "회원 로그인",
        "디시인사이드 로그인"
    )
    if (DcLoginHeuristics.isPasswordChangeCampaign(bodyText)) return false
    val explicitLoginText = explicitLoginPhrases.any { bodyText.contains(it, ignoreCase = true) }
    val isLoginUrl = location.contains("/login") || location.contains("msign.dcinside.com/login")
    val requestedSearchPage = isSearchPageUrl(requested)

    return if (requestedSearchPage) {
        isLoginUrl || loginFormExists || explicitLoginText
    } else {
        val loginIndicators = listOf("???", "login", "???", "????", "디시인사이드 로그인")
        isLoginUrl || loginFormExists || explicitLoginText || loginIndicators.count { bodyText.contains(it, ignoreCase = true) } >= 2
    }
}

internal fun evaluateManagerPermission(document: org.jsoup.nodes.Document, requestedUrl: String? = null): ManagerPermissionStatus {
    val bodyText = document.body()?.text().orEmpty()
    val normalizedBodyText = bodyText.replace(Regex("\\s+"), " ")

    val managerSelectors = listOf(
        "a[onclick*=listSearchHead(999)]",
        "a[href*=manager]",
        "a[href*=minor_manager]",
        "button[onclick*=manager]",
        "form[action*=manager]",
        ".btn_admin",
        ".useradmin"
    )
    val managerEvidence = managerSelectors.any { selector ->
        document.select(selector).any { element ->
            val text = element.text().trim()
            text.contains("매니저") ||
                text.contains("관리") ||
                element.attr("href").contains("manager", ignoreCase = true) ||
                element.attr("onclick").contains("manager", ignoreCase = true) ||
                element.attr("action").contains("manager", ignoreCase = true)
        }
    }
    val ciTokenExists = document.select("input[name=ci_t]").attr("value").isNotBlank()

    if (managerEvidence || ciTokenExists) {
        return ManagerPermissionStatus.CONFIRMED
    }

    val hasPostRows = document.select(".ub-content").isNotEmpty()
    val explicitNoPermissionPhrases = listOf(
        "관리자 권한이 없습니다",
        "매니저 권한이 없습니다",
        "권한이 없습니다",
        "접근 권한이 없습니다",
        "잘못된 접근입니다",
        "권한이 없는",
        "매니저만",
        "관리자만"
    )
    // A list page with posts is never a denial page; a post title such as "관리자만" must not stop the bot.
    if (!hasPostRows && explicitNoPermissionPhrases.any { normalizedBodyText.contains(it) }) {
        return ManagerPermissionStatus.NO_PERMISSION
    }

    if (isConfirmedLoginPage(document, requestedUrl)) {
        return ManagerPermissionStatus.LOGIN_REQUIRED
    }

    val hasSearchMarkers = document.select("input[name=search_pos], .bottom_paging_box, .sch_result, .sch_no_result").isNotEmpty()

    // Empty, maintenance, rate-limit or script-only redirect pages carry no evidence about manager rights.
    // A search URL alone cannot prove that a usable search page was returned.
    return if (hasPostRows || hasSearchMarkers) {
        ManagerPermissionStatus.AMBIGUOUS
    } else {
        ManagerPermissionStatus.UNVERIFIED
    }
}
