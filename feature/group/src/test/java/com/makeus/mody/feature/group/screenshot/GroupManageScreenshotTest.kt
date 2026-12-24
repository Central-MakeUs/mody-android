package com.makeus.mody.feature.group.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.makeus.mody.core.designsystem.theme.ModyTheme
import com.makeus.mody.core.model.Group
import com.makeus.mody.feature.group.manage.GroupManageContent
import com.makeus.mody.feature.group.manage.GroupMenuSheetBody
import com.makeus.mody.feature.group.manage.contract.GroupManageState
import com.makeus.mody.feature.group.order.GroupOrderEditContent
import com.makeus.mody.feature.group.order.contract.GroupOrderEditState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 그룹 관리 화면들을 시안 프레임 크기(402×874)로 그려 PNG 로 남긴다 — 기기 없이 시안과 나란히 보는 용도.
 * 결과: feature/group/build/outputs/roborazzi/
 *
 * 비교(회귀) 테스트가 아니다. 기준 이미지를 커밋하지 않고 매번 기록만 한다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w402dp-h874dp-xxhdpi")
class GroupManageScreenshotTest {

    private val groups = listOf(
        Group(groupId = 1, code = "ABCDEF", name = "아자아자"),
        Group(groupId = 2, code = "ABCDEF", name = "2키로만 빼자"),
        Group(groupId = 3, code = "ABCDEF", name = "퀸의 모임"),
    )

    private fun capture(name: String, content: @Composable () -> Unit) =
        captureRoboImage("build/outputs/roborazzi/$name.png") { ModyTheme { content() } }

    @Test
    fun groupManage() = capture("group_manage") {
        GroupManageContent(state = GroupManageState(groups = groups), onIntent = {})
    }

    @Test
    fun groupManageLoadFailed() = capture("group_manage_load_failed") {
        GroupManageContent(state = GroupManageState(loadFailed = true), onIntent = {})
    }

    @Test
    fun groupMenuSheet() = capture("group_manage_menu_sheet") {
        SheetFrame {
            GroupMenuSheetBody(group = groups.first(), onCopyCode = {}, onKakaoShare = {}, onLeave = {})
        }
    }

    @Test
    fun groupOrderEdit() = capture("group_order_edit") {
        GroupOrderEditContent(
            // 시안처럼 "아자아자"를 두 번째로 끌어 놓은 모습(핸들 Gray8).
            state = GroupOrderEditState(
                groups = listOf(groups[1], groups[0], groups[2]),
                originalOrder = listOf(1, 2, 3),
            ),
            onIntent = {},
            previewDraggingId = 1,
        )
    }
}

/** 시트 내용만 그리면 맥락이 없어 딤 + 흰 시트(상단 36) + 드래그 핸들 위에 얹는다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetFrame(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp))
                .background(ModyTheme.colors.white),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BottomSheetDefaults.DragHandle()
            content()
        }
    }
}
