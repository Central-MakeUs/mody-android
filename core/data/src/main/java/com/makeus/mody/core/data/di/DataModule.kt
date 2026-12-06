package com.makeus.mody.core.data.di

import com.makeus.mody.core.data.repository.AuthRepositoryImpl
import com.makeus.mody.core.data.repository.ChallengeRepositoryImpl
import com.makeus.mody.core.data.repository.CrashlyticsErrorReporter
import com.makeus.mody.core.data.repository.HealthRepositoryImpl
import com.makeus.mody.core.data.repository.FeedRepositoryImpl
import com.makeus.mody.core.data.repository.FirebaseAnalyticsLogger
import com.makeus.mody.core.data.repository.GroupRepositoryImpl
import com.makeus.mody.core.data.repository.ImageShareRepositoryImpl
import com.makeus.mody.core.data.repository.ImageUploadRepositoryImpl
import com.makeus.mody.core.data.repository.MyPageRepositoryImpl
import com.makeus.mody.core.data.repository.NoticeRepositoryImpl
import com.makeus.mody.core.data.repository.NotificationRepositoryImpl
import com.makeus.mody.core.data.repository.OnboardingRepositoryImpl
import com.makeus.mody.core.data.repository.PushTokenRepositoryImpl
import com.makeus.mody.core.data.repository.RecordRepositoryImpl
import com.makeus.mody.core.data.repository.RemoteConfigRepositoryImpl
import com.makeus.mody.core.data.repository.SessionRepositoryImpl
import com.makeus.mody.core.data.repository.TokenManagerImpl
import com.makeus.mody.core.domain.analytics.AnalyticsLogger
import com.makeus.mody.core.domain.repository.AuthRepository
import com.makeus.mody.core.domain.error.ErrorReporter
import com.makeus.mody.core.domain.repository.ChallengeRepository
import com.makeus.mody.core.domain.repository.HealthRepository
import com.makeus.mody.core.domain.repository.FeedRepository
import com.makeus.mody.core.domain.repository.GroupRepository
import com.makeus.mody.core.domain.repository.ImageShareRepository
import com.makeus.mody.core.domain.repository.ImageUploadRepository
import com.makeus.mody.core.domain.repository.MyPageRepository
import com.makeus.mody.core.domain.repository.NoticeRepository
import com.makeus.mody.core.domain.repository.NotificationRepository
import com.makeus.mody.core.domain.repository.OnboardingRepository
import com.makeus.mody.core.domain.repository.PushTokenRepository
import com.makeus.mody.core.domain.repository.RecordRepository
import com.makeus.mody.core.domain.repository.RemoteConfigRepository
import com.makeus.mody.core.domain.repository.SessionRepository
import com.makeus.mody.core.network.interceptor.TokenManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * :core:data 바인딩 모듈.
 * Repository 구현체 추가되면 여기 @Binds 로 인터페이스에 연결.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindTokenManager(impl: TokenManagerImpl): TokenManager

    @Binds
    @Singleton
    abstract fun bindSessionRepository(impl: SessionRepositoryImpl): SessionRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindOnboardingRepository(impl: OnboardingRepositoryImpl): OnboardingRepository

    @Binds
    @Singleton
    abstract fun bindGroupRepository(impl: GroupRepositoryImpl): GroupRepository

    @Binds
    @Singleton
    abstract fun bindRecordRepository(impl: RecordRepositoryImpl): RecordRepository

    @Binds
    @Singleton
    abstract fun bindFeedRepository(impl: FeedRepositoryImpl): FeedRepository

    @Binds
    @Singleton
    abstract fun bindChallengeRepository(impl: ChallengeRepositoryImpl): ChallengeRepository

    @Binds
    @Singleton
    abstract fun bindHealthRepository(impl: HealthRepositoryImpl): HealthRepository

    @Binds
    @Singleton
    abstract fun bindRemoteConfigRepository(impl: RemoteConfigRepositoryImpl): RemoteConfigRepository

    @Binds
    @Singleton
    abstract fun bindPushTokenRepository(impl: PushTokenRepositoryImpl): PushTokenRepository

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(impl: NotificationRepositoryImpl): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindMyPageRepository(impl: MyPageRepositoryImpl): MyPageRepository

    @Binds
    @Singleton
    abstract fun bindNoticeRepository(impl: NoticeRepositoryImpl): NoticeRepository

    @Binds
    @Singleton
    abstract fun bindImageUploadRepository(impl: ImageUploadRepositoryImpl): ImageUploadRepository

    @Binds
    @Singleton
    abstract fun bindImageShareRepository(impl: ImageShareRepositoryImpl): ImageShareRepository

    @Binds
    @Singleton
    abstract fun bindErrorReporter(impl: CrashlyticsErrorReporter): ErrorReporter

    @Binds
    @Singleton
    abstract fun bindAnalyticsLogger(impl: FirebaseAnalyticsLogger): AnalyticsLogger
}
