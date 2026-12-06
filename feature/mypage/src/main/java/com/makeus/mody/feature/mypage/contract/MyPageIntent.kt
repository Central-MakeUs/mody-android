package com.makeus.mody.feature.mypage.contract

import com.makeus.mody.core.commonui.base.UiIntent
import com.makeus.mody.core.model.FeedbackType

sealed class MyPageIntent : UiIntent {
    /** 화면 진입/재개 시 데이터 로드. */
    data object Refresh : MyPageIntent()

    data object AlarmClicked : MyPageIntent()
    data object ProfileSettingClicked : MyPageIntent()

    /** "체중 기록하기" → 바텀시트 오픈. */
    data object WeightRecordClicked : MyPageIntent()

    /** 바텀시트 닫기(취소/스크림). */
    data object WeightRecordDismissed : MyPageIntent()

    /** "기록 완료" → 서버 저장. recordedOn: ISO(yyyy-MM-dd). */
    data class WeightRecordSubmitted(val recordedOn: String, val weightKg: Double) : MyPageIntent()

    /** 체중 저장 실패 토스트 소비. */
    data object WeightErrorShown : MyPageIntent()
    data object NotificationSettingClicked : MyPageIntent()
    data object GroupSettingClicked : MyPageIntent()
    data object HealthDataSettingClicked : MyPageIntent()

    /** 건강 데이터 연동 설정(Health Connect) 진입 요청 소비. */
    data object HealthSettingsLaunched : MyPageIntent()

    /** 이용약관·개인정보처리방침·문의 지원 페이지(인앱 WebView). */
    data object SupportClicked : MyPageIntent()

    /** "목표 체중 변경" → 바텀시트 오픈. */
    data object TargetWeightClicked : MyPageIntent()

    /** 목표 체중 시트 닫기. */
    data object TargetWeightDismissed : MyPageIntent()

    /** "변경 완료" → 서버 저장. */
    data class TargetWeightSubmitted(val targetWeightKg: Double) : MyPageIntent()

    /** 공지사항 목록. */
    data object NoticeClicked : MyPageIntent()

    /** "모디에 의견 남기기" → 의견 보내기 시트 오픈. */
    data object FeedbackClicked : MyPageIntent()

    /** 의견 보내기 시트 닫기. */
    data object FeedbackDismissed : MyPageIntent()

    /** "의견 보내기" → 서버 전송. */
    data class FeedbackSubmitted(val type: FeedbackType, val content: String) : MyPageIntent()

    /** 의견 전송 결과 토스트 소비. */
    data object FeedbackNoticeShown : MyPageIntent()
}
