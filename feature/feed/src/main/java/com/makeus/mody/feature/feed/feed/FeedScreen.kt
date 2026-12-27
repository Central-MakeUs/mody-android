package com.makeus.mody.feature.feed.feed

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makeus.mody.core.designsystem.component.ModyBottomSheet
import com.makeus.mody.core.designsystem.component.LocalBottomBarInset
import com.makeus.mody.core.designsystem.component.ModyChip
import com.makeus.mody.core.designsystem.component.ModyDialog
import com.makeus.mody.core.designsystem.component.ModyGroupCard
import com.makeus.mody.core.designsystem.component.ModyErrorDialog
import com.makeus.mody.core.designsystem.component.ModyLoadingIndicator
import com.makeus.mody.core.designsystem.component.ModyLoadingOverlay
import com.makeus.mody.core.designsystem.component.ModyLogoTopBar
import com.makeus.mody.core.designsystem.component.ModyTextSkeleton
import com.makeus.mody.core.designsystem.component.LocalModyToast
import com.makeus.mody.core.designsystem.component.ModyFeedbackSheet
import com.makeus.mody.core.designsystem.component.ModyToastType
import com.makeus.mody.core.designsystem.icon.ModyIcons
import com.makeus.mody.core.designsystem.theme.ModyTheme
import com.makeus.mody.feature.feed.R
import com.makeus.mody.feature.feed.feed.component.DaySwipeContainer
import com.makeus.mody.feature.feed.feed.component.FeedCard
import com.makeus.mody.feature.feed.feed.component.FeedSkeletonList
import com.makeus.mody.feature.feed.feed.component.FeedWeekSection
import com.makeus.mody.feature.feed.feed.component.FeedbackBanner
import com.makeus.mody.feature.feed.feed.contract.FeedCardUi
import com.makeus.mody.feature.feed.feed.contract.FeedIntent
import com.makeus.mody.feature.feed.feed.contract.FeedState
import com.makeus.mody.feature.feed.feed.contract.GroupUi
import com.makeus.mody.feature.feed.feed.contract.WeekDayUi
import java.time.LocalDate
import com.makeus.mody.core.model.FeedbackType

/** 유저가 속할 수 있는 그룹 최대 개수. */
private const val MAX_GROUP_COUNT = 4

/** 그룹명 자리 스켈레톤 폭. 네 글자(“아자아자”) 정도를 가늠한 값. */
private val GroupNameSkeletonWidth = 96.dp

/** 실제 진입점: ViewModel 상태를 stateless [FeedContent] 로 흘려보낸다. */
@Composable
fun FeedScreen(viewModel: FeedViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 기록 작성 후 복귀 등 화면 재진입 시 캘린더/피드 재조회.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onIntent(FeedIntent.ScreenResumed)
    }
    FeedContent(state = state, onIntent = viewModel::onIntent)
}

