# praylist-android

기도제목 기록·공유 앱 **프레이리스트(Praylist)** 의 안드로이드 앱입니다.
Kotlin · Jetpack Compose · Material 3 · Hilt. 서버 저장소는 [praylist-server](https://github.com/heejuring/praylist-server) 입니다.

> 기획서(피그마): https://www.figma.com/design/1I3QmfCbmJYqQJKZqBQEVX — 화면 11종(S1~S11)
> 설계 결정 기록: [docs/adr](docs/adr)

## 구조 한눈에

```
ui/        화면(Composable) + ViewModel        ← 기획서 화면 번호(S2 home, S4 detail ...)와 패키지명을 맞춘다
domain/    UseCase · 모델 (Android 의존성 없음)  ← Sprint 1
data/      Repository · Retrofit API · Room     ← Sprint 1
core/      날짜 계산 등 순수 유틸               ← PrayerDays
ui/theme/  피그마 컬러·타이포·모서리 토큰
```

단방향 데이터 흐름: 화면은 `UiState`를 그리고 이벤트(`onXxx`)만 올린다. 상태 변경은 ViewModel이 한다.

## 실행

필요한 것: Android Studio 2026.1+, JDK 21(Studio에 포함), USB 디버깅을 켠 안드로이드 폰(또는 에뮬레이터).

1. Android Studio → **Open** → 이 폴더 선택. Gradle 동기화가 끝날 때까지 기다린다(처음 5~10분).
2. 폰을 USB로 연결하고 상단 기기 목록에서 선택 → ▶ Run.
3. 아이보리 배경에 "프레이리스트"가 보이면 성공.

명령줄:

```bash
./gradlew assembleDebug                      # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug                       # 연결된 폰에 설치
./gradlew ktlintCheck detekt testDebugUnitTest   # CI와 같은 검사
./gradlew ktlintFormat                       # 서식 자동 수정
```

## 코드 규칙 (요약 — 전체는 기획서 08)

이 프로젝트는 포트폴리오이므로 **상세 주석이 머지 조건**입니다. detekt가 CI에서 강제합니다.

1. 모든 `public` 클래스·함수·프로퍼티에 KDoc. 역할 · `@param` · `@return`.
2. 파일 상단에 "이 파일이 왜 존재하는지" 한 단락 + 관련 기획서 화면/섹션 번호.
3. 복잡한 분기·날짜 계산·권한 처리에는 **왜** 그렇게 했는지 인라인 주석.
4. 화면 Composable은 `@Preview` 필수. 상태(State)와 이벤트(onXxx)를 매개변수로 분리.
5. 문자열은 `strings.xml`, 색은 `ui/theme/Color.kt` 에서만. 하드코딩 금지.
6. 아이콘·이미지에 `contentDescription`. 장식용이면 `null`과 그 이유를 주석으로.
7. `TODO`/`FIXME`는 이슈 번호와 함께: `// TODO(#12): ...`
8. 설계 결정은 `docs/adr/` 에 남깁니다.

## 릴리스 · 스토어

서명·AAB 빌드·Play Console 등록 순서는 [docs/release.md](docs/release.md), 스토어 문안과 데이터 보안 설문 답안은 [docs/store-listing.md](docs/store-listing.md) 에 있다.
`keystore.properties`·`local.properties`·`app/google-services.json` 은 Git 에 넣지 않는다(각 파일의 키 이름은 `app/build.gradle.kts` 상단 주석 참조).

## 브랜치

`main`(배포) ← `dev`(통합) ← `feature/이슈번호-설명`. PR 템플릿의 체크리스트를 채운 뒤 머지합니다.
