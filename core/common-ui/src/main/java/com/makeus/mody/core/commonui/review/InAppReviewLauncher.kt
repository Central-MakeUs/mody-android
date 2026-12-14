package com.makeus.mody.core.commonui.review

import com.google.android.play.core.review.ReviewManagerFactory
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.makeus.mody.core.commonui.activity.CurrentActivityHolder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Play 앱 내 리뷰(별점 시트)를 띄운다.
 *
 * 시트를 실제로 보여 줄지는 Play 가 할당량으로 정하고, 사용자가 별점을 남겼는지도 알려 주지 않는다.
 * 그래서 이 함수가 끝났다는 건 "요청을 넘겼다"는 뜻일 뿐이다. Play 에서 받은 설치본에서만 뜨고
 * 로컬 설치본(사이드로드)에선 조용히 아무것도 안 뜬다.
 *
 * Google 가이드상 띄우기 전에 "앱이 마음에 드세요?" 같은 질문을 하면 안 된다 — 바로 호출한다.
 */
@Singleton
class InAppReviewLauncher @Inject constructor(
    private val currentActivityHolder: CurrentActivityHolder,
) {
    /** 요청을 넘겼으면 true. 포그라운드 Activity 가 없으면 false(다음 기회에 다시). 실패는 예외로 던진다. */
    suspend fun launch(): Boolean {
        val activity = currentActivityHolder.current ?: return false
        val manager = ReviewManagerFactory.create(activity)
        val reviewInfo = manager.requestReview()
        manager.launchReview(activity, reviewInfo)
        return true
    }
}
