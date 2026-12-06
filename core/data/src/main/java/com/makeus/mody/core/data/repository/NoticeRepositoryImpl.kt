package com.makeus.mody.core.data.repository

import com.makeus.mody.core.domain.repository.NoticeRepository
import com.makeus.mody.core.model.Notice
import com.makeus.mody.core.model.NoticeDetail
import com.makeus.mody.core.model.NoticePage
import com.makeus.mody.core.network.api.NoticeApi
import com.makeus.mody.core.network.model.unwrapResult
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoticeRepositoryImpl @Inject constructor(
    private val noticeApi: NoticeApi,
) : NoticeRepository {

    override suspend fun getNotices(cursor: Long?): NoticePage {
        val response = noticeApi.getNotices(cursor = cursor, size = PAGE_SIZE).unwrapResult()
        return NoticePage(
            notices = response.notices.map {
                Notice(noticeId = it.noticeId, title = it.title, publishedOn = it.publishedAt.toLocalDateOrNull())
            },
            nextCursor = response.nextCursor,
            hasNext = response.hasNext,
        )
    }

    override suspend fun getNotice(noticeId: Long): NoticeDetail {
        val response = noticeApi.getNotice(noticeId).unwrapResult()
        return NoticeDetail(
            title = response.title,
            content = response.content,
            publishedOn = response.publishedAt.toLocalDateOrNull(),
        )
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}

/**
 * 게시 시각 → 날짜. 화면엔 날짜만 쓰고, 오프셋 유무(2026-11-20T10:00:00 / ...+09:00)와 상관없이
 * 앞 10자(yyyy-MM-dd)가 서버(KST) 기준 날짜라 그대로 읽는다. 형식이 다르면 null.
 */
private fun String?.toLocalDateOrNull(): LocalDate? =
    this?.takeIf { it.length >= 10 }?.let { runCatching { LocalDate.parse(it.substring(0, 10)) }.getOrNull() }
