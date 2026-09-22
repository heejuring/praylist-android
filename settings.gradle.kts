/*
 * 파일 목적: Gradle 루트 설정. 플러그인·라이브러리를 받아올 저장소와 포함할 모듈을 정한다.
 *
 * 모듈 구성(기획서 07 "아키텍처" 행):
 *  - :app     — 지금은 단일 모듈. Sprint 1에서 domain / data 모듈로 나눌 때 여기 include를 추가한다.
 *    처음부터 3모듈로 나누면 학습 초기에 부담이 커서, 패키지로 먼저 나누고 모듈 분리는 뒤로 미룬다.
 */
pluginManagement {
    repositories {
        google {
            // google() 저장소에서 안드로이드 관련 그룹만 찾도록 좁혀 의존성 해석 속도를 높인다.
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // 모듈별 build.gradle.kts에 repositories를 따로 적는 것을 금지해 저장소 설정을 한곳에 모은다.
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "praylist-android"
include(":app")
