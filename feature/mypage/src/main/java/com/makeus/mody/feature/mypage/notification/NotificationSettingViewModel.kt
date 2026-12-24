package com.makeus.mody.feature.mypage.notification

import androidx.lifecycle.viewModelScope
import com.makeus.mody.core.commonui.base.BaseViewModel
import com.makeus.mody.core.domain.analytics.AnalyticsEvent
import com.makeus.mody.core.domain.analytics.AnalyticsLogger
import com.makeus.mody.core.domain.analytics.ScheduleEntrySource
import com.makeus.mody.core.domain.analytics.log
import com.makeus.mody.core.domain.repository.MyPageRepository
import com.makeus.mody.core.model.ExerciseSchedule
import com.makeus.mody.core.model.MealSchedule
import com.makeus.mody.core.model.MealType
import com.makeus.mody.core.model.NotificationSettings
import com.makeus.mody.core.model.error.ErrorAlert
import com.makeus.mody.core.model.error.toErrorAlert
import com.makeus.mody.core.navigation.NavigationEvent
import com.makeus.mody.core.navigation.NavigationHelper
import com.makeus.mody.feature.mypage.notification.contract.NotificationSettingIntent
import com.makeus.mody.feature.mypage.notification.contract.NotificationSettingState
import com.makeus.mody.feature.mypage.notification.contract.QueuedError
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


/** 토글 연타를 합치는 디바운스 시간. */
private const val TOGGLE_DEBOUNCE_MS = 400L

/** 스케줄(끼니·운동) 연속 편집을 합치는 디바운스 시간. 드래그를 감안해 토글보다 약간 길게. */
private const val SCHEDULE_DEBOUNCE_MS = 500L

