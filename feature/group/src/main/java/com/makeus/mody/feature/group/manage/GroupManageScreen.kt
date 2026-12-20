package com.makeus.mody.feature.group.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makeus.mody.core.designsystem.component.LocalModyToast
import com.makeus.mody.core.designsystem.component.ModyBackTopBar
import com.makeus.mody.core.designsystem.component.ModyBottomSheet
import com.makeus.mody.core.designsystem.component.ModyDialog
import com.makeus.mody.core.designsystem.component.ModyErrorDialog
import com.makeus.mody.core.designsystem.component.ModyGroupCard
import com.makeus.mody.core.designsystem.component.ModyLoadingOverlay
import com.makeus.mody.core.designsystem.component.ModyLoadingScreen
import com.makeus.mody.core.designsystem.component.ModyScreenScaffold
import com.makeus.mody.core.designsystem.component.ModyToastType
import com.makeus.mody.core.designsystem.icon.ModyIcons
import com.makeus.mody.core.designsystem.theme.ModyTheme
import com.makeus.mody.feature.group.component.GroupLoadFailedContent
import com.makeus.mody.core.model.Group
import com.makeus.mody.feature.group.manage.contract.GroupManageIntent
import com.makeus.mody.feature.group.manage.contract.GroupManageState
import com.makeus.mody.feature.group.share.KakaoInviteSharer

@Composable
fun GroupManageScreen(viewModel: GroupManageViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onIntent(GroupManageIntent.ScreenResumed)
    }

    GroupManageContent(
        state = state,
        onIntent = viewModel::onIntent,
        // 클립보드·카카오 공유는 Context 가 필요한 플랫폼 부수효과라 Screen 에서 한다(GroupShareScreen 과 같다).
        onCopyCode = { group ->
            clipboard.setText(AnnotatedString(group.code))
            viewModel.onIntent(GroupManageIntent.CodeCopied)
        },
        onKakaoShare = { group ->
            viewModel.onIntent(GroupManageIntent.KakaoShareClicked)
            KakaoInviteSharer.share(context, group.code, group.name) {
                viewModel.onIntent(GroupManageIntent.KakaoShareFailed)
            }
        },
    )
}

