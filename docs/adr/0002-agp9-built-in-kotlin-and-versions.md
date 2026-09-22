# ADR-0002: AGP 9 내장 Kotlin과 버전 정책

- 상태: 채택 (2026-09-22)
- 관련: build.gradle.kts, gradle/libs.versions.toml

## 배경

착수일 기준 Android Gradle Plugin 안정판은 9.4.1이다. AGP 9부터 Kotlin 지원이 플러그인에 내장되어
`org.jetbrains.kotlin.android` 플러그인을 적용하면 오류가 난다. 반면 Compose 컴파일러 플러그인
(`org.jetbrains.kotlin.plugin.compose`)은 AGP 9에서도 여전히 필요하며, 이를 빼면 "Compose Compiler Gradle plugin is required" 오류가 난다.
(착수 당일 공식 문서 요약을 잘못 읽어 한 번 빠뜨렸다가 빌드 오류로 확인했다.)

## 결정

- AGP **9.4.1**, Gradle **9.7.1**(서버와 동일), JDK 21로 빌드하되 바이트코드 타깃은 **17**(Android 권장).
- Kotlin **2.3.21**: Compose 컴파일러 플러그인 버전이 곧 Kotlin 버전이므로 명시한다. 서버 저장소와 동일 버전으로 통일.
- Compose는 BOM(`androidx.compose:compose-bom`)으로 묶음 버전을 관리한다. 개별 Compose 라이브러리 버전은 적지 않는다.
- 애노테이션 처리는 **KSP만** 쓴다(kapt는 내장 Kotlin과 호환되지 않는다).
- 모든 버전은 `gradle/libs.versions.toml` 에만 적는다. 업그레이드는 스프린트 시작일에만 한다.
- 정적 분석 detekt 1.23.8은 Kotlin 2.0.21로 빌드되어 있어, detekt 전용 classpath에서만 Kotlin을 2.0.21로 고정한다
  (루트 build.gradle.kts). 프로젝트 컴파일에는 영향이 없다.

## 결과

Android Studio의 새 프로젝트 마법사를 쓰지 않고 빌드 파일을 직접 작성했다. 모든 의존성에 "왜 필요한지" 주석이 있다.
라이브러리는 실제로 쓰는 스프린트에 추가한다(Room · Retrofit · Coil 등은 Sprint 1~2).
