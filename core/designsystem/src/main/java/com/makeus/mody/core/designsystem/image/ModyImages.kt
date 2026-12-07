package com.makeus.mody.core.designsystem.image

import androidx.annotation.DrawableRes
import com.makeus.mody.core.designsystem.R

/**
 * Mody 이미지 토큰. feature 모듈에서 raw `R.drawable.img_xxx` 대신 참조한다.
 */
object ModyImages {
    @DrawableRes val DefaultAvatar = R.drawable.img_default_avatar

    /** 피드 의견 배너 캐릭터(시안 개발 파일 129:3557). */
    @DrawableRes val FeedbackBanner = R.drawable.img_feedback_banner

    /** 강제 업데이트 모달 일러스트(시안 개발 파일 85:3337). */
    @DrawableRes val DialogUpdate = R.drawable.img_dialog_update

    /** 공지 모달 일러스트(시안 개발 파일 85:3384). */
    @DrawableRes val DialogNotice = R.drawable.img_dialog_notice

    /** 공지 모달 대체 일러스트(시안 개발 파일 85:3361, 별 없는 돋보기). 용도 미정. */
    @DrawableRes val DialogNoticeAlt = R.drawable.img_dialog_notice_alt
}
