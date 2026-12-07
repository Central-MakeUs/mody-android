package com.makeus.mody.feature.mypage.weight

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.makeus.mody.core.designsystem.R
import com.makeus.mody.core.designsystem.component.ModyBottomSheet
import com.makeus.mody.core.designsystem.component.ModyButton
import com.makeus.mody.core.designsystem.component.ModyButtonVariant
import com.makeus.mody.core.designsystem.component.ModyTextField
import com.makeus.mody.core.designsystem.component.WheelPicker
import com.makeus.mody.core.designsystem.theme.ModyTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** 체중 휠 범위 20~150kg (정책, 정수 단위). */
private val WEIGHTS = (20..150).toList()
private val DISPLAY_FMT = DateTimeFormatter.ofPattern("yyyy.MM.dd")
/** yyyy.MM.dd 형식(2자리 월/일) 강제. */
private val DATE_REGEX = Regex("""\d{4}\.\d{2}\.\d{2}""")

/** 표시 문자열(yyyy.MM.dd) → LocalDate. 형식/실제 날짜 아니면 null. */
private fun parseDate(text: String): LocalDate? {
    if (!DATE_REGEX.matches(text)) return null
    return runCatching { LocalDate.parse(text.replace('.', '-')) }.getOrNull()
}

/**
 * 체중 기록 바텀시트. 날짜(형식 검증) + 현재 체중(휠) 입력 → "기록 완료".
 * @param initialWeightKg 휠 기본 선택값(현재 체중). 없으면 호출 측에서 기본값 지정.
 * @param onConfirm (recordedOn=ISO yyyy-MM-dd, weightKg)
 */
@Composable
fun WeightRecordSheet(
    initialWeightKg: Int,
    isSaving: Boolean,
    onConfirm: (recordedOn: String, weightKg: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val today = remember { LocalDate.now() }
    var dateText by remember { mutableStateOf(today.format(DISPLAY_FMT)) }
    var weight by remember { mutableIntStateOf(initialWeightKg.coerceIn(WEIGHTS.first(), WEIGHTS.last())) }
    val parsed = remember(dateText) { parseDate(dateText) }
    val dateInvalid = dateText.isNotEmpty() && parsed == null

    // 내용(날짜+휠+버튼)이 화면 절반보다 길어 반만 펼치면 버튼이 접힘 → 항상 완전 확장.
    ModyBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        ) {
            FieldLabel("날짜")
            DateField(value = dateText, invalid = dateInvalid, onValueChange = { dateText = it })

            Spacer(modifier = Modifier.height(24.dp))
            FieldLabel("현재 체중")
            WeightWheel(value = weight, onChange = { weight = it })

            Spacer(modifier = Modifier.height(24.dp))
            ModyButton(
                text = "기록 완료",
                onClick = { parsed?.let { onConfirm(it.toString(), weight.toDouble()) } },
                variant = ModyButtonVariant.Primary,
                enabled = parsed != null && !isSaving,
            )
        }
    }
}

/** 목표 체중 허용 범위(서버 검증과 같다, kg). */
private const val TARGET_MIN_KG = 20.0
private const val TARGET_MAX_KG = 300.0

/** 숫자 + 소수점 하나 + 소수 둘째 자리까지("55", "55.", "55.5", "55.55"). */
private val TARGET_INPUT_REGEX = Regex("""\d{0,3}(\.\d{0,2})?""")

/** 입력 문자열 → kg. 범위(20~300) 밖이거나 숫자가 아니면 null. */
private fun parseTargetKg(text: String): Double? =
    text.toDoubleOrNull()?.takeIf { it in TARGET_MIN_KG..TARGET_MAX_KG }

/** 56.0 → "56", 55.5 → "55.5". 입력칸 초깃값용. */
private fun formatTargetKg(kg: Double): String =
    if (kg % 1.0 == 0.0) kg.toInt().toString() else kg.toString()

/**
 * 목표 체중 변경 바텀시트. 시안에 이 시트가 없어 체중 기록 시트의 입력칸 모양으로 둔다
 * (라벨 "목표 체중", 버튼 "변경 완료"). 서버가 소수 둘째 자리까지 받아 휠 대신 직접 입력이다.
 * @param initialWeightKg 입력칸 초깃값(지금 목표 체중). 없으면 빈 칸.
 */
