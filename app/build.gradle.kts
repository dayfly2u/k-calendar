import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// release 서명 정보(업로드 키 위치·비밀번호)는 커밋하지 않는 local.properties에서만 읽는다 — local.properties.example 참고.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val uploadStoreFile: String? = localProperties.getProperty("UPLOAD_STORE_FILE")?.takeIf { it.isNotBlank() }

android {
    namespace = "com.khomenote"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.khomenote"
        minSdk = 26
        targetSdk = 36
        versionCode = 11
        versionName = "1.0.0"
    }

    // store = Google Play용(새 패키지, 아침 메일 없음), mine = 내 폰용(지금 패키지 그대로, 아침 메일 있음).
    // ⚠️ mine은 내 폰에 debug(이 PC의 ~/.android/debug.keystore)로만 빌드해서 깐다 — 서명이 다른 빌드를 덮어 깔 수 없고,
    //    그걸 풀려고 앱을 지우면 실데이터가 사라진다. 설치: assembleMineDebug → app/build/outputs/apk/mine/debug/app-mine-debug.apk
    flavorDimensions += "dist"
    productFlavors {
        create("store") {
            dimension = "dist"
            applicationId = "com.dayfly2u.kcalendar"
        }
        create("mine") {
            dimension = "dist"
            applicationId = "com.khomenote"
        }
    }

    signingConfigs {
        if (uploadStoreFile != null) {
            create("upload") {
                storeFile = file(uploadStoreFile)
                storePassword = localProperties.getProperty("UPLOAD_STORE_PASSWORD")
                keyAlias = localProperties.getProperty("UPLOAD_KEY_ALIAS")
                keyPassword = localProperties.getProperty("UPLOAD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // 업로드 키가 local.properties에 없으면 서명 없이 빌드된다(빌드 자체는 깨지지 않게).
            if (uploadStoreFile != null) signingConfig = signingConfigs.getByName("upload")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // 한국어(values-ko)·영어(values, 기본) — Android 13+ "앱별 언어" 메뉴용 locale 목록을 리소스에서 자동으로 만든다.
    androidResources {
        generateLocaleConfig = true
    }

    // 화면 문구 함수 테스트는 strings.xml을 읽어야 해서 Robolectric으로 돌린다(앱에는 안 들어감).
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.core)
    debugImplementation(libs.androidx.ui.tooling)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.korean.lunar.calendar)
    // 아침 요약 메일(mine 빌드 전용): Google 로그인(gmail.send) + Gmail API 호출 — store 빌드에는 넣지 않는다.
    "mineImplementation"(libs.play.services.auth)
    "mineImplementation"(libs.okhttp)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
