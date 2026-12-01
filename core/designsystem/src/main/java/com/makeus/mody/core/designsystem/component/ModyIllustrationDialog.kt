package com.makeus.mody.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.makeus.mody.core.designsystem.image.ModyImages
import com.makeus.mody.core.designsystem.theme.ModyTheme

/**
 * 일러스트 + 제목 + 본문 + 버튼 하나짜리 모달(시안 개발 파일 Modal1~3, 85:3337·85:3361·85:3384).
 * 스플래시 게이트의 강제 업데이트·공지에 쓴다.
 *
 * [ModyDialog] 와 규격이 다르다(radius 12 vs 20, 버튼 40 vs 48, 상단 여백 48). 공용 다이얼로그를
 * 바꾸면 다른 화면이 전부 바뀌므로 따로 둔다.
 *
 * 시안 실측(328 폭 모달):
 * - 패딩: 위 48 / 아래 28 / 좌우 16
 * - 일러스트(90) → 텍스트 28, 텍스트 블록 → 버튼 36, 제목 → 본문 4
 *
 * @param onDismissRequest 백키·스크림. 진행을 막아야 하는 모달이면 빈 람다를 넘긴다.
 * @param confirmEnabled false 면 버튼을 비활성으로 노출(진행 차단형 공지).
 */
@Composable
fun ModyIllustrationDialog(
    @DrawableRes illustration: Int,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    confirmEnabled: Boolean = true,
) {
    // 기본 폭(플랫폼 마진)이 아니라 시안 폭 328 을 쓴다. 좁은 화면에선 좌우 16 을 남기고 줄어든다.
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        IllustrationDialogContent(
            illustration = illustration,
            title = title,
            confirmText = confirmText,
            onConfirm = onConfirm,
            modifier = modifier,
            message = message,
            confirmEnabled = confirmEnabled,
        )
    }
}

/** 모달 본문. Dialog 창은 프리뷰에 안 그려져서 본문만 따로 둔다. */
@Composable
private fun IllustrationDialogContent(
    @DrawableRes illustration: Int,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    confirmEnabled: Boolean = true,
) {
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .widthIn(max = 328.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ModyTheme.colors.white)
            .padding(start = 16.dp, end = 16.dp, top = 48.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 문구는 원격 설정이라 길이 제한이 없다. 길면 이 부분만 스크롤하고 버튼은 늘 보이게 둔다 —
        // 강제 업데이트는 닫을 수 없어 버튼이 화면 밖으로 밀리면 빠져나갈 길이 없다.
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(illustration),
                contentDescription = null,
                modifier = Modifier.size(90.dp),
            )
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = title,
                style = ModyTheme.typography.b2,
                color = ModyTheme.colors.gray10,
                textAlign = TextAlign.Center,
            )
            if (message != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message,
                    style = ModyTheme.typography.c2,
                    color = ModyTheme.colors.gray06,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(modifier = Modifier.height(36.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (confirmEnabled) ModyTheme.colors.primary100 else ModyTheme.colors.gray02)
                .clickable(enabled = confirmEnabled, onClick = onConfirm),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = confirmText,
                style = ModyTheme.typography.b6,
                color = if (confirmEnabled) ModyTheme.colors.gray10 else ModyTheme.colors.gray05,
            )
        }
    }
}

/** 시안 Modal3(85:3337) — 강제 업데이트. */
@Preview(name = "Modal3 · 업데이트")
@Composable
private fun UpdateDialogPreview() {
    ModyTheme {
        IllustrationDialogContent(
            illustration = ModyImages.DialogUpdate,
            title = "업데이트가 필요해요",
            message = "’채팅 기능’이 추가되었어요.\n원활한 이용을 위해 업데이트가 꼭 필요해요!",
            confirmText = "업데이트 하기",
            onConfirm = {},
        )
    }
}

/** 시안 Modal1(85:3384) — 공지. */
@Preview(name = "Modal1 · 공지")
@Composable
private fun NoticeDialogPreview() {
    ModyTheme {
        IllustrationDialogContent(
            illustration = ModyImages.DialogNotice,
            title = "채팅 신규 기능 출시",
            message = "피드를 눌러보세요!\n친구들과 댓글로 대화할 수 있어요.",
            confirmText = "확인",
            onConfirm = {},
        )
    }
}

/** 시안 Modal2(85:3361) — 공지 대체 일러스트. */
@Preview(name = "Modal2 · 공지(대체)")
@Composable
private fun NoticeAltDialogPreview() {
    ModyTheme {
        IllustrationDialogContent(
            illustration = ModyImages.DialogNoticeAlt,
            title = "채팅 신규 기능 출시",
            message = "피드를 눌러보세요!\n친구들과 댓글로 대화할 수 있어요.",
            confirmText = "확인",
            onConfirm = {},
        )
    }
}
