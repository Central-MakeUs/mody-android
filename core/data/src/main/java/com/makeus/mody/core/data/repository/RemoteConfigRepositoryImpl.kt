package com.makeus.mody.core.data.repository

import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import com.google.firebase.Firebase
import com.makeus.mody.core.model.RemoteNotice
import com.makeus.mody.core.model.SplashGate
import com.makeus.mody.core.model.UpdateNotice
import com.makeus.mody.core.domain.repository.RemoteConfigRepository
import org.json.JSONObject
import java.net.URI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class RemoteConfigRepositoryImpl @Inject constructor() : RemoteConfigRepository {

    private val remoteConfig: FirebaseRemoteConfig = Firebase.remoteConfig.apply {
        setConfigSettingsAsync(
            remoteConfigSettings { minimumFetchIntervalInSeconds = MIN_FETCH_INTERVAL },
        )
        // 원격값 없거나 fetch 전 기본값 — 심사 안전 방향(게이트 미발동).
        setDefaultsAsync(
            mapOf(
                KEY_GUEST_LOGIN to false,
                KEY_FORCE_UPDATE to false,
                KEY_MIN_SUPPORTED_VERSION to "",
                KEY_PLAY_STORE_URL to "",
                KEY_NOTICE to "",
                KEY_UPDATE_NOTICE to "",
                // 빈 값 = 히든 로그인 비활성. 콘솔에 값이 있어야만 열린다.
                KEY_REVIEW_LOGIN_PASSWORD to "",
                KEY_PRIVACY_POLICY_URL to DEFAULT_PRIVACY_POLICY_URL,
                KEY_TERMS_OF_SERVICE_URL to DEFAULT_TERMS_OF_SERVICE_URL,
            ),
        )
    }

    // 히든 로그인은 fetch 전엔 하드코딩 차단(false) — 원격/캐시값은 refresh 이후에만 반영.
    private val _guestLoginEnabled = MutableStateFlow(false)
    override val guestLoginEnabled: StateFlow<Boolean> = _guestLoginEnabled.asStateFlow()

    override suspend fun refresh() {
        try {
            suspendCancellableCoroutine { cont ->
                remoteConfig.fetchAndActivate()
                    .addOnCompleteListener { task -> cont.resume(task.isSuccessful) }
            }
        } finally {
            // 성공/실패/타임아웃 취소 모두 현재 활성값(캐시·기본값)으로 상태 갱신.
            _guestLoginEnabled.value = remoteConfig.getBoolean(KEY_GUEST_LOGIN)
        }
    }

    // 원격 미설정·fetch 실패면 기본값인 빈 문자열이 나오고, 호출 측이 이를 "비활성"으로 다룬다.
    override fun reviewLoginPassword(): String = remoteConfig.getString(KEY_REVIEW_LOGIN_PASSWORD)

    // 약관 URL 은 플래그와 달리 fetch 전에도 기본값(setDefaultsAsync)이 즉시 반환되므로
    // refresh 없이 바로 사용 가능. 콘솔에 값이 있으면 그 값이, 없으면 GitHub Pages 기본값이 나온다.
    override fun privacyPolicyUrl(): String =
        sanitizeLegalUrl(remoteConfig.getString(KEY_PRIVACY_POLICY_URL), DEFAULT_PRIVACY_POLICY_URL)

    override fun termsOfServiceUrl(): String =
        sanitizeLegalUrl(remoteConfig.getString(KEY_TERMS_OF_SERVICE_URL), DEFAULT_TERMS_OF_SERVICE_URL)

    /**
     * 원격 설정 URL 방어. 콘솔 값이 변조/오설정돼도 JS 활성 WebView 에 임의 페이지가
     * 로드되지 않도록, HTTPS 이면서 약관 호스트 허용목록에 든 값만 사용하고 나머지는 기본값으로 폴백.
     */
    private fun sanitizeLegalUrl(raw: String, default: String): String {
        if (raw.isBlank()) return default
        return runCatching {
            val uri = URI(raw)
            val host = uri.host?.lowercase()
            if (uri.scheme.equals("https", ignoreCase = true) && host in LEGAL_URL_ALLOWED_HOSTS) {
                raw
            } else {
                default
            }
        }.getOrDefault(default)
    }

    override fun splashGate(): SplashGate = SplashGate(
        forceUpdate = remoteConfig.getBoolean(KEY_FORCE_UPDATE),
        minimumSupportedVersion = remoteConfig.getString(KEY_MIN_SUPPORTED_VERSION).ifBlank { null },
        playStoreUrl = remoteConfig.getString(KEY_PLAY_STORE_URL).ifBlank { null },
        notice = parseNotice(remoteConfig.getString(KEY_NOTICE)),
        updateNotice = parseUpdateNotice(remoteConfig.getString(KEY_UPDATE_NOTICE)),
    )

    /**
     * update_notice JSON → [UpdateNotice]. 공지와 같은 키 이름({"title","contents"})을 쓴다.
     * 비었거나 파싱 실패면 null(앱 기본 문구). 강제 업데이트는 문구가 틀려도 떠야 하므로 실패를 막지 않는다.
     */
    private fun parseUpdateNotice(raw: String): UpdateNotice? {
        if (raw.isBlank()) return null
        return runCatching {
            val json = JSONObject(raw)
            val title = json.text("title")
            val message = json.text("contents") ?: json.text("message")
            if (title == null && message == null) null else UpdateNotice(title = title, message = message)
        }.getOrNull()
    }

    /**
     * 문자열 필드만, 비어 있지 않을 때만. optString 은 JSON null 을 "null" 문자열로 돌려줘
     * `{"title":null}` 이 화면에 "null" 로 찍힌다.
     */
    private fun JSONObject.text(key: String): String? = (opt(key) as? String)?.takeIf { it.isNotBlank() }

    /**
     * notice_flag JSON → [RemoteNotice]. 비었거나 파싱 실패면 공지 없음(null).
     * iOS 정의 스키마: {"title","contents","skipPossible"} — 혹시 모를 변형(message)도 수용.
     */
    private fun parseNotice(raw: String): RemoteNotice? {
        if (raw.isBlank()) return null
        return runCatching {
            val json = JSONObject(raw)
            val title = json.text("title")
            val message = json.text("contents") ?: json.text("message")
            if (title == null && message == null) return null
            RemoteNotice(
                title = title ?: "공지사항",
                message = message.orEmpty(),
                skipPossible = json.optBoolean("skipPossible", true),
            )
        }.getOrNull()
    }

    private companion object {
        /** 심사용 히든 로그인 허용 — 심사 기간에만 콘솔에서 true 게시. */
        const val KEY_GUEST_LOGIN = "guest_login_flag"

        /** 심사용 히든 로그인 비밀번호. 콘솔 미설정 시 빈 문자열 → 히든 로그인 차단. */
        const val KEY_REVIEW_LOGIN_PASSWORD = "review_login_password"

        const val KEY_FORCE_UPDATE = "force_update_flag"
        const val KEY_MIN_SUPPORTED_VERSION = "minimum_supported_version"
        /**
         * 안드로이드 스토어 이동 URL.
         *
         * iOS 는 같은 콘솔의 `app_store_url`(앱스토어 링크)을 읽는다. 한 키를 같이 쓰면
         * 한쪽 플랫폼이 반드시 남의 스토어로 간다 — 실제로 안드로이드가 `app_store_url`
         * 기본값(애플 링크)을 받고 있었다. 플랫폼별로 키를 나눈다.
         */
        const val KEY_PLAY_STORE_URL = "play_store_url"
        const val KEY_NOTICE = "notice_flag"

        /** 업데이트 모달 문구. 안드로이드가 추가한 키(iOS 미사용) — 기존 키는 rename 하지 않는다. */
        const val KEY_UPDATE_NOTICE = "update_notice"

        /** 약관 상세 웹 URL. 콘솔 미설정 시 아래 기본값(GitHub Pages) 사용. */
        const val KEY_PRIVACY_POLICY_URL = "privacy_policy_url"
        const val KEY_TERMS_OF_SERVICE_URL = "terms_of_service_url"

        // 조직 GitHub Pages 게시본. 문구 수정은 mody-legal repo HTML 만 고치면 되고 앱 재배포 불필요.
        const val DEFAULT_PRIVACY_POLICY_URL = "https://central-makeus.github.io/mody-legal/privacy.html"
        const val DEFAULT_TERMS_OF_SERVICE_URL = "https://central-makeus.github.io/mody-legal/terms.html"

        // 약관 URL 로 허용하는 호스트. RC 값이 이 밖이면 기본값으로 폴백.
        val LEGAL_URL_ALLOWED_HOSTS = setOf("central-makeus.github.io")

        // 개발 단계: 매 실행 즉시 fetch 로 플래그 토글 확인 용이. 배포 시 3600 등으로 상향 권장.
        const val MIN_FETCH_INTERVAL = 0L
    }
}
