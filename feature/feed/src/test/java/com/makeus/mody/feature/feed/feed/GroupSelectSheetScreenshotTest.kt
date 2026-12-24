package com.makeus.mody.feature.feed.feed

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
import com.makeus.mody.feature.feed.feed.contract.GroupUi
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 피드 그룹 선택 시트(156:4450 / 최대 그룹 156:4599)를 시안 프레임 크기로 PNG 로 남긴다.
 * 결과: feature/feed/build/outputs/roborazzi/ — 비교 아닌 기록용.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w402dp-h874dp-xxhdpi")
class GroupSelectSheetScreenshotTest {

    private val groups = listOf(
        GroupUi(id = 1, name = "아자아자", code = "ABCDEF", isCurrent = true),
        GroupUi(id = 2, name = "2키로만 빼자", code = "ABCDEF", isCurrent = false),
        GroupUi(id = 3, name = "퀸의 모임", code = "ABCDEF", isCurrent = false),
    )

    private fun capture(name: String, groups: List<GroupUi>) =
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            ModyTheme {
                SheetFrame {
                    GroupSelectSheetBody(groups = groups, onSelect = {}, onManageClick = {}, onAddGroup = {})
                }
            }
        }

    @Test
    fun groupSelectSheet() = capture("feed_group_select_sheet", groups)

    @Test
    fun groupSelectSheetFull() = capture(
        "feed_group_select_sheet_full",
        groups + GroupUi(id = 4, name = "퀸의 모임", code = "ABCDEF", isCurrent = false),
    )
}

/** 딤 + 흰 시트(상단 36) + 드래그 핸들 위에 시트 내용을 얹는다. */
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
