package com.makeus.mody.feature.group.manage.contract

import com.makeus.mody.core.commonui.base.UiState
import com.makeus.mody.core.model.Group
import com.makeus.mody.core.model.error.ErrorAlert

data class GroupManageState(
    val groups: List<Group> = emptyList(),
    val isLoading: Boolean = false,
    /** 첫 조회 실패 — 목록이 비어 있을 때만 켠다(빈 화면 + 다시 시도). */
    val loadFailed: Boolean = false,
    /** null 이 아니면 그 그룹의 더보기 시트(Feed_그룹관리_상세)를 띄운다. */
    val menuTarget: Group? = null,
    /** null 이 아니면 그 그룹의 나가기 확인 다이얼로그를 띄운다. */
    val leaveTarget: Group? = null,
    /** 나가기 요청 중. 확인 다이얼로그는 확정 즉시 닫고 오버레이로 대기를 보여준다. */
    val isProcessing: Boolean = false,
    /** 나가기 실패 다이얼로그. 확인 시 소비. */
    val error: ErrorAlert? = null,
    /** 성공 토스트 문구. 띄우면 소비. */
    val notice: String? = null,
    /** 카카오 공유 실패 다이얼로그. 콜백이 늦게 와도 사라지지 않게 상태로 둔다. */
    val shareFailed: Boolean = false,
) : UiState
