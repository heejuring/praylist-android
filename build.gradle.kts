/*
 * 파일 목적: 루트 빌드 스크립트. 각 모듈이 쓸 플러그인을 "선언만"(apply false) 하고,
 * 모든 모듈에 공통으로 적용할 코드 검사(ktlint · detekt)를 설정한다.
 *
 * 버전은 gradle/libs.versions.toml(버전 카탈로그)에 한 번만 적고 여기서는 libs.plugins.* 로 참조한다.
 *
 * AGP 9 주의(ADR-0002 참조):
 *  - AGP 9부터 Kotlin 지원이 내장(built-in Kotlin)되어 org.jetbrains.kotlin.android 플러그인을
 *    적용하면 안 된다. 단, Compose 컴파일러 플러그인(org.jetbrains.kotlin.plugin.compose)은 여전히
 *    Kotlin 버전과 짝을 맞춰 적용해야 한다(없으면 "Compose Compiler Gradle plugin is required" 오류).
 */
import io.gitlab.arturbosch.detekt.Detekt

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint) apply false
}

// ---- 코드 검사: 모든 모듈에 동일 규칙 적용 --------------------------------------------------
// detekt 1.23.x는 Kotlin 2.0.21로 빌드되어 있어 프로젝트의 최신 Kotlin과 같은 클래스패스에서 실패한다.
// detekt 전용 설정(classpath)에서만 Kotlin을 2.0.21로 고정한다(서버 저장소와 같은 조치).
allprojects {
    configurations.matching { it.name == "detekt" }.all {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin") {
                useVersion("2.0.21")
            }
        }
    }
}

subprojects {
    apply(plugin = "io.gitlab.arturbosch.detekt")
    apply(plugin = "org.jlleitschuh.gradle.ktlint")

    detekt {
        // 기획서 08 "모든 public 심볼 KDoc 필수" 규칙은 config/detekt/detekt.yml 에 있다.
        config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
        buildUponDefaultConfig = true
        source.setFrom(files("src/main/kotlin"))
    }

    tasks.withType<Detekt>().configureEach {
        jvmTarget = "17"
        reports {
            html.required.set(true)
            sarif.required.set(true)
        }
    }

    configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        android.set(true)
        filter {
            exclude { it.file.path.contains("/build/") }
        }
    }
}
