package com.makeus.mody.feature.mypage.notification

import androidx.lifecycle.viewModelScope
import com.makeus.mody.core.domain.analytics.AnalyticsLogger
import com.makeus.mody.core.navigation.NavigationEvent
import com.makeus.mody.core.navigation.NavigationHelper
import com.makeus.mody.feature.mypage.notification.contract.NotificationSettingIntent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NotificationSettingViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val repository = FakeMyPageRepository()
    private val navigationHelper = NavigationHelper()
    private val analytics = object : AnalyticsLogger {
        override fun logScreenView(screenName: String, params: Map<String, String>) = Unit
        override fun logEvent(name: String, params: Map<String, String>) = Unit
        override fun setUserProperty(name: String, value: String?) = Unit
    }

    // lazy: init 의 조회가 viewModelScope(Main) 를 잡기 전에 규칙이 Main 을 바꿔 둬야 한다.
    private val viewModel by lazy { NotificationSettingViewModel(repository, navigationHelper, analytics) }
    private val state get() = viewModel.state.value

    private fun runTest(block: suspend TestScope.() -> Unit) = runTest(mainRule.dispatcher, testBody = block)

    private fun TestScope.collectNavigation(): List<NavigationEvent> {
        val events = mutableListOf<NavigationEvent>()
        backgroundScope.launch(mainRule.dispatcher) { navigationHelper.navigationFlow.collect { events += it } }
        return events
    }

    private fun intent(i: NotificationSettingIntent) = viewModel.onIntent(i)

    // ── 조회 ──

    @Test
    fun `캐시를 먼저 보여주고 서버 응답으로 갱신한다`() = runTest {
        repository.cached = settings(comment = false)
        repository.server = settings(comment = true)
        val gate = CompletableDeferred<Unit>().also { repository.refreshGate = it }

        viewModel
        assertTrue(state.isLoaded)
        assertFalse(state.commentEnabled)

        gate.complete(Unit)
        runCurrent()
        assertTrue(state.commentEnabled)
    }

    @Test
    fun `조회 중에 바꾼 토글은 응답이 와도 지킨다`() = runTest {
        repository.cached = settings(comment = false, challenge = false)
        repository.server = settings(comment = false, challenge = true)
        val gate = CompletableDeferred<Unit>().also { repository.refreshGate = it }
        viewModel

        intent(NotificationSettingIntent.CommentToggled(true))
        gate.complete(Unit)
        runCurrent()

        assertTrue("사용자가 켠 값 유지", state.commentEnabled)
        assertTrue("건드리지 않은 항목은 서버값", state.challengeEnabled)
    }

    @Test
    fun `조회 중에 켰다가 다시 끈 토글도 사용자 값을 지킨다`() = runTest {
        // 캐시는 꺼짐, 서버는 켜짐(다른 기기에서 바뀜). 시작·끝 값 비교로는 "안 바꿈"으로 보여 서버값이 덮었다.
        repository.cached = settings(comment = false)
        repository.server = settings(comment = true)
        val gate = CompletableDeferred<Unit>().also { repository.refreshGate = it }
        viewModel

        intent(NotificationSettingIntent.CommentToggled(true))
        intent(NotificationSettingIntent.CommentToggled(false))
        gate.complete(Unit)
        runCurrent()
        assertFalse(state.commentEnabled)

        advanceTimeBy(401)
        assertEquals(false, repository.completedToggles.single().comment)
    }

    @Test
    fun `조회 중 운동 요일 하나를 바꾸면 그 요일만 덮고 서버에만 있던 요일은 남긴다`() = runTest {
        repository.cached = settings(exerciseDays = mapOf(1 to (9 to 0)))
        repository.server = settings(exerciseDays = mapOf(1 to (9 to 0), 3 to (20 to 0)))
        val gate = CompletableDeferred<Unit>().also { repository.refreshGate = it }
        viewModel

        intent(NotificationSettingIntent.ExerciseDaySet(day = 5, hour = 7, minute = 30))
        gate.complete(Unit)
        runCurrent()

        assertEquals(mapOf(1 to (9 to 0), 3 to (20 to 0), 5 to (7 to 30)), state.exerciseTimes)
    }

    @Test
    fun `조회 중 운동 요일을 지우면 응답에 그 요일이 있어도 지운 채로 둔다`() = runTest {
        repository.cached = settings(exerciseDays = mapOf(1 to (9 to 0), 3 to (20 to 0)))
        repository.server = settings(exerciseDays = mapOf(1 to (9 to 0), 3 to (20 to 0)))
        val gate = CompletableDeferred<Unit>().also { repository.refreshGate = it }
        viewModel

        intent(NotificationSettingIntent.ExerciseDayRemoved(day = 3))
        gate.complete(Unit)
        runCurrent()

        assertEquals(mapOf(1 to (9 to 0)), state.exerciseTimes)
    }

    // ── 디바운스·화면 가려짐 ──

    @Test
    fun `토글 연타는 마지막 상태로 한 번만 보낸다`() = runTest {
        repository.server = settings()
        viewModel
        intent(NotificationSettingIntent.CommentToggled(true))
        intent(NotificationSettingIntent.ChallengeToggled(true))
        intent(NotificationSettingIntent.RecordReminderToggled(true))
        advanceTimeBy(399)
        assertTrue(repository.toggleCalls.isEmpty())

        advanceTimeBy(2)
        assertEquals(listOf(SentToggles(record = true, comment = true, challenge = true)), repository.completedToggles)
    }

    @Test
    fun `화면이 가려지면 디바운스를 기다리지 않고 바로 보낸다`() = runTest {
        viewModel
        intent(NotificationSettingIntent.CommentToggled(true))
        intent(NotificationSettingIntent.ScreenStopped)
        runCurrent()

        assertEquals(1, repository.completedToggles.size)
        advanceTimeBy(1_000)
        assertEquals("디바운스 타이머가 또 보내지 않는다", 1, repository.toggleCalls.size)
    }

    @Test
    fun `이미 전송 중이면 화면이 가려져도 끊고 다시 보내지 않는다`() = runTest {
        viewModel
        val gate = CompletableDeferred<Unit>().also { repository.toggleGate = it }
        intent(NotificationSettingIntent.CommentToggled(true))
        advanceTimeBy(401)
        assertEquals(1, repository.toggleCalls.size)

        intent(NotificationSettingIntent.ScreenStopped)
        gate.complete(Unit)
        runCurrent()

        assertEquals(1, repository.toggleCalls.size)
        assertEquals(1, repository.completedToggles.size)
    }

    @Test
    fun `보낼 게 없으면 화면이 가려져도 아무것도 보내지 않는다`() = runTest {
        viewModel
        intent(NotificationSettingIntent.ScreenStopped)
        advanceTimeBy(1_000)
        assertTrue(repository.toggleCalls.isEmpty())
        assertTrue(repository.scheduleCalls.isEmpty())
    }

    @Test
    fun `설정을 못 읽은 상태에서는 토글을 보내지 않는다`() = runTest {
        repository.refreshError = RuntimeException("down")
        viewModel
        assertFalse(state.isLoaded)

        intent(NotificationSettingIntent.CommentToggled(true))
        intent(NotificationSettingIntent.ScreenStopped)
        advanceTimeBy(1_000)
        assertTrue(repository.toggleCalls.isEmpty())
    }

    // ── 뒤로가기 ──

    @Test
    fun `뒤로가기는 전송을 기다리지 않고 바로 닫는다`() = runTest {
        val nav = collectNavigation()
        viewModel
        repository.toggleGate = CompletableDeferred()
        intent(NotificationSettingIntent.CommentToggled(true))
        intent(NotificationSettingIntent.BackClicked)

        assertEquals(listOf<NavigationEvent>(NavigationEvent.Up), nav)
        assertEquals(1, repository.toggleCalls.size)
    }

    @Test
    fun `뒤로가기로 화면이 닫혀도 대기 중이던 변경은 끝까지 보낸다`() = runTest {
        collectNavigation()
        viewModel
        val gate = CompletableDeferred<Unit>().also { repository.toggleGate = it }
        intent(NotificationSettingIntent.CommentToggled(true))
        intent(NotificationSettingIntent.BackClicked)

        viewModel.viewModelScope.cancel() // 화면이 닫혀 ViewModel 이 정리된 상황
        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf(SentToggles(record = false, comment = true, challenge = false)), repository.completedToggles)
    }

    @Test
    fun `전송 중에 뒤로가기하면 끊기는 요청 대신 다시 보낸다`() = runTest {
        collectNavigation()
        viewModel
        val gate = CompletableDeferred<Unit>().also { repository.toggleGate = it }
        intent(NotificationSettingIntent.CommentToggled(true))
        advanceTimeBy(401) // 디바운스가 끝나 전송 중
        intent(NotificationSettingIntent.BackClicked)
        viewModel.viewModelScope.cancel()
        gate.complete(Unit)
        runCurrent()

        assertEquals(1, repository.completedToggles.size)
    }

    @Test
    fun `뒤로가기를 연타해도 Up 은 한 번만 나간다`() = runTest {
        val nav = collectNavigation()
        viewModel
        intent(NotificationSettingIntent.BackClicked)
        intent(NotificationSettingIntent.BackClicked)
        assertEquals(listOf<NavigationEvent>(NavigationEvent.Up), nav)
    }

    @Test
    fun `보낼 게 없으면 뒤로가기는 요청 없이 닫는다`() = runTest {
        val nav = collectNavigation()
        viewModel
        intent(NotificationSettingIntent.BackClicked)
        runCurrent()
        assertEquals(listOf<NavigationEvent>(NavigationEvent.Up), nav)
        assertTrue(repository.toggleCalls.isEmpty())
        assertTrue(repository.scheduleCalls.isEmpty())
    }
}
