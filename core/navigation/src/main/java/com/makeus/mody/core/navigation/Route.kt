package com.makeus.mody.core.navigation

import kotlinx.serialization.Serializable

sealed interface Route

@Serializable
data object AuthGraphBaseRoute : Route

sealed interface AuthGraph : Route {
    @Serializable
    data object LoginRoute : AuthGraph
}

@Serializable
data object OnboardingGraphBaseRoute : Route

/** 약관 상세로 열 문서 종류. TermsDetailRoute 인자 및 URL 매핑에 사용. */
enum class TermsType {
    /** 개인정보처리방침 */
    Privacy,

    /** 이용약관 */
    Service,
}

sealed interface OnboardingGraph : Route {
    // 입력 스텝 순서: 약관 동의 → 닉네임 → 생년월일 → 체중 → 알림 → 권한 요청 → (그룹)

    /** 로그인 직후 첫 스텝. 필수 약관 2개 동의 후 닉네임으로. */
    @Serializable
    data object TermsRoute : OnboardingGraph

    /** 약관 전문(웹) 상세. WebView 로 표시. */
    @Serializable
    data class TermsDetailRoute(val type: TermsType) : OnboardingGraph

    @Serializable
    data object NicknameRoute : OnboardingGraph

    @Serializable
    data object BirthRoute : OnboardingGraph

    @Serializable
    data object WeightRoute : OnboardingGraph

    @Serializable
    data object AlarmRoute : OnboardingGraph

    /** 접근 권한 요청(알림/카메라/사진/건강) 안내 + 요청. 프로필 저장 후 그룹 진입 직전. */
    @Serializable
    data object PermissionRoute : OnboardingGraph
}

@Serializable
data object GroupGraphBaseRoute : Route

/**
 * 그룹 코드 참여 화면([GroupGraph.GroupEntryRoute]) 진입 출처.
 * 화면 문구(title/subtitle)와 뒤로가기 노출을 소스별로 분기한다.
 * 새 진입 경로(예: 전체 그룹 탈퇴 후 재참여)가 생기면 여기에 추가한다.
 */
enum class GroupEntrySource {
    /** 온보딩 회원가입 완료 플로우 — 시작점이라 뒤로가기 없음. */
    Onboarding,

    /** 피드 "그룹 추가하기 → 참여" — 피드로 복귀하는 뒤로가기 있음. */
    Feed,

    /** 전체 그룹 탈퇴 후 강제 재참여 — 돌아갈 곳이 없어 뒤로가기 없음. */
    NoGroup,
}

sealed interface GroupGraph : Route {
    /**
     * 그룹 코드 참여 화면.
     * @param source 진입 출처. 소스별로 title/subtitle/뒤로가기 노출을 분기한다.
     *               (온보딩=플로우 시작점이라 뒤로가기 없음, 피드=복귀용 뒤로가기 있음 등)
     */
    @Serializable
    data class GroupEntryRoute(
        val source: GroupEntrySource = GroupEntrySource.Onboarding,
    ) : GroupGraph

    @Serializable
    data object JoinGroupRoute : GroupGraph

    /**
     * 그룹 생성(이름 입력) 화면.
     * @param source 생성 플로우를 시작한 곳. 피드 추가 모달에서는 참여 화면을 거치지 않고
     *               바로 오므로 출처를 따로 들고 온다(사용 로그 entry_source).
     */
    @Serializable
    data class CreateGroupRoute(
        val source: GroupEntrySource = GroupEntrySource.Onboarding,
    ) : GroupGraph

    @Serializable
    data object GroupShareRoute : GroupGraph
}

/**
 * 피드 그룹 선택 시트 "그룹 관리" 에서 들어가는 화면들. 탭 위로 push 된다.
 * [GroupGraph] 와 달리 중첩 그래프가 아니다 — 그쪽은 참여/생성/초대가 한 ViewModel 을
 * 공유하는 흐름이라, 여기 화면이 그 그래프에 섞이면 그 ViewModel 이 같이 생긴다.
 */
sealed interface GroupManageGraph : Route {
    /** 그룹 관리(목록 + 그룹별 더보기 시트). */
    @Serializable
    data object GroupManageRoute : GroupManageGraph

    /** 그룹 순서 편집. 완료하면 서버에 저장하고 관리 화면으로 돌아간다. */
    @Serializable
    data object GroupOrderEditRoute : GroupManageGraph
}

@Serializable
data object RecordGraphBaseRoute : Route

sealed interface RecordGraph : Route {
    /** 식사 기록 (record/food) */
    @Serializable
    data object FoodRoute : RecordGraph

    /** 운동 기록 (record/health) */
    @Serializable
    data object HealthRoute : RecordGraph
}

