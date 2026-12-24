package com.makeus.mody.feature.group.order

import android.util.Log
import androidx.lifecycle.viewModelScope
import com.makeus.mody.core.commonui.base.BaseViewModel
import com.makeus.mody.core.domain.repository.GroupRepository
import com.makeus.mody.core.model.error.toErrorAlert
import com.makeus.mody.core.navigation.NavigationEvent
import com.makeus.mody.core.navigation.NavigationHelper
import com.makeus.mody.feature.group.order.contract.GroupOrderEditIntent
import com.makeus.mody.feature.group.order.contract.GroupOrderEditState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 그룹 순서 편집(Feed_그룹관리_순서 편집). 저장은 "완료" 때 한 번만 한다. */
@HiltViewModel
class GroupOrderEditViewModel @Inject constructor(
    private val groupRepository: GroupRepository,
    private val navigationHelper: NavigationHelper,
) : BaseViewModel<GroupOrderEditState, GroupOrderEditIntent>(GroupOrderEditState()) {

    init {
        load()
    }

    override suspend fun processIntent(intent: GroupOrderEditIntent) {
        when (intent) {
            is GroupOrderEditIntent.Moved -> move(intent.groupId, intent.toIndex)
            // 저장 중에 닫으면 저장이 끝난 뒤 한 번 더 뒤로 가 관리 화면까지 닫힌다.
            is GroupOrderEditIntent.CancelClicked ->
                if (!currentState.isSaving) navigationHelper.navigate(NavigationEvent.Up)
            is GroupOrderEditIntent.DoneClicked -> save()
            is GroupOrderEditIntent.RetryClicked -> load()
            is GroupOrderEditIntent.ErrorShown -> setState { copy(error = null) }
        }
    }

    private fun load() = viewModelScope.launch {
        setState { copy(isLoading = true, loadFailed = false) }
        try {
            val groups = groupRepository.getMyGroups()
            setState {
                copy(groups = groups, originalOrder = groups.map { it.groupId }, isLoading = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "그룹 목록 조회 실패", e)
            setState { copy(isLoading = false, loadFailed = true) }
        }
    }

    private fun move(groupId: Long, toIndex: Int) {
        if (currentState.isSaving) return
        val groups = currentState.groups
        val from = groups.indexOfFirst { it.groupId == groupId }
        if (from < 0 || toIndex !in groups.indices || from == toIndex) return
        val reordered = groups.toMutableList().apply { add(toIndex, removeAt(from)) }
        setState { copy(groups = reordered) }
    }

    private fun save() = viewModelScope.launch {
        val state = currentState
        if (state.isSaving || state.isLoading || state.loadFailed) return@launch
        if (!state.isChanged) {
            navigationHelper.navigate(NavigationEvent.Up)
            return@launch
        }
        val order = state.groups.map { it.groupId }
        setState { copy(isSaving = true) }
        try {
            groupRepository.updateGroupOrder(order)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setState { copy(isSaving = false, error = e.toErrorAlert("순서를 저장하지 못했어요")) }
            return@launch
        }
        // isSaving 은 내리지 않는다 — 닫히는 사이 "완료"를 또 눌러도 다시 저장·이동하지 않게.
        navigationHelper.navigate(NavigationEvent.Up)
    }

    private companion object {
        const val TAG = "GroupOrderEditViewModel"
    }
}
