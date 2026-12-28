package com.makeus.mody.feature.mypage

import com.makeus.mody.core.designsystem.component.LocalBottomBarInset
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makeus.mody.core.commonui.health.openHealthConnect
import com.makeus.mody.core.designsystem.component.LocalModyToast
import com.makeus.mody.core.designsystem.component.ModyAvatar
import com.makeus.mody.core.designsystem.component.ModyAvatarSkeleton
import com.makeus.mody.core.designsystem.component.ModyErrorDialog
import com.makeus.mody.core.designsystem.component.ModyLogoTopBar
import com.makeus.mody.core.designsystem.component.ModyTextSkeleton
import com.makeus.mody.core.designsystem.component.ModyToastType
import com.makeus.mody.core.designsystem.icon.ModyIcons
import com.makeus.mody.core.designsystem.theme.ModyTheme
import com.makeus.mody.core.model.WeightSummary
import com.makeus.mody.feature.mypage.contract.MyPageIntent
import com.makeus.mody.feature.mypage.contract.MyPageState
import com.makeus.mody.feature.mypage.feedback.FeedbackSheet
import com.makeus.mody.feature.mypage.weight.TargetWeightSheet
import com.makeus.mody.feature.mypage.weight.WeightRecordSheet
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

@Composable
fun MyPageScreen(viewModel: MyPageViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // 탭 진입 시 최신화(다른 화면에서 프로필/체중 변경 반영). VM은 탭 전환에도 유지되므로 재조회 필요.
    LaunchedEffect(Unit) { viewModel.onIntent(MyPageIntent.Refresh) }
    // 의견 전송 성공 → 모디 토스트(성공). 실패는 아래 다이얼로그(실패는 확인을 받아야 놓치지 않는다).
    val toast = LocalModyToast.current
    LaunchedEffect(state.feedbackNotice) {
        state.feedbackNotice?.let {
            toast.show(it, ModyToastType.Success)
            viewModel.onIntent(MyPageIntent.FeedbackNoticeShown)
        }
    }
    // 건강 데이터 연동 설정 → Health Connect(시스템). 앱 내 화면 없이 그쪽으로 넘긴다.
    LaunchedEffect(state.healthSettingsRequest) {
        state.healthSettingsRequest?.let {
            openHealthConnect(context, it)
            viewModel.onIntent(MyPageIntent.HealthSettingsLaunched)
        }
    }
    MyPageContent(state = state, onIntent = viewModel::onIntent)
}

private val ProfileAvatarSize = 48.dp

/** 스켈레톤 폭 — 들어갈 값의 대략적인 글자 수를 가늠한 값. */
private val NicknameSkeletonWidth = 88.dp
private val DaysTogetherSkeletonWidth = 148.dp
private val WeightSkeletonWidth = 56.dp
private val WeightMinFontSize = 14.sp

