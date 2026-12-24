package com.makeus.mody.feature.group.order.contract

import com.makeus.mody.core.commonui.base.UiState
import com.makeus.mody.core.model.Group
import com.makeus.mody.core.model.error.ErrorAlert

data class GroupOrderEditState(
    /** 편집 중인 순서. */
    val groups: List<Group> = emptyList(),
    /** 들어올 때의 순서(id). 그대로면 "완료"가 저장 없이 닫는다. */
    val originalOrder: List<Long> = emptyList(),
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
    val isSaving: Boolean = false,
    /** 저장 실패 다이얼로그. 확인 시 소비하고 편집 화면에 남는다(다시 "완료"로 재시도). */
    val error: ErrorAlert? = null,
) : UiState {
    val isChanged: Boolean get() = groups.map { it.groupId } != originalOrder
}
