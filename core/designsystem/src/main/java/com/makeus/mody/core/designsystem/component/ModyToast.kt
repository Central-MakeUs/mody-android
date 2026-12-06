package com.makeus.mody.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.makeus.mody.core.designsystem.icon.ModyIcons
import com.makeus.mody.core.designsystem.theme.ModyTheme
import kotlinx.coroutines.delay

/** 토스트 종류. [Success] 는 브랜드 노랑 체크를 붙인다. */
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
    private var nextId = 0L

    fun show(message: String, type: ModyToastType = ModyToastType.Info) {
        current = ModyToastData(message = message, type = type, id = nextId++)
    }

    internal fun dismiss(id: Long) {
        if (current?.id == id) current = null
    }
}

/**
 * 화면에서 쓰는 토스트. 호스트([ModyToastHost])는 MainActivity 가 하나 둔다.
 * 기본값은 아무 데도 그리지 않는 상태라 프리뷰·테스트에서 호스트 없이도 안전하다.
 */
val LocalModyToast = staticCompositionLocalOf { ModyToastState() }

/** 토스트가 떠 있는 시간. */
private const val TOAST_DURATION_MS = 2_000L

/**
 * 토스트를 그리는 자리. 화면 루트 맨 위에 둔다.
 *
 * 위치는 화면 위쪽(상태바 아래 12)에서 내려온다 — 아래쪽은 하단 탭 바·댓글 입력바·키보드가
 * 화면마다 달라 어디에 둬도 무언가를 가린다.
 */
@Composable
fun ModyToastHost(state: ModyToastState, modifier: Modifier = Modifier) {
    val data = state.current
    // 사라지는 동안에도 마지막 문구를 그린다(current 는 이미 null).
    var shown by remember { mutableStateOf<ModyToastData?>(null) }
    if (data != null) shown = data

    LaunchedEffect(data?.id) {
        if (data == null) return@LaunchedEffect
        delay(TOAST_DURATION_MS)
        state.dismiss(data.id)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 12.dp, start = 24.dp, end = 24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = data != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
        ) {
            shown?.let { ModyToast(message = it.message, type = it.type) }
        }
    }
}

/**
 * 토스트 모양. 진회색(Gray10) 바탕 · radius 12 · 좌우 16 위아래 12, 흰 C1 글자.
 * 그림자는 두지 않는다 — 진한 바탕이라 흰 화면에서 충분히 보이고, 그림자가 퍼지면 바깥에 어두운 덩어리가 생긴다.
 * 성공이면 앞에 노랑 체크(ic_check_fill, 20).
 */
@Composable
fun ModyToast(message: String, type: ModyToastType, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .widthIn(max = 354.dp)
            .clip(shape)
            .background(ModyTheme.colors.gray10)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            // 화면 읽기 도구가 토스트 문구를 읽어주도록.
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (type == ModyToastType.Success) {
            Image(
                painter = painterResource(ModyIcons.CheckFill),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = message,
            style = ModyTheme.typography.c1,
            color = ModyTheme.colors.white,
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