@HiltViewModel
class NotificationSettingViewModel @Inject constructor(
    private val myPageRepository: MyPageRepository,
    private val navigationHelper: NavigationHelper,
    private val analyticsLogger: AnalyticsLogger,
) : BaseViewModel<NotificationSettingState, NotificationSettingIntent>(NotificationSettingState()) {

    // 토글 디바운스 job. 새 토글마다 리셋.
    private var toggleSyncJob: Job? = null

    // 스케줄 디바운스 job. 새 편집마다 리셋.
    private var scheduleSyncJob: Job? = null

    // 진행 중인 조회. 재시도 연타로 조회가 겹치는 것을 막는다.
    private var loadJob: Job? = null

    // 디바운스 대기 중(아직 보내기 전)인지. job.isActive 는 전송 중·실패 후 재동기화 중에도
    // true 라, 그걸로 판단하면 화면이 가려질 때 이미 나간 요청을 끊고 다시 보낸다.
    private var toggleSyncPending = false
    private var scheduleSyncPending = false

    // 조회 응답을 기다리는 동안 사용자가 건드린 항목. 응답이 와도 이 항목은 화면값을 지킨다.
    // 시작·끝 값 비교로는 "바꿨다가 되돌린" 편집을 놓친다(그 사이 서버값이 달라졌으면 덮인다).
    private val fieldsEditedDuringLoad = mutableSetOf<EditableField>()
    private val exerciseDaysEditedDuringLoad = mutableSetOf<Int>()

    // 뒤로가기 연타로 Up 이 두 번 나가 한 화면 더 올라가는 것을 막는다.
    private var leaving = false

    init {
        load()
    }

    override suspend fun processIntent(intent: NotificationSettingIntent) {
        when (intent) {
            is NotificationSettingIntent.Load -> load()
            is NotificationSettingIntent.BackClicked -> {
                if (leaving) return
                leaving = true
                // 대기 중인 변경은 화면이 닫혀도 끝까지 보내고, 화면은 기다리지 않고 바로 닫는다.
                // 전송을 기다렸다 닫으면 그 사이 다른 화면(알림 탭 등)이 올라왔을 때 Up 이 그 화면을 닫는다.
                flushPendingSync()
                if (!navigationHelper.navigate(NavigationEvent.Up)) leaving = false
            }

            // 돌아왔을 때 저장 실패를 알 수 있게, 뒤로가기와 달리 실패 처리를 그대로 둔다.
            is NotificationSettingIntent.ScreenStopped -> {
                if (toggleSyncPending) scheduleToggleSync(delayMs = 0)
                if (scheduleSyncPending) scheduleSync(delayMs = 0)
            }

            is NotificationSettingIntent.CommentToggled -> {
                setState { copy(commentEnabled = intent.enabled) }
                fieldsEditedDuringLoad += EditableField.COMMENT
                scheduleToggleSync()
            }

            is NotificationSettingIntent.ChallengeToggled -> {
                setState { copy(challengeEnabled = intent.enabled) }
                fieldsEditedDuringLoad += EditableField.CHALLENGE
                scheduleToggleSync()
            }

            is NotificationSettingIntent.RecordReminderToggled -> {
                setState { copy(recordReminderEnabled = intent.enabled) }
                fieldsEditedDuringLoad += EditableField.RECORD_REMINDER
                scheduleToggleSync()
            }

            is NotificationSettingIntent.MealHoursChanged -> {
                setState { copy(breakfastHour = intent.breakfast, lunchHour = intent.lunch, dinnerHour = intent.dinner) }
                // 끼니 3개는 한 번에 바뀌어 들어오므로 한 묶음으로 본다.
                fieldsEditedDuringLoad += EditableField.MEALS
                scheduleSync()
            }

            is NotificationSettingIntent.ExerciseDaySet -> {
                setState { copy(exerciseTimes = exerciseTimes + (intent.day to (intent.hour to intent.minute))) }
                exerciseDaysEditedDuringLoad += intent.day
                scheduleSync()
            }

            is NotificationSettingIntent.ExerciseDayRemoved -> {
                setState { copy(exerciseTimes = exerciseTimes - intent.day) }
                exerciseDaysEditedDuringLoad += intent.day
                scheduleSync()
            }

            is NotificationSettingIntent.ExerciseAllTimesSet -> {
                // '적용'은 시트 확인 시점이다. 서버 반영은 디바운스 뒤라 여기서 결과를 기다리지 않는다.
                analyticsLogger.log(
                    AnalyticsEvent.ExerciseTimeSheetApply(
                        currentState.exerciseTimes.size,
                        ScheduleEntrySource.MYPAGE,
                    ),
                )
                setState {
                    copy(exerciseTimes = exerciseTimes.mapValues { intent.hour to intent.minute })
                }
                exerciseDaysEditedDuringLoad += currentState.exerciseTimes.keys
                scheduleSync()
            }

            is NotificationSettingIntent.SameTimeClicked -> analyticsLogger.log(
                AnalyticsEvent.SameTimeClick(currentState.exerciseTimes.size, ScheduleEntrySource.MYPAGE),
            )

            is NotificationSettingIntent.SameTimeSheetDismissed -> analyticsLogger.log(
                AnalyticsEvent.ExerciseTimeSheetClose(
                    currentState.exerciseTimes.size,
                    ScheduleEntrySource.MYPAGE,
                ),
            )

            // 띄운 그 건만 지운다 — 같은 확인이 두 번 와도 다음 실패는 남는다.
            is NotificationSettingIntent.ErrorShown ->
                setState { copy(errors = errors.filterNot { it.id == intent.id }) }
        }
    }

    /**
     * 캐시 우선 + 백그라운드 재동기화(stale-while-revalidate).
     * 캐시가 있으면 즉시 표시해 진입 스피너를 없애고, 서버값으로 조용히 갱신한다.
     * 콜드(캐시 없음)에서만 스피너 1회.
     *
     * 진행 중이면 무시한다 — 실패 화면의 "다시 시도" 를 연타하면 조회가 겹쳐 나가고,
     * 먼저 보낸 요청이 늦게 끝나면서 최신 결과를 덮어쓴다.
     */
    private fun load() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch { loadOnce() }
    }

    private suspend fun loadOnce() {
        val cached = runCatching { myPageRepository.getCachedNotificationSettings() }.getOrNull()
        if (cached != null) {
            applySettings(cached)
        } else {
            setState { copy(isLoading = true) }
        }
        fieldsEditedDuringLoad.clear()
        exerciseDaysEditedDuringLoad.clear()
        try {
            val fresh = myPageRepository.refreshNotificationSettings()
            // 캐시를 보여주는 동안 사용자가 바꾼 값은 응답으로 되돌리지 않는다. 되돌리면 대기 중인
            // 전송도 되돌린 값을 실어 보내 변경이 서버에서도 사라진다.
            setState {
                withSettings(fresh).keepEdits(
                    edited = this,
                    fields = fieldsEditedDuringLoad,
                    exerciseDays = exerciseDaysEditedDuringLoad,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 캐시가 있으면 조용히 무시(오프라인 등 stale 유지), 없으면 에러 노출.
            setState {
                copy(isLoading = false, errors = if (cached == null) errors + queued(e.toErrorAlert("알림 설정을 불러오지 못했어요")) else errors)
            }
        }
    }

    private fun applySettings(s: NotificationSettings) = setState { withSettings(s) }

    private fun NotificationSettingState.withSettings(s: NotificationSettings) =
        copy(
            recordReminderEnabled = s.recordReminderEnabled,
            commentEnabled = s.commentNotificationEnabled,
            challengeEnabled = s.challengeNotificationEnabled,
            // 끼니가 응답에 있으면 그 값(skipped=null), 없으면 기존 기본값 유지.
            breakfastHour = s.meals.hourOf(MealType.BREAKFAST, breakfastHour),
            lunchHour = s.meals.hourOf(MealType.LUNCH, lunchHour),
            dinnerHour = s.meals.hourOf(MealType.DINNER, dinnerHour),
            exerciseTimes = s.exercises.associate { it.dayOfWeek to (it.hour to it.minute) },
            isLoading = false,
            isLoaded = true,
        )

    /**
     * 뒤로가기 직전 디바운스 대기·전송 중인 토글/스케줄 변경을 즉시 전송.
     *
     * 화면이 닫히면 viewModelScope 가 취소되므로 [NonCancellable] 로 끝까지 보낸다.
     * 전송 중이던 요청도 그 취소에 같이 끊기니 다시 보낸다(전체 교체라 같은 값을 두 번 보내도 같다).
     * 실패해도 조용히 무시 — 다음 진입 시 서버값으로 재동기화되므로 이탈을 막지 않는다.
     */
    private fun flushPendingSync() {
        val pendingToggle = toggleSyncJob?.isActive == true
        val pendingSchedule = scheduleSyncJob?.isActive == true
        toggleSyncJob?.cancel()
        scheduleSyncJob?.cancel()
        toggleSyncPending = false
        scheduleSyncPending = false
        if (!pendingToggle && !pendingSchedule) return
        // UNDISPATCHED: 바로 NonCancellable 구간에 들어가야 직후 화면이 닫혀도 시작 전에 취소되지 않는다.
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) {
                if (pendingToggle) ignoreFailure { pushToggles() }
                if (pendingSchedule) ignoreFailure { pushSchedules() }
            }
        }
    }

    /** 저장 실패 후 서버값으로 되돌린다(낙관적 UI 정정). 이것까지 실패하면 다음 진입에 다시 맞춘다. */
    private suspend fun resyncFromServer() {
        ignoreFailure { applySettings(myPageRepository.refreshNotificationSettings()) }
    }

    private var nextErrorId = 0L

    private fun queued(alert: ErrorAlert) = QueuedError(id = nextErrorId++, alert = alert)

    /** 실패는 무시하되 취소는 전파한다(runCatching 은 CancellationException 까지 삼킨다). */
    private suspend inline fun ignoreFailure(block: () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    /**
     * 토글 변경을 디바운스해 PATCH. 연타(예: 3개 연속 토글)를 마지막 상태 1회 전송으로 합친다.
     * 매번 새 변경이 오면 이전 대기 job 을 취소해 타이머를 리셋한다.
     */
    private fun scheduleToggleSync(delayMs: Long = TOGGLE_DEBOUNCE_MS) {
        toggleSyncJob?.cancel()
        toggleSyncPending = true
        toggleSyncJob = viewModelScope.launch {
            delay(delayMs)
            toggleSyncPending = false
            try {
                pushToggles()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 저장 실패 → 다이얼로그 + 서버값으로 재동기화(낙관적 UI 정정). 켜진 줄 알고 넘어가면 알림이 안 온다.
                setState { copy(errors = errors + queued(e.toErrorAlert("알림 설정을 저장하지 못했어요"))) }
                resyncFromServer()
            }
        }
    }

    /**
     * 토글 3개 전체를 서버에 전송.
     * 서버 PATCH 가 "보낸 필드만 적용, 나머지는 false 로 리셋"(전체 교체) 하므로,
     * 변경된 하나만 보내면 나머지 토글이 꺼진다. 항상 현재 상태 3개를 함께 보내 보존한다.
     * TODO(server): PATCH 가 부분 수정(안 보낸 필드 미변경)으로 고쳐지면 변경 필드만 전송하도록 원복.
     *
     * 전체 교체라서 아직 못 읽은 값도 같이 실린다 — 조회 전에는 절대 보내지 않는다.
     * 안 그러면 조회 실패 시 기본값 false 3개가 사용자가 켜둔 설정을 덮어쓴다.
     */
    private suspend fun pushToggles() {
        val s = currentState
        if (!s.isLoaded) return
        myPageRepository.updateNotificationToggles(
            recordReminderEnabled = s.recordReminderEnabled,
            commentNotificationEnabled = s.commentEnabled,
            challengeNotificationEnabled = s.challengeEnabled,
        )
    }

    /**
     * 스케줄 변경을 디바운스해 PUT. 끼니/운동을 연속으로 편집(드래그·연타)하면 매 변경마다
     * PUT 이 쏟아지고, 화면을 벗어나면 viewModelScope 취소로 in-flight 요청이 전부 죽어
     * 아무것도 저장되지 않는다. 마지막 상태 1회 전송으로 합쳐 요청 폭풍·취소 창을 줄인다.
     */
    private fun scheduleSync(delayMs: Long = SCHEDULE_DEBOUNCE_MS) {
        scheduleSyncJob?.cancel()
        scheduleSyncPending = true
        scheduleSyncJob = viewModelScope.launch {
            delay(delayMs)
            scheduleSyncPending = false
            try {
                pushSchedules()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 실패 → 다이얼로그 + 서버값으로 재동기화(낙관적 편집 정정).
                setState { copy(errors = errors + queued(e.toErrorAlert("알림 시간을 저장하지 못했어요"))) }
                resyncFromServer()
            }
        }
    }

    /**
     * 현재 상태의 식사(3)/운동 스케줄 전체를 PUT.
     * 여기도 전체 교체라 [pushToggles] 와 같은 이유로 조회 전에는 보내지 않는다
     * (기본 시각 8/12/18 + 빈 운동 목록이 실제 스케줄을 지운다).
     */
    private suspend fun pushSchedules() {
        val s = currentState
        if (!s.isLoaded) return
        val meals = listOf(
            meal(MealType.BREAKFAST, s.breakfastHour),
            meal(MealType.LUNCH, s.lunchHour),
            meal(MealType.DINNER, s.dinnerHour),
        )
        val exercises = s.exerciseTimes.map { (day, t) ->
            ExerciseSchedule(dayOfWeek = day, hour = t.first, minute = t.second)
        }
        myPageRepository.updateSchedules(meals, exercises)
    }
}

