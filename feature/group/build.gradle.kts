plugins {
    alias(libs.plugins.mody.android.feature)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.makeus.mody.feature.group"
    buildFeatures { buildConfig = true }

    // 카카오 콘솔 메시지 템플릿 id. 초대 카드의 문구·이미지·버튼 링크는 전부 콘솔에 있고
    // 앱은 이 id 와 치환 인자(code·groupName)만 넘긴다 — KakaoInviteSharer 주석 참고.
    buildTypes {
        debug {
            buildConfigField("long", "KAKAO_SHARE_TEMPLATE_ID", "135810L") // 모디 DEV
        }
        release {
            buildConfigField("long", "KAKAO_SHARE_TEMPLATE_ID", "135811L") // 모디 PROD
        }
    }

    testOptions.unitTests {
        // 스크린샷 테스트(Robolectric)가 폰트·drawable 리소스를 읽는다.
        isIncludeAndroidResources = true
        // ViewModel 테스트에서 android.util.Log 가 "not mocked" 로 죽지 않게.
        isReturnDefaultValues = true
        all {
            // 그룹 관리 화면 스크린샷을 build/outputs/roborazzi 에 PNG 로 남긴다(비교 아닌 기록).
            it.systemProperty("roborazzi.test.record", "true")
        }
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.kakao.share)
    implementation(libs.lottie.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation(libs.androidx.ui.test.manifest)
}
