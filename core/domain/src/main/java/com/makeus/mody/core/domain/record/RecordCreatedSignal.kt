package com.makeus.mody.core.domain.record

import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * "방금 기록을 올렸다" 신호. 기록 생성이 성공하면 RecordRepository 가 남기고, 피드가 돌아왔을 때 consume 한다.
 * 피드 의견 배너처럼 "기록 작성 직후에만" 보여 줄 것들의 트리거다.
 *
 * process 생존 동안만 유효한 단순 보관소(InviteCodeHolder 와 같은 패턴). 앱을 다시 켜면 사라진다 — 그게 의도다.
 */
@Singleton
class RecordCreatedSignal @Inject constructor() {
    @Volatile
    private var createdOn: LocalDate? = null

    fun notifyCreated(date: LocalDate = LocalDate.now()) {
        createdOn = date
    }

    /** 마지막으로 기록을 올린 날을 반환하고 비운다(1회성). 없으면 null. */
    fun consume(): LocalDate? = createdOn?.also { createdOn = null }
}
