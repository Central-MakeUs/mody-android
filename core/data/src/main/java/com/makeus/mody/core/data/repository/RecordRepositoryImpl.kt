package com.makeus.mody.core.data.repository

import android.content.Context
import android.net.Uri
import com.makeus.mody.core.data.upload.uriUploadBody
import com.makeus.mody.core.model.CropRegion
import com.makeus.mody.core.domain.repository.RecordRepository
import com.makeus.mody.core.domain.repository.SessionRepository
import com.makeus.mody.core.network.api.RecordApi
import com.makeus.mody.core.network.model.record.ImageCropRegionDto
import com.makeus.mody.core.network.model.record.RecordCreateRequest
import com.makeus.mody.core.network.model.unwrapResult
import com.makeus.mody.core.network.upload.PresignedUploader
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import com.makeus.mody.core.domain.record.RecordCreatedSignal
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

@Singleton
class RecordRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val recordApi: RecordApi,
    private val presignedUploader: PresignedUploader,
    private val recordCreatedSignal: RecordCreatedSignal,
    private val sessionRepository: SessionRepository,
) : RecordRepository {

    override suspend fun createMealRecord(
        imageUri: String,
        menu: String,
        mealTime: LocalTime,
        cropRegion: CropRegion?,
    ): Long {
        val uri = Uri.parse(imageUri)
        val contentType = context.contentResolver.getType(uri) ?: DEFAULT_MIME
        // 파일을 못 열면 presigned 발급 전에 실패한다. 업로드는 스트리밍(이유는 uriUploadBody).
        val body = uriUploadBody(context, uri, contentType)

        // 1) presigned URL 발급 (imageKey 확장자는 fileName 확장자로 결정)
        val presigned = recordApi.createPresignedUrl(
            domain = UPLOAD_DOMAIN,
            fileName = "meal.${contentType.toExtension()}",
        ).unwrapResult()

        // 2) S3 직접 업로드
        presignedUploader.upload(presigned.presignedUrl, body)

        // 3) 기록 생성
        return recordApi.createRecord(
            RecordCreateRequest(
                recordType = "MEAL",
                imageKey = presigned.imageKey,
                mealTime = mealTime.format(TIME_FORMATTER),
                menu = menu,
                imageCropRegion = cropRegion?.toDto(),
            ),
        ).unwrapResult().recordId.also {
            recordCreatedSignal.notifyCreated()
            countRecordCreated()
        }
    }

    override suspend fun createExerciseRecord(
        imageUri: String,
        exerciseName: String,
        durationHours: Int,
        durationMinutes: Int,
        cropRegion: CropRegion?,
    ): Long {
        val uri = Uri.parse(imageUri)
        val contentType = context.contentResolver.getType(uri) ?: DEFAULT_MIME
        // 파일을 못 열면 presigned 발급 전에 실패한다. 업로드는 스트리밍(이유는 uriUploadBody).
        val body = uriUploadBody(context, uri, contentType)

        // 1) presigned URL 발급
        val presigned = recordApi.createPresignedUrl(
            domain = UPLOAD_DOMAIN,
            fileName = "exercise.${contentType.toExtension()}",
        ).unwrapResult()

        // 2) S3 직접 업로드
        presignedUploader.upload(presigned.presignedUrl, body)

        // 3) 기록 생성
        return recordApi.createRecord(
            RecordCreateRequest(
                recordType = "EXERCISE",
                imageKey = presigned.imageKey,
                exerciseName = exerciseName,
                exerciseDurationHours = durationHours,
                exerciseDurationMinutes = durationMinutes,
                imageCropRegion = cropRegion?.toDto(),
            ),
        ).unwrapResult().recordId.also {
            recordCreatedSignal.notifyCreated()
            countRecordCreated()
        }
    }

    /** 별점 요청 시점용 누적 횟수. 기록은 이미 올라갔으니 세기 실패가 "기록 실패"로 보이면 안 된다. */
    private suspend fun countRecordCreated() {
        try {
            sessionRepository.incrementRecordCreatedCount()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    // 실패를 삼키지 않는다 — 지워진 줄 알고 화면을 닫으면 다음 진입에 되살아난 것처럼 보인다.
    override suspend fun deleteRecord(recordId: Long) {
        recordApi.deleteRecord(recordId).unwrapResult()
    }

    private fun CropRegion.toDto(): ImageCropRegionDto =
        ImageCropRegionDto(x = x, y = y, width = width, height = height)

    private fun String.toExtension(): String = when (this.lowercase()) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> "jpg" // image/jpeg 및 그 외는 jpg 로 취급 (서버 허용: jpg/jpeg/png/webp)
    }

    private companion object {
        const val UPLOAD_DOMAIN = "record"
        const val DEFAULT_MIME = "image/jpeg"
        val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    }
}
