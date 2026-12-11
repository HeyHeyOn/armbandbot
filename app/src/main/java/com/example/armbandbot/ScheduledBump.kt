package com.heyheyon.armbandbot

import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import org.jsoup.nodes.Document

/** A thrown or unrecognised response after dispatch must stay UNKNOWN in the shared claim. */
internal fun runScheduledBump(
    key: PostKey,
    loadDetail: () -> Document,
    readyToSend: () -> Boolean,
    claim: (() -> String) -> String,
    send: () -> String,
    verify: () -> Boolean,
): String? {
    var failure = "요청 전 · 게시글 조회 실패"
    return try {
        val detail = loadDetail()
        if (detail.selectFirst(".write_div") == null ||
            detail.select("#no").attr("value") != key.postNo ||
            detail.select("#gallery_id").attr("value") != key.gallId
        ) return "요청 전 · 대상 게시글을 확인할 수 없습니다."
        if (detail.select(".title_headtext, .gallview_head .gall_subject").text().contains(Regex("공지|고정"))) {
            return "제외 · 공지 또는 고정 글"
        }
        if (!automationHasBumpControl(detail)) return "요청 전 · 끌올 관리 버튼을 확인할 수 없습니다."

        failure = "요청 전 · 로그인 또는 예약 상태 확인 실패"
        if (!readyToSend()) return null
        var status: String? = null
        val result = claim {
            if (!readyToSend()) return@claim """{"result":"skipped"}"""
            failure = "요청 응답 미확인 · 중복 요청 생략"
            val body = send()
            when (classifyModerationClaimStatus(body)) {
                ClaimStatus.SUCCEEDED -> {
                    failure = "서버 승인 · 목록 확인 실패, 중복 요청 생략"
                    if (verify()) {
                        status = "끌올 완료"
                        body
                    } else {
                        status = failure
                        """{"result":"unknown"}"""
                    }
                }
                ClaimStatus.FAILED -> {
                    status = "서버가 끌올 요청을 거절했습니다."
                    body
                }
                else -> {
                    status = failure
                    """{"result":"unknown"}"""
                }
            }
        }
        if (JSONObject(result).optString("result") == "skipped") null else status
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (paused: SchedulePausedException) {
        throw paused
    } catch (_: Exception) {
        failure
    }
}