sealed interface FeedGraph : Route {
    /**
     * 기록 상세(좌우 슬라이드) + 댓글. 탭한 카드의 groupId/recordId 로 진입.
     * date(ISO): 그날 그룹 전체 기록으로 슬라이드를 구성하기 위한 조회 기준.
     * 알림 링크는 ?date= 로 날짜를 준다. 없으면(옛 링크) null — 상세 응답의 recordedOn 으로 채우고,
     * 그것도 없으면 그 기록 한 장만 보여준다.
     */
    @Serializable
    data class RecordDetailRoute(
        val groupId: Long,
        val recordId: Long,
        val date: String? = null,
    ) : FeedGraph
}

/**
 * 챌린지 관련 풀스크린 route. 챌린지 메인은 바텀탭(MainScreen) 안에 있고,
 * 여기엔 탭 위로 push 되는 화면만 둔다.
 */
sealed interface ChallengeGraph : Route {
    /**
     * 그룹 필수(걸음 수) 챌린지 변경. 챌린지 탭의 "챌린지 변경" 에서 진입.
     * @param groupId 어느 그룹의 챌린지를 바꿀지. 탭이 보고 있는 그룹을 그대로 넘긴다.
     * @param progressPercent 바꾸기 직전 진행 중 챌린지 달성률(0~100). 사용 로그(변경 시점 진행률) 전용 —
     *                        변경 화면은 진행률을 조회하지 않는다.
     */
    @Serializable
    data class StepChallengeChangeRoute(
        val groupId: Long,
        val progressPercent: Int = 0,
    ) : ChallengeGraph

    /**
     * 주간 챌린지 상세(인증 사진 그리드 + 공유). 챌린지 탭의 주간 챌린지 카드에서 진입.
     *
     * 제목/마감 요일을 인자로 받는다. 상세 API(`GET /weekly-challenges/{challengeId}`)는
     * 목록이 주지 않는 `challengeId` 를 요구해 호출할 수 없어, 목록이 이미 가진 값을 넘긴다.
     * TODO(challenge): 목록 응답에 challengeId 가 추가되면 상세 API 로 대체.
     */
    @Serializable
    data class WeeklyChallengeDetailRoute(
        val groupId: Long,
        val groupChallengeId: Long,
        val title: String,
        /** 서버 enum 문자열(MONDAY~SUNDAY). D-day 표시용. */
        val deadlineDayOfWeek: String,
    ) : ChallengeGraph
}

@Serializable
data object NotificationGraphBaseRoute : Route

sealed interface NotificationGraph : Route {
    /** 알림 목록 */
    @Serializable
    data object NotificationRoute : NotificationGraph
}

@Serializable
data object MyPageGraphBaseRoute : Route

sealed interface MyPageGraph : Route {
    /** 프로필 설정(이름/생년월일/로그아웃/탈퇴) */
    @Serializable
    data object ProfileEditRoute : MyPageGraph

    /** 알림 설정(코멘트/챌린지/식사·운동 토글 + 식사/운동 스케줄) */
    @Serializable
    data object NotificationSettingRoute : MyPageGraph

    /** 그룹 설정(그룹 나가기) */
    @Serializable
    data object GroupSettingRoute : MyPageGraph

    /** 이용약관·개인정보처리방침·문의 지원 페이지(인앱 WebView) */
    @Serializable
    data object SupportRoute : MyPageGraph

    /**
     * 건강 데이터(Health Connect) 권한 설정 가이드.
     * 시스템 설정으로 바로 보내면 어디를 눌러야 할지 몰라 이탈해서, 3단계 안내를 먼저 보여준다.
     */
    @Serializable
    data object HealthGuideRoute : MyPageGraph

    /**
     * 건강 데이터(Health Connect) 권한 사용 근거 화면.
     *
     * Health Connect 앱/시스템 설정에서 "이 앱이 데이터를 사용하는 방법"을 누르면 열린다
     * (`androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE` / Android 14+ 는
     * `VIEW_PERMISSION_USAGE`). 매니페스트에 인텐트 필터만 있고 이 화면이 없으면 앱 홈이
     * 열려, 어떤 데이터를 왜 쓰는지 확인할 방법이 없다 — 스토어 심사가 밟는 경로다.
     *
     * 로그인 전에도 열릴 수 있으므로 세션에 의존하지 않는다.
     */
    @Serializable
    data object HealthRationaleRoute : MyPageGraph

    /** 공지사항 목록(최신순). */
    @Serializable
    data object NoticeListRoute : MyPageGraph

    /** 공지사항 상세. */
    @Serializable
    data class NoticeDetailRoute(val noticeId: Long) : MyPageGraph
}

@Serializable
data object MainRoute : Route