@Composable
internal fun GroupManageContent(
    state: GroupManageState,
    onIntent: (GroupManageIntent) -> Unit,
    onCopyCode: (Group) -> Unit = {},
    onKakaoShare: (Group) -> Unit = {},
) {
    ModyScreenScaffold(
        topBar = {
            ModyBackTopBar(
                title = "그룹 관리",
                onBackClick = { onIntent(GroupManageIntent.BackClicked) },
                trailingContent = {
                    Text(
                        text = "순서 편집",
                        style = ModyTheme.typography.b7,
                        color = ModyTheme.colors.gray08,
                        modifier = Modifier.clickable { onIntent(GroupManageIntent.OrderEditClicked) },
                    )
                },
            )
        },
    ) {
        when {
            state.isLoading && state.groups.isEmpty() -> ModyLoadingScreen()
            state.loadFailed -> GroupLoadFailedContent(onRetry = { onIntent(GroupManageIntent.RetryClicked) })
            else -> Column(
                // 시안 실측: 탑바 끝 110 → 목록 패딩 16, 가로 24(354 폭), 카드 간격 8(83 + 8 = 91).
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.groups.forEach { group ->
                    ModyGroupCard(
                        name = group.name,
                        code = group.code,
                        onClick = { onIntent(GroupManageIntent.MoreClicked(group)) },
                        trailing = {
                            Icon(
                                painter = painterResource(ModyIcons.More),
                                contentDescription = "${group.name} 그룹 더보기",
                                tint = ModyTheme.colors.gray04,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                    )
                }
            }
        }
    }

    state.menuTarget?.let { group ->
        GroupMenuSheet(
            group = group,
            onCopyCode = { onCopyCode(group) },
            onKakaoShare = { onKakaoShare(group) },
            onLeave = { onIntent(GroupManageIntent.LeaveClicked) },
            onDismiss = { onIntent(GroupManageIntent.MenuDismissed) },
        )
    }

    // 문구는 마이페이지 그룹 설정의 나가기 확인과 같다 — 같은 동작이 두 곳에서 다르게 말하지 않게.
    state.leaveTarget?.let {
        ModyDialog(
            title = "정말 그룹에서 나가실건가요?",
            message = "그룹에서 나가면 모든 정보가 사라져요.",
            dismissText = "취소",
            confirmText = "그룹 나가기",
            onConfirm = { onIntent(GroupManageIntent.LeaveConfirmed) },
            onDismissRequest = { onIntent(GroupManageIntent.LeaveDismissed) },
        )
    }

    if (state.isProcessing) ModyLoadingOverlay()

    state.error?.let { error ->
        ModyErrorDialog(
            title = error.title,
            message = error.message,
            onDismiss = { onIntent(GroupManageIntent.ErrorShown) },
        )
    }

    if (state.shareFailed) {
        ModyErrorDialog(
            title = "공유에 실패했어요",
            message = "잠시 후 다시 시도해주세요.\n코드를 복사해 직접 보내도 돼요.",
            onDismiss = { onIntent(GroupManageIntent.ShareErrorShown) },
        )
    }

    val toast = LocalModyToast.current
    LaunchedEffect(state.notice) {
        state.notice?.let {
            toast.show(it, ModyToastType.Success)
            onIntent(GroupManageIntent.NoticeShown)
        }
    }
}

/**
 * 그룹 더보기 시트(Feed_그룹관리_상세 156:4364).
 *
 * 시안 실측: 헤더 가로 24, 이름행 → 코드 6, 헤더 끝 94 → 목록 114 = 20, 항목 패딩 12×24,
 * 항목 ↔ 구분선 4(항목 끝 49 → 선 53 → 다음 항목 57), 구분선은 x25~377(양옆 25), 바닥 40.
 */
@Composable
private fun GroupMenuSheet(
    group: Group,
    onCopyCode: () -> Unit,
    onKakaoShare: () -> Unit,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModyBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        GroupMenuSheetBody(group, onCopyCode, onKakaoShare, onLeave)
    }
}

/** 시트 안쪽. 프리뷰·스크린샷은 팝업 창을 못 그려 여기만 떼어 본다. */
@Composable
internal fun GroupMenuSheetBody(
    group: Group,
    onCopyCode: () -> Unit,
    onKakaoShare: () -> Unit,
    onLeave: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = group.name,
                    style = ModyTheme.typography.b2,
                    color = ModyTheme.colors.gray10,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "그룹",
                    style = ModyTheme.typography.c2,
                    color = ModyTheme.colors.gray05,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "그룹코드 ${group.code}",
                style = ModyTheme.typography.b7,
                color = ModyTheme.colors.gray06,
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Column(
            modifier = Modifier.padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MenuItem(text = "그룹 코드 복사", onClick = onCopyCode)
            MenuDivider()
            MenuItem(text = "카카오톡으로 공유", onClick = onKakaoShare)
            MenuDivider()
            MenuItem(text = "그룹 나가기", color = ModyTheme.colors.error, onClick = onLeave)
        }
    }
}

@Composable
private fun MenuItem(
    text: String,
    onClick: () -> Unit,
    color: Color = ModyTheme.colors.gray10,
) {
    Text(
        text = text,
        style = ModyTheme.typography.b4,
        color = color,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

@Composable
private fun MenuDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 25.dp)
            .height(1.dp)
            .background(ModyTheme.colors.gray01),
    )
}

internal val PreviewGroups = listOf(
    Group(groupId = 1, code = "ABCDEF", name = "아자아자"),
    Group(groupId = 2, code = "ABCDEF", name = "2키로만 빼자"),
    Group(groupId = 3, code = "ABCDEF", name = "퀸의 모임"),
)

@Preview(showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun GroupManagePreview() {
    ModyTheme {
        GroupManageContent(state = GroupManageState(groups = PreviewGroups), onIntent = {})
    }
}

@Preview(showBackground = true, widthDp = 402)
@Composable
private fun GroupMenuSheetContentPreview() {
    ModyTheme {
        GroupMenuSheetBody(
            group = PreviewGroups.first(),
            onCopyCode = {},
            onKakaoShare = {},
            onLeave = {},
        )
    }
}
