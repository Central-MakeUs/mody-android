package com.makeus.mody.feature.mypage.notification.contract

import com.makeus.mody.core.commonui.base.UiState
import com.makeus.mody.core.domain.feature.CommentFeature
import com.makeus.mody.core.model.error.ErrorAlert

data class NotificationSettingState(
    /** 식사 및 운동 알림(끄면 식사/운동 스케줄 편집 숨김). */
    val recordReminderEnabled: Boolean = false,
    val commentEnabled: Boolean = false,
    val challengeEnabled: Boolean = false,
    /**
     * 응원 댓글 기능 노출([CommentFeature]). 닫히면 "코멘트 알림" 토글 행을 숨긴다.
     *
     * 위 [commentEnabled] 와 다르다 — 저쪽은 사용자가 켜둔 알림 수신 여부이고,
     * 이건 기능 자체를 보여줄지다.
     */
    val commentFeatureEnabled: Boolean = CommentFeature.ENABLED,
    // 식사 시각(null = 식사 안 함).
    val breakfastHour: Int? = 8,
    val lunchHour: Int? = 12,
    val dinnerHour: Int? = 18,
    /** 선택된 운동요일(1=월~7=일) → (hour24, minute). */
    val exerciseTimes: Map<Int, Pair<Int, Int>> = emptyMap(),
    val isLoading: Boolean = true,
    /**
     * 서버(또는 캐시)에서 설정을 실제로 읽었는지. 위 토글 기본값 false 는 "꺼짐"이 아니라
     * "아직 모름"이라, 이 값이 false 인 상태로 PATCH 하면 안 읽은 값이 서버에 확정 저장된다
     * (서버 PATCH 가 전체 교체라 항상 토글 3개를 함께 보내기 때문).
     */
    val isLoaded: Boolean = false,
    /**
     * 조회·저장 실패 대기열. 토글·시간 저장이 거의 동시에 실패하면 하나가 덮여 사라지지 않게 차례로 보여준다.
     * 화면은 [error](맨 앞)만 띄우고, 확인하면 다음 것이 뜬다.
     */
    val errors: List<QueuedError> = emptyList(),
) : UiState {
    /** 지금 띄울 실패(대기열 맨 앞). */
    val error: QueuedError? get() = errors.firstOrNull()
}

/**
 * 대기열의 실패 한 건. 확인을 두 번 눌러도(확인 + 뒤로가기) 다음 실패까지 지워지지 않게
 * 띄운 건의 [id] 로만 지운다.
 */
data class QueuedError(val id: Long, val alert: ErrorAlert)
