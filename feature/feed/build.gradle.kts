plugins {
    alias(libs.plugins.mody.android.feature)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.makeus.mody.feature.feed"

    testOptions.unitTests {
        // 스크린샷 테스트(Robolectric)가 폰트·drawable 리소스를 읽는다.
        isIncludeAndroidResources = true
        all {
            // 그룹 선택 시트 스크린샷을 build/outputs/roborazzi 에 PNG 로 남긴다(비교 아닌 기록).
            it.systemProperty("roborazzi.test.record", "true")
        }
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation(libs.androidx.ui.test.manifest)
}
