/*
 * 파일 목적: :app 모듈의 빌드 정의. SDK 버전, 빌드 타입, 의존성이 여기 있다.
 * 버전 숫자는 gradle/libs.versions.toml 에서만 바꾼다.
 */
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler) // Compose 컴파일러. Kotlin 버전(libs.versions.kotlin)과 반드시 동일해야 한다.
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.room)
}

// FCM 푸시: Firebase 콘솔에서 받은 app/google-services.json(Git 제외)이 있을 때만 플러그인을 적용한다.
// 파일이 없으면(CI·푸시 미설정) Firebase 가 초기화되지 않고, 앱은 앱 안의 알림 화면만으로 동작한다(PushTokenRegistrar.available 참고).
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

// 로그인 키와 서버 주소는 local.properties(Git 제외)에서 읽는다. 파일이나 키가 없으면(CI) 빈 값으로 빌드만 된다.
// 키 이름: google.webClientId, api.baseUrl, privacy.url, support.email
val localProperties =
    Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) file.inputStream().use(::load)
    }

// 키가 없거나 값이 비어 있으면(local.properties 에 "api.baseUrl=" 처럼 빈 줄만 있는 경우) 기본값을 쓴다.
// 빈 문자열을 그대로 넘기면 Retrofit 이 "URL scheme 이 없다"며 앱 시작 시 죽는다(에뮬레이터 테스트에서 발견).
fun localProperty(key: String, default: String = ""): String = localProperties.getProperty(key)?.takeIf { it.isNotBlank() } ?: default

// 릴리스 서명 정보는 keystore.properties(Git 제외)에서 읽는다. 파일이 없으면(CI) 서명 없이 빌드만 된다(Sprint 6).
// 키 이름: storeFile, storePassword, keyAlias, keyPassword
val keystoreFile = rootProject.file("keystore.properties")
val keystoreProperties =
    Properties().apply {
        if (keystoreFile.exists()) keystoreFile.inputStream().use(::load)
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
        versionCode = 2
        versionName = "0.1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 구글 웹 클라이언트 ID는 비밀이 아닌 공개 식별자다(APK 안에 들어가는 것이 정상). 서버 application.yml 의 값과 같아야 한다.
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${localProperty("google.webClientId")}\"")
        // 마이 화면의 개인정보처리방침 주소·문의 메일(Sprint 6 에 정한다). 비어 있으면 그 줄을 숨긴다.
        buildConfigField("String", "PRIVACY_POLICY_URL", "\"${localProperty("privacy.url")}\"")
        buildConfigField("String", "SUPPORT_EMAIL", "\"${localProperty("support.email")}\"")
    }

    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8 코드 축소·난독화. 릴리스 크기와 리버스 엔지니어링 난도에 영향.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // 운영 서버 주소(Sprint 6 에 도메인을 정하면 바꾼다). 릴리스는 HTTPS 만 허용한다.
            buildConfigField("String", "API_BASE_URL", "\"${localProperty("api.releaseBaseUrl", "https://praylist.jindocard.com/")}\"")
            manifestPlaceholders["usesCleartextTraffic"] = "false"
            if (keystoreFile.exists()) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            // 디버그 빌드는 패키지명을 다르게 해 같은 폰에 스토어 버전과 나란히 설치할 수 있게 한다.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // 기본값은 USB로 연결한 폰에서 `adb reverse tcp:8080 tcp:8080` 후 PC의 로컬 서버에 붙는 주소.
            // 같은 와이파이의 PC IP(예: http://192.168.0.10:8080/)를 local.properties 의 api.baseUrl 에 적어도 된다.
            buildConfigField("String", "API_BASE_URL", "\"${localProperty("api.baseUrl", "http://localhost:8080/")}\"")
            // 로컬 서버는 HTTPS가 아니므로 디버그 빌드에서만 평문 HTTP를 허용한다.
            manifestPlaceholders["usesCleartextTraffic"] = "true"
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
        // BuildConfig 클래스 생성(서버 주소·로그인 키 같은 빌드별 상수).
        buildConfig = true
    }

    testOptions {
        unitTests {
            // Compose Preview·리소스 접근이 필요한 단위 테스트를 위해.
            isIncludeAndroidResources = true
            // android.util.Log 같은 프레임워크 호출이 JVM 단위 테스트에서 예외 대신 기본값을 돌려주게 한다.
            isReturnDefaultValues = true
            // JUnit 5(Jupiter)로 단위 테스트를 돌린다. 기본은 JUnit 4라 이 설정이 없으면 테스트가 발견되지 않는다.
            all { it.useJUnitPlatform() }
        }
    }

    room {
        // DB 스키마 버전별 JSON. 저장소에 넣어 두고, 스키마를 바꿀 때 이전 버전과 비교해 migration 을 쓴다.
        schemaDirectory("$projectDir/schemas")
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
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling) // @Preview는 디버그 빌드에서만 필요

    // ---- DI (Hilt) ----
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // ---- 비동기 ----
    implementation(libs.kotlinx.coroutines.android)

    // ---- 로그인 (구글 Credential Manager) ----
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    // ---- 서버 통신 · 저장 ----
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // ---- 홈 화면 위젯 (Glance) ----
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    // ---- 사진 · 영상 ----
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.video)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)

    // ---- 푸시 (FCM) ----
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    // ---- 단위 테스트 (JVM) ----
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockwebserver)

    // ---- UI 테스트 (기기/에뮬레이터) ----
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
