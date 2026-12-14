package com.makeus.mody.core.domain.repository

import com.makeus.mody.core.model.FeedbackType
import com.makeus.mody.core.model.ExerciseSchedule
import com.makeus.mody.core.model.MealSchedule
import com.makeus.mody.core.model.MyProfile
import com.makeus.mody.core.model.NotificationSettings
import com.makeus.mody.core.model.ProfileDetail
import com.makeus.mody.core.model.WeightSummary

/** 마이페이지 데이터. */
interface MyPageRepository {
    /** 상단 프로필(닉네임·프로필사진·함께한 일수). */
    suspend fun getProfile(): MyProfile

    /** 체중 요약(이전·현재·목표). */
    suspend fun getWeightSummary(): WeightSummary

    /** 체중 기록 생성. recordedOn: ISO(yyyy-MM-dd), weightKg: kg. */
    suspend fun recordWeight(recordedOn: String, weightKg: Double)

    /** 목표 체중만 변경(20.0~300.0kg). 체중 기록은 남지 않고, 이후 [getWeightSummary] 의 목표에 반영된다. */
    suspend fun updateTargetWeight(targetWeightKg: Double)

    /** 모디에게 의견 보내기. [content] 는 앞뒤 공백을 지워 1~[FeedbackType.MAX_CONTENT_LENGTH] 자. */
    suspend fun sendFeedback(type: FeedbackType, content: String)

    /**
     * 피드 의견 배너를 띄워도 되는지. 의견을 한 번도 안 보냈고, 지금 앱 버전에서 아직
     * [FEEDBACK_BANNER_MAX_SHOWN] 번 안 띄웠으면 true. 보내면 [sendFeedback] 이 기억해 다시는 띄우지 않는다.
     */
    suspend fun shouldShowFeedbackPrompt(): Boolean

    /** 의견을 한 번이라도 보냈는지. 떠 있는 배너를 내릴지 볼 때 쓴다(노출 횟수와 무관). */
    suspend fun hasSentFeedback(): Boolean

    /** 피드 의견 배너를 한 번 띄웠다. 지금 앱 버전의 노출 횟수를 하나 올린다. */
    suspend fun markFeedbackPromptShown()

    companion object {
        /** 업데이트(앱 버전)마다 피드 의견 배너를 띄우는 최대 횟수. */
        const val FEEDBACK_BANNER_MAX_SHOWN = 3
    }

    /** 프로필 설정 상세(이름·생년월일·로그인 수단). */
    suspend fun getProfileDetail(): ProfileDetail

    /**
     * 이름/생년월일/프로필 이미지 수정.
     * @param imageKey 이미지 변경 시에만 지정. null=변경 없음, ""=기본 이미지 리셋, 그 외=업로드한 키.
     * @return 반영된 프로필 이미지 URL(기본 이미지면 null일 수 있음).
     */
    suspend fun updateProfile(name: String, birthDate: String?, imageKey: String? = null): String?

    /**
     * 캐시된 알림 설정(로컬). 아직 캐시가 없으면 null.
     * 진입 즉시 표시용 — 서버 확인은 [refreshNotificationSettings] 로 백그라운드 재동기화한다.
     */
    suspend fun getCachedNotificationSettings(): NotificationSettings?

    /** 서버에서 알림 설정을 조회해 로컬 캐시에 반영하고 반환. */
    suspend fun refreshNotificationSettings(): NotificationSettings

    /**
     * 알림 토글 수정. 서버 PATCH 가 전체 교체(안 보낸 필드 false 리셋)이므로
     * 호출 측은 세 토글의 현재 값을 항상 모두 전달해야 한다.
     */
    suspend fun updateNotificationToggles(
        recordReminderEnabled: Boolean? = null,
        commentNotificationEnabled: Boolean? = null,
        challengeNotificationEnabled: Boolean? = null,
    )

    /** 식사(3)/운동 스케줄 수정. */
    suspend fun updateSchedules(meals: List<MealSchedule>, exercises: List<ExerciseSchedule>)
}
