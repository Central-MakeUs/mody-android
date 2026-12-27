package com.makeus.mody.core.network.interceptor

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/** 서버 로그에서 요청을 보낸 앱 버전을 가려낼 수 있게 플랫폼·버전을 싣는다. */
@Singleton
class ClientInfoInterceptor @Inject constructor(
    @ApplicationContext context: Context,
) : Interceptor {

    private val appVersion: String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    override fun intercept(chain: Interceptor.Chain): Response =
        chain.proceed(
            chain.request().newBuilder()
                .header("X-Platform", "android")
                .header("X-App-Version", appVersion)
                .build(),
        )
}
