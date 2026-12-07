package com.makeus.mody.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.makeus.mody.core.designsystem.icon.ModyIcons
import com.makeus.mody.core.designsystem.theme.ModyTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** 토스트 종류. 지금은 모양이 같다(앱 아이콘) — 성공·안내를 나눌 시안이 오면 여기서 갈린다. */
enum class ModyToastType { Info, Success }

/** 떠 있는 토스트 한 건. [id] 로 같은 문구를 연달아 띄워도 매번 새로 뜬다. */
data class ModyToastData(val message: String, val type: ModyToastType, val id: Long)

/**
 * 앱 안에서 그리는 토스트 상태. 시스템 토스트는 Android 11+ 에서 모양을 바꿀 수 없고
 * 제조사마다 달라(12+ 는 앱 아이콘까지 붙는다) 모디 디자인으로 직접 그린다.
 *
 * 화면에서는 [LocalModyToast] 로 꺼내 [show] 만 부른다. 새 토스트는 떠 있는 것을 바로 바꾼다.
 * 알림 방식 규칙: 성공·가벼운 안내만 토스트, 실패는 다이얼로그(CLAUDE.md).
 */
@Stable
class ModyToastState {
    var current: ModyToastData? by mutableStateOf(null)
        private set

    /** 마지막으로 띄운 토스트. 사라지는 애니메이션 동안에도 문구를 그리려고 지우지 않는다. */
    internal var displayed: ModyToastData? by mutableStateOf(null)
        private set
    private var nextId = 0L

    fun show(message: String, type: ModyToastType = ModyToastType.Info) {
        val data = ModyToastData(message = message, type = type, id = nextId++)
        displayed = data
        current = data
    }

    internal fun dismiss(id: Long) {
        if (current?.id == id) current = null
    }

    /**
     * 화면 아래쪽 바(하단 탭 바·댓글 입력바)의 위 끝 — 창 바닥에서 잰 px. 토스트는 이 위에 뜬다.
     * 여러 화면이 잠깐 겹칠 수 있어(화면 전환 중) 키별로 들고 가장 높은 것을 쓴다 — 전환하는 동안
     * 토스트가 잠깐 높은 쪽으로 옮겨갈 수 있지만 전환이 끝나면 남은 화면 것으로 돌아온다.
     */
    private val anchors = mutableStateMapOf<Any, Int>()
    internal val anchorPx: Int get() = anchors.values.maxOrNull() ?: 0

    internal fun setAnchor(key: Any, px: Int) {
        // 레이아웃마다 불린다 — 같은 값이면 쓰지 않아 읽는 쪽이 매 프레임 갱신되지 않게.
        if (anchors[key] != px) anchors[key] = px
    }

    internal fun clearAnchor(key: Any) {
        anchors.remove(key)
    }
}

/**
 * 화면 아래에 붙은 바(하단 탭 바·입력바)에 붙이면 토스트가 그 바로 위에 뜬다.
 * 키보드가 올라와 바가 따라 올라가도 위치를 다시 잰다. 화면을 떠나면 자동으로 빠진다.
 */
@Composable
fun Modifier.modyToastAnchor(): Modifier {
    val toast = LocalModyToast.current
    val key = remember { Any() }
    DisposableEffect(toast) {
        onDispose { toast.clearAnchor(key) }
    }
    // 호스트와 같은 루트 좌표로 잰다(창·뷰 좌표를 섞으면 루트가 창 맨 위가 아닐 때 어긋난다).
    return onGloballyPositioned { coords ->
        val root = coords.findRootCoordinates()
        toast.setAnchor(key, (root.size.height - coords.positionInRoot().y).roundToInt().coerceAtLeast(0))
    }
}

/**
 * 화면에서 쓰는 토스트. 호스트([ModyToastHost])는 MainActivity 가 하나 둔다.
 * 기본값은 아무 데도 그리지 않는 상태라 프리뷰·테스트에서 호스트 없이도 안전하다.
 */
val LocalModyToast = staticCompositionLocalOf { ModyToastState() }

/** 토스트가 떠 있는 기본 시간. 화면 읽기 도구를 쓰면 시스템 권장값으로 늘린다. */
private const val TOAST_DURATION_MS = 2_500L

/**
 * 토스트를 그리는 자리. 화면 루트 맨 위에 둔다.
 *
 * 위치는 화면 아래쪽. 바([modyToastAnchor])가 있으면 그 위 12, 없으면 시스템 내비게이션 위 24
 * (키보드가 떠 있으면 키보드 위)에서 올라온다.
 */
@Composable
fun ModyToastHost(state: ModyToastState, modifier: Modifier = Modifier) {
    val data = state.current
    val accessibilityManager = LocalAccessibilityManager.current

    LaunchedEffect(data?.id) {
        if (data == null) return@LaunchedEffect
        // TalkBack 등을 켰으면 읽을 시간을 시스템 권장값만큼 준다.
        val timeout = accessibilityManager?.calculateRecommendedTimeoutMillis(
            originalTimeoutMillis = TOAST_DURATION_MS,
            containsIcons = true,
            containsText = true,
        ) ?: TOAST_DURATION_MS
        delay(timeout)
        state.dismiss(data.id)
    }

    // 바 유무가 바뀔 때만 다시 그린다. 바 높이 자체는 레이아웃 단계(offset)에서 읽어 키보드 애니메이션 중
    // 매 프레임 다시 그리지 않는다.
    val hasAnchor by remember(state) { derivedStateOf { state.anchorPx > 0 } }
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (hasAnchor) {
                    Modifier.offset { IntOffset(0, -(state.anchorPx + 12.dp.roundToPx())) }
                } else {
                    Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)).padding(bottom = 24.dp)
                },
            )
            .padding(horizontal = 24.dp)
            // 계속 있는 자리에 live region 을 둬야 새 문구가 들어올 때 읽어준다.
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = data != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            state.displayed?.let { ModyToast(message = it.message, type = it.type) }
        }
    }
}

/**
 * 토스트 모양 — 앱 알림 배너처럼 앱 아이콘을 앞에 둔다.
 * 흰 바탕 · Gray1 테두리 · 옅은 그림자 · radius 12 · 좌 12 우 16 위아래 10, 앱 아이콘(ic_logo) 24 → 10 → Gray10 C1.
 * 어두운 바탕이면 검정 앱 아이콘이 묻혀 흰 바탕으로 둔다.
 * [type] 은 지금 모양을 바꾸지 않는다(성공·안내 모두 앱 아이콘) — 시안이 갈리면 여기서 나눈다.
 */
@Composable
fun ModyToast(message: String, type: ModyToastType, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .widthIn(max = 354.dp)
            .shadow(elevation = 6.dp, shape = shape)
            .clip(shape)
            .background(ModyTheme.colors.white)
            .border(1.dp, ModyTheme.colors.gray01, shape)
            .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(
            painter = painterResource(ModyIcons.Logo),
            contentDescription = null,
            modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)),
        )
        Text(
            text = message,
            style = ModyTheme.typography.c1,
            color = ModyTheme.colors.gray10,
            textAlign = TextAlign.Start,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ModyToastPreview() {
    ModyTheme {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModyToast(message = "버디님에게 알림을 보냈어요", type = ModyToastType.Success)
            ModyToast(message = "이모지는 잠시 후에 다시 보낼 수 있어요", type = ModyToastType.Info)
        }
    }
}
