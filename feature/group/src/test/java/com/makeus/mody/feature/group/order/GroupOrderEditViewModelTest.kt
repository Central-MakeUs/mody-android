package com.makeus.mody.feature.group.order

import com.makeus.mody.core.navigation.NavigationEvent
import com.makeus.mody.core.navigation.NavigationHelper
import com.makeus.mody.feature.group.fake.FakeGroupRepository
import com.makeus.mody.feature.group.fake.GroupA
import com.makeus.mody.feature.group.fake.GroupB
import com.makeus.mody.feature.group.fake.GroupC
import com.makeus.mody.feature.group.fake.MainDispatcherRule
import com.makeus.mody.feature.group.order.contract.GroupOrderEditIntent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GroupOrderEditViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val repository = FakeGroupRepository(groups = listOf(GroupA, GroupB, GroupC))
    private val navigationHelper = NavigationHelper()

    private fun TestScope.collectNavigation(): List<NavigationEvent> {
        val events = mutableListOf<NavigationEvent>()
        backgroundScope.launch(mainRule.dispatcher) { navigationHelper.navigationFlow.collect { events += it } }
        return events
    }

    private fun createViewModel() = GroupOrderEditViewModel(repository, navigationHelper)

    private fun GroupOrderEditViewModel.order() = state.value.groups.map { it.groupId }

    @Test
    fun `진입하면 현재 순서를 불러오고 변경 없음`() = runTest {
        val vm = createViewModel()
        assertEquals(listOf(1L, 2L, 3L), vm.order())
        assertFalse(vm.state.value.isChanged)
    }

    @Test
    fun `끌어 옮기면 그 자리로 간다`() = runTest {
        val vm = createViewModel()
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 1, toIndex = 1))
        assertEquals(listOf(2L, 1L, 3L), vm.order())
        assertTrue(vm.state.value.isChanged)

        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 3, toIndex = 0))
        assertEquals(listOf(3L, 2L, 1L), vm.order())
    }

    @Test
    fun `같은 이동이 두 번 와도 결과는 한 번과 같다`() = runTest {
        val vm = createViewModel()
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 1, toIndex = 2))
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 1, toIndex = 2))
        assertEquals(listOf(2L, 3L, 1L), vm.order())
    }

    @Test
    fun `범위 밖·없는 그룹 이동은 무시`() = runTest {
        val vm = createViewModel()
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 1, toIndex = 5))
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 1, toIndex = -1))
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 99, toIndex = 0))
        assertEquals(listOf(1L, 2L, 3L), vm.order())
    }

    @Test
    fun `원래 순서로 되돌리면 변경 없음`() = runTest {
        val vm = createViewModel()
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 1, toIndex = 2))
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 1, toIndex = 0))
        assertFalse(vm.state.value.isChanged)
    }

    @Test
    fun `바뀐 게 없으면 완료는 저장 없이 닫는다`() = runTest {
        val events = collectNavigation()
        val vm = createViewModel()
        vm.onIntent(GroupOrderEditIntent.DoneClicked)
        assertTrue(repository.savedOrders.isEmpty())
        assertEquals(listOf(NavigationEvent.Up), events)
    }

    @Test
    fun `바뀌었으면 완료가 새 순서를 저장하고 닫는다`() = runTest {
        val events = collectNavigation()
        val vm = createViewModel()
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 2, toIndex = 0))
        vm.onIntent(GroupOrderEditIntent.DoneClicked)
        assertEquals(listOf(listOf(2L, 1L, 3L)), repository.savedOrders)
        assertEquals(listOf(NavigationEvent.Up), events)
    }

    @Test
    fun `저장 실패는 에러 다이얼로그, 화면에 남아 다시 완료하면 저장된다`() = runTest {
        val events = collectNavigation()
        val vm = createViewModel()
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 2, toIndex = 0))
        repository.orderError = RuntimeException("down")
        vm.onIntent(GroupOrderEditIntent.DoneClicked)

        assertNotNull(vm.state.value.error)
        assertFalse(vm.state.value.isSaving)
        assertTrue(events.isEmpty())
        // 편집한 순서는 그대로 남아 있다.
        assertEquals(listOf(2L, 1L, 3L), vm.order())

        vm.onIntent(GroupOrderEditIntent.ErrorShown)
        repository.orderError = null
        vm.onIntent(GroupOrderEditIntent.DoneClicked)
        assertEquals(listOf(listOf(2L, 1L, 3L)), repository.savedOrders)
        assertEquals(listOf(NavigationEvent.Up), events)
    }

    @Test
    fun `저장 중에는 취소·이동·완료 연타가 먹지 않는다`() = runTest {
        val events = collectNavigation()
        val gate = CompletableDeferred<Unit>()
        repository.orderGate = gate
        val vm = createViewModel()
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 2, toIndex = 0))
        vm.onIntent(GroupOrderEditIntent.DoneClicked)
        assertTrue(vm.state.value.isSaving)

        vm.onIntent(GroupOrderEditIntent.CancelClicked)
        vm.onIntent(GroupOrderEditIntent.DoneClicked)
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 3, toIndex = 0))
        assertTrue(events.isEmpty())

        gate.complete(Unit)
        // 저장은 한 번, 닫기도 한 번.
        assertEquals(listOf(listOf(2L, 1L, 3L)), repository.savedOrders)
        assertEquals(listOf(NavigationEvent.Up), events)
    }

    @Test
    fun `취소는 저장하지 않고 닫는다`() = runTest {
        val events = collectNavigation()
        val vm = createViewModel()
        vm.onIntent(GroupOrderEditIntent.Moved(groupId = 2, toIndex = 0))
        vm.onIntent(GroupOrderEditIntent.CancelClicked)
        assertTrue(repository.savedOrders.isEmpty())
        assertEquals(listOf(NavigationEvent.Up), events)
    }

    @Test
    fun `목록을 못 불러왔으면 완료는 아무것도 하지 않고, 다시 시도로 복구`() = runTest {
        val events = collectNavigation()
        repository.getMyGroupsError = RuntimeException("down")
        val vm = createViewModel()
        assertTrue(vm.state.value.loadFailed)

        vm.onIntent(GroupOrderEditIntent.DoneClicked)
        assertTrue(events.isEmpty())
        assertTrue(repository.savedOrders.isEmpty())

        repository.getMyGroupsError = null
        vm.onIntent(GroupOrderEditIntent.RetryClicked)
        assertFalse(vm.state.value.loadFailed)
        assertEquals(listOf(1L, 2L, 3L), vm.order())
    }
}
