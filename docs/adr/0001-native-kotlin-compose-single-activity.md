# ADR-0001: Kotlin 네이티브 + Jetpack Compose + 단일 액티비티

- 상태: 채택 (2026-09-11)
- 관련: 기획서 07 "앱 스택"

## 배경

프레이리스트 앱은 안드로이드 취업 포트폴리오다. 초안에서는 React 기반 크로스플랫폼(PWA → Capacitor → Expo)을
검토했지만, 안드로이드 채용 공고 대부분이 Kotlin·Compose 경험을 요구한다.

## 결정

- 언어 Kotlin, UI는 XML 레이아웃 대신 **Jetpack Compose + Material 3**.
- **단일 액티비티(MainActivity)** + Navigation Compose로 화면 전환. 액티비티를 화면마다 만들지 않는다.
- 아키텍처 MVVM + Clean(UI → ViewModel → UseCase → Repository). Sprint 0은 단일 모듈(:app)에 패키지로만 나누고,
  Sprint 1에서 domain / data 모듈 분리를 결정한다.
- 의존성 주입 Hilt, 애노테이션 처리 KSP(kapt 금지).
- iOS는 v2. 그때 Kotlin Multiplatform으로 domain/data를 공유할 수 있도록 Android 의존성을 UI 계층에 가둔다.

## 대안과 기각 이유

| 대안 | 기각 이유 |
|---|---|
| React Native + Expo | 두 스토어 동시 출시엔 유리하나 안드로이드 네이티브 역량을 보여줄 수 없음 |
| XML 레이아웃 + Fragment | 신규 프로젝트에 권장되지 않음. Compose가 현재 표준 |
| 처음부터 멀티모듈 | 학습 초기 부담. 패키지 경계를 먼저 지키고 필요할 때 모듈로 승격 |

## 결과

- 장점: 채용 시장 표준 스택, 서버와 같은 언어, Compose Preview로 기기 없이 UI 확인.
- 비용: 학습 스프린트 2주 필요. iOS 부재.
