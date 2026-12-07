package com.makeus.mody.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationLinkParserTest {

    @Test
    fun `댓글·버디 기록 링크는 날짜 없이 기록 상세로 간다`() {
        assertEquals(
            NotificationDestination.Screen(FeedGraph.RecordDetailRoute(groupId = 3, recordId = 42)),
            NotificationLinkParser.parse("/groups/3/records/42"),
        )
    }

    @Test
    fun `쿼리스트링과 끝 슬래시는 무시한다`() {
        assertEquals(
            NotificationDestination.Screen(FeedGraph.RecordDetailRoute(groupId = 3, recordId = 42)),
            NotificationLinkParser.parse("/groups/3/records/42/?from=push"),
        )
    }

    @Test
    fun `date 쿼리가 있으면 그날로 연다`() {
        assertEquals(
            NotificationDestination.Screen(FeedGraph.RecordDetailRoute(groupId = 3, recordId = 42, date = "2026-12-06")),
            NotificationLinkParser.parse("/groups/3/records/42?date=2026-12-06"),
        )
        assertEquals(
            NotificationDestination.Screen(FeedGraph.RecordDetailRoute(groupId = 3, recordId = 42, date = "2026-12-06")),
            NotificationLinkParser.parse("/groups/3/records/42?from=push&date=2026-12-06"),
        )
    }

    @Test
    fun `date 가 날짜 형식이 아니면 없는 것으로 본다`() {
        assertEquals(
            NotificationDestination.Screen(FeedGraph.RecordDetailRoute(groupId = 3, recordId = 42)),
            NotificationLinkParser.parse("/groups/3/records/42?date=2026-13-40"),
        )
        assertEquals(
            NotificationDestination.Screen(FeedGraph.RecordDetailRoute(groupId = 3, recordId = 42)),
            NotificationLinkParser.parse("/groups/3/records/42?date="),
        )
    }

    @Test
    fun `id 가 숫자가 아니면 무시한다`() {
        assertNull(NotificationLinkParser.parse("/groups/abc/records/42"))
        assertNull(NotificationLinkParser.parse("/groups/3/records/new"))
    }

    @Test
    fun `groupId 없는 옛 댓글 링크는 열 수 없어 무시한다`() {
        assertNull(NotificationLinkParser.parse("/records/42"))
    }

    @Test
    fun `기존 경로는 그대로 동작한다`() {
        assertEquals(NotificationDestination.Screen(RecordGraph.HealthRoute), NotificationLinkParser.parse("/records/exercise"))
        assertEquals(NotificationDestination.Screen(RecordGraph.FoodRoute), NotificationLinkParser.parse("/records/meal/new"))
        assertEquals(NotificationDestination.GroupHome(7), NotificationLinkParser.parse("/groups/7/home"))
    }
}
