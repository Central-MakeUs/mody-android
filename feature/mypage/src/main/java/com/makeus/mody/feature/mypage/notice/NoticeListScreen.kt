package com.makeus.mody.feature.mypage.notice

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makeus.mody.core.designsystem.component.ModyBackTopBar
import com.makeus.mody.core.designsystem.component.ModyErrorDialog
import com.makeus.mody.core.designsystem.component.ModyLoadingScreen
import com.makeus.mody.core.designsystem.component.ModyScreenScaffold
import com.makeus.mody.core.designsystem.icon.ModyIcons
import com.makeus.mody.core.designsystem.theme.ModyTheme
import com.makeus.mody.core.model.Notice
import com.makeus.mody.feature.mypage.notice.contract.NoticeListIntent
import com.makeus.mody.feature.mypage.notice.contract.NoticeListState
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** 게시일 표시. 시안: 2026.11.20 */
internal val NoticeDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd")

@Composable
fun NoticeListScreen(viewModel: NoticeListViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    NoticeListContent(state = state, onIntent = viewModel::onIntent)
}

@Composable
private fun NoticeListContent(state: NoticeListState, onIntent: (NoticeListIntent) -> Unit) {
    ModyScreenScaffold(
        topBar = { ModyBackTopBar(title = "공지사항", onBackClick = { onIntent(NoticeListIntent.BackClicked) }) },
    ) {
        when {
            !state.isInitialLoaded -> ModyLoadingScreen()
            state.isEmpty -> NoticeEmpty(modifier = Modifier.fillMaxSize())
            else -> NoticeList(
                notices = state.notices,
                onLoadMore = { onIntent(NoticeListIntent.LoadMore) },
                onClick = { onIntent(NoticeListIntent.NoticeClicked(it)) },
            )
        }
    }
    ModyErrorDialog(
        message = state.error?.message,
        title = state.error?.title ?: "요청에 실패했어요",
        onDismiss = { onIntent(NoticeListIntent.ErrorShown) },
    )
}

@Composable
private fun NoticeList(notices: List<Notice>, onLoadMore: () -> Unit, onClick: (Long) -> Unit) {
    val listState = rememberLazyListState()
    // 마지막에서 3칸 이내면 다음 페이지. 중복·끝 판단은 ViewModel 이 한다.
    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            lastVisible >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        items(notices, key = { it.noticeId }) { notice ->
            NoticeRow(notice = notice, onClick = { onClick(notice.noticeId) })
        }
    }
}

/** 시안 129:4386 — 좌우 24·위아래 20, 제목(B6·Gray9) 4 게시일(C2·Gray6), 하단 구분선 Gray1. */
@Composable
private fun NoticeRow(notice: Notice, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().background(ModyTheme.colors.white).clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = notice.title, style = ModyTheme.typography.b6, color = ModyTheme.colors.gray09)
                notice.publishedOn?.let {
                    Text(text = it.format(NoticeDateFormat), style = ModyTheme.typography.c2, color = ModyTheme.colors.gray06)
                }
            }
            Icon(
                painter = painterResource(ModyIcons.Right),
                contentDescription = null,
                tint = ModyTheme.colors.gray04,
                modifier = Modifier.size(24.dp),
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(ModyTheme.colors.gray01))
    }
}

/** 공지 없음. 시안에 빈 상태가 없어 알림함 빈 상태와 같은 문구 톤으로 둔다. */
@Composable
private fun NoticeEmpty(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(text = "아직 공지사항이 없어요.", style = ModyTheme.typography.b7, color = ModyTheme.colors.gray06)
    }
}

@Preview(showBackground = true)
@Composable
private fun NoticeListPreview() {
    ModyTheme {
        NoticeListContent(
            state = NoticeListState(
                isInitialLoaded = true,
                notices = listOf(
                    Notice(1, "서비스 이용약관 개정 안내", LocalDate.of(2026, 11, 20)),
                    Notice(2, "v.2.3.0 업데이트 안내", LocalDate.of(2026, 11, 20)),
                ),
            ),
            onIntent = {},
        )
    }
}
