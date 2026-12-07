package com.makeus.mody.core.domain.repository

import com.makeus.mody.core.model.NoticeDetail
import com.makeus.mody.core.model.NoticePage

interface NoticeRepository {
    /** 공지 목록(최신순). cursor=null 이면 첫 페이지. */
    suspend fun getNotices(cursor: Long? = null): NoticePage

    /** 공지 상세. 없거나 삭제됐으면 예외(NOTICE302). */
    suspend fun getNotice(noticeId: Long): NoticeDetail
}
