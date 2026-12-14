package com.makeus.mody.feature.feed.feed.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.launch

/** 날짜가 넘어가는 가로 이동 거리. 세로 스크롤 중 살짝 비껴간 손가락으로는 안 넘어가게 넉넉히 둔다. */
private val SWIPE_THRESHOLD = 72.dp

/** 끄는 동안 콘텐츠가 손가락을 따라오는 비율. 1 이면 그대로 따라와 화면이 넘어가는 것처럼 보여 줄인다. */
private const val DRAG_FOLLOW = 0.25f

/**
 * 피드 영역 가로 스와이프로 날짜를 넘긴다. 왼쪽으로 밀면 다음 날, 오른쪽으로 밀면 전날([onSwipe] 의 인자가
 * 다음 날이면 true). 끄는 동안 콘텐츠가 살짝 따라오고, 놓으면 제자리로 돌아온다.
 *
 * 가로 터치 슬롭을 넘어야 잡으므로 목록의 세로 스크롤·카드 탭과 겹치지 않는다. 미래 날짜 막기 같은
 * 판단은 ViewModel 이 한다.
 */
@Composable
internal fun DaySwipeContainer(
    onSwipe: (toNextDay: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val thresholdPx = with(LocalDensity.current) { SWIPE_THRESHOLD.toPx() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    Box(
        modifier = modifier
            .pointerInput(thresholdPx) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (abs(total) > thresholdPx) currentOnSwipe(total < 0)
                        scope.launch { offset.animateTo(0f) }
                    },
                    onDragCancel = { scope.launch { offset.animateTo(0f) } },
                ) { change, dragAmount ->
                    change.consume()
                    total += dragAmount
                    scope.launch { offset.snapTo(total * DRAG_FOLLOW) }
                }
            }
            .graphicsLayer { translationX = offset.value },
    ) {
        content()
    }
}
