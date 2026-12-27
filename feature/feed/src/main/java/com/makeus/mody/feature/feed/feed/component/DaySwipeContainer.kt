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

/** 날짜가 넘어가는 가로 이동 거리. 날짜 칸을 누르다 살짝 미끄러진 정도로는 안 넘어가게 칸 폭(약 57dp)쯤으로 둔다. */
private val SWIPE_THRESHOLD = 56.dp

/** 끄는 동안 캘린더가 손가락을 따라오는 비율. 1 이면 주 전체가 넘어가는 것처럼 보여 줄인다. */
private const val DRAG_FOLLOW = 0.25f

/**
 * 주간 캘린더를 가로로 밀어 날짜를 하루씩 넘긴다. 왼쪽으로 밀면 다음 날, 오른쪽으로 밀면 전날([onSwipe] 의
 * 인자가 다음 날이면 true). 끄는 동안 캘린더가 살짝 따라오고, 놓으면 제자리로 돌아온다.
 *
 * 가로 터치 슬롭을 넘어야 잡으므로 날짜 칸 탭과 겹치지 않는다. 미래 날짜 막기 같은 판단은 ViewModel 이 한다.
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
