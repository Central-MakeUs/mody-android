package com.makeus.mody.feature.mypage.noticedetail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makeus.mody.core.designsystem.component.ModyBackTopBar
import com.makeus.mody.core.designsystem.component.ModyErrorDialog
import com.makeus.mody.core.designsystem.component.ModyLoadingScreen
import com.makeus.mody.core.designsystem.component.ModyScreenScaffold
import com.makeus.mody.core.designsystem.theme.ModyTheme
import com.makeus.mody.core.model.NoticeDetail
import com.makeus.mody.feature.mypage.notice.NoticeDateFormat
import com.makeus.mody.feature.mypage.noticedetail.contract.NoticeDetailIntent
import com.makeus.mody.feature.mypage.noticedetail.contract.NoticeDetailState
import java.time.LocalDate

@Composable
fun NoticeDetailScreen(viewModel: NoticeDetailViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    NoticeDetailContent(state = state, onIntent = viewModel::onIntent)
}

@Composable
private fun NoticeDetailContent(state: NoticeDetailState, onIntent: (NoticeDetailIntent) -> Unit) {
    ModyScreenScaffold(
        topBar = { ModyBackTopBar(title = "공지사항", onBackClick = { onIntent(NoticeDetailIntent.BackClicked) }) },
    ) {
        val notice = state.notice
        when {
            state.isLoading -> ModyLoadingScreen()
            notice != null -> NoticeBody(notice)
        }
    }
    ModyErrorDialog(
        message = state.error?.message,
        title = state.error?.title ?: "요청에 실패했어요",
        onDismiss = { onIntent(NoticeDetailIntent.ErrorShown) },
    )
}

/**
 * 시안 129:4419.
 * - 머리: 좌우 24·위아래 12, 제목(B3·Gray9) 4 게시일(C2·Gray6), 하단 구분선 Gray1
 * - 본문: 패딩 24, B7·Gray8. 서버 줄바꿈(\n)을 그대로 보여준다.
 */
@Composable
private fun NoticeBody(notice: NoticeDetail) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = notice.title, style = ModyTheme.typography.b3, color = ModyTheme.colors.gray09)
            notice.publishedOn?.let {
                Text(text = it.format(NoticeDateFormat), style = ModyTheme.typography.c2, color = ModyTheme.colors.gray06)
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(ModyTheme.colors.gray01))
        Text(
            text = notice.content,
            style = ModyTheme.typography.b7,
            color = ModyTheme.colors.gray08,
            modifier = Modifier.fillMaxWidth().padding(24.dp).navigationBarsPadding(),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun NoticeDetailPreview() {
    ModyTheme {
        NoticeDetailContent(
            state = NoticeDetailState(
                isLoading = false,
                notice = NoticeDetail(
                    title = "서비스 이용약관 개정 안내",
                    content = "안녕하세요, 모디 팀입니다.\n더 나은 서비스 제공을 위해 이용약관이 아래와 같이 개정될 예정입니다.\n\n모디팀 드림",
                    publishedOn = LocalDate.of(2026, 11, 20),
                ),
            ),
            onIntent = {},
        )
    }
}