@Composable
private fun MyPageContent(
    state: MyPageState,
    onIntent: (MyPageIntent) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ModyTheme.colors.white)
            .verticalScroll(rememberScrollState()),
    ) {
        ModyLogoTopBar(
            onAlarmClick = { onIntent(MyPageIntent.AlarmClicked) },
            hasUnreadNotification = state.hasUnreadNotification,
        )

        Spacer(modifier = Modifier.height(28.dp))
        ProfileRow(
            nickname = state.nickname,
            avatarUrl = state.profileImageUrl,
            daysTogether = state.daysTogether,
            isLoaded = state.isProfileLoaded,
            onProfileSettingClick = { onIntent(MyPageIntent.ProfileSettingClicked) },
        )

        Spacer(modifier = Modifier.height(24.dp))
        WeightSection(
            weight = state.weight,
            isLoaded = state.isWeightLoaded,
            onRecordClick = { onIntent(MyPageIntent.WeightRecordClicked) },
            onTargetClick = { onIntent(MyPageIntent.TargetWeightClicked) },
        )

        Spacer(modifier = Modifier.height(8.dp))
        SectionDivider()

        // 순서는 시안 129:3774. (시안 5번째 "문의 및 약관 확인"은 "공지사항" 오타 — 기획 확인)
        SettingsRow("알림 설정") { onIntent(MyPageIntent.NotificationSettingClicked) }
        SettingsRow("그룹 설정") { onIntent(MyPageIntent.GroupSettingClicked) }
        // 스토어 정책 필수: 이용약관·개인정보처리방침·문의를 모은 지원 페이지(인앱 WebView).
        SettingsRow("문의 및 약관 확인") { onIntent(MyPageIntent.SupportClicked) }
        // 건강 데이터 연동(걸음 수 챌린지용).
        SettingsRow("건강 데이터 연동 설정") { onIntent(MyPageIntent.HealthDataSettingClicked) }
        SettingsRow("공지사항") { onIntent(MyPageIntent.NoticeClicked) }
        SettingsRow("모디에 의견 남기기") { onIntent(MyPageIntent.FeedbackClicked) }
        // 떠 있는 하단 탭 바에 마지막 항목이 가리지 않게.
        Spacer(modifier = Modifier.height(LocalBottomBarInset.current))
    }

    if (state.showWeightSheet) {
        WeightRecordSheet(
            // 휠 기본값 = 현재 체중(없으면 60kg).
            initialWeightKg = state.weight?.currentKg?.roundToInt() ?: 60,
            isSaving = state.isRecordingWeight,
            onConfirm = { recordedOn, weightKg ->
                onIntent(MyPageIntent.WeightRecordSubmitted(recordedOn, weightKg))
            },
            onDismiss = { onIntent(MyPageIntent.WeightRecordDismissed) },
        )
    }

    if (state.showTargetWeightSheet) {
        TargetWeightSheet(
            // 입력칸 초깃값 = 지금 목표(없으면 빈 칸).
            initialWeightKg = state.weight?.targetKg,
            isSaving = state.isUpdatingTargetWeight,
            onConfirm = { onIntent(MyPageIntent.TargetWeightSubmitted(it)) },
            onDismiss = { onIntent(MyPageIntent.TargetWeightDismissed) },
        )
    }

    // 사용자가 누른 동작의 실패는 다이얼로그. 시트 위에 떠서 확인 후 그대로 다시 보낼 수 있다.
    state.actionError?.let { error ->
        ModyErrorDialog(
            title = error.title,
            message = error.message,
            onDismiss = { onIntent(MyPageIntent.ActionErrorShown) },
        )
    }

    if (state.showFeedbackSheet) {
        FeedbackSheet(
            isSending = state.isSendingFeedback,
            onSubmit = { type, content -> onIntent(MyPageIntent.FeedbackSubmitted(type, content)) },
            onDismiss = { onIntent(MyPageIntent.FeedbackDismissed) },
        )
    }
}

@Composable
private fun ProfileRow(
    nickname: String,
    avatarUrl: String?,
    daysTogether: Int,
    isLoaded: Boolean,
    onProfileSettingClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 조회 전 ModyAvatar 를 그리면 기본 아바타가 떴다가 실제 사진으로 바뀐다.
        if (isLoaded) {
            ModyAvatar(imageUrl = avatarUrl, size = ProfileAvatarSize)
        } else {
            ModyAvatarSkeleton(size = ProfileAvatarSize)
        }
        Spacer(modifier = Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (isLoaded) {
                Text(
                    text = nickname,
                    style = ModyTheme.typography.b3,
                    color = ModyTheme.colors.gray10,
                )
            } else {
                ModyTextSkeleton(
                    width = NicknameSkeletonWidth,
                    lineHeight = ModyTheme.typography.b3.lineHeight,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            val dateStyle = ModyTheme.typography.b5
            if (isLoaded) {
                Text(
                    text = buildAnnotatedString {
                        append("모디와 함께한지 ")
                        withStyle(
                            SpanStyle(
                                color = ModyTheme.colors.primary100,
                                fontSize = dateStyle.fontSize,
                                fontWeight = dateStyle.fontWeight,
                            ),
                        ) { append("${daysTogether}일") }
                        append("째")
                    },
                    // 기본(모디와 함께한지 / 째) = b7 · gray05
                    style = ModyTheme.typography.b7,
                    color = ModyTheme.colors.gray05,
                )
            } else {
                // 문구까지 통째로 가린다 — 일수만 스켈레톤이면 "모디와 함께한지 [   ]째" 가 돼
                // 값이 비어 보이는 것과 다를 게 없다.
                ModyTextSkeleton(
                    width = DaysTogetherSkeletonWidth,
                    lineHeight = ModyTheme.typography.b7.lineHeight,
                )
            }
        }
        // 프로필 설정 칩
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(ModyTheme.colors.gray03)
                .clickable(onClick = onProfileSettingClick)
                .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Text(
                text = "프로필 설정",
                style = ModyTheme.typography.c1,
                color = ModyTheme.colors.white,
            )
        }
    }
}

