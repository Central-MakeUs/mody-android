package com.makeus.mody.feature.mypage.feedback

import androidx.compose.runtime.Composable
import com.makeus.mody.core.designsystem.component.ModyFeedbackSheet
import com.makeus.mody.core.model.FeedbackType

/** 마이페이지 "모디에 의견 남기기" 시트. 모양은 공용 [ModyFeedbackSheet], 유형은 [FeedbackType] 순서대로. */
@Composable
fun FeedbackSheet(
    isSending: Boolean,
    onSubmit: (FeedbackType, String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModyFeedbackSheet(
        options = FeedbackType.entries.map { it.label },
        maxLength = FeedbackType.MAX_CONTENT_LENGTH,
        isSending = isSending,
        onSubmit = { index, content -> onSubmit(FeedbackType.entries[index], content) },
        onDismiss = onDismiss,
    )
}
