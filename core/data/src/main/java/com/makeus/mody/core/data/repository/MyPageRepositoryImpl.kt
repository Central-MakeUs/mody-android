package com.makeus.mody.core.data.repository

import com.makeus.mody.core.data.cache.NotificationSettingsCache
import com.makeus.mody.core.data.mapper.toDomain
import com.makeus.mody.core.data.mapper.toItem
import com.makeus.mody.core.model.ExerciseSchedule
import com.makeus.mody.core.model.FeedbackType
import com.makeus.mody.core.model.LoginType
import com.makeus.mody.core.model.MealSchedule
import com.makeus.mody.core.model.MyProfile
import com.makeus.mody.core.model.NotificationSettings
import com.makeus.mody.core.model.ProfileDetail
import com.makeus.mody.core.model.WeightSummary
import com.makeus.mody.core.domain.repository.MyPageRepository
import com.makeus.mody.core.network.api.MyPageApi
import com.makeus.mody.core.network.model.mypage.MyPageFeedbackRequest
import com.makeus.mody.core.network.model.mypage.MyPageProfileResponse
import com.makeus.mody.core.network.model.mypage.MyPageProfileUpdateRequest
import com.makeus.mody.core.network.model.mypage.MyPageTargetWeightRequest
import com.makeus.mody.core.network.model.mypage.MyPageWeightCreateRequest
import com.makeus.mody.core.network.model.mypage.NotificationSettingRequest
import com.makeus.mody.core.network.model.mypage.ScheduleRequest
import com.makeus.mody.core.network.model.unwrapResult
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MyPageRepositoryImpl @Inject constructor(
    private val myPageApi: MyPageApi,
    private val notificationCache: NotificationSettingsCache,
) : MyPageRepository {

    override suspend fun getProfile(): MyProfile {
        val me = myPageApi.getMe().unwrapResult()
        return MyProfile(
            memberId = me.memberId,
            nickname = me.nickname,
            profileImageUrl = me.profileImageUrl,
            daysTogether = me.daysTogether,
        )
    }

    override suspend fun getWeightSummary(): WeightSummary {
        val w = myPageApi.getWeights().unwrapResult()
        return WeightSummary(
            startKg = w.startWeightKg,
            currentKg = w.currentWeightKg,
            targetKg = w.targetWeightKg,
        )
    }

    override suspend fun recordWeight(recordedOn: String, weightKg: Double) {
        myPageApi.createWeight(
            MyPageWeightCreateRequest(recordedOn = recordedOn, weightKg = weightKg),
        ).unwrapResult()
    }

    override suspend fun updateTargetWeight(targetWeightKg: Double) {
        myPageApi.updateTargetWeight(MyPageTargetWeightRequest(targetWeightKg = targetWeightKg)).unwrapResult()
    }

    override suspend fun sendFeedback(type: FeedbackType, content: String) {
        myPageApi.sendFeedback(MyPageFeedbackRequest(feedbackType = type.name, content = content.trim())).unwrapResult()
    }

    override suspend fun getProfileDetail(): ProfileDetail =
        myPageApi.getProfile().unwrapResult().toDomain()

    override suspend fun updateProfile(name: String, birthDate: String?, imageKey: String?): String? =
        myPageApi.updateProfile(
            MyPageProfileUpdateRequest(nickname = name, birthDate = birthDate, imageKey = imageKey),
        ).unwrapResult().profileImageUrl

    override suspend fun getCachedNotificationSettings(): NotificationSettings? =
        notificationCache.read()

    override suspend fun refreshNotificationSettings(): NotificationSettings {
        val settings = myPageApi.getNotificationSettings().unwrapResult().toDomain()
        // 캐시는 best-effort hint — 캐시 IO 실패가 서버 조회 성공을 가리면 안 됨.
        runCatching { notificationCache.write(settings) }
        return settings
    }

    override suspend fun updateNotificationToggles(
        recordReminderEnabled: Boolean?,
        commentNotificationEnabled: Boolean?,
        challengeNotificationEnabled: Boolean?,
    ) {
        myPageApi.updateNotificationSettings(
            NotificationSettingRequest(
                recordReminderEnabled = recordReminderEnabled,
                commentNotificationEnabled = commentNotificationEnabled,
                challengeNotificationEnabled = challengeNotificationEnabled,
            ),
        ).unwrapResult()
        // 서버 반영 성공 → 캐시의 변경된 토글만 갱신(다음 진입 즉시성 유지). 캐시 없으면 skip.
        // 캐시 IO 실패가 이미 성공한 서버 반영을 실패로 둔갑시키지 않게 best-effort.
        runCatching {
            notificationCache.read()?.let { cached ->
                notificationCache.write(
                    cached.copy(
                        recordReminderEnabled = recordReminderEnabled ?: cached.recordReminderEnabled,
                        commentNotificationEnabled = commentNotificationEnabled ?: cached.commentNotificationEnabled,
                        challengeNotificationEnabled = challengeNotificationEnabled ?: cached.challengeNotificationEnabled,
                    ),
                )
            }
        }
    }

    override suspend fun updateSchedules(
        meals: List<MealSchedule>,
        exercises: List<ExerciseSchedule>,
    ) {
        myPageApi.updateSchedules(
            ScheduleRequest(
                mealSchedules = meals.map { it.toItem() },
                exerciseSchedules = exercises.map { it.toItem() },
            ),
        ).unwrapResult()
        // 서버 반영 성공 → 캐시 스케줄 교체. 캐시 없으면 skip. 캐시 IO 실패는 무시(best-effort).
        runCatching {
            notificationCache.read()?.let { cached ->
                notificationCache.write(cached.copy(meals = meals, exercises = exercises))
            }
        }
    }

    private fun MyPageProfileResponse.toDomain(): ProfileDetail = ProfileDetail(
        name = name,
        birthDate = birthDate,
        loginType = LoginType.from(loginType),
    )
}
