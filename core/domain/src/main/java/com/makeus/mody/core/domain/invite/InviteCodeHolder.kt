package com.makeus.mody.core.domain.invite

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 딥링크(https://dev-mody.store/invite?code=XXX, 카카오톡 공유 버튼)로 들어온 초대 코드를 임시 보관.
 * MainActivity 가 set, 그룹 참여 화면(GroupViewModel)이 consume(1회성)하여 코드 필드에 채운다.
 *
 * 이미 그룹이 있어 메인에 있는 사용자는 참여 화면이 없다 — MainScreenViewModel 이 값을 보고
 * 참여 화면으로 보낸다. 앱이 떠 있는 동안 링크가 와도 반응하도록 StateFlow 로 노출한다.
 *
 * process 생존 동안만 유효한 단순 보관소. 저장/영속 아님.
 */
@Singleton
class InviteCodeHolder @Inject constructor() {
    private val _pendingCode = MutableStateFlow<String?>(null)
    val pendingCode: StateFlow<String?> = _pendingCode.asStateFlow()

    fun set(code: String) {
        _pendingCode.value = code
    }

    /** 보관된 코드를 반환하고 비운다(1회성). 없으면 null. */
    fun consume(): String? = _pendingCode.value?.also { _pendingCode.value = null }
}
