package com.makeus.mody.feature.feed.feed.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.makeus.mody.core.designsystem.icon.ModyIcons
import com.makeus.mody.core.designsystem.image.ModyImages
import com.makeus.mody.core.designsystem.theme.ModyTheme

/**
 * 피드 카드 사이 "의견 남겨주세요" 배너(시안 개발 파일 129:3552).
 *
 * 노출 규칙(기획): 기록을 올리고 피드로 돌아왔을 때 가장 최근 내 기록 아래에 잠깐 뜬다. 다른 날짜로 가거나
 * 날짜가 바뀌거나 앱을 다시 켜면 사라진다. 업데이트마다 3번까지, 의견을 한 번 보낸 사람에겐 다시 안 띄운다.
 * 누르면 피드에서 바로 의견 보내기 시트가 뜬다.
 *
 * 시안 실측(354×62):
 * - 바탕 Main4, 테두리 Gray1, radius 8, 좌 12 · 우 10
 * - 제목 B5·Gray9 → 2 → 설명 C4·Gray7
 * - 캐릭터: 9.96° 기울여 오른쪽에서 46.4·위 8.4 자리, 아래는 배너 밖으로 잘린다
 * - 오른쪽 화살표 Gray5
 */
@Composable
fun FeedbackBanner(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .clip(shape)
            .background(ModyTheme.colors.primary400)
            .border(1.dp, ModyTheme.colors.gray01, shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = "모디, 잘 사용하고 계신가요?", style = ModyTheme.typography.b5, color = ModyTheme.colors.gray09)
            Text(text = "더 좋은 모디를 위해 의견을 남겨주세요!", style = ModyTheme.typography.c4, color = ModyTheme.colors.gray07)
        }
        Image(
            painter = painterResource(ModyImages.FeedbackBanner),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.4.dp, end = 46.4.dp)
                .size(width = 50.14.dp, height = 54.67.dp)
                .graphicsLayer { rotationZ = 9.96f },
        )
        Icon(
            painter = painterResource(ModyIcons.Right),
            contentDescription = null,
            tint = ModyTheme.colors.gray05,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
                .size(24.dp),
        )
    }
}

@Preview(showBackground = true, widthDp = 354)
@Composable
private fun FeedbackBannerPreview() {
    ModyTheme { FeedbackBanner(onClick = {}) }
}
