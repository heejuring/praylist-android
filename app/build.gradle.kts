/*
 * 파일 목적: :app 모듈의 빌드 정의. SDK 버전, 빌드 타입, 의존성이 여기 있다.
 * 버전 숫자는 gradle/libs.versions.toml 에서만 바꾼다.
 */
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler) // Compose 컴파일러. Kotlin 버전(libs.versions.kotlin)과 반드시 동일해야 한다.
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.praylist.android"
    // 설치된 SDK 플랫폼(android-37.0)과 맞춘다. targetSdk는 Play 스토어 요구 API 레벨을 충족해야 한다(기획서 10).
    compileSdk = 37

    defaultConfig {
        applicationId = "com.praylist.android"
        // Android 8.0 이상. 어댑티브 아이콘·알림 채널이 26부터 지원되고 사용자 99%를 커버한다(기획서 07).
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // R8 코드 축소·난독화. 릴리스 크기와 리버스 엔지니어링 난도에 영향.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // 서명 설정은 Sprint 6(스토어 준비)에서 CI 시크릿 기반으로 추가한다. 로컬에는 키를 두지 않는다.
        }
        debug {
            // 디버그 빌드는 패키지명을 다르게 해 같은 폰에 스토어 버전과 나란히 설치할 수 있게 한다.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // AGP 9 내장 Kotlin의 컴파일러 옵션. (org.jetbrains.kotlin.android 플러그인은 적용하지 않는다)
    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            // 명시적 API 모드는 켜지 않는다. 대신 detekt의 Undocumented* 규칙으로 public 심볼 문서화를 강제한다.
        }
    }

    buildFeatures {
        // Compose 사용 선언. 컴파일러 플러그인은 plugins 블록의 compose.compiler가 담당한다.
        compose = true
        // BuildConfig 클래스 생성(서버 URL 등 빌드별 상수를 넣기 위해 Sprint 1부터 사용).
        buildConfig = true
    }

    testOptions {
        unitTests {
            // Compose Preview·리소스 접근이 필요한 단위 테스트를 위해.
            isIncludeAndroidResources = true
            // JUnit 5(Jupiter)로 단위 테스트를 돌린다. 기본은 JUnit 4라 이 설정이 없으면 테스트가 발견되지 않는다.
            all { it.useJUnitPlatform() }
        }
    }

    packaging {
        resources {
            // 여러 라이브러리가 같은 라이선스 파일을 포함해 충돌하는 것을 막는다.
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/LICENSE*"
        }
    }
}

dependencies {
    // ---- AndroidX · Compose ----
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling) // @Preview는 디버그 빌드에서만 필요

    // ---- DI (Hilt) ----
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // ---- 비동기 ----
    implementation(libs.kotlinx.coroutines.android)

    // ---- 단위 테스트 (JVM) ----
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)

    // ---- UI 테스트 (기기/에뮬레이터) ----
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
