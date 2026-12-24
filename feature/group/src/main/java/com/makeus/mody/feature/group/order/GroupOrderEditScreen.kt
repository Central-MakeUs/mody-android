package com.makeus.mody.feature.group.order

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makeus.mody.core.designsystem.component.ModyErrorDialog
import com.makeus.mody.core.designsystem.component.ModyGroupCard
import com.makeus.mody.core.designsystem.component.ModyLoadingOverlay
import com.makeus.mody.core.designsystem.component.ModyLoadingScreen
import com.makeus.mody.core.designsystem.component.ModyScreenScaffold
import com.makeus.mody.core.designsystem.icon.ModyIcons
import com.makeus.mody.core.designsystem.theme.ModyTheme
import com.makeus.mody.feature.group.component.GroupLoadFailedContent
import com.makeus.mody.core.model.Group
import com.makeus.mody.feature.group.order.contract.GroupOrderEditIntent
import com.makeus.mody.feature.group.order.contract.GroupOrderEditState
import kotlin.math.roundToInt

@Composable
fun GroupOrderEditScreen(viewModel: GroupOrderEditViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 시스템 뒤로가기도 "취소"와 같게 — 저장 중이면 ViewModel 이 무시한다.
    BackHandler { viewModel.onIntent(GroupOrderEditIntent.CancelClicked) }
    GroupOrderEditContent(state = state, onIntent = viewModel::onIntent)
}

@Composable
internal fun GroupOrderEditContent(
    state: GroupOrderEditState,
    onIntent: (GroupOrderEditIntent) -> Unit,
    /** 스크린샷용: 드래그 중인 카드 모습을 고정해서 그린다. */
    previewDraggingId: Long? = null,
) {
    ModyScreenScaffold(
        topBar = {
            OrderEditTopBar(
                onCancel = { onIntent(GroupOrderEditIntent.CancelClicked) },
                onDone = { onIntent(GroupOrderEditIntent.DoneClicked) },
            )
        },
    ) {
        when {
            state.isLoading -> ModyLoadingScreen()
            state.loadFailed -> GroupLoadFailedContent(onRetry = { onIntent(GroupOrderEditIntent.RetryClicked) })
            else -> ReorderableGroupList(
                groups = state.groups,
                onMove = { id, to -> onIntent(GroupOrderEditIntent.Moved(id, to)) },
                previewDraggingId = previewDraggingId,
            )
        }
    }

    if (state.isSaving) ModyLoadingOverlay()

    state.error?.let { error ->
        ModyErrorDialog(
            title = error.title,
            message = error.message,
            onDismiss = { onIntent(GroupOrderEditIntent.ErrorShown) },
        )
    }
}

/**
 * "취소 · 그룹 순서 편집 · 완료" (156:4418). 높이 48, 가로 24.
 * 제목은 양옆 버튼 폭과 상관없이 가운데 — Row SpaceBetween 이면 "취소"/"완료" 폭 차이만큼 밀린다.
 */
@Composable
private fun OrderEditTopBar(onCancel: () -> Unit, onDone: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 24.dp),
    ) {
        Text(
            text = "취소",
            style = ModyTheme.typography.b7,
            color = ModyTheme.colors.gray07,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .clickable(onClick = onCancel),
        )
        Text(
            text = "그룹 순서 편집",
            style = ModyTheme.typography.b6,
            color = ModyTheme.colors.gray09,
            modifier = Modifier.align(Alignment.Center),
        )
        Text(
            text = "완료",
            style = ModyTheme.typography.b5,
            color = ModyTheme.colors.primary0,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .clickable(onClick = onDone),
        )
    }
}

/**
 * 핸들(≡)을 위아래로 끌어 순서를 바꾼다. 그룹이 최대 4개라 Lazy 없이 Column 으로 둔다.
 *
 * 끌기 시작한 자리 + 누적 이동량 / (카드 높이 + 간격) 으로 목표 자리를 정하고, 바뀔 때마다
 * id 와 목표 자리를 올린다. 카드는 목록상 자리에서 남은 이동량만큼 떠서 손가락을 따라간다.
 * 드래그 중인 카드는 핸들이 Gray8(156:4436), 나머지는 Gray6(156:4426).
 *
 * 시안 실측: 탑바 끝 110 → 목록 패딩 16, 가로 24, 카드 간격 8.
 */
