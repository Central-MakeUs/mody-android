package com.makeus.mody.core.model

import java.time.LocalDate

/** 공지사항 목록 한 건. */
data class Notice(
    val noticeId: Long,
    val title: String,
    /** 게시일. 서버 값을 읽지 못하면 null(날짜 줄을 비운다). */
    val publishedOn: LocalDate?,
)

/** 공지사항 목록 한 페이지(최신순, 커서). */
data class NoticePage(
    val notices: List<Notice>,
    val nextCursor: Long?,
    val hasNext: Boolean,
)

/** 공지사항 상세. [content] 의 줄바꿈(\n)은 그대로 보여준다. */
data class NoticeDetail(
    val title: String,
    val content: String,
    val publishedOn: LocalDate?,
)