/** 상태를 받아 렌더만 하는 stateless 화면. 프리뷰/테스트는 여기에 직접 상태를 넣는다. */
@Composable
private fun FeedContent(
    state: FeedState,
    onIntent: (FeedIntent) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ModyTheme.colors.white),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            // 상단 여백(시스템바 아래 12dp)은 ModyLogoTopBar(height 48 센터정렬)가 내장.
            ModyLogoTopBar(
                onAlarmClick = { onIntent(FeedIntent.AlarmClicked) },
                hasUnreadNotification = state.hasUnreadNotification,
            )
            GroupSelector(
                groupName = state.groupName,
                onClick = { onIntent(FeedIntent.GroupSelectorClicked) },
            )
            // 주간 캘린더를 가로로 밀면 하루 앞/뒤.
            DaySwipeContainer(onSwipe = { toNextDay -> onIntent(FeedIntent.DaySwiped(toNextDay)) }) {
                FeedWeekSection(
                    weekLabel = state.weekLabel,
                    weekDays = state.weekDays,
                    canGoNextWeek = state.canGoNextWeek,
                    onPrevWeek = { onIntent(FeedIntent.PrevWeekClicked) },
                    onNextWeek = { onIntent(FeedIntent.NextWeekClicked) },
                    onDaySelected = { date -> onIntent(FeedIntent.DaySelected(date)) },
                )
            }

            if (state.isLoading) {
                // 날짜 전환/첫 로드 중: 개수 모르므로 고정 스켈레톤으로 대기(체감 지연 완화).
                FeedSkeletonList(modifier = Modifier.weight(1f))
            } else if (state.isEmpty) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        // 떠 있는 하단 탭 바 위 영역에서 가운데 — 안 빼면 버튼이 바 밑으로 내려간다.
                        .padding(bottom = LocalBottomBarInset.current),
                    contentAlignment = Alignment.Center,
                ) {
                    FeedEmptyContent(
                        onPokeClick = { onIntent(FeedIntent.PokeClicked) },
                    )
                }
            } else {
                FeedList(
                    state = state,
                    onFeedbackBannerClick = { onIntent(FeedIntent.FeedbackBannerClicked) },
                    onCardClick = { id -> onIntent(FeedIntent.FeedCardClicked(id)) },
                    onReportClick = { id -> onIntent(FeedIntent.ReportClicked(id)) },
                    onDeleteClick = { id -> onIntent(FeedIntent.DeleteClicked(id)) },
                    onLoadMore = { onIntent(FeedIntent.LoadMoreFeeds) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        // 신고·삭제 확정 후 응답 대기(확인 다이얼로그는 확정 즉시 닫힌다).
        if (state.isReporting || state.isDeleting) ModyLoadingOverlay()
    }

    if (state.isGroupSheetVisible) {
        GroupSelectSheet(
            groups = state.groups,
            onSelect = { id -> onIntent(FeedIntent.GroupSelected(id)) },
            onManageClick = { onIntent(FeedIntent.GroupManageClicked) },
            onAddGroup = { onIntent(FeedIntent.AddGroupClicked) },
            onDismiss = { onIntent(FeedIntent.GroupSheetDismissed) },
        )
    }

    if (state.isAddGroupDialogVisible) {
        GroupAddDialog(
            onJoin = { onIntent(FeedIntent.JoinGroupClicked) },
            onCreate = { onIntent(FeedIntent.CreateGroupClicked) },
            onDismiss = { onIntent(FeedIntent.AddGroupDialogDismissed) },
        )
    }

    if (state.reportTargetRecordId != null) {
        ModyDialog(
            title = "게시물을 신고하시겠어요?",
            message = "신고한 게시물은 검토 후 삭제 처리할 예정입니다.",
            confirmText = "신고",
            dismissText = "취소",
            // 접수 중 중복 탭 방지
            confirmEnabled = !state.isReporting,
            onConfirm = { onIntent(FeedIntent.ReportConfirmed) },
            onDismissRequest = { onIntent(FeedIntent.ReportDialogDismissed) },
        )
    }

    if (state.showReportComplete) {
        ModyDialog(
            title = "신고가 완료되었어요",
            message = "검토 및 처리는 최대 7일까지 걸릴 수 있어요.",
            confirmText = "확인",
            onConfirm = { onIntent(FeedIntent.ReportCompleteConfirmed) },
            onDismissRequest = { onIntent(FeedIntent.ReportCompleteConfirmed) },
        )
    }

    if (state.deleteTargetRecordId != null) {
        ModyDialog(
            title = "게시물을 삭제하시겠어요?",
            message = "한번 삭제한 게시물은 복구할 수 없어요.",
            confirmText = "삭제",
            dismissText = "취소",
            // 삭제 중 중복 탭 방지
            confirmEnabled = !state.isDeleting,
            onConfirm = { onIntent(FeedIntent.DeleteConfirmed) },
            onDismissRequest = { onIntent(FeedIntent.DeleteDialogDismissed) },
        )
    }

    ModyErrorDialog(
        message = state.reportError,
        onDismiss = { onIntent(FeedIntent.ReportErrorShown) },
    )

    ModyErrorDialog(
        message = state.deleteError,
        onDismiss = { onIntent(FeedIntent.DeleteErrorShown) },
    )

    if (state.showFeedbackSheet) {
        ModyFeedbackSheet(
            options = FeedbackType.entries.map { it.label },
            maxLength = FeedbackType.MAX_CONTENT_LENGTH,
            isSending = state.isSendingFeedback,
            onSubmit = { index, content -> onIntent(FeedIntent.FeedbackSubmitted(FeedbackType.entries[index], content)) },
            onDismiss = { onIntent(FeedIntent.FeedbackSheetDismissed) },
        )
    }

    // 의견 전송 실패는 시트 위 다이얼로그(시트는 열어 둬 다시 보낼 수 있다), 성공은 토스트.
    state.feedbackError?.let { error ->
        ModyErrorDialog(
            title = error.title,
            message = error.message,
            onDismiss = { onIntent(FeedIntent.FeedbackErrorShown) },
        )
    }
    val toast = LocalModyToast.current
    LaunchedEffect(state.feedbackNotice) {
        state.feedbackNotice?.let {
            toast.show(it, ModyToastType.Success)
            onIntent(FeedIntent.FeedbackNoticeShown)
        }
    }
}

/** 그룹 추가 방식 선택 다이얼로그: 참여하기 / 생성하기 (다크 버튼 2개). */
@Composable
private fun GroupAddDialog(
    onJoin: () -> Unit,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(ModyTheme.colors.white)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GroupAddOption(
                icon = ModyIcons.User,
                text = "그룹 참여하기",
                onClick = onJoin,
            )
            GroupAddOption(
                icon = ModyIcons.Plus,
                text = "그룹 생성하기",
                onClick = onCreate,
            )
        }
    }
}