@Composable
private fun WeightSection(
    weight: WeightSummary?,
    isLoaded: Boolean,
    onRecordClick: () -> Unit,
    onTargetClick: () -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
        Text(
            text = "체중 기록",
            style = ModyTheme.typography.b3,
            color = ModyTheme.colors.gray10,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ModyTheme.colors.gray01)
                .padding(12.dp),
        ) {
            WeightCard(weight = weight, isLoaded = isLoaded)
            Spacer(modifier = Modifier.height(16.dp))
            // 시안 129:3815: 두 버튼 반반, 간격 10.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WeightActionButton(text = "체중 기록", onClick = onRecordClick, modifier = Modifier.weight(1f))
                WeightActionButton(text = "목표 체중 변경", onClick = onTargetClick, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** 체중 카드 버튼(시안 129:3816): 높이 40, radius 8, Gray9 바탕 · 흰 B6. ModyButton(48·12)과 규격이 달라 따로 둔다. */
@Composable
private fun WeightActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ModyTheme.colors.gray09)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = ModyTheme.typography.b6, color = ModyTheme.colors.white)
    }
}

/** 이전 > 현재 > 목표 3열. 조회 전엔 스켈레톤, 조회 후 값이 없으면 "-". */
@Composable
private fun WeightCard(weight: WeightSummary?, isLoaded: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ModyTheme.colors.white)
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeightColumn("이전 체중", weight?.startKg, isLoaded, Modifier.weight(1f))
        WeightArrow()
        WeightColumn("현재 체중", weight?.currentKg, isLoaded, Modifier.weight(1f))
        WeightArrow()
        WeightColumn("목표 체중", weight?.targetKg, isLoaded, Modifier.weight(1f))
    }
}

@Composable
private fun WeightColumn(
    label: String,
    kg: Double?,
    isLoaded: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 라벨은 고정 문구라 그대로 둔다 — 숫자 자리만 가린다.
        Text(text = label, style = ModyTheme.typography.c2, color = ModyTheme.colors.gray05)
        Spacer(modifier = Modifier.height(4.dp))
        if (!isLoaded) {
            ModyTextSkeleton(
                width = WeightSkeletonWidth,
                lineHeight = ModyTheme.typography.h2.lineHeight,
            )
            return@Column
        }
        val numberStyle = ModyTheme.typography.h2
        val unitStyle = ModyTheme.typography.b7
        val unitColor = ModyTheme.colors.gray08
        // 소수 둘째 자리(예: 123.45)면 칸 폭을 넘어 줄이 바뀐다 — 한 줄로 두고 글자를 줄인다.
        // 단위는 em 이라 숫자와 같은 비율로 줄어든다.
        BasicText(
            text = buildAnnotatedString {
                append(kg?.let { formatKg(it) } ?: "-")
                withStyle(
                    SpanStyle(
                        fontSize = (unitStyle.fontSize.value / numberStyle.fontSize.value).em,
                        fontWeight = unitStyle.fontWeight,
                        color = unitColor,
                    ),
                ) { append(" kg") }
            },
            style = numberStyle.copy(color = ModyTheme.colors.gray10),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = WeightMinFontSize,
                maxFontSize = numberStyle.fontSize,
            ),
        )
    }
}

@Composable
private fun WeightArrow() {
    Icon(
        painter = painterResource(ModyIcons.Right),
        contentDescription = null,
        tint = ModyTheme.colors.gray02,
        modifier = Modifier.size(24.dp),
    )
}

/** 56.0 → "56", 56.5 → "56.5", 56.555 → "56.56". */
private fun formatKg(kg: Double): String =
    BigDecimal.valueOf(kg).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

@Preview(showBackground = true, backgroundColor = 0xFFF5F5F5, widthDp = 360)
@Composable
private fun WeightCardPreview() {
    ModyTheme {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeightCard(WeightSummary(startKg = 60.0, currentKg = 58.5, targetKg = 55.0), isLoaded = true)
            WeightCard(WeightSummary(startKg = 100.0, currentKg = 99.55, targetKg = 85.25), isLoaded = true)
            WeightCard(WeightSummary(startKg = 150.0, currentKg = 123.45, targetKg = 288.88), isLoaded = true)
        }
    }
}

@Composable
private fun SectionDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(ModyTheme.colors.gray01),
    )
}

@Composable
private fun SettingsRow(title: String, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = ModyTheme.typography.b4,
                color = ModyTheme.colors.gray09,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(ModyIcons.Right),
                contentDescription = null,
                tint = ModyTheme.colors.gray04,
                modifier = Modifier.size(24.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ModyTheme.colors.gray01),
        )
    }
}
