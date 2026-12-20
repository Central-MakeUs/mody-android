package com.makeus.mody.feature.group.manage.contract

import com.makeus.mody.core.commonui.base.UiIntent
import com.makeus.mody.core.model.Group

sealed class GroupManageIntent : UiIntent {
    /** 화면 진입·복귀(ON_RESUME) — 순서 편집에서 돌아오면 바뀐 순서를 다시 받는다. */
    data object ScreenResumed : GroupManageIntent()

    /** 첫 조회 실패 화면 "다시 시도" */
    data object RetryClicked : GroupManageIntent()

    data object BackClicked : GroupManageIntent()

    /** 탑바 "순서 편집" */
    data object OrderEditClicked : GroupManageIntent()

    /** 그룹 카드(더보기) 탭 → 더보기 시트 */
    data class MoreClicked(val group: Group) : GroupManageIntent()

    /** 더보기 시트 닫기 */
    data object MenuDismissed : GroupManageIntent()

    /** 시트 "그룹 코드 복사". 클립보드 쓰기는 Screen 이 먼저 한다. */
    data object CodeCopied : GroupManageIntent()

    /** 시트 "카카오톡으로 공유". 공유 호출(Context 필요)은 Screen 이 한다. */
    data object KakaoShareClicked : GroupManageIntent()

    /** 카카오 공유 실패 콜백 */
    data object KakaoShareFailed : GroupManageIntent()

    data object ShareErrorShown : GroupManageIntent()

    /** 시트 "그룹 나가기" → 확인 다이얼로그 */
    data object LeaveClicked : GroupManageIntent()

    data object LeaveDismissed : GroupManageIntent()

    /** 확인 다이얼로그 "그룹 나가기" → 서버 요청 */
    data object LeaveConfirmed : GroupManageIntent()

    data object ErrorShown : GroupManageIntent()

    data object NoticeShown : GroupManageIntent()
}
