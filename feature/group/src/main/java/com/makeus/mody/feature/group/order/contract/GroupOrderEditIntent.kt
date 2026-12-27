package com.makeus.mody.feature.group.order.contract

import com.makeus.mody.core.commonui.base.UiIntent

sealed class GroupOrderEditIntent : UiIntent {
    /**
     * 드래그로 [groupId] 를 [toIndex] 자리로 옮김. 위치가 아니라 id 로 받아, 상태 반영 전에
     * 같은 이동이 한 번 더 와도 결과가 같다.
     */
    data class Moved(val groupId: Long, val toIndex: Int) : GroupOrderEditIntent()

    /** "취소" 또는 시스템 뒤로가기 — 저장하지 않고 닫는다. */
    data object CancelClicked : GroupOrderEditIntent()

    /** "완료" — 바뀌었으면 저장 후 닫는다. */
    data object DoneClicked : GroupOrderEditIntent()

    data object RetryClicked : GroupOrderEditIntent()

    data object ErrorShown : GroupOrderEditIntent()
}
