package com.makeus.mody.feature.mypage.noticedetail.contract

import com.makeus.mody.core.commonui.base.UiIntent
import com.makeus.mody.core.commonui.base.UiState
import com.makeus.mody.core.model.NoticeDetail
import com.makeus.mody.core.model.error.ErrorAlert

data class NoticeDetailState(
    val notice: NoticeDetail? = null,
    val isLoading: Boolean = true,
    /** 조회 실패. 확인하면 목록으로 돌아간다(지워진 공지 NOTICE302 포함). */
    val error: ErrorAlert? = null,
) : UiState

sealed class NoticeDetailIntent : UiIntent {
    data object BackClicked : NoticeDetailIntent()
    data object ErrorShown : NoticeDetailIntent()
}
