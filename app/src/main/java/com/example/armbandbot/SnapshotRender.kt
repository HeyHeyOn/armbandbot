package com.heyheyon.armbandbot

import org.json.JSONArray
import org.jsoup.nodes.Document

/** App-only reader projection. The evidence file uses the original mobile DOM. */
internal fun renderSnapshotDocument(
    liveDoc: Document, comments: JSONArray?, blockedCommentNo: String?, pumResolution: PumResolution?,
): Document {
    val doc = PumSnapshot.withStaticCard(liveDoc, pumResolution)
    // 1. 광고/네비/헤더/푸터/사이드바 등 불필요 요소 제거
    doc.select(
        "header.header, nav.nav, footer.dcfoot, .adv-group, .adv-groupno, .adv-groupin, .ad-md, .pwlink, .con-search-box, .outside-search-box, .view-btm-con, .reco-search, #singoPopup, #blockLayer, #voice_share, #sns_share, #bottom_listwrap, .section.right_content, .right_content, .stickyunit"
    ).remove()
    doc.head().append("<meta name=\"referrer\" content=\"unsafe-url\">")

    // 2. 모든 script 제거 (JS 간섭 방지)
    doc.select("script").remove()

    // 3. 댓글창 + 댓글창 이후 불필요 요소 제거
    // 기준 앵커: #jquery_jplayer (댓글창 바로 앞 요소) 또는 .view_comment
    val commentParent = doc.selectFirst(".view_content_wrap, article.gallview_contents, .gallview_contents")
    val commentAnchor = doc.selectFirst(".view_comment, #focus_cmt")
    val jplayer = doc.getElementById("jquery_jplayer")

    // jplayer 제거
    jplayer?.remove()

    // 댓글창 이후 형제 요소 제거 (글쓰기 버튼 영역 등)
    if (commentAnchor != null) {
        var next = commentAnchor.nextElementSibling()
        while (next != null) {
            val toRemove = next
            next = next.nextElementSibling()
            toRemove.remove()
        }
        commentAnchor.remove()
    } else {
        doc.select(".view_comment, #focus_cmt, .view_bottom_btnbox").remove()
    }

    // 4. commentsArray로 실제 DC 렌더링 구조로 댓글 블록 생성 후 body 끝에 append
    run {
        // 차단된 댓글 강조 + 기타 최소 보정 스타일만 head에 삽입
        doc.head().append("""<style>
.view_comment{display:block!important}
.comment_wrap.show{display:block!important}
.comment_box{display:block!important}
.cmt_list{display:block!important}
.cmt_list li.ub-content{display:block!important}
.reply.show{display:block!important}
.reply_list{display:block!important}
.reply_list li.ub-content{display:block!important}
/* 차단 강조는 스냅샷 뷰어에서만 표시 */
.voice_wrap iframe{max-width:100%}
img.written_dccon{max-width:80px;max-height:80px}
</style>""")

        // 실제 DC 구조로 view_comment 블록 생성
        // 구조: div.view_comment#focus_cmt > div.comment_wrap.show > div.comment_box > ul.cmt_list
        // 상위댓글: ul.cmt_list > li.ub-content > div.cmt_info.clear
        // 답글: ul.cmt_list 다음 li > div.reply.show > div.reply_box > ul.reply_list > li.ub-content > div.reply_info.clear
        val viewCommentDiv = org.jsoup.nodes.Element("div")
        viewCommentDiv.addClass("view_comment")
        viewCommentDiv.attr("id", "focus_cmt")
        viewCommentDiv.attr("style", "display:block")

        val commentWrap = org.jsoup.nodes.Element("div")
        commentWrap.addClass("comment_wrap show")
        commentWrap.attr("style", "display:block")

        val countDiv = org.jsoup.nodes.Element("div")
        countDiv.addClass("comment_count")
        val numBox = org.jsoup.nodes.Element("div")
        numBox.addClass("fl num_box")
        numBox.html("전체 댓글 <em class=\"font_red\">${comments?.length() ?: 0}</em>개")
        countDiv.appendChild(numBox)
        commentWrap.appendChild(countDiv)

        val commentBox = org.jsoup.nodes.Element("div")
        commentBox.addClass("comment_box")
        commentBox.attr("style", "display:block")

        val cmtList = org.jsoup.nodes.Element("ul")
        cmtList.addClass("cmt_list add")
        cmtList.attr("style", "display:block")

        // 헬퍼: 닉네임 span 생성
        fun makeNickSpan(nick: String, uid: String, ip: String): org.jsoup.nodes.Element {
            val writerSpan = org.jsoup.nodes.Element("span")
            writerSpan.addClass("gall_writer ub-writer")
            writerSpan.attr("data-nick", nick)
            writerSpan.attr("data-uid", uid)
            writerSpan.attr("data-ip", ip)
            val nickSpan = org.jsoup.nodes.Element("span")
            nickSpan.addClass("nickname")
            val nickEm = org.jsoup.nodes.Element("em")
            nickEm.text(nick)
            nickSpan.appendChild(nickEm)
            if (ip.isNotEmpty()) {
                val ipSpan = org.jsoup.nodes.Element("span")
                ipSpan.addClass("ip")
                ipSpan.text("($ip)")
                nickSpan.appendChild(ipSpan)
            } else if (uid.isNotEmpty()) {
                val ipSpan = org.jsoup.nodes.Element("span")
                ipSpan.addClass("ip")
                ipSpan.text("($uid)")
                nickSpan.appendChild(ipSpan)
            }
            writerSpan.appendChild(nickSpan)
            return writerSpan
        }

        // 헬퍼: 텍스트+디시콘+보이스리플 콘텐츠 div 생성 (cmt_txtbox)
        fun makeTxtBox(memo: String, vrPlayerTag: String, isReply: Boolean): org.jsoup.nodes.Element {
            val txtBox = org.jsoup.nodes.Element("div")
            txtBox.addClass("clear cmt_txtbox" + if (isReply) " btn_re_reply_write_all" else "")

            val content = org.jsoup.Jsoup.parseBodyFragment(memo).body()
            if (content.selectFirst("iframe[src*=voice/player]") == null && vrPlayerTag.isNotBlank()) {
                org.jsoup.Jsoup.parseBodyFragment(vrPlayerTag).select("iframe[src*=voice/player]").forEach { content.appendChild(it) }
            }
            SnapshotMedia.normalize(content)
            // A comment can contain a mention, text, a voice clip and several stickers together.
            val text = txtBox.appendElement("div").addClass("usertxt ub-word")
            content.childNodes().toList().forEach { text.appendChild(it) }
            return txtBox
        }

        if (comments != null && comments.length() > 0) {
            var i = 0
            while (i < comments.length()) {
                val cmt = comments.getJSONObject(i)
                val depth = cmt.optInt("depth", 0)
                // If the parent was removed, keep its visible replies without inventing a parent.

                val nick = cmt.optString("name", "")
                val uid = cmt.optString("user_id", "")
                val ip = cmt.optString("ip", "")
                val date = cmt.optString("reg_date", "")
                val memo = cmt.optString("memo", "")
                val vrPlayerTag = cmt.optString("vr_player_tag", "")
                val no = cmt.optString("no", "")
                val isBlocked = blockedCommentNo != null && no == blockedCommentNo

                // li.ub-content > div.cmt_info.clear
                val li = org.jsoup.nodes.Element("li")
                li.addClass("ub-content")
                if (isBlocked) li.addClass("dc-blocked-cmt")
                li.attr("id", "comment_li_$no")
                li.attr("style", "display:block")

                val cmt_info = org.jsoup.nodes.Element("div")
                cmt_info.addClass("cmt_info clear")
                cmt_info.attr("data-no", no)

                val addbox = org.jsoup.nodes.Element("div")
                addbox.addClass("addbox")

                val nickbox = org.jsoup.nodes.Element("div")
                nickbox.addClass("cmt_nickbox")
                nickbox.appendChild(makeNickSpan(nick, uid, ip))
                addbox.appendChild(nickbox)
                addbox.appendChild(makeTxtBox(memo, vrPlayerTag, false))
                cmt_info.appendChild(addbox)

                val frDiv = org.jsoup.nodes.Element("div")
                frDiv.addClass("fr clear")
                val dateSpan = org.jsoup.nodes.Element("span")
                dateSpan.addClass("date_time")
                dateSpan.text(date)
                frDiv.appendChild(dateSpan)
                cmt_info.appendChild(frDiv)
                li.appendChild(cmt_info)
                if (depth == 0) cmtList.appendChild(li)

                // 이 댓글에 속한 답글 수집 (다음 depth==1 댓글들)
                val replies = mutableListOf<org.json.JSONObject>()
                var j = if (depth == 1) i else i + 1
                while (j < comments.length() && comments.getJSONObject(j).optInt("depth", 0) == 1) {
                    replies.add(comments.getJSONObject(j))
                    j++
                }

                if (replies.isNotEmpty()) {
                    // li > div.reply.show > div.reply_box > ul.reply_list
                    val replyOuterLi = org.jsoup.nodes.Element("li")
                    replyOuterLi.attr("style", "display:block")
                    val replyDiv = org.jsoup.nodes.Element("div")
                    replyDiv.addClass("reply show")
                    replyDiv.attr("style", "display:block")
                    val replyBox = org.jsoup.nodes.Element("div")
                    replyBox.addClass("reply_box")
                    val replyList = org.jsoup.nodes.Element("ul")
                    replyList.addClass("reply_list")
                    replyList.attr("id", "reply_list_$no")
                    replyList.attr("style", "display:block")

                    replies.forEach { rep ->
                        val rNick = rep.optString("name", "")
                        val rUid = rep.optString("user_id", "")
                        val rIp = rep.optString("ip", "")
                        val rDate = rep.optString("reg_date", "")
                        val rMemo = rep.optString("memo", "")
                        val rVrTag = rep.optString("vr_player_tag", "")
                        val rNo = rep.optString("no", "")
                        val rBlocked = blockedCommentNo != null && rNo == blockedCommentNo

                        val rLi = org.jsoup.nodes.Element("li")
                        rLi.addClass("ub-content")
                        if (rBlocked) rLi.addClass("dc-blocked-cmt")
                        rLi.attr("id", "reply_li_$rNo")
                        rLi.attr("style", "display:block")

                        val repInfo = org.jsoup.nodes.Element("div")
                        repInfo.addClass("reply_info clear")
                        repInfo.attr("data-no", rNo)

                        val rAddbox = org.jsoup.nodes.Element("div")
                        rAddbox.addClass("addbox")
                        val rNickbox = org.jsoup.nodes.Element("div")
                        rNickbox.addClass("cmt_nickbox")
                        rNickbox.appendChild(makeNickSpan(rNick, rUid, rIp))
                        rAddbox.appendChild(rNickbox)
                        rAddbox.appendChild(makeTxtBox(rMemo, rVrTag, true))
                        repInfo.appendChild(rAddbox)

                        val rFr = org.jsoup.nodes.Element("div")
                        rFr.addClass("fr clear")
                        val rDate2 = org.jsoup.nodes.Element("span")
                        rDate2.addClass("date_time")
                        rDate2.text(rDate)
                        rFr.appendChild(rDate2)
                        repInfo.appendChild(rFr)
                        rLi.appendChild(repInfo)
                        replyList.appendChild(rLi)
                    }
                    replyBox.appendChild(replyList)
                    replyDiv.appendChild(replyBox)
                    replyOuterLi.appendChild(replyDiv)
                    cmtList.appendChild(replyOuterLi)
                    i = j
                } else {
                    i++
                }
            }
        }

        commentBox.appendChild(cmtList)
        commentWrap.appendChild(commentBox)
        viewCommentDiv.appendChild(commentWrap)

        // 원본 댓글창 위치(view_content_wrap 내부)에 삽입, 없으면 body 끝
        if (commentParent != null) {
            commentParent.appendChild(viewCommentDiv)
        } else {
            doc.body()?.appendChild(viewCommentDiv)
        }
    }

    // 6. Final inert cleanup runs after generated comments are appended, for every snapshot.
    PumSnapshot.removeExecutableBehavior(doc)

    return doc
}