/** 조회 중 편집 추적 단위. 끼니 3개는 한 번에 바뀌어 들어오므로 한 묶음이다. 운동은 요일별로 따로 센다. */
private enum class EditableField { RECORD_REMINDER, COMMENT, CHALLENGE, MEALS }

/**
 * 서버 응답을 반영한 상태(this)에, 조회 중 사용자가 건드린 항목만 화면값([edited])으로 되돌린다.
 * 운동은 건드린 요일만 덮는다 — 맵을 통째로 쓰면 서버에만 있던 요일이 빠진 채 전체 교체 PUT 으로 나간다.
 */
private fun NotificationSettingState.keepEdits(
    edited: NotificationSettingState,
    fields: Set<EditableField>,
    exerciseDays: Set<Int>,
): NotificationSettingState = copy(
    recordReminderEnabled = if (EditableField.RECORD_REMINDER in fields) edited.recordReminderEnabled else recordReminderEnabled,
    commentEnabled = if (EditableField.COMMENT in fields) edited.commentEnabled else commentEnabled,
    challengeEnabled = if (EditableField.CHALLENGE in fields) edited.challengeEnabled else challengeEnabled,
    breakfastHour = if (EditableField.MEALS in fields) edited.breakfastHour else breakfastHour,
    lunchHour = if (EditableField.MEALS in fields) edited.lunchHour else lunchHour,
    dinnerHour = if (EditableField.MEALS in fields) edited.dinnerHour else dinnerHour,
    exerciseTimes = exerciseTimes.toMutableMap().apply {
        exerciseDays.forEach { day ->
            val time = edited.exerciseTimes[day]
            if (time == null) remove(day) else put(day, time)
        }
    },
)

/** hour==null → 식사 안 함(skipped). 시각은 서버 필수라 기본값으로 채움. */
private fun meal(type: MealType, hour: Int?): MealSchedule =
    MealSchedule(type = type, hour = hour ?: 0, minute = 0, skipped = hour == null)

/** 해당 끼니가 응답에 있으면 시각(skipped면 null), 없으면 [fallback]. */
private fun List<MealSchedule>.hourOf(type: MealType, fallback: Int?): Int? {
    val m = firstOrNull { it.type == type } ?: return fallback
    return if (m.skipped) null else m.hour
}
