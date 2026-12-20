package com.makeus.mody.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.makeus.mody.core.designsystem.theme.ModyTheme

/**
 * 그룹 한 줄 카드 — 이름 + "그룹" + 그룹코드, 오른쪽에 칩·아이콘 자리.
 *
 * 피드 그룹 선택 시트(156:4574)·그룹 관리(156:4392)·순서 편집(156:4420) 세 곳이 같은 규격이다.
 * 피드와 그룹 관리가 다른 feature 모듈이라 여기 둔다 — 각자 그리면 한쪽만 시안대로 남는다
 * (선택 시트가 이미 radius 12·gap 12·"그룹" Gray6 로 갈라져 있었다).
 *
 * 시안 실측: padding 16, radius 10, 이름행 → 코드 6, 이름 → "그룹" 4.
 *
 * @param highlighted 지금 보고 있는 그룹. Main4 배경 + Main 2dp 테두리(156:4574).
 * @param trailing 오른쪽 끝 자리("현재 보는 중" 칩, 더보기, 드래그 핸들).
 */
@Composable
fun ModyGroupCard(
    name: String,
    code: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (highlighted) {
                    Modifier
                        .background(ModyTheme.colors.primary400)
                        .border(2.dp, ModyTheme.colors.primary100, shape)
                } else {
                    Modifier.background(ModyTheme.colors.gray01)
                },
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    style = ModyTheme.typography.b3,
                    color = ModyTheme.colors.gray10,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "그룹",
                    style = ModyTheme.typography.c2,
                    color = ModyTheme.colors.gray05,
                )
            }
            Text(
                text = "그룹코드 $code",
                style = ModyTheme.typography.c2,
                color = ModyTheme.colors.gray06,
            )
        }
        if (trailing != null) {
            // 이름이 길어도 칩·아이콘과 붙지 않게. 시안엔 긴 이름 예시가 없어 최소 간격만 둔다.
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Preview(showBackground = true, widthDp = 354)
@Composable
private fun ModyGroupCardPreview() {
    ModyTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ModyGroupCard(name = "아자아자", code = "ABCDEF", highlighted = true) {
                ModyChip(text = "현재 보는 중")
            }
            ModyGroupCard(name = "2키로만 빼자", code = "ABCDEF")
        }
    }
}
