package com.makeus.mody.feature.group.fake

import com.makeus.mody.core.domain.repository.GroupRepository
import com.makeus.mody.core.model.Group
import kotlinx.coroutines.CompletableDeferred

/** 그룹 관리·순서 편집 ViewModel 테스트용. 서버 상태를 [groups] 로 흉내 낸다. */
class FakeGroupRepository(
    var groups: List<Group> = emptyList(),
) : GroupRepository {
    var getMyGroupsError: Exception? = null
    var leaveError: Exception? = null
    var orderError: Exception? = null

    /** null 이 아니면 순서 저장이 이걸 기다린다 — "저장 중" 상태를 붙잡아 두는 용도. */
    var orderGate: CompletableDeferred<Unit>? = null

    val leftGroupIds = mutableListOf<Long>()
    val savedOrders = mutableListOf<List<Long>>()
    var markNoGroupsCalls = 0
    var getMyGroupsCalls = 0

    /** 조회마다 하나씩 꺼내 기다린다. 응답은 요청 시점 목록이라 "늦게 온 옛 응답"을 재현한다. */
    val getMyGroupsGates = ArrayDeque<CompletableDeferred<Unit>>()

    override suspend fun getMyGroups(): List<Group> {
        getMyGroupsCalls++
        val snapshot = groups
        getMyGroupsGates.removeFirstOrNull()?.await()
        getMyGroupsError?.let { throw it }
        return snapshot
    }

    override suspend fun leaveGroup(groupId: Long) {
        leaveError?.let { throw it }
        leftGroupIds += groupId
        groups = groups.filterNot { it.groupId == groupId }
    }

    override suspend fun updateGroupOrder(groupIds: List<Long>) {
        orderGate?.await()
        orderError?.let { throw it }
        savedOrders += groupIds
        groups = groupIds.map { id -> groups.first { it.groupId == id } }
    }

    override suspend fun markNoGroups() {
        markNoGroupsCalls++
    }

    override suspend fun createGroup(name: String): Group = error("not used")

    override suspend fun joinGroup(code: String): Group = error("not used")
}

val GroupA = Group(groupId = 1, code = "AAAAAA", name = "아자아자")
val GroupB = Group(groupId = 2, code = "BBBBBB", name = "2키로만 빼자")
val GroupC = Group(groupId = 3, code = "CCCCCC", name = "퀸의 모임")
