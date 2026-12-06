package com.makeus.mody.feature.mypage.noticedetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.makeus.mody.core.commonui.base.BaseViewModel
import com.makeus.mody.core.domain.repository.NoticeRepository
import com.makeus.mody.core.model.error.toErrorAlert
import com.makeus.mody.core.navigation.MyPageGraph
import com.makeus.mody.core.navigation.NavigationEvent
import com.makeus.mody.core.navigation.NavigationHelper
import com.makeus.mody.feature.mypage.noticedetail.contract.NoticeDetailIntent
import com.makeus.mody.feature.mypage.noticedetail.contract.NoticeDetailState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NoticeDetailViewModel @Inject constructor(
    private val noticeRepository: NoticeRepository,
    private val navigationHelper: NavigationHelper,
    savedStateHandle: SavedStateHandle,
) : BaseViewModel<NoticeDetailState, NoticeDetailIntent>(NoticeDetailState()) {

    private val noticeId = savedStateHandle.toRoute<MyPageGraph.NoticeDetailRoute>().noticeId

    init {
        load()
    }

    override suspend fun processIntent(intent: NoticeDetailIntent) {
        when (intent) {
            is NoticeDetailIntent.BackClicked -> navigationHelper.navigate(NavigationEvent.Up)
            // 볼 내용이 없는 화면에 남겨두지 않는다.
            is NoticeDetailIntent.ErrorShown -> {
                setState { copy(error = null) }
                navigationHelper.navigate(NavigationEvent.Up)
            }
        }
    }

    private fun load() = viewModelScope.launch {
        try {
            val notice = noticeRepository.getNotice(noticeId)
            setState { copy(notice = notice, isLoading = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setState { copy(isLoading = false, error = e.toErrorAlert("공지사항을 불러오지 못했어요")) }
        }
    }
}