@Composable
private fun ReorderableGroupList(
    groups: List<Group>,
    onMove: (groupId: Long, toIndex: Int) -> Unit,
    previewDraggingId: Long?,
) {
    val gapPx = with(LocalDensity.current) { ItemGap.toPx() }
    var itemHeightPx by remember { mutableIntStateOf(0) }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var startIndex by remember { mutableIntStateOf(0) }
    var dragDelta by remember { mutableFloatStateOf(0f) }
    // 마지막으로 보낸 목표 자리. 목록(latestGroups)은 재구성 뒤에야 바뀌므로 그걸로 비교하면
    // 한 입력 묶음 안에서 "넘었다가 되돌아온" 이동을 놓친다.
    var lastTargetIndex by remember { mutableIntStateOf(0) }
    val latestGroups by rememberUpdatedState(groups)
    val latestOnMove by rememberUpdatedState(onMove)

    Column(
        // 작은 화면·큰 글꼴에서 아래 핸들까지 닿게 스크롤. 드래그는 핸들이 세로 이동을 소비해
        // 끄는 동안엔 목록이 스크롤되지 않으므로, 끌기 오프셋(손가락 이동량 기준)과 어긋나지 않는다.
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(ItemGap),
    ) {
        groups.forEachIndexed { index, group ->
            key(group.groupId) {
                val isDragging = group.groupId == (draggingId ?: previewDraggingId)
                val stride = itemHeightPx + gapPx
                val offsetY = if (group.groupId == draggingId) dragDelta - (index - startIndex) * stride else 0f
                ModyGroupCard(
                    name = group.name,
                    code = group.code,
                    modifier = Modifier
                        .onSizeChanged { itemHeightPx = it.height }
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer { translationY = offsetY },
                    trailing = {
                        Icon(
                            painter = painterResource(ModyIcons.Ham),
                            contentDescription = "${group.name} 그룹 순서 이동",
                            tint = if (isDragging) ModyTheme.colors.gray08 else ModyTheme.colors.gray06,
                            modifier = Modifier
                                .size(24.dp)
                                .pointerInput(group.groupId) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            draggingId = group.groupId
                                            startIndex = latestGroups.indexOfFirst { it.groupId == group.groupId }
                                            lastTargetIndex = startIndex
                                            dragDelta = 0f
                                        },
                                        onDragEnd = { draggingId = null; dragDelta = 0f },
                                        onDragCancel = { draggingId = null; dragDelta = 0f },
                                        onVerticalDrag = { change, amount ->
                                            change.consume()
                                            val step = itemHeightPx + gapPx
                                            if (step <= 0f) return@detectVerticalDragGestures
                                            val last = latestGroups.lastIndex
                                            // 목록 밖으로는 못 끌게 맨 위/맨 아래 자리에서 멈춘다.
                                            dragDelta = (dragDelta + amount)
                                                .coerceIn(-startIndex * step, (last - startIndex) * step)
                                            val target = (startIndex + (dragDelta / step).roundToInt())
                                                .coerceIn(0, last)
                                            if (target != lastTargetIndex) {
                                                lastTargetIndex = target
                                                latestOnMove(group.groupId, target)
                                            }
                                        },
                                    )
                                },
                        )
                    },
                )
            }
        }
    }
}

private val ItemGap = 8.dp

@Preview(showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun GroupOrderEditPreview() {
    val groups = listOf(
        Group(groupId = 2, code = "ABCDEF", name = "2키로만 빼자"),
        Group(groupId = 1, code = "ABCDEF", name = "아자아자"),
        Group(groupId = 3, code = "ABCDEF", name = "퀸의 모임"),
    )
    ModyTheme {
        GroupOrderEditContent(
            state = GroupOrderEditState(groups = groups, originalOrder = listOf(1, 2, 3)),
            onIntent = {},
            previewDraggingId = 1,
        )
    }
}
