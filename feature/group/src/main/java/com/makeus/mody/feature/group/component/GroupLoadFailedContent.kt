package com.makeus.mody.feature.group.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.makeus.mody.core.designsystem.theme.ModyTheme

/**
 * 그룹 목록 첫 조회 실패: 빈 화면 + 다시 시도(CLAUDE.md "화면 진입 조회 실패").
 * 그룹 관리·순서 편집이 같이 쓴다. 시안이 없어 기존 토큰으로만 그렸다.
 */
@Composable
internal fun GroupLoadFailedContent(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "그룹 목록을 불러오지 못했어요",
            style = ModyTheme.typography.b7,
            color = ModyTheme.colors.gray08,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "다시 시도",
            style = ModyTheme.typography.c1,
            color = ModyTheme.colors.gray06,
            modifier = Modifier
                .clickable(onClick = onRetry)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}
