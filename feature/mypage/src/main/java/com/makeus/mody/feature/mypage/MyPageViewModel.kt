package com.makeus.mody.feature.mypage

import androidx.lifecycle.viewModelScope
import com.makeus.mody.core.commonui.base.BaseViewModel
import com.makeus.mody.core.domain.notification.UnreadNotificationStore
import com.makeus.mody.core.model.FeedbackType
import com.makeus.mody.core.model.HealthAvailability
import com.makeus.mody.core.model.error.toErrorAlert
import com.makeus.mody.core.domain.repository.HealthRepository
import com.makeus.mody.core.domain.repository.MyPageRepository
import com.makeus.mody.core.navigation.GroupManageGraph
import com.makeus.mody.core.navigation.MyPageGraph
import com.makeus.mody.core.navigation.NavigationEvent
import com.makeus.mody.core.navigation.NavigationHelper
import com.makeus.mody.core.navigation.NotificationGraph
import com.makeus.mody.feature.mypage.contract.MyPageIntent
import com.makeus.mody.feature.mypage.contract.MyPageState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import javax.inject.Inject

@HiltViewModel
class MyPageViewModel @Inject constructor(
    private val myPageRepository: MyPageRepository,
    private val healthRepository: HealthRepository,
    private val navigationHelper: NavigationHelper,
    private val unreadNotificationStore: UnreadNotificationStore,
) : BaseViewModel<MyPageState, MyPageIntent>(MyPageState()) {

    /**
     * 체중을 바꾼 횟수. 요약 조회가 시작된 뒤 체중 기록·목표 변경이 끝나면, 늦게 도착한 조회 결과가
     * 방금 바꾼 값을 옛 값으로 덮지 않게 그 결과의 체중은 버린다.
     */
    private var weightVersion = 0

    init {
        load()
        // 상단바 알림 뱃지 — 값은 앱 전역 단일 소스(다른 탭·푸시 수신과 표시가 어긋나지 않게).
        viewModelScope.launch {
            unreadNotificationStore.hasUnread.collect { hasUnread ->
                setState { copy(hasUnreadNotification = hasUnread) }
            }
        }
    }

    override suspend fun processIntent(intent: MyPageIntent) {
        when (intent) {
            is MyPageIntent.Refresh -> {
                load()
                // 알림함을 보고 돌아온 경우가 있어 진입마다 뱃지도 재조회.
                viewModelScope.launch { unreadNotificationStore.refresh() }
            }
            is MyPageIntent.AlarmClicked ->
                navigationHelper.navigate(NavigationEvent.To(NotificationGraph.NotificationRoute))

            is MyPageIntent.ProfileSettingClicked ->
                navigationHelper.navigate(NavigationEvent.To(MyPageGraph.ProfileEditRoute))

            is MyPageIntent.NotificationSettingClicked ->
                navigationHelper.navigate(NavigationEvent.To(MyPageGraph.NotificationSettingRoute))

            // 피드 그룹 선택 시트의 "그룹 관리" 와 같은 화면으로 보낸다.
            is MyPageIntent.GroupSettingClicked ->
                navigationHelper.navigate(NavigationEvent.To(GroupManageGraph.GroupManageRoute))

            is MyPageIntent.SupportClicked ->
                navigationHelper.navigate(NavigationEvent.To(MyPageGraph.SupportRoute))

            is MyPageIntent.WeightRecordClicked -> setState { copy(showWeightSheet = true) }
            is MyPageIntent.WeightRecordDismissed -> setState { copy(showWeightSheet = false) }
            is MyPageIntent.WeightRecordSubmitted -> recordWeight(intent.recordedOn, intent.weightKg)
            is MyPageIntent.ActionErrorShown -> setState { copy(actionError = null) }

            // Health Connect 가 깔려 있으면 설정 화면에서 어디를 눌러야 할지 몰라 이탈해서,
            // 3단계 안내를 먼저 보여준다(가이드 화면이 설정 진입까지 책임진다).
            //
            // 미설치·업데이트 필요면 안내할 설정 화면 자체가 없다 — 그때는 예전처럼 바로
            // 스토어로 보낸다. 설치도 안 된 앱의 설정 화면을 안내하면 더 헷갈린다.
            // 목적지가 기기 상태에 따라 갈려 인텐트는 화면이 만든다.
            is MyPageIntent.HealthDataSettingClicked -> {
                val availability = healthRepository.availability()
                if (availability == HealthAvailability.AVAILABLE) {
                    navigationHelper.navigate(NavigationEvent.To(MyPageGraph.HealthGuideRoute))
                } else {
                    setState { copy(healthSettingsRequest = availability) }
                }
            }

            is MyPageIntent.HealthSettingsLaunched -> setState { copy(healthSettingsRequest = null) }

            is MyPageIntent.TargetWeightClicked -> setState { copy(showTargetWeightSheet = true) }
            is MyPageIntent.TargetWeightDismissed -> setState { copy(showTargetWeightSheet = false) }
            is MyPageIntent.TargetWeightSubmitted -> updateTargetWeight(intent.targetWeightKg)

            is MyPageIntent.NoticeClicked ->
                navigationHelper.navigate(NavigationEvent.To(MyPageGraph.NoticeListRoute))

            is MyPageIntent.FeedbackClicked -> setState { copy(showFeedbackSheet = true) }
            is MyPageIntent.FeedbackDismissed -> setState { copy(showFeedbackSheet = false) }
            is MyPageIntent.FeedbackSubmitted -> sendFeedback(intent.type, intent.content)
            is MyPageIntent.FeedbackNoticeShown -> setState { copy(feedbackNotice = null) }
        }
    }

    /** 목표 체중만 변경. 성공하면 요약을 다시 받아 카드에 반영하고 시트를 닫는다. */
    private fun updateTargetWeight(targetWeightKg: Double) = viewModelScope.launch {
        if (currentState.isUpdatingTargetWeight) return@launch
        setState { copy(isUpdatingTargetWeight = true, actionError = null) }
        try {
            myPageRepository.updateTargetWeight(targetWeightKg)
            weightVersion++
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 시트는 유지해 입력값 그대로 다시 시도할 수 있게. 범위 오류(MEMBER306) 등 서버 문구를 그대로 보여준다.
            setState { copy(isUpdatingTargetWeight = false, actionError = e.toErrorAlert("목표 체중을 저장하지 못했어요")) }
            return@launch
        }
        // 변경은 이미 성공 — 요약 재조회가 실패해도 목표 칸만은 고른 값으로 맞춘다.
        val w = weightSummaryOrNull()
        setState {
            copy(
                weight = w ?: weight?.copy(targetKg = targetWeightKg),
                isUpdatingTargetWeight = false,
                showTargetWeightSheet = false,
            )
        }
    }

    /** 의견 전송. 성공하면 시트를 닫고, 실패하면 쓴 내용을 지키도록 시트를 유지한다. */
    private fun sendFeedback(type: FeedbackType, content: String) = viewModelScope.launch {
        if (currentState.isSendingFeedback) return@launch
        setState { copy(isSendingFeedback = true) }
        try {
            myPageRepository.sendFeedback(type, content)
            setState { copy(isSendingFeedback = false, showFeedbackSheet = false, feedbackNotice = "소중한 의견 감사해요!") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setState { copy(isSendingFeedback = false, actionError = e.toErrorAlert("의견을 보내지 못했어요")) }
        }
    }

    private fun recordWeight(recordedOn: String, weightKg: Double) = viewModelScope.launch {
        if (currentState.isRecordingWeight) return@launch
        setState { copy(isRecordingWeight = true, actionError = null) }
        try {
            myPageRepository.recordWeight(recordedOn, weightKg)
            weightVersion++
            // 저장 성공 → 요약 갱신(실패해도 기존 값 유지). 시트 닫기.
            val w = weightSummaryOrNull()
            setState { copy(weight = w ?: weight, isRecordingWeight = false, showWeightSheet = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 저장 실패 → 시트 유지 + 다이얼로그(입력값 보존, 재시도 가능).
            setState { copy(isRecordingWeight = false, actionError = e.toErrorAlert("체중을 저장하지 못했어요")) }
        }
    }

    /** 취소는 전파, 그 외 실패만 null. (runCatching은 CancellationException까지 삼켜 사용 금지) */
    private suspend fun weightSummaryOrNull() = try {
        myPageRepository.getWeightSummary()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** 프로필 로드 실패도 null 로 흡수. (weightSummaryOrNull 과 동일 정책) */
    private suspend fun profileOrNull() = try {
        myPageRepository.getProfile()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun load() = viewModelScope.launch {
        setState { copy(isLoading = true) }
        val versionAtStart = weightVersion
        // async 를 launch 의 직접 자식으로 두고 예외가 나면 try/catch 를 우회해
        // 부모 Job 으로 전파되어 크래시난다(예: 토큰 만료 시 getProfile 401).
        // 각 호출을 개별적으로 잡아 null 로 흡수한 뒤 supervisorScope 로 병렬 실행한다.
        val (p, w) = supervisorScope {
            val profileDeferred = async { profileOrNull() }
            val weightDeferred = async { weightSummaryOrNull() }
            profileDeferred.await() to weightDeferred.await()
        }
        // 실패한 값은 기존 상태 유지. 로딩만 해제.
        // 프로필은 항목별로 `?:` 하지 않는다 — 기본 이미지로 바꾸면 profileImageUrl 이 null 로
        // 내려오는데, `?: profileImageUrl` 이면 "조회 실패"와 구분이 안 돼 옛 이미지가 남는다.
        setState {
            copy(
                nickname = p?.nickname ?: nickname,
                profileImageUrl = if (p != null) p.profileImageUrl else profileImageUrl,
                daysTogether = p?.daysTogether ?: daysTogether,
                // 조회 중에 체중을 바꿨으면 이 결과는 옛 값이다.
                weight = if (weightVersion == versionAtStart) w ?: weight else weight,
                isProfileLoaded = isProfileLoaded || p != null,
                isWeightLoaded = isWeightLoaded || w != null,
                isLoading = false,
            )
        }
    }
}
