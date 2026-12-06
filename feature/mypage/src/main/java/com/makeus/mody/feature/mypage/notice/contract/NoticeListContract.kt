package com.makeus.mody.feature.mypage.notice.contract

import com.makeus.mody.core.commonui.base.UiIntent
import com.makeus.mody.core.commonui.base.UiState
import com.makeus.mody.core.model.Notice
import com.makeus.mody.core.model.error.ErrorAlert

data class NoticeListState(
    val notices: List<Notice> = emptyList(),
    /** 첫 페이지를 받아봤는지(성공·실패 모두). 그 전엔 빈 화면 대신 로딩. */
    val isInitialLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val error: ErrorAlert? = null,
) : UiState {
    val isEmpty: Boolean get() = isInitialLoaded && notices.isEmpty() && error == null
}

sealed class NoticeListIntent : UiIntent {
    data object BackClicked : NoticeListIntent()
    data object LoadMore : NoticeListIntent()
    data class NoticeClicked(val noticeId: Long) : NoticeListIntent()
    data object ErrorShown : NoticeListIntent()
}
