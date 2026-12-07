package com.makeus.mody.core.model

/** "모디에게 의견 보내기" 유형. 서버 enum 이름과 같다. [label] 은 시안 문구. */
enum class FeedbackType(val label: String) {
    IMPROVEMENT("개선했으면 하는 점이 있어요"),
    FEATURE_REQUEST("새로운 기능을 제안하고 싶어요"),
    BUG("오류가 발생했어요"),
    OTHER("그 외 의견을 남기고 싶어요"),
    ;

    companion object {
        /** 의견 내용 최대 글자 수(서버 검증과 같다). */
        const val MAX_CONTENT_LENGTH = 1000
    }
}
