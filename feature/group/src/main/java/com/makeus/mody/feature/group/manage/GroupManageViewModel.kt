package com.makeus.mody.feature.group.manage

import android.util.Log
import androidx.lifecycle.viewModelScope
import com.makeus.mody.core.commonui.base.BaseViewModel
import com.makeus.mody.core.domain.repository.GroupRepository
import com.makeus.mody.core.model.error.toErrorAlert
import com.makeus.mody.core.navigation.GroupEntrySource
import com.makeus.mody.core.navigation.GroupGraph
import com.makeus.mody.core.navigation.GroupManageGraph
import com.makeus.mody.core.navigation.NavigationEvent
import com.makeus.mody.core.navigation.NavigationHelper
import com.makeus.mody.feature.group.manage.contract.GroupManageIntent
import com.makeus.mody.feature.group.manage.contract.GroupManageState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 그룹 관리(Feed_그룹관리). 피드 그룹 선택 시트의 "그룹 관리" 에서 들어온다.
 *
 * 나가기 흐름은 마이페이지 그룹 설정(GroupSettingViewModel)과
 * 같은 규칙을 따른다 — 성공 후 재조회 실패를 "나가기 실패"로 보이지 않게 로컬에서 먼저 빼고,
 * 그룹이 하나도 남지 않으면 참여/생성으로 보낸다.
 */
@HiltViewModel
class GroupManageViewModel @Inject constructor(
    private val groupRepository: GroupRepository,
    private val navigationHelper: NavigationHelper,
) : BaseViewModel<GroupManageState, GroupManageIntent>(GroupManageState()) {

    /** 목록 조회. 재개가 겹치면 앞의 것을 취소해 늦게 온 목록이 최신을 덮지 않게 한다. */
    private var loadJob: Job? = null

    override suspend fun processIntent(intent: GroupManageIntent) {
        when (intent) {
            is GroupManageIntent.ScreenResumed,
            is GroupManageIntent.RetryClicked -> load()

            is GroupManageIntent.BackClicked -> navigationHelper.navigate(NavigationEvent.Up)
            is GroupManageIntent.OrderEditClicked ->
                navigationHelper.navigate(NavigationEvent.To(GroupManageGraph.GroupOrderEditRoute))

            is GroupManageIntent.MoreClicked -> setState { copy(menuTarget = intent.group) }
            is GroupManageIntent.MenuDismissed -> setState { copy(menuTarget = null) }

            // 복사 안내는 띄우지 않는다 — Android 13+ 는 시스템이 복사 팝업을 띄워 토스트와 겹친다.
            is GroupManageIntent.CodeCopied -> setState { copy(menuTarget = null) }
            is GroupManageIntent.KakaoShareClicked -> setState { copy(menuTarget = null) }
            is GroupManageIntent.KakaoShareFailed -> setState { copy(shareFailed = true) }
            is GroupManageIntent.ShareErrorShown -> setState { copy(shareFailed = false) }

            is GroupManageIntent.LeaveClicked ->
                setState { copy(leaveTarget = menuTarget, menuTarget = null) }
            is GroupManageIntent.LeaveDismissed -> setState { copy(leaveTarget = null) }
            is GroupManageIntent.LeaveConfirmed -> leaveGroup()

            is GroupManageIntent.ErrorShown -> setState { copy(error = null) }
        }
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            // 복귀 재조회는 목록을 그대로 둔 채 조용히. 첫 조회만 로딩을 보여준다.
            setState { copy(isLoading = groups.isEmpty(), loadFailed = false) }
            try {
                val groups = groupRepository.getMyGroups()
                // 서버가 "그룹 없음"이라고 확인해 줬을 때만 참여 화면으로 보낸다.
                if (groups.isEmpty()) {
                    redirectToGroupOnboarding()
                    return@launch
                }
                setState { copy(groups = groups, isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "그룹 목록 조회 실패", e)
                // 이미 목록이 떠 있으면 그대로 두고, 없을 때만 빈 화면 + 다시 시도.
                setState { copy(isLoading = false, loadFailed = groups.isEmpty()) }
            }
        }
    }

    private fun leaveGroup() = viewModelScope.launch {
        val target = currentState.leaveTarget ?: return@launch
        if (currentState.isProcessing) return@launch
        setState { copy(isProcessing = true, leaveTarget = null) }
        try {
            groupRepository.leaveGroup(target.groupId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setState { copy(isProcessing = false, error = e.toErrorAlert("그룹 나가기에 실패했어요")) }
            return@launch
        }
        setState {
            copy(groups = groups.filterNot { it.groupId == target.groupId }, isProcessing = false)
        }
        // 남은 그룹은 서버로 확인한다 — 다른 기기에서 새로 참여했을 수 있어, 로컬 목록이 비었다고
        // "그룹 없음"으로 단정하면 남은 그룹이 있는데 참여 화면으로 쫓겨난다.
        // load() 는 이전 재조회를 끊고 시작하므로, 먼저 나간 그룹의 늦은 응답이 목록을 되살리지 못한다.
        // 확인이 실패하면 목록이 빈 경우에만 "다시 시도" 화면을 띄운다.
        load()
    }

    /** 그룹이 하나도 없으면 참여/생성으로(백스택 제거 → 피드 복귀 불가). */
    private suspend fun redirectToGroupOnboarding() {
        // 세션 반영이 실패해도 이동은 막지 않는다 — 다음 실행에서 같은 검사로 복구된다.
        try {
            groupRepository.markNoGroups()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "그룹 없음 세션 반영 실패 — 다음 실행에서 다시 시도된다", e)
        }
        navigationHelper.navigate(
            NavigationEvent.To(
                GroupGraph.GroupEntryRoute(source = GroupEntrySource.NoGroup),
                popUpTo = true,
            ),
        )
    }

    private companion object {
        const val TAG = "GroupManageViewModel"
    }
}
