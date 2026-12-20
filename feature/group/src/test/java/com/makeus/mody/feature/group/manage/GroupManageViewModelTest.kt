package com.makeus.mody.feature.group.manage

import com.makeus.mody.core.navigation.GroupEntrySource
import com.makeus.mody.core.navigation.GroupGraph
import com.makeus.mody.core.navigation.GroupManageGraph
import com.makeus.mody.core.navigation.NavigationEvent
import com.makeus.mody.core.navigation.NavigationHelper
import com.makeus.mody.feature.group.fake.FakeGroupRepository
import com.makeus.mody.feature.group.fake.GroupA
import com.makeus.mody.feature.group.fake.GroupB
import com.makeus.mody.feature.group.fake.GroupC
import com.makeus.mody.feature.group.fake.MainDispatcherRule
import com.makeus.mody.feature.group.manage.contract.GroupManageIntent
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GroupManageViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val repository = FakeGroupRepository(groups = listOf(GroupA, GroupB, GroupC))
    private val navigationHelper = NavigationHelper()
    // lazy: viewModelScope 가 Main 을 잡기 전에 규칙이 Main 을 바꿔 둬야 한다.
    private val viewModel by lazy { GroupManageViewModel(repository, navigationHelper) }

    private fun TestScope.collectNavigation(): List<NavigationEvent> {
        val events = mutableListOf<NavigationEvent>()
        backgroundScope.launch(mainRule.dispatcher) { navigationHelper.navigationFlow.collect { events += it } }
        return events
    }

    private fun resumed() = viewModel.onIntent(GroupManageIntent.ScreenResumed)

    @Test
    fun `진입하면 서버 순서대로 그룹을 보여준다`() = runTest {
        resumed()
        assertEquals(listOf(GroupA, GroupB, GroupC), viewModel.state.value.groups)
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun `첫 조회가 실패하면 다시 시도 화면, 다시 시도하면 목록`() = runTest {
        repository.getMyGroupsError = RuntimeException("down")
        resumed()
        assertTrue(viewModel.state.value.loadFailed)

        repository.getMyGroupsError = null
        viewModel.onIntent(GroupManageIntent.RetryClicked)
        assertFalse(viewModel.state.value.loadFailed)
        assertEquals(3, viewModel.state.value.groups.size)
    }

    @Test
    fun `목록이 있는 상태의 재조회 실패는 목록을 지우지 않는다`() = runTest {
        resumed()
        repository.getMyGroupsError = RuntimeException("down")
        resumed()
        assertFalse(viewModel.state.value.loadFailed)
        assertEquals(3, viewModel.state.value.groups.size)
    }

    @Test
    fun `순서 편집으로 이동`() = runTest {
        val events = collectNavigation()
        viewModel.onIntent(GroupManageIntent.OrderEditClicked)
        assertEquals(listOf(NavigationEvent.To(GroupManageGraph.GroupOrderEditRoute)), events)
    }

    @Test
    fun `더보기 시트 열고 코드 복사하면 시트가 닫히고 토스트`() = runTest {
        resumed()
        viewModel.onIntent(GroupManageIntent.MoreClicked(GroupB))
        assertEquals(GroupB, viewModel.state.value.menuTarget)

        viewModel.onIntent(GroupManageIntent.CodeCopied)
        assertNull(viewModel.state.value.menuTarget)
        assertEquals("그룹 코드가 복사되었어요", viewModel.state.value.notice)

        viewModel.onIntent(GroupManageIntent.NoticeShown)
        assertNull(viewModel.state.value.notice)
    }

    @Test
    fun `카카오 공유는 시트를 닫고, 실패하면 다이얼로그`() = runTest {
        viewModel.onIntent(GroupManageIntent.MoreClicked(GroupA))
        viewModel.onIntent(GroupManageIntent.KakaoShareClicked)
        assertNull(viewModel.state.value.menuTarget)

        viewModel.onIntent(GroupManageIntent.KakaoShareFailed)
        assertTrue(viewModel.state.value.shareFailed)
        viewModel.onIntent(GroupManageIntent.ShareErrorShown)
        assertFalse(viewModel.state.value.shareFailed)
    }

    @Test
    fun `나가기는 확인을 거쳐 서버에 요청하고 목록에서 빠진다`() = runTest {
        resumed()
        viewModel.onIntent(GroupManageIntent.MoreClicked(GroupB))
        viewModel.onIntent(GroupManageIntent.LeaveClicked)
        // 시트는 닫히고 확인 다이얼로그로 넘어간다. 아직 요청 전.
        assertNull(viewModel.state.value.menuTarget)
        assertEquals(GroupB, viewModel.state.value.leaveTarget)
        assertTrue(repository.leftGroupIds.isEmpty())

        viewModel.onIntent(GroupManageIntent.LeaveConfirmed)
        assertEquals(listOf(GroupB.groupId), repository.leftGroupIds)
        assertEquals(listOf(GroupA, GroupC), viewModel.state.value.groups)
        assertNull(viewModel.state.value.leaveTarget)
        assertFalse(viewModel.state.value.isProcessing)
    }

    @Test
    fun `나가기 취소하면 요청하지 않는다`() = runTest {
        viewModel.onIntent(GroupManageIntent.MoreClicked(GroupB))
        viewModel.onIntent(GroupManageIntent.LeaveClicked)
        viewModel.onIntent(GroupManageIntent.LeaveDismissed)
        assertNull(viewModel.state.value.leaveTarget)
        assertTrue(repository.leftGroupIds.isEmpty())
    }

    @Test
    fun `나가기 실패는 에러 다이얼로그, 목록은 그대로`() = runTest {
        resumed()
        repository.leaveError = RuntimeException("down")
        viewModel.onIntent(GroupManageIntent.MoreClicked(GroupB))
        viewModel.onIntent(GroupManageIntent.LeaveClicked)
        viewModel.onIntent(GroupManageIntent.LeaveConfirmed)

        assertNotNull(viewModel.state.value.error)
        assertEquals(3, viewModel.state.value.groups.size)
        assertFalse(viewModel.state.value.isProcessing)
    }

    @Test
    fun `나가기 뒤 재조회가 실패해도 나간 그룹은 빠진 채로 둔다`() = runTest {
        resumed()
        viewModel.onIntent(GroupManageIntent.MoreClicked(GroupA))
        viewModel.onIntent(GroupManageIntent.LeaveClicked)
        repository.getMyGroupsError = RuntimeException("down")
        viewModel.onIntent(GroupManageIntent.LeaveConfirmed)

        assertNull(viewModel.state.value.error)
        assertEquals(listOf(GroupB, GroupC), viewModel.state.value.groups)
    }

    @Test
    fun `마지막 그룹을 나가면 세션을 내리고 그룹 참여로 보낸다`() = runTest {
        repository.groups = listOf(GroupA)
        val events = collectNavigation()
        resumed()
        viewModel.onIntent(GroupManageIntent.MoreClicked(GroupA))
        viewModel.onIntent(GroupManageIntent.LeaveClicked)
        viewModel.onIntent(GroupManageIntent.LeaveConfirmed)

        assertEquals(1, repository.markNoGroupsCalls)
        assertEquals(
            listOf(
                NavigationEvent.To(
                    GroupGraph.GroupEntryRoute(source = GroupEntrySource.NoGroup),
                    popUpTo = true,
                ),
            ),
            events,
        )
    }
}
