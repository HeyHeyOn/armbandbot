package com.heyheyon.armbandbot

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Test

/** Cases from the 2026-10-25 login reports: unrecognised pages must not be read as missing manager rights. */
class ManagerPermissionPolicyTest {
    private val list = "https://gall.dcinside.com/mgallery/board/lists/?id=laboratory1&page=1"
    private fun classify(html: String, location: String = list) =
        evaluateManagerPermission(Jsoup.parse(html, location), list)

    @Test fun emptyMaintenanceRateLimitAndScriptRedirectAreUnverified() {
        assertEquals(ManagerPermissionStatus.UNVERIFIED, classify(""))
        assertEquals(ManagerPermissionStatus.UNVERIFIED, classify("<html><body><h1>서비스 점검 중입니다</h1></body></html>"))
        assertEquals(ManagerPermissionStatus.UNVERIFIED, classify("<html><body>요청이 많아 잠시 후 다시 시도해 주세요.</body></html>"))
        assertEquals(ManagerPermissionStatus.UNVERIFIED,
            classify("<html><head><script>location.replace('https://sign.dcinside.com/login')</script></head><body></body></html>"))
    }

    @Test fun postTitleWithPermissionWordsIsNotADenial() {
        val row = "<table><tr class='ub-content' data-no='1'><td class='gall_tit'>관리자만 볼 수 있는 공지? 권한이 없습니다</td></tr></table>"
        assertEquals(ManagerPermissionStatus.AMBIGUOUS, classify("<html><body>$row</body></html>"))
    }

    @Test fun explicitDenialLoginAndManagerEvidenceKeepTheirMeaning() {
        assertEquals(ManagerPermissionStatus.NO_PERMISSION, classify("<html><body><p>매니저 권한이 없습니다.</p></body></html>"))
        assertEquals(ManagerPermissionStatus.LOGIN_REQUIRED,
            classify("<html><body><form action='/login'><input name='user_id'><input type='password' name='pw'></form></body></html>"))
        assertEquals(ManagerPermissionStatus.CONFIRMED, classify("<html><body><input name='ci_t' value='token'></body></html>"))
        assertEquals(ManagerPermissionStatus.CONFIRMED,
            classify("<html><body><a onclick='listSearchHead(999)'>관리</a><tr class='ub-content'></tr></body></html>"))
    }

    @Test fun ordinaryListWithoutManagerControlsStaysAmbiguous() {
        val rows = (1..3).joinToString("") { "<tr class='ub-content' data-no='$it'><td class='gall_tit'>글 $it</td></tr>" }
        assertEquals(ManagerPermissionStatus.AMBIGUOUS, classify("<html><body><table>$rows</table></body></html>"))
    }

    @Test fun searchUrlDoesNotTurnEmptyOrErrorResponseIntoAValidList() {
        val search = "$list&s_type=search_subject&s_keyword=owned"
        for (html in listOf("", "<p>잠시 후 다시 시도해 주세요.</p>", "<script>location='/login'</script>")) {
            assertEquals(ManagerPermissionStatus.UNVERIFIED,
                evaluateManagerPermission(Jsoup.parse(html, search), search))
        }
        assertEquals(ManagerPermissionStatus.AMBIGUOUS,
            evaluateManagerPermission(Jsoup.parse("<div class='sch_no_result'>검색 결과 없음</div>", search), search))
    }
}