@Composable
private fun GroupAddOption(
    @androidx.annotation.DrawableRes icon: Int,
    text: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ModyTheme.colors.gray10)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = ModyTheme.colors.white,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = ModyTheme.typography.b6,
            color = ModyTheme.colors.white,
        )
    }
}

/** 피드 카드 목록 (Feed_기본 시안). 끝에 다다르면 다음 페이지 로드. */
@Composable
private fun FeedList(
    state: FeedState,
    onFeedbackBannerClick: () -> Unit,
    onCardClick: (Long) -> Unit,
    onReportClick: (Long) -> Unit,
    onDeleteClick: (Long) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    // 마지막에서 3칸 이내로 스크롤되면 다음 페이지 요청.
    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            state.hasMoreFeeds && !state.isLoadingMore && last >= state.feeds.size - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        // top 16: 시안 주간 스트립 끝 283 → 첫 카드 299.
        // bottom: 떠 있는 하단 탭 바(LocalBottomBarInset) + 그 위 글쓰기 버튼 자리(80).
        contentPadding = PaddingValues(
            start = 24.dp,
            end = 24.dp,
            top = 16.dp,
            bottom = 80.dp + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        itemsIndexed(state.feeds, key = { _, card -> card.id }) { index, card ->
            // 남의 글이면 신고, 내 글이면 삭제. myMemberId 로딩 전(null)에는 둘 다 숨긴다 —
            // 판별이 뒤집히면 항목이 신고↔삭제로 바뀌어 보인다.
            val isMine = state.myMemberId != null && card.memberId == state.myMemberId
            val isOthers = state.myMemberId != null && card.memberId != state.myMemberId
            FeedCard(
                card = card,
                // 댓글이 꺼져 있으면 null → 화살표도 탭도 사라진다.
                onClick = { onCardClick(card.id) }.takeIf { state.commentEnabled },
                onReportClick = { onReportClick(card.id) }.takeIf { isOthers },
                onDeleteClick = { onDeleteClick(card.id) }.takeIf { isMine },
            )
            // 의견 배너(시안 129:3528): 가장 최근 내 기록 바로 아래. 위치·노출은 FeedState.feedbackBannerAfterIndex.
            if (index == state.feedbackBannerAfterIndex) {
                Spacer(modifier = Modifier.height(20.dp))
                FeedbackBanner(onClick = onFeedbackBannerClick)
            }
        }
        if (state.isLoadingMore) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // 목록 하단 더보기 자리라 기본 50 은 과하다. 크기는 size 인자로 준다
                    // (modifier 로 걸면 컴포넌트 내부 size 와 겹친다).
                    ModyLoadingIndicator(size = 24.dp)
                }
            }
        }
    }
}

