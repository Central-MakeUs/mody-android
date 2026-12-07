package com.makeus.mody.core.network.model.notice

import kotlinx.serialization.Serializable

/** GET /api/v1/notices — 공지 목록(최신순, 커서). */
@Serializable
data class NoticeListResponse(
    val notices: List<NoticeSummaryResponse> = emptyList(),
    val nextCursor: Long? = null,
    val hasNext: Boolean = false,
)

@Serializable
data class NoticeSummaryResponse(
    val noticeId: Long = 0,
    val title: String = "",
    /** 게시 시각(ISO-8601). */
    val publishedAt: String? = null,
)

/** GET /api/v1/notices/{noticeId} — 공지 상세. 없거나 삭제됐으면 NOTICE302(404). */
@Serializable
data class NoticeDetailResponse(
    val title: String = "",
    val content: String = "",
    val publishedAt: String? = null,
)
