package com.makeus.mody.core.navigation

import java.time.LocalDate

/**
 * 알림 딥링크 목적지. 서버가 보내는 link(URL path)를 파싱한 결과.
 *  - [Screen]: 그대로 push 할 라우트(운동/식사 기록 입력).
 *  - [GroupHome]: 별도 라우트가 없어 Feed 탭 + 그룹 전환으로 처리(groupId 만 넘김).
 *
 * FCM 푸시 탭(MainActivity)과 알림 목록 아이템 탭(NotificationViewModel) 공용.
 */
sealed interface NotificationDestination {
    data class Screen(val route: Route) : NotificationDestination
    data class GroupHome(val groupId: Long) : NotificationDestination
}

/**
 * 서버 알림 link(URL path) → 앱 목적지 매핑.
 * 지원 경로:
 *  - /records/exercise, /records/exercise/new → 운동 기록 입력
 *  - /records/meal, /records/meal/new         → 식사 기록 입력
 *  - /groups/{groupId}/home                   → 해당 그룹 홈(버디 참여/어디가셨나요/콕 찌르기)
 *  - /groups/{groupId}/records/{recordId}[?date=yyyy-MM-dd] → 기록 상세(댓글). 댓글 알림·버디 식사/운동 기록 알림.
 *    date(기록한 날)가 있으면 그날 기록 전체를 넘겨볼 수 있다.
 * 미지원(예: groupId 없는 옛 댓글 링크 /records/{recordId}, 챌린지)·파싱 실패는 null → 호출부에서 무시.
 */
object NotificationLinkParser {
    fun parse(link: String?): NotificationDestination? {
        if (link.isNullOrBlank()) return null
        // 쿼리스트링 제거 후 경로 세그먼트만. 앞뒤 슬래시 무시.
        val segments = link.substringBefore('?').trim('/').split('/').filter { it.isNotBlank() }
        // "/", "///" 등은 blank 가 아니어도 세그먼트가 비어 segments[0] 접근 시 크래시 → 선제 차단.
        if (segments.isEmpty()) return null
        return when {
            // 서버 실제 발송값은 "/records/meal" 형태(/new 없음) — 둘 다 허용.
            segments[0] == "records" && (segments.size == 2 || (segments.size == 3 && segments[2] == "new")) ->
                when (segments[1]) {
                    "exercise" -> NotificationDestination.Screen(RecordGraph.HealthRoute)
                    "meal" -> NotificationDestination.Screen(RecordGraph.FoodRoute)
                    else -> null
                }

            segments.size == 3 && segments[0] == "groups" && segments[2] == "home" ->
                segments[1].toLongOrNull()?.let { NotificationDestination.GroupHome(it) }

            // date 는 쿼리로 온다(형식이 틀리면 없는 것으로 — 상세 화면이 상세 응답의 날짜로 채운다).
            segments.size == 4 && segments[0] == "groups" && segments[2] == "records" -> {
                val groupId = segments[1].toLongOrNull()
                val recordId = segments[3].toLongOrNull()
                if (groupId != null && recordId != null) {
                    NotificationDestination.Screen(
                        FeedGraph.RecordDetailRoute(groupId = groupId, recordId = recordId, date = link.dateQuery()),
                    )
                } else {
                    null
                }
            }

            else -> null
        }
    }
}

/** 쿼리의 date=yyyy-MM-dd. 없거나 날짜가 아니면 null. android.net.Uri 없이 읽어 JVM 테스트로 확인한다. */
private fun String.dateQuery(): String? =
    substringAfter('?', missingDelimiterValue = "")
        .split('&')
        .firstNotNullOfOrNull { param -> param.split('=', limit = 2).takeIf { it[0] == "date" }?.getOrNull(1) }
        ?.takeIf { value -> runCatching { LocalDate.parse(value) }.isSuccess }
