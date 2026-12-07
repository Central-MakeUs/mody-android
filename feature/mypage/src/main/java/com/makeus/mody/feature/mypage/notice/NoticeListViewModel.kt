package com.makeus.mody.feature.mypage.notice

import androidx.lifecycle.viewModelScope
import com.makeus.mody.core.commonui.base.BaseViewModel
import com.makeus.mody.core.domain.repository.NoticeRepository
import com.makeus.mody.core.model.error.toErrorAlert
import com.makeus.mody.core.navigation.MyPageGraph
import com.makeus.mody.core.navigation.NavigationEvent
import com.makeus.mody.core.navigation.NavigationHelper
import com.makeus.mody.feature.mypage.notice.contract.NoticeListIntent
import com.makeus.mody.feature.mypage.notice.contract.NoticeListState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NoticeListViewModel @Inject constructor(
    private val noticeRepository: NoticeRepository,
    private val navigationHelper: NavigationHelper,
) : BaseViewModel<NoticeListState, NoticeListIntent>(NoticeListState()) {

    private var nextCursor: Long? = null
    private var hasNext: Boolean = true

    init {
        load(initial = true)
    }

    override suspend fun processIntent(intent: NoticeListIntent) {
        when (intent) {
            is NoticeListIntent.BackClicked -> navigationHelper.navigate(NavigationEvent.Up)
            is NoticeListIntent.LoadMore -> load(initial = false)
            is NoticeListIntent.Retry -> load(initial = true)
            is NoticeListIntent.NoticeClicked ->
                navigationHelper.navigate(NavigationEvent.To(MyPageGraph.NoticeDetailRoute(intent.noticeId)))
            is NoticeListIntent.ErrorShown -> setState { copy(error = null) }
        }
    }

    /** 목록 한 페이지. 진행 중이거나 더 받을 게 없으면 무시(스크롤 끝 감지가 여러 번 불러도 한 번만). */
    private fun load(initial: Boolean) {
        if (currentState.isLoading) return
        if (!initial && !hasNext) return
        viewModelScope.launch {
            setState { copy(isLoading = true) }
            try {
                val page = noticeRepository.getNotices(cursor = if (initial) null else nextCursor)
                nextCursor = page.nextCursor
                hasNext = page.hasNext && page.nextCursor != null
                setState {
                    copy(
                        notices = if (initial) page.notices else (notices + page.notices).distinctBy { it.noticeId },
                        isLoading = false,
                        isInitialLoaded = true,
                        failedInitial = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 다음 페이지 실패는 다시 스크롤하면 재시도된다. 알림은 띄워 "끝까지 봤다"로 오해하지 않게.
                setState {
                    copy(
                        isLoading = false,
                        isInitialLoaded = true,
                        failedInitial = initial,
                        error = e.toErrorAlert("공지사항을 불러오지 못했어요"),
                    )
                }
            }
        }
    }
}
