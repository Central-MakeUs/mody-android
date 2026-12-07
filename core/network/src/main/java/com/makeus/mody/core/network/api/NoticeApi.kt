package com.makeus.mody.core.network.api

import com.makeus.mody.core.network.model.ApiResponse
import com.makeus.mody.core.network.model.notice.NoticeDetailResponse
import com.makeus.mody.core.network.model.notice.NoticeListResponse
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface NoticeApi {

    /** 공지 목록(최신순). cursor=null 이면 첫 페이지. size 기본 20, 최대 50. */
    @GET("api/v1/notices")
    suspend fun getNotices(
        @Query("cursor") cursor: Long? = null,
        @Query("size") size: Int? = null,
    ): ApiResponse<NoticeListResponse>

    /** 공지 상세. */
    @GET("api/v1/notices/{noticeId}")
    suspend fun getNotice(@Path("noticeId") noticeId: Long): ApiResponse<NoticeDetailResponse>
}
