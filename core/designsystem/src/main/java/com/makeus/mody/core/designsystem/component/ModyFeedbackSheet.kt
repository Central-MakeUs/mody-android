package com.makeus.mody.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.makeus.mody.core.designsystem.theme.ModyTheme

/**
 * "모디에게 의견 보내기" 바텀시트(시안 개발 파일 129:3851 · 129:3953).
 *
 * 시안 실측(시트 안, 좌우 24):
 * - 제목(B2·Gray10) 2 설명(C2·Gray6) → 18 → 유형 4개(간격 14, 라디오 18 + 8 + B7·Gray9) → 14 → 입력칸 → 20 → 버튼
 * - 입력칸: 테두리 Gray1, radius 12, 좌 16·우 14·위아래 12, 입력 B6·Gray9 / 안내 B7·Gray3
 * - 버튼: 글이 없으면 비활성(Gray2·Gray5), 있으면 Main
 *
 * 글자 수: 시안엔 없지만 서버가 1000자를 넘으면 거절해서, 입력을 1000자에서 막고 남은 양을 보여준다.
 * 이모지가 반으로 잘리지 않게 UTF-16 단위가 아니라 글자(코드 포인트) 단위로 센다.
 * 키보드 여백은 ModyBottomSheet(기본 insets)가 맡는다.
 *
 * 마이페이지와 피드 배너 두 곳에서 연다 — 유형은 문구 목록([options])과 고른 순서로만 주고받아
 * 디자인 시스템이 도메인 타입을 모르게 둔다.
 *
 * @param onSubmit (고른 유형의 순서, 내용)
 */
@Composable
fun ModyFeedbackSheet(
    options: List<String>,
    maxLength: Int,
    isSending: Boolean,
    onSubmit: (optionIndex: Int, content: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var content by rememberSaveable { mutableStateOf("") }
    // 보내는 중에 닫으면 실패했을 때 쓴 글이 사라진다 — 끝날 때까지 닫지 않는다.
    // 숨김 전환 자체를 거부해야 한다(ModyBottomSheet.canDismiss). 최신 값을 읽게 rememberUpdatedState 로 넘긴다.
    val sending by rememberUpdatedState(isSending)
    ModyBottomSheet(
        onDismissRequest = { if (!isSending) onDismiss() },
        skipPartiallyExpanded = true,
        canDismiss = { !sending },
    ) {
        FeedbackSheetContent(
            options = options,
            selected = selected,
            maxLength = maxLength,
            content = content,
            isSending = isSending,
            onSelect = { selected = it },
            onContentChange = { content = it.takeCodePoints(maxLength) },
            onSubmit = { onSubmit(selected, content) },
        )
    }
}

@Composable
private fun FeedbackSheetContent(
    options: List<String>,
    selected: Int,
    maxLength: Int,
    content: String,
    isSending: Boolean,
    onSelect: (Int) -> Unit,
    onContentChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 16.dp),
    ) {
        Text(text = "모디에게 의견 보내기", style = ModyTheme.typography.b2, color = ModyTheme.colors.gray10)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "모디를 사용하면서 느낀 점을 자유롭게 알려주세요!",
            style = ModyTheme.typography.c2,
            color = ModyTheme.colors.gray06,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            options.forEachIndexed { index, label ->
                FeedbackOption(label = label, selected = index == selected, onClick = { onSelect(index) })
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        FeedbackInput(value = content, maxLength = maxLength, onValueChange = onContentChange)
        Spacer(modifier = Modifier.height(20.dp))
        ModyButton(
            text = "의견 보내기",
            onClick = onSubmit,
            variant = ModyButtonVariant.Primary,
            enabled = content.isNotBlank() && !isSending,
        )
    }
}

@Composable
private fun FeedbackOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioMark(selected = selected)
        Text(text = label, style = ModyTheme.typography.b7, color = ModyTheme.colors.gray09)
    }
}

/** 시안 라디오 18: 선택 = 검정 원 + 가운데 흰 점(지름 9), 미선택 = 흰 원 + Gray2 테두리. */
@Composable
private fun RadioMark(selected: Boolean) {
    if (selected) {
        Box(
            modifier = Modifier.size(18.dp).clip(CircleShape).background(ModyTheme.colors.gray10),
            contentAlignment = Alignment.Center,
        ) {
            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(ModyTheme.colors.white))
        }
    } else {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(ModyTheme.colors.white)
                .border(1.125.dp, ModyTheme.colors.gray02, CircleShape),
        )
    }
}

@Composable
private fun FeedbackInput(value: String, maxLength: Int, onValueChange: (String) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
                .clip(shape)
                .background(ModyTheme.colors.white)
                .border(1.dp, ModyTheme.colors.gray01, shape)
                .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = ModyTheme.typography.b6.copy(color = ModyTheme.colors.gray09),
                cursorBrush = SolidColor(ModyTheme.colors.gray09),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(text = "여러분의 의견을 들려주세요!", style = ModyTheme.typography.b7, color = ModyTheme.colors.gray03)
                    }
                    inner()
                },
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${value.codePointCount(0, value.length)}/$maxLength",
            style = ModyTheme.typography.c2,
            color = ModyTheme.colors.gray05,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FeedbackSheetContentPreview() {
    ModyTheme {
        FeedbackSheetContent(
            options = listOf("개선했으면 하는 점이 있어요", "새로운 기능을 제안하고 싶어요", "오류가 발생했어요", "그 외 의견을 남기고 싶어요"),
            selected = 0,
            maxLength = 1000,
            content = "",
            isSending = false,
            onSelect = {},
            onContentChange = {},
            onSubmit = {},
        )
    }
}

/** 앞에서부터 [max] 글자(코드 포인트)만 남긴다. 이모지(서로게이트 쌍)를 반으로 자르지 않는다. */
private fun String.takeCodePoints(max: Int): String {
    if (codePointCount(0, length) <= max) return this
    return substring(0, offsetByCodePoints(0, max))
}
