package com.makeus.mody.feature.mypage.notification

import com.makeus.mody.core.domain.repository.MyPageRepository
import com.makeus.mody.core.model.ExerciseSchedule
import com.makeus.mody.core.model.MealSchedule
import com.makeus.mody.core.model.MealType
import com.makeus.mody.core.model.NotificationSettings
import kotlinx.coroutines.CompletableDeferred

fun settings(
    record: Boolean = false,
    comment: Boolean = false,
    challenge: Boolean = false,
    breakfast: Int? = 8,
    exerciseDays: Map<Int, Pair<Int, Int>> = emptyMap(),
) = NotificationSettings(
    recordReminderEnabled = record,
    commentNotificationEnabled = comment,
    challengeNotificationEnabled = challenge,
    meals = listOf(
        MealSchedule(MealType.BREAKFAST, hour = breakfast ?: 0, minute = 0, skipped = breakfast == null),
        MealSchedule(MealType.LUNCH, hour = 12, minute = 0, skipped = false),
        MealSchedule(MealType.DINNER, hour = 18, minute = 0, skipped = false),
    ),
    exercises = exerciseDays.map { (day, t) -> ExerciseSchedule(day, t.first, t.second) },
)

data class SentToggles(val record: Boolean?, val comment: Boolean?, val challenge: Boolean?)

/** 알림 설정 화면이 쓰는 4개만 구현한 가짜. 응답·전송을 게이트로 붙잡아 경합을 재현한다. */
class FakeMyPageRepository(
    var cached: NotificationSettings? = null,
    var server: NotificationSettings = settings(),
) : MyPageRepository {

    /** null 이 아니면 조회 응답을 이 게이트가 열릴 때까지 붙잡는다. */
    var refreshGate: CompletableDeferred<Unit>? = null
    var refreshError: Exception? = null

    /** null 이 아니면 토글 전송을 이 게이트가 열릴 때까지 붙잡는다(전송 중 상태 재현). */
    var toggleGate: CompletableDeferred<Unit>? = null
    var toggleError: Exception? = null

    /** 전송을 시작한 토글 요청. */
    val toggleCalls = mutableListOf<SentToggles>()
    /** 끝까지 완료된 토글 요청(취소되면 여기 안 남는다). */
    val completedToggles = mutableListOf<SentToggles>()
    val scheduleCalls = mutableListOf<Pair<List<MealSchedule>, List<ExerciseSchedule>>>()

    override suspend fun getCachedNotificationSettings(): NotificationSettings? = cached

    override suspend fun refreshNotificationSettings(): NotificationSettings {
        refreshGate?.await()
        refreshError?.let { throw it }
        return server
    }

    override suspend fun updateNotificationToggles(
        recordReminderEnabled: Boolean?,
        commentNotificationEnabled: Boolean?,
        challengeNotificationEnabled: Boolean?,
    ) {
        val sent = SentToggles(recordReminderEnabled, commentNotificationEnabled, challengeNotificationEnabled)
        toggleCalls += sent
        toggleGate?.await()
        toggleError?.let { throw it }
        completedToggles += sent
    }

    override suspend fun updateSchedules(meals: List<MealSchedule>, exercises: List<ExerciseSchedule>) {
        scheduleCalls += meals to exercises
    }

    override suspend fun getProfile() = TODO()
    override suspend fun getWeightSummary() = TODO()
    override suspend fun recordWeight(recordedOn: String, weightKg: Double) = TODO()
    override suspend fun updateTargetWeight(targetWeightKg: Double) = TODO()
    override suspend fun sendFeedback(type: com.makeus.mody.core.model.FeedbackType, content: String) = TODO()
    override suspend fun shouldShowFeedbackPrompt() = TODO()
    override suspend fun hasSentFeedback() = TODO()
    override suspend fun markFeedbackPromptShown() = TODO()
    override suspend fun getProfileDetail() = TODO()
    override suspend fun updateProfile(name: String, birthDate: String?, imageKey: String?) = TODO()
}
