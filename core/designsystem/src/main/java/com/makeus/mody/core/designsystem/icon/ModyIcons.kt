package com.makeus.mody.core.designsystem.icon

import androidx.annotation.DrawableRes
import com.makeus.mody.core.designsystem.R

/**
 * Mody 아이콘 토큰. feature 모듈에서 raw `R.drawable.ic_xxx` 대신 `ModyIcons.Xxx` 를 참조한다.
 * 아이콘 리소스명이 바뀌어도 여기 한 줄만 고치면 된다.
 *
 * TODO: 아래 Figma export 원본명(의미 불명) → 의미 있는 이름으로 교체
 *   Icon / Vector20804 / Plus1 / Plus2 / Profile1 / CheckFill1
 */
object ModyIcons {
    @DrawableRes val Alarm = R.drawable.ic_alarm
    @DrawableRes val AlertFilled = R.drawable.ic_alert_filled
    @DrawableRes val Award = R.drawable.ic_award
    @DrawableRes val AwardFill = R.drawable.ic_award_fill
    @DrawableRes val Camera = R.drawable.ic_camera
    @DrawableRes val Challenge = R.drawable.ic_challenge
    @DrawableRes val Check = R.drawable.ic_check
    @DrawableRes val CheckFill = R.drawable.ic_check_fill
    @DrawableRes val CheckFill1 = R.drawable.ic_check_fill_1
    @DrawableRes val ChevronLeft = R.drawable.ic_chevron_left
    @DrawableRes val Clear = R.drawable.ic_clear
    @DrawableRes val Clock = R.drawable.ic_clock
    @DrawableRes val Comment = R.drawable.ic_comment

    /** 피드 카드 사진 위 댓글 표시(흰 선, 시안 개발 파일 97:3540). [Comment] 와 모양이 다르다. */
    @DrawableRes val FeedComment = R.drawable.ic_feed_comment
    @DrawableRes val Cook = R.drawable.ic_cook
    @DrawableRes val CookFill = R.drawable.ic_cook_fill
    /** 1등 왕관(옐로). */
    @DrawableRes val Crown = R.drawable.ic_crown
    @DrawableRes val Down = R.drawable.ic_down
    @DrawableRes val Edit = R.drawable.ic_edit
    @DrawableRes val Exchange = R.drawable.ic_exchange
    @DrawableRes val Exercise = R.drawable.ic_exercise
    @DrawableRes val ExerciseFill = R.drawable.ic_exercise_fill
    @DrawableRes val Feed = R.drawable.ic_feed
    @DrawableRes val FeedFill = R.drawable.ic_feed_fill
    @DrawableRes val Fire = R.drawable.ic_fire
    @DrawableRes val FireFill = R.drawable.ic_fire_fill
    @DrawableRes val Footprint = R.drawable.ic_footprint
    @DrawableRes val FootprintFill = R.drawable.ic_footprint_fill
    @DrawableRes val Icon = R.drawable.ic_icon
    @DrawableRes val Ham = R.drawable.ic_ham
    @DrawableRes val Image = R.drawable.ic_image
    @DrawableRes val ImageFill = R.drawable.ic_image_fill
    @DrawableRes val Google = R.drawable.ic_google
    @DrawableRes val Kakao = R.drawable.ic_kakao
    @DrawableRes val Left = R.drawable.ic_left
    @DrawableRes val Logo = R.drawable.ic_logo
    @DrawableRes val LogoWordmark = R.drawable.ic_logo_wordmark
    /** 가로 점 3개(더보기) — 피드 카드 신고 메뉴 등. */
    @DrawableRes val Meatball = R.drawable.ic_meatball
    @DrawableRes val Medal = R.drawable.ic_medal
    @DrawableRes val More = R.drawable.ic_more
    @DrawableRes val Mypage = R.drawable.ic_mypage
    /** 콕 찌르기(손가락). */
    @DrawableRes val Nudge = R.drawable.ic_nudge
    @DrawableRes val Party = R.drawable.ic_party
    @DrawableRes val Plus = R.drawable.ic_plus
    @DrawableRes val Plus1 = R.drawable.ic_plus_1
    @DrawableRes val Plus2 = R.drawable.ic_plus_2
    @DrawableRes val Profile = R.drawable.ic_profile
    @DrawableRes val Profile1 = R.drawable.ic_profile_1

    // 하단 탭(시안 menu 35:3564). 선택 시 _fill.
    @DrawableRes val TabFeed = R.drawable.ic_tab_feed
    @DrawableRes val TabFeedFill = R.drawable.ic_tab_feed_fill
    @DrawableRes val TabChallenge = R.drawable.ic_tab_challenge
    @DrawableRes val TabChallengeFill = R.drawable.ic_tab_challenge_fill
    @DrawableRes val TabMy = R.drawable.ic_tab_my
    @DrawableRes val TabMyFill = R.drawable.ic_tab_my_fill
    @DrawableRes val Record = R.drawable.ic_record
    /** 새로고침(원형 화살표). */
    @DrawableRes val Reset = R.drawable.ic_reset
    @DrawableRes val Right = R.drawable.ic_right
    @DrawableRes val Send = R.drawable.ic_send
    @DrawableRes val SendFilled = R.drawable.ic_send_filled
    /** 촬영(셔터) 버튼 아이콘. 카메라 아이콘([Camera])과 다름. */
    @DrawableRes val Shutter = R.drawable.ic_shutter
    @DrawableRes val Star = R.drawable.ic_star
    @DrawableRes val Up = R.drawable.ic_up
    @DrawableRes val User = R.drawable.ic_user
    @DrawableRes val Vector20804 = R.drawable.ic_vector_20804
}
