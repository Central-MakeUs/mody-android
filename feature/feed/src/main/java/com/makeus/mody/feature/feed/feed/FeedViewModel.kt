package com.makeus.mody.feature.feed.feed

import android.util.Log
import androidx.lifecycle.viewModelScope
import com.makeus.mody.core.commonui.base.BaseViewModel
import com.makeus.mody.core.model.FeedbackType
import com.makeus.mody.core.commonui.review.InAppReviewLauncher
import com.makeus.mody.core.model.Group
import com.makeus.mody.core.model.error.toErrorAlert
import com.makeus.mody.core.domain.analytics.AnalyticsEvent
import com.makeus.mody.core.domain.analytics.AnalyticsLogger
import com.makeus.mody.core.domain.analytics.AnalyticsUserProperty
import com.makeus.mody.core.domain.analytics.GroupEntryPoint
import com.makeus.mody.core.domain.analytics.log
import com.makeus.mody.core.domain.notification.PendingGroupSelectionHolder
import com.makeus.mody.core.domain.notification.UnreadNotificationStore
import com.makeus.mody.core.domain.record.RecordCreatedSignal
import com.makeus.mody.core.domain.repository.FeedRepository
import com.makeus.mody.core.domain.repository.GroupRepository
import com.makeus.mody.core.domain.repository.MyPageRepository
import com.makeus.mody.core.domain.repository.RecordRepository
import com.makeus.mody.core.domain.repository.SessionRepository
import com.makeus.mody.core.navigation.FeedGraph
import com.makeus.mody.core.navigation.GroupEntrySource
import com.makeus.mody.core.navigation.GroupGraph
import com.makeus.mody.core.navigation.GroupManageGraph
import com.makeus.mody.core.navigation.NavigationEvent
import com.makeus.mody.core.navigation.NavigationHelper
import com.makeus.mody.core.navigation.NotificationGraph
import com.makeus.mody.core.navigation.PendingStreakTabHolder
import com.makeus.mody.core.navigation.RecordGraph
import com.makeus.mody.feature.feed.feed.contract.FeedIntent
import com.makeus.mody.feature.feed.feed.contract.FeedState
import com.makeus.mody.feature.feed.feed.contract.GroupUi
import com.makeus.mody.feature.feed.feed.contract.WeekDayUi
import com.makeus.mody.feature.feed.feed.contract.toFeedCardUi
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val groupRepository: GroupRepository,
    private val feedRepository: FeedRepository,
    private val navigationHelper: NavigationHelper,
    private val pendingGroupSelectionHolder: PendingGroupSelectionHolder,
    private val pendingStreakTabHolder: PendingStreakTabHolder,
    private val sessionRepository: SessionRepository,
    private val myPageRepository: MyPageRepository,
    private val recordRepository: RecordRepository,
    private val unreadNotificationStore: UnreadNotificationStore,
    private val inAppReviewLauncher: InAppReviewLauncher,
    private val recordCreatedSignal: RecordCreatedSignal,
    private val analyticsLogger: AnalyticsLogger,
) : BaseViewModel<FeedState, FeedIntent>(FeedState()) {

    init {
        // 상단바 알림 뱃지 — 값은 앱 전역 단일 소스(다른 탭·푸시 수신과 표시가 어긋나지 않게).
        viewModelScope.launch {
            unreadNotificationStore.hasUnread.collect { hasUnread ->
                setState { copy(hasUnreadNotification = hasUnread) }
            }
        }
    }

    /** 현재 선택된 날짜 (피드 조회 기준). */
    private var selectedDate: LocalDate = LocalDate.now()

    /** 주간 스트립에 표시 중인 주의 일요일. */
    private var weekStart: LocalDate = sundayOf(selectedDate)

    /** 현재 보고 있는 그룹. 선택 시마다 세션에 저장해 재진입 때 복원. */
    private var currentGroupId: Long? = null

    /** 내가 속한 전체 그룹 (선택 시트용). */
    private var myGroups: List<Group> = emptyList()

    /** 날짜별 기록 유무 캐시 (주 이동 시 누적). */
    private var recordDates: Map<LocalDate, Boolean> = emptyMap()

    /** 현재 날짜 피드의 다음 커서 (무한 스크롤). null 이면 더 없음. */
    private var feedsCursor: Long? = null

    /** 의견 배너를 띄운 날(기록을 올린 날). 이 날짜를 보고 있을 때만 배너가 산다. */
    private var feedbackBannerDate: LocalDate? = null

    /**
     * 배너 판단 세대. 판단·전송이 서로 다른 코루틴이라, 늦게 끝난 판단이 그 사이 성공한 전송("다시 안 띄움")을
     * 덮어쓰지 않게 시작할 때 값을 잡고 반영 직전에 비교한다. 전송 성공·새 판단마다 올린다.
     */
    private var feedbackBannerGeneration = 0

    /** 이번에 켠 배너를 노출 횟수에 셌는지. 배너가 실제로 화면에 붙은 첫 순간에 한 번만 센다. */
    private var feedbackBannerCounted = false

    /** 별점 요청 진행 중 job. 재개가 겹쳐도 한 번만 요청하게 막는다. */
    private var appReviewJob: Job? = null

    /** 재개 시 그룹 목록 재조회. 재개가 겹치면 앞의 것을 취소해 늦게 온 목록이 최신을 덮지 않게 한다. */
    private var groupRefreshJob: Job? = null

    /** 날짜 연속 선택(주간 스와이프 등) 시 API 난사 방지용 디바운스 job. */
    private var selectDayJob: Job? = null

    init {
        setState {
            copy(
                weekLabel = formatWeekLabel(weekStart),
                weekDays = buildWeekDays(),
                canGoNextWeek = canGoNextWeek(),
            )
        }
        loadMyGroup()
        loadMyMemberId()
        observePendingGroupSelection()
    }

    /**
     * 기록을 올리고 돌아왔으면 의견 배너를 켠다(자격: 의견 미전송 + 이번 버전 노출 3회 미만, 실패하면 안 띄운다).
     * 날짜가 바뀌었으면(자정을 넘김) 켜져 있던 배너를 끈다.
     */
    private fun checkFeedbackBanner() = viewModelScope.launch {
        val generation = ++feedbackBannerGeneration
        val today = LocalDate.now()
        if (feedbackBannerDate != null && feedbackBannerDate != today) hideFeedbackBanner()
        // 마이페이지에서 의견을 보내고 탭으로 돌아왔으면(같은 ViewModel) 떠 있던 배너를 내린다.
        if (feedbackBannerDate != null) {
            val sent = try {
                myPageRepository.hasSentFeedback()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (generation != feedbackBannerGeneration) return@launch
            if (sent) hideFeedbackBanner()
        }
        val createdOn = recordCreatedSignal.consume() ?: return@launch
        if (createdOn != today || feedbackBannerDate == today) return@launch
        val eligible = try {
            myPageRepository.shouldShowFeedbackPrompt()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        if (!eligible || generation != feedbackBannerGeneration) return@launch
        feedbackBannerDate = today
        feedbackBannerCounted = false
        setState { copy(feedbackBannerActive = selectedDate == today) }
        countFeedbackBannerIfShown()
    }

    private fun hideFeedbackBanner() {
        feedbackBannerDate = null
        setState { copy(feedbackBannerActive = false) }
    }

    /** 배너가 실제로 붙었으면(내 기록이 목록에 있음) 노출 1회로 센다. 켤 때마다 한 번만. */
    private fun countFeedbackBannerIfShown() {
        if (feedbackBannerCounted || !currentState.showFeedbackBanner) return
        feedbackBannerCounted = true
        viewModelScope.launch {
            // 세지 못하면 한 번 더 뜰 뿐이라 삼킨다.
            try {
                myPageRepository.markFeedbackPromptShown()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    /**
     * 이 기기에서 기록을 [APP_REVIEW_RECORD_COUNT] 번 올렸으면 별점(Play 앱 내 리뷰)을 한 번 요청한다(기획: 최초 사용자
     * 기록 3회). 기기당 한 번 — 요청을 넘긴 뒤에만 기억해, 실패하거나 Activity 가 없으면 다음 재개에 다시 본다.
     * 사용자가 누른 동작이 아니라서 실패는 조용히 넘긴다.
     */
    private fun requestAppReviewIfDue() {
        if (appReviewJob?.isActive == true) return
        appReviewJob = viewModelScope.launch {
            try {
                if (sessionRepository.isAppReviewRequested()) return@launch
                if (sessionRepository.getRecordCreatedCount() < APP_REVIEW_RECORD_COUNT) return@launch
                if (inAppReviewLauncher.launch()) sessionRepository.saveAppReviewRequested()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "별점 요청 실패", e)
            }
        }
    }

    /** 배너에서 연 시트의 의견 전송. 성공하면 배너를 내리고 토스트, 실패하면 시트를 둔 채 다이얼로그. */
    private fun sendFeedback(type: FeedbackType, content: String) = viewModelScope.launch {
        if (currentState.isSendingFeedback) return@launch
        setState { copy(isSendingFeedback = true) }
        try {
            myPageRepository.sendFeedback(type, content)
            // 진행 중이던 배너 판단이 늦게 끝나도 다시 켜지 않게, 날짜 배정까지 지운다(오늘 칸을 눌러도 안 켜진다).
            feedbackBannerGeneration++
            hideFeedbackBanner()
            setState {
                copy(
                    isSendingFeedback = false,
                    showFeedbackSheet = false,
                    feedbackNotice = "소중한 의견 감사해요!",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setState { copy(isSendingFeedback = false, feedbackError = e.toErrorAlert("의견을 보내지 못했어요")) }
        }
    }

    /** 내 memberId 조회 — 내 게시물엔 신고 메뉴를 숨기기 위한 판별값. 실패 시 null 유지(신고 메뉴 전체 미노출). */
    private fun loadMyMemberId() = viewModelScope.launch {
        runCatching { myPageRepository.getProfile() }
            .onSuccess {
                setState { copy(myMemberId = it.memberId) }
                countFeedbackBannerIfShown()
            }
    }

    /**
     * 그룹홈 알림 딥링크로 대기 중인 groupId 가 생기면 해당 그룹으로 전환.
     * 앱 실행 중 알림 탭(warm) 대응. 콜드 스타트는 loadMyGroup 에서 첫 선택 시 반영한다.
     * (myGroups 로딩 전엔 flow 값이 있어도 skip → loadMyGroup 이 처리.)
     */
    private fun observePendingGroupSelection() = viewModelScope.launch {
        pendingGroupSelectionHolder.pendingGroupId.collect { groupId ->
            if (groupId == null) return@collect
            if (myGroups.any { it.groupId == groupId }) {
                pendingGroupSelectionHolder.consume()
                selectGroup(groupId)
            }
        }
    }

    override suspend fun processIntent(intent: FeedIntent) {
        when (intent) {
            is FeedIntent.ScreenResumed -> {
                // 그룹 관리에서 순서를 바꾸거나 나가고 돌아왔을 수 있어 목록부터 다시 본다.
                refreshGroupsThenFeed()
                // 기록을 올리고 돌아왔으면 의견 배너를 켠다.
                checkFeedbackBanner()
                // 기록을 올리고 돌아왔으면 별점 요청 시점인지 본다.
                requestAppReviewIfDue()
                // 알림함을 보고 돌아온 경우가 있어 재개마다 뱃지도 재조회.
                viewModelScope.launch { unreadNotificationStore.refresh() }
            }
            is FeedIntent.PrevWeekClicked -> moveWeek(-1)
            is FeedIntent.NextWeekClicked -> moveWeek(1)
            is FeedIntent.DaySelected -> selectDay(intent.date)
            is FeedIntent.DaySwiped -> swipeDay(intent.toNextDay)

            is FeedIntent.FabClicked -> setState { copy(isFabExpanded = !isFabExpanded) }
            is FeedIntent.FabDismissed -> setState { copy(isFabExpanded = false) }

            is FeedIntent.GroupSelectorClicked -> {
                analyticsLogger.log(AnalyticsEvent.GroupSelectorClick(myGroups.size))
                setState { copy(isGroupSheetVisible = true) }
            }
            is FeedIntent.GroupSelected -> selectGroup(intent.groupId)
            is FeedIntent.GroupSheetDismissed -> setState { copy(isGroupSheetVisible = false) }
            is FeedIntent.GroupManageClicked -> {
                setState { copy(isGroupSheetVisible = false) }
                navigationHelper.navigate(NavigationEvent.To(GroupManageGraph.GroupManageRoute))
            }
            is FeedIntent.AddGroupClicked -> {
                analyticsLogger.log(AnalyticsEvent.GroupAddClick(myGroups.size))
                setState { copy(isGroupSheetVisible = false, isAddGroupDialogVisible = true) }
            }
            is FeedIntent.JoinGroupClicked -> {
                setState { copy(isAddGroupDialogVisible = false) }
                navigationHelper.navigate(
                    NavigationEvent.To(GroupGraph.GroupEntryRoute(source = GroupEntrySource.Feed)),
                )
            }
            is FeedIntent.CreateGroupClicked -> {
                setState { copy(isAddGroupDialogVisible = false) }
                // 그룹 참여 화면을 거치지 않으므로 생성 시작은 여기서 남긴다(GR-04).
                analyticsLogger.log(AnalyticsEvent.GroupCreateClick(GroupEntryPoint.FEED))
                navigationHelper.navigate(
                    NavigationEvent.To(GroupGraph.CreateGroupRoute(source = GroupEntrySource.Feed)),
                )
            }
            is FeedIntent.AddGroupDialogDismissed -> setState { copy(isAddGroupDialogVisible = false) }
            is FeedIntent.LoadMoreFeeds -> loadMoreFeeds()

            is FeedIntent.AlarmClicked ->
                navigationHelper.navigate(NavigationEvent.To(NotificationGraph.NotificationRoute))
            // 챌린지 탭(연속 기록)으로. 탭 전환은 MainScreenViewModel, 서브탭은 ChallengeViewModel 이 처리.
            is FeedIntent.PokeClicked -> {
                analyticsLogger.log(AnalyticsEvent.PokeCtaClick)
                pendingStreakTabHolder.set()
            }
            is FeedIntent.FeedCardClicked -> {
                // 화면에서 이미 탭을 막지만 여기서도 한 번 더 — 화살표만 되살리고 이쪽을
                // 빠뜨리면 댓글 화면이 열린다. 되돌릴 땐 FeedState.commentEnabled 하나만 바꾼다.
                if (!currentState.commentEnabled) return
                val groupId = currentGroupId ?: return
                navigationHelper.navigate(
                    NavigationEvent.To(
                        FeedGraph.RecordDetailRoute(groupId, intent.id, selectedDate.toString()),
                    ),
                )
            }
            is FeedIntent.ReportClicked -> setState { copy(reportTargetRecordId = intent.recordId) }
            is FeedIntent.ReportDialogDismissed -> setState { copy(reportTargetRecordId = null) }
            is FeedIntent.ReportConfirmed -> reportRecord()
            is FeedIntent.ReportCompleteConfirmed -> setState { copy(showReportComplete = false) }
            is FeedIntent.ReportErrorShown -> setState { copy(reportError = null) }
            is FeedIntent.DeleteClicked -> setState { copy(deleteTargetRecordId = intent.recordId) }
            is FeedIntent.DeleteDialogDismissed -> setState { copy(deleteTargetRecordId = null) }
            is FeedIntent.DeleteConfirmed -> deleteRecord()
            is FeedIntent.DeleteErrorShown -> setState { copy(deleteError = null) }
            is FeedIntent.WriteExerciseClicked -> {
                setState { copy(isFabExpanded = false) }
                navigationHelper.navigate(NavigationEvent.To(RecordGraph.HealthRoute))
            }
            is FeedIntent.FeedbackBannerClicked -> setState { copy(showFeedbackSheet = true) }
            is FeedIntent.FeedbackSheetDismissed -> setState { copy(showFeedbackSheet = false) }
            is FeedIntent.FeedbackSubmitted -> sendFeedback(intent.type, intent.content)
            is FeedIntent.FeedbackNoticeShown -> setState { copy(feedbackNotice = null) }
            is FeedIntent.FeedbackErrorShown -> setState { copy(feedbackError = null) }
            is FeedIntent.WriteMealClicked -> {
                setState { copy(isFabExpanded = false) }
                navigationHelper.navigate(NavigationEvent.To(RecordGraph.FoodRoute))
            }
        }
    }

    /**
     * 내 그룹 조회 → 현재 그룹 결정.
     * 우선순위: 그룹홈 알림 딥링크 대기 groupId > 마지막 선택 그룹(세션 저장) > 첫 그룹.
     * (탈퇴/이동으로 더는 내 그룹이 아닌 저장값은 무시.)
     */
    private fun loadMyGroup() = viewModelScope.launch {
        runCatching { groupRepository.getMyGroups() }
            .onSuccess { groups ->
                // 피드 노출(screen_view) 시점엔 그룹 수를 몰라 사용자 속성으로 둔다(HM-01).
                analyticsLogger.setUserProperty(AnalyticsUserProperty.GROUP_COUNT, groups.size.toString())
                // 속한 그룹이 없으면(다른 기기에서 전부 나감 등) 그룹 참여/생성으로 강제 이동.
                // 백스택 제거 → 피드 복귀 불가. 세션 플래그도 내려 재접속 시 GROUP 시작.
                if (groups.isEmpty()) {
                    markNoGroupsOrLog()
                    navigationHelper.navigate(NavigationEvent.To(
                        GroupGraph.GroupEntryRoute(source = GroupEntrySource.NoGroup),
                        popUpTo = true,
                    ))
                    return@onSuccess
                }
                myGroups = groups
                val pendingGroupId = pendingGroupSelectionHolder.pendingGroupId.value
                    ?.takeIf { id -> groups.any { it.groupId == id } }
                val lastGroupId = runCatching { sessionRepository.getLastGroupId() }.getOrNull()
                    ?.takeIf { id -> groups.any { it.groupId == id } }
                val group = (pendingGroupId ?: lastGroupId)
                    ?.let { id -> groups.first { it.groupId == id } }
                    ?: groups.firstOrNull()
                    ?: return@onSuccess
                if (pendingGroupId != null) pendingGroupSelectionHolder.consume()
                currentGroupId = group.groupId
                saveLastGroup(group.groupId)
                setState { copy(groupName = group.name, groups = buildGroupUis()) }
                loadCalendar()
                loadFeeds(selectedDate)
            }
        // 실패 시 그룹명/기록 점 미표시. TODO(feed): 에러 노출 정책 정해지면 처리.
    }

    /**
     * 화면 복귀 시 그룹 목록부터 다시 본다 — 그룹 관리에서 순서를 바꾸거나 나간 결과가 시트에
     * 반영되도록. 보고 있던 그룹을 나갔으면 목록 첫 그룹으로 옮긴다(순서 편집으로 사용자가 정한
     * 맨 위 그룹). 목록 조회가 실패하면 그룹은 그대로 두고 피드만 갱신한다.
     * 첫 진입(그룹 미로딩)에는 init 의 loadMyGroup 이 처리하므로 skip.
     */
    private fun refreshGroupsThenFeed() {
        if (currentGroupId == null) return
        groupRefreshJob?.cancel()
        groupRefreshJob = viewModelScope.launch {
            val groups = try {
                groupRepository.getMyGroups()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "재개 시 그룹 목록 조회 실패 — 현재 그룹으로 피드만 갱신", e)
                refresh()
                return@launch
            }
            if (groups.isEmpty()) {
                markNoGroupsOrLog()
                navigationHelper.navigate(NavigationEvent.To(
                    GroupGraph.GroupEntryRoute(source = GroupEntrySource.NoGroup),
                    popUpTo = true,
                ))
                return@launch
            }
            myGroups = groups
            val current = groups.firstOrNull { it.groupId == currentGroupId }
            if (current == null) {
                selectGroup(groups.first().groupId)
            } else {
                // 다른 기기에서 이름이 바뀌었을 수도 있어 셀렉터 이름도 같이 맞춘다.
                setState { copy(groupName = current.name, groups = buildGroupUis()) }
                refresh()
            }
        }
    }

    /**
     * 화면 복귀 시 재조회. 기록 작성 후 돌아오면 새 기록/점이 반영되도록
     * 현재 그룹의 캘린더 + 선택 날짜 피드를 다시 불러온다.
     * 첫 진입(그룹 미로딩)에는 init 의 loadMyGroup 이 처리하므로 skip.
     */
    private fun refresh() {
        if (currentGroupId == null) return
        loadCalendar()
        // 복귀 시엔 이미 피드가 떠 있으므로 스켈레톤 없이 조용히 갱신(깜빡임 방지).
        loadFeeds(selectedDate, showLoading = false)
    }

    /** 그룹 선택 시트에서 다른 그룹 선택 → 현재 그룹 교체 후 재조회. */
    private fun selectGroup(groupId: Long) {
        val group = myGroups.firstOrNull { it.groupId == groupId } ?: return
        setState { copy(isGroupSheetVisible = false) }
        if (groupId == currentGroupId) return
        currentGroupId = groupId
        saveLastGroup(groupId)
        recordDates = emptyMap()
        setState {
            copy(
                groupName = group.name,
                groups = buildGroupUis(),
                feeds = emptyList(),
                weekDays = buildWeekDays(),
            )
        }
        loadCalendar()
        loadFeeds(selectedDate)
    }

    /** 마지막 선택 그룹 영속화. 실패해도 화면 동작엔 영향 없음(다음 진입에 복원만 안 될 뿐). */
    private fun saveLastGroup(groupId: Long) = viewModelScope.launch {
        runCatching { sessionRepository.saveLastGroupId(groupId) }
    }

    private fun buildGroupUis(): List<GroupUi> =
        myGroups.map {
            GroupUi(
                id = it.groupId,
                name = it.name,
                code = it.code,
                isCurrent = it.groupId == currentGroupId,
            )
        }

    /** 표시 중인 주의 기록 유무 캘린더 조회. */
    private fun loadCalendar() = viewModelScope.launch {
        val groupId = currentGroupId ?: return@launch
        runCatching { feedRepository.getActivityCalendar(groupId, weekStart) }
            .onSuccess { calendar ->
                // 조회 중 그룹이 바뀌었으면(나간 그룹의 늦은 응답) 버린다.
                if (groupId != currentGroupId) return@onSuccess
                recordDates = recordDates + calendar.days.associate { it.date to it.hasRecord }
                setState { copy(weekDays = buildWeekDays()) }
            }
    }

    private fun moveWeek(deltaWeeks: Long) {
        // 다음 주(미래)로는 이동 불가 — 이번 주가 상한.
        if (deltaWeeks > 0 && !canGoNextWeek()) return
        weekStart = weekStart.plusWeeks(deltaWeeks)
        setState {
            copy(
                weekLabel = formatWeekLabel(weekStart),
                weekDays = buildWeekDays(),
                canGoNextWeek = canGoNextWeek(),
            )
        }
        loadCalendar()
    }

    /**
     * 스와이프로 하루 앞/뒤. 오늘 이후로는 못 간다. 주를 넘어가면 주간 스트립도 그 주로 옮긴다.
     * 실제 조회는 탭과 같은 selectDay(디바운스) — 연속으로 밀어도 마지막 날만 불러온다.
     */
    private fun swipeDay(toNextDay: Boolean) {
        val date = selectedDate.plusDays(if (toNextDay) 1 else -1)
        if (date.isAfter(LocalDate.now())) return
        val week = sundayOf(date)
        if (week != weekStart) {
            weekStart = week
            setState { copy(weekLabel = formatWeekLabel(weekStart), canGoNextWeek = canGoNextWeek()) }
            loadCalendar()
        }
        selectDay(date)
    }

    /** 이번 주 시작(일요일)보다 이전 주만 다음 주 이동 허용. */
    private fun canGoNextWeek(): Boolean = weekStart.isBefore(sundayOf(LocalDate.now()))

    /** 날짜 탭 연속 변경(주간 스와이프 등) 시 매 탭마다 조회하지 않도록 300ms 디바운스. */
    private fun selectDay(date: LocalDate) {
        selectedDate = date
        // 의견 배너는 다른 날짜로 가면 사라진다(돌아와도 다시 안 뜬다). 기록을 올릴 때 다른 날짜를 보고 있었다면
        // 아직 꺼 둔 상태라, 그날(오늘)로 오면 켠다.
        feedbackBannerDate?.let { bannerDate ->
            if (date == bannerDate) setState { copy(feedbackBannerActive = true) } else hideFeedbackBanner()
        }
        // 캘린더상 기록 없는(불 꺼진) 날: 스켈레톤 대신 빈 화면 즉시 + 백그라운드 조용히 조회.
        // 기록 있거나(true) 미상(null)인 날: 탭 즉시 스켈레톤(디바운스 대기 동안 이전 피드 안 남게).
        val hasRecord = recordDates[date] != false
        setState {
            copy(
                weekDays = buildWeekDays(),
                isLoading = hasRecord,
                feeds = if (hasRecord) feeds else emptyList(),
            )
        }
        selectDayJob?.cancel()
        selectDayJob = viewModelScope.launch {
            delay(300)
            loadFeedsSuspend(date, showLoading = hasRecord)
        }
    }

    /** 선택 날짜의 그룹 기록 목록 첫 페이지 조회 (즉시 호출용, 디바운스 없음). */
    private fun loadFeeds(date: LocalDate, showLoading: Boolean = true) = viewModelScope.launch {
        loadFeedsSuspend(date, showLoading)
    }

    /**
     * @param showLoading 스켈레톤 표시 여부. 캘린더상 기록 없는(불 꺼진) 날은 빈 화면을 즉시 보여주고
     *  백그라운드로 조용히 조회하기 위해 false.
     */
    private suspend fun loadFeedsSuspend(date: LocalDate, showLoading: Boolean = true) {
        val groupId = currentGroupId ?: return
        feedsCursor = null
        if (showLoading) setState { copy(isLoading = true) }
        runCatching { feedRepository.getRecords(groupId, date) }
            .onSuccess { page ->
                // 조회 중 날짜가 바뀌었으면(늦게 도착한 이전 날짜 응답) 무시 — 엉뚱한 날짜 결과 덮어쓰기 방지.
                if (date != selectedDate || groupId != currentGroupId) return@onSuccess
                feedsCursor = page.nextCursor.takeIf { page.hasNext }
                setState {
                    copy(
                        feeds = page.records.map { it.toFeedCardUi() },
                        isLoading = false,
                        hasMoreFeeds = feedsCursor != null,
                    )
                }
                countFeedbackBannerIfShown()
            }
            .onFailure {
                if (date != selectedDate || groupId != currentGroupId) return@onFailure
                // TODO(feed): 에러 노출 정책. 지금은 빈 목록.
                setState { copy(feeds = emptyList(), isLoading = false, hasMoreFeeds = false) }
            }
    }

    /** 신고 확인 다이얼로그 "신고하기" → 서버 접수 후 완료/실패 다이얼로그 전환. */
    private fun reportRecord() = viewModelScope.launch {
        val groupId = currentGroupId ?: return@launch
        val recordId = currentState.reportTargetRecordId ?: return@launch
        if (currentState.isReporting) return@launch
        // 다이얼로그는 바로 닫고 오버레이로 대기를 보여준다. 대상 id 는 위에서 붙들었다.
        setState { copy(isReporting = true, reportTargetRecordId = null) }
        runCatching { feedRepository.reportRecord(groupId, recordId) }
            .onSuccess {
                setState {
                    copy(isReporting = false, reportTargetRecordId = null, showReportComplete = true)
                }
            }
            .onFailure {
                setState {
                    copy(
                        isReporting = false,
                        reportTargetRecordId = null,
                        reportError = "신고 접수에 실패했어요. 다시 시도해주세요.",
                    )
                }
            }
    }

    /**
     * 삭제 확인 다이얼로그 "삭제하기" → 서버 삭제 후 목록에서 제거.
     *
     * 성공하면 카드를 먼저 지워 결과를 즉시 보여주고, 캘린더를 다시 받는다 — 그날의 마지막
     * 기록이었으면 주간 스트립의 불이 꺼져야 한다. 목록 재조회는 하지 않는다(깜빡임).
     */
    private fun deleteRecord() = viewModelScope.launch {
        val recordId = currentState.deleteTargetRecordId ?: return@launch
        if (currentState.isDeleting) return@launch
        // 다이얼로그는 바로 닫고 오버레이로 대기를 보여준다. 대상 id 는 위에서 붙들었다.
        setState { copy(isDeleting = true, deleteTargetRecordId = null) }
        runCatching { recordRepository.deleteRecord(recordId) }
            .onSuccess {
                setState {
                    copy(
                        isDeleting = false,
                        deleteTargetRecordId = null,
                        feeds = feeds.filterNot { it.id == recordId },
                    )
                }
                loadCalendar()
            }
            .onFailure {
                setState {
                    copy(
                        isDeleting = false,
                        deleteTargetRecordId = null,
                        deleteError = "게시물 삭제에 실패했어요. 다시 시도해주세요.",
                    )
                }
            }
    }

    /** 무한 스크롤: 다음 커서 페이지를 기존 목록에 이어붙임. */
    private fun loadMoreFeeds() = viewModelScope.launch {
        val groupId = currentGroupId ?: return@launch
        val cursor = feedsCursor ?: return@launch
        if (currentState.isLoadingMore) return@launch
        val date = selectedDate // 요청 시점 날짜 고정 — 조회 중 날짜 바뀌면 이어붙이기 취소.
        setState { copy(isLoadingMore = true) }
        runCatching { feedRepository.getRecords(groupId, date, cursor = cursor) }
            .onSuccess { page ->
                // 날짜·그룹이 바뀌었으면 다른 목록에 이어붙는 것 방지. 로딩 표시는 풀어 둔다 —
                // 안 풀면 새 목록에서 다음 페이지를 영영 못 부른다.
                if (date != selectedDate || groupId != currentGroupId) {
                    setState { copy(isLoadingMore = false) }
                    return@onSuccess
                }
                feedsCursor = page.nextCursor.takeIf { page.hasNext }
                setState {
                    copy(
                        feeds = feeds + page.records.map { it.toFeedCardUi() },
                        isLoadingMore = false,
                        hasMoreFeeds = feedsCursor != null,
                    )
                }
            }
            .onFailure {
                setState { copy(isLoadingMore = false) }
            }
    }

    private fun buildWeekDays(): List<WeekDayUi> {
        val today = LocalDate.now()
        return (0L..6L).map { offset ->
            val date = weekStart.plusDays(offset)
            WeekDayUi(
                date = date,
                weekdayLabel = WEEKDAY_LABELS[offset.toInt()],
                isSelected = date == selectedDate,
                hasFeed = recordDates[date] ?: false,
                isFuture = date.isAfter(today),
            )
        }
    }

    /** 해당 날짜가 속한 주(일요일 시작)의 일요일. */
    private fun sundayOf(date: LocalDate): LocalDate =
        date.minusDays((date.dayOfWeek.value % DayOfWeek.SUNDAY.value).toLong())

    /** "7월 2주차" — 주 시작 일요일이 그 달의 몇 번째 일요일인지. */
    private fun formatWeekLabel(sunday: LocalDate): String {
        val weekOrdinal = (sunday.dayOfMonth - 1) / 7 + 1
        return "${sunday.monthValue}월 ${weekOrdinal}주차"
    }

    /**
     * "속한 그룹 없음"을 세션에 반영한다. 실패해도 이동은 막지 않는다 —
     * 여기서 멈추면 사용자는 보여줄 게 없는 빈 피드에 갇힌다. 세션이 안 내려가도
     * 다음 실행에 MAIN 으로 들어와 같은 검사가 다시 돌아 스스로 복구된다.
     *
     * 다만 조용히 삼키지는 않는다 — 반복되면 세션 저장 자체가 깨진 신호다.
     */
    private suspend fun markNoGroupsOrLog() {
        try {
            groupRepository.markNoGroups()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "그룹 없음 세션 반영 실패 — 다음 실행에서 다시 시도된다", e)
        }
    }

    private companion object {
        val WEEKDAY_LABELS = listOf("일", "월", "화", "수", "목", "금", "토")
        const val TAG = "FeedViewModel"

        /** 별점을 요청하는 누적 기록 횟수(기획: 기록 3번째). */
        const val APP_REVIEW_RECORD_COUNT = 3
    }
}