@Composable
fun TargetWeightSheet(
    initialWeightKg: Double?,
    isSaving: Boolean,
    onConfirm: (targetWeightKg: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    // 회전 등으로 다시 만들어져도 쓰던 값이 남게(시트는 VM 상태로 열려 있다).
    var text by rememberSaveable { mutableStateOf(initialWeightKg?.let(::formatTargetKg).orEmpty()) }
    val parsed = remember(text) { parseTargetKg(text) }
    // 빈 칸은 아직 안 쓴 것 — 경고는 쓴 값이 틀렸을 때만.
    val invalid = text.isNotEmpty() && parsed == null

    // 저장 중에 닫으면 실패했을 때 쓴 값이 사라진다 — 끝날 때까지 닫지 않는다.
    // 키보드 여백은 ModyBottomSheet(기본 insets)가 맡는다.
    ModyBottomSheet(onDismissRequest = { if (!isSaving) onDismiss() }, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        ) {
            FieldLabel("목표 체중")
            TargetWeightField(value = text, invalid = invalid, onValueChange = { text = it })

            Spacer(modifier = Modifier.height(24.dp))
            ModyButton(
                text = "변경 완료",
                onClick = { parsed?.let(onConfirm) },
                variant = ModyButtonVariant.Primary,
                enabled = parsed != null && !isSaving,
            )
        }
    }
}

/** 날짜 칸과 같은 입력칸(높이 52, radius 12, 포커스 Main · 오류 빨강) + 오른쪽 "kg". */
@Composable
private fun TargetWeightField(value: String, invalid: Boolean, onValueChange: (String) -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor = when {
        invalid -> ModyTheme.colors.error
        focused -> ModyTheme.colors.primary100
        else -> ModyTheme.colors.gray02
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModyTextField(
            value = value,
            // 형식에 안 맞는 글자는 아예 안 받는다(소수점 둘, 셋째 자리 등).
            // 소수점을 쉼표로 내는 키보드(로케일)가 있어 점으로 바꾼다 — 그냥 버리면 "20,5" 가 205 가 된다.
            onValueChange = { raw -> raw.replace(',', '.').let { if (TARGET_INPUT_REGEX.matches(it)) onValueChange(it) } },
            placeholder = "55.5",
            interactionSource = interactionSource,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            inputFilter = { raw -> raw.replace(',', '.').filter { it.isDigit() || it == '.' } },
            alertIcon = if (invalid) R.drawable.ic_alert_filled else null,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        KgUnit()
    }
    if (invalid) {
        Spacer(modifier = Modifier.height(9.dp))
        Text(
            text = "20~300kg 사이로 입력해주세요",
            style = ModyTheme.typography.c1,
            color = ModyTheme.colors.error,
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = ModyTheme.typography.b7,
        color = ModyTheme.colors.gray08,
    )
    Spacer(modifier = Modifier.height(12.dp))
}

@Composable
private fun DateField(value: String, invalid: Boolean, onValueChange: (String) -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor = when {
        invalid -> ModyTheme.colors.error
        focused -> ModyTheme.colors.primary100
        else -> ModyTheme.colors.gray02
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        ModyTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = "2026.01.01",
            interactionSource = interactionSource,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            // 숫자와 점만 허용(yyyy.MM.dd).
            inputFilter = { raw -> raw.filter { it.isDigit() || it == '.' } },
            alertIcon = if (invalid) R.drawable.ic_alert_filled else null,
            trailingIcon = if (value.isNotEmpty()) R.drawable.ic_clear else null,
            onTrailingIconClick = { onValueChange("") },
            trailingIconContentDescription = "입력 지우기",
        )
    }
    if (invalid) {
        Spacer(modifier = Modifier.height(9.dp))
        Text(
            text = "날짜 형식이 맞지 않아요",
            style = ModyTheme.typography.c1,
            color = ModyTheme.colors.error,
        )
    }
}

/** 체중 휠. 온보딩 WeightScreen과 동일 패턴(좌측 투명 kg balancer로 선택박스 정중앙). */
@Composable
private fun WeightWheel(value: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KgUnit(modifier = Modifier.alpha(0f))
        Spacer(modifier = Modifier.width(4.dp))
        WheelPicker(
            items = WEIGHTS,
            selectedIndex = remember(value) { WEIGHTS.indexOf(value).coerceAtLeast(0) },
            onSelectedChange = { onChange(WEIGHTS[it]) },
            modifier = Modifier.width(72.dp),
            itemHeight = 36.dp,
            fillItemWidth = true,
            label = { "$it" },
        )
        Spacer(modifier = Modifier.width(4.dp))
        KgUnit()
    }
}

@Composable
private fun KgUnit(modifier: Modifier = Modifier) {
    Text(
        text = "kg",
        style = ModyTheme.typography.b7,
        color = ModyTheme.colors.gray04,
        modifier = modifier,
    )
}