/** 그룹명 셀렉터: "아자아자 그룹" + 화살표. 탭 → 그룹 선택 시트. */
@Composable
private fun GroupSelector(
    groupName: String,
    onClick: () -> Unit,
) {
    // 그룹 조회 전에는 이름이 비어 있다. 한 번 채워지면 다시 비지 않으므로(그룹 전환도 새 이름을
    // 바로 넣는다) 이 조건이 곧 "첫 로드" 다 — 복귀 재조회에 스켈레톤이 깜빡이지 않는다.
    val isGroupLoaded = groupName.isNotBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Row(
            // 그룹 목록이 없으면 시트를 열어도 빈 화면이라 그 전엔 막는다.
            modifier = Modifier.clickable(enabled = isGroupLoaded, onClick = onClick),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isGroupLoaded) {
                // 이름과 "그룹" 은 글자 크기가 달라 세로 중앙 정렬이면 어긋난다. 베이스라인으로 맞춘다.
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = groupName,
                        style = ModyTheme.typography.b2,
                        color = ModyTheme.colors.gray10,
                        modifier = Modifier.alignByBaseline(),
                    )
                    // 이름만 있으면 이게 그룹인지 알기 어려워 뒤에 종류를 붙인다.
                    Text(
                        text = "그룹",
                        style = ModyTheme.typography.b7,
                        color = ModyTheme.colors.gray05,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
            } else {
                // "그룹" 라벨은 같이 숨긴다 — placeholder 옆에 홀로 남으면 그게 그룹명처럼 보인다.
                ModyTextSkeleton(
                    width = GroupNameSkeletonWidth,
                    lineHeight = ModyTheme.typography.b2.lineHeight,
                )
            }
            Icon(
                painter = painterResource(ModyIcons.Up),
                contentDescription = "그룹 선택",
                tint = ModyTheme.colors.gray10,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * 그룹 선택 바텀시트 (Feed_그룹 선택 156:4450 / 최대 그룹 156:4599).
 *
 * 시안 실측(시트 기준): 가로 24, 헤더 → 목록 16(헤더 끝 28 → 목록 44), 카드 간격 8(83 + 8 = 91),
 * 목록 → 버튼·최대 안내 16(목록 끝 309 → 버튼 325), 바닥 40.
 */
@Composable
private fun GroupSelectSheet(
    groups: List<GroupUi>,
    onSelect: (Long) -> Unit,
    onManageClick: () -> Unit,
    onAddGroup: () -> Unit,
    onDismiss: () -> Unit,
) {
    // 그룹 최대 4개 — 스크롤 불필요. 부분 확장 없이 콘텐츠 높이만큼 꽉 올려 "그룹 추가하기"까지 항상 노출.
    ModyBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        GroupSelectSheetBody(groups, onSelect, onManageClick, onAddGroup)
    }
}

/** 시트 안쪽. 프리뷰·스크린샷은 팝업 창을 못 그려 여기만 떼어 본다. */
@Composable
internal fun GroupSelectSheetBody(
    groups: List<GroupUi>,
    onSelect: (Long) -> Unit,
    onManageClick: () -> Unit,
    onAddGroup: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 40.dp),
    ) {
        GroupSheetHeader(onManageClick = onManageClick)
        Spacer(modifier = Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            groups.forEach { group ->
                ModyGroupCard(
                    name = group.name,
                    code = group.code,
                    highlighted = group.isCurrent,
                    onClick = { onSelect(group.id) },
                    trailing = if (group.isCurrent) {
                        { ModyChip(text = "현재 보는 중") }
                    } else {
                        null
                    },
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        // 꽉 차면 버튼 대신 안내 문구(156:4748). 비활성 버튼으로 두면 왜 못 누르는지 모른다.
        if (groups.size < MAX_GROUP_COUNT) {
            AddGroupButton(onClick = onAddGroup)
        } else {
            Text(
                text = "참여 가능한 최대 그룹 수에 도달했어요",
                style = ModyTheme.typography.c2,
                color = ModyTheme.colors.gray06,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** "내 그룹" + "그룹 관리 >" (156:4567). */
@Composable
private fun GroupSheetHeader(onManageClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "내 그룹",
            style = ModyTheme.typography.b2,
            color = ModyTheme.colors.gray10,
        )
        Row(
            modifier = Modifier.clickable(onClick = onManageClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "그룹 관리",
                style = ModyTheme.typography.b7,
                color = ModyTheme.colors.gray08,
            )
            // 시안 실측: 텍스트 0~60, 아이콘 58~82 → 2 겹친다(텍스트 mr -2). 아이콘 글리프 앞 여백을 먹는 값.
            Icon(
                painter = painterResource(ModyIcons.Right),
                contentDescription = null,
                tint = ModyTheme.colors.gray08,
                modifier = Modifier
                    .offset(x = (-2).dp)
                    .size(24.dp),
            )
        }
    }
}

/** "그룹 추가하기 +" (156:4593): 높이 48, radius 12, Main, 텍스트 ↔ 아이콘 4. */
@Composable
private fun AddGroupButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ModyTheme.colors.primary100)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        Text(
            text = "그룹 추가하기",
            style = ModyTheme.typography.b6,
            color = ModyTheme.colors.gray10,
        )
        Icon(
            painter = painterResource(ModyIcons.Plus),
            contentDescription = null,
            tint = ModyTheme.colors.gray10,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** 선택한 날짜에 올라온 피드가 없을 때 (Feed_존재 안 함 시안). */
@Composable
private fun FeedEmptyContent(
    onPokeClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.img_feed_empty),
            contentDescription = null,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "오늘 피드를 올린 분이 없어요",
                style = ModyTheme.typography.b3,
                color = ModyTheme.colors.gray10,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "콕찌르기를 통해 알려주세요!",
                style = ModyTheme.typography.b7,
                color = ModyTheme.colors.gray06,
            )
        }
        Box(
            modifier = Modifier
                .width(140.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ModyTheme.colors.primary100)
                .clickable(onClick = onPokeClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "콕 찌르기 하러 가기",
                style = ModyTheme.typography.b6,
                color = ModyTheme.colors.gray10,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 프리뷰: 더미 상태는 여기에만 존재 → 앱 런타임 경로에는 더미 없음.
// Android Studio Split/Design 탭에서 확인. 기기 실행 불필요.
// ---------------------------------------------------------------------------

private fun previewWeekDays(selected: LocalDate): List<WeekDayUi> {
    val sunday = LocalDate.of(2026, 7, 12)
    val labels = listOf("일", "월", "화", "수", "목", "금", "토")
    return (0..6).map { i ->
        val date = sunday.plusDays(i.toLong())
        WeekDayUi(
            date = date,
            weekdayLabel = labels[i],
            isSelected = date == selected,
            hasFeed = i % 2 == 1, // 격일로 점 표시
            isFuture = date.isAfter(LocalDate.of(2026, 7, 15)),
        )
    }
}

private val PREVIEW_FEEDS = listOf(
    FeedCardUi(
        id = 1,
        authorName = "난화영이다",
        dayCount = 2,
        primaryLabel = "식사 시간",
        primaryValue = "13:00",
        secondaryLabel = "메뉴",
        secondaryValue = "계란 3알, 사과 2조각",
    ),
    FeedCardUi(
        id = 2,
        authorName = "모나",
        dayCount = 5,
        primaryLabel = "운동 시간",
        primaryValue = "45분",
        secondaryLabel = "운동종류",
        secondaryValue = "런닝",
    ),
    FeedCardUi(
        id = 3,
        authorName = "난화영이다",
        dayCount = 2,
        primaryLabel = "운동 시간",
        primaryValue = "68분",
        secondaryLabel = "운동종류",
        secondaryValue = "필라테스",
    ),
)

private val PREVIEW_BASE_STATE = FeedState(
    groupName = "아자아자",
    weekLabel = "7월 2주차",
    weekDays = previewWeekDays(LocalDate.of(2026, 7, 16)),
)

/** 피드 목록 있는 상태. */
@Preview(name = "Feed - 목록", showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun FeedContentListPreview() {
    ModyTheme {
        FeedContent(
            state = PREVIEW_BASE_STATE.copy(feeds = PREVIEW_FEEDS),
            onIntent = {},
        )
    }
}

/** 의견 배너: 기록을 막 올린 상태 — 가장 최근 내 기록(첫 내 카드) 바로 아래. */
@Preview(name = "Feed - 의견 배너", showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun FeedContentFeedbackBannerPreview() {
    ModyTheme {
        FeedContent(
            state = PREVIEW_BASE_STATE.copy(
                feeds = listOf(
                    PREVIEW_FEEDS[1].copy(id = 10, memberId = PREVIEW_MY_MEMBER_ID, authorName = "버디"),
                ) + PREVIEW_FEEDS,
                myMemberId = PREVIEW_MY_MEMBER_ID,
                feedbackBannerActive = true,
            ),
            onIntent = {},
        )
    }
}

private const val PREVIEW_MY_MEMBER_ID = 7L

/** 빈 상태. */
@Preview(name = "Feed - 빈 상태", showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun FeedContentEmptyPreview() {
    ModyTheme {
        FeedContent(
            state = PREVIEW_BASE_STATE.copy(feeds = emptyList()),
            onIntent = {},
        )
    }
}
