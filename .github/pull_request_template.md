## 무엇을

<!-- 이 PR이 바꾸는 것을 한두 문장으로 -->

## 왜

<!-- 기획서 화면 번호(예: S2 홈, S4 상세)와 이슈 번호 -->

Closes #

## 어떻게 확인했나

- [ ] `./gradlew ktlintCheck detekt testDebugUnitTest` 통과
- [ ] 실기기에서 실행 (기종 / Android 버전: )
- [ ] 피그마 화면과 대조 (색 · 서체 · 여백)
- [ ] 빈 상태 · 로딩 · 에러 · 오프라인 확인 (해당 시)

## 코드 규칙 체크 (기획서 08)

- [ ] 새 public 클래스·함수·프로퍼티에 KDoc이 있다
- [ ] 파일 상단에 "이 파일이 왜 존재하는지" 주석이 있다
- [ ] 화면 Composable에 `@Preview`가 있다
- [ ] 아이콘·이미지에 `contentDescription` (장식용이면 null과 그 이유)
- [ ] 문자열은 `strings.xml`, 색은 `Color.kt` 에서만 가져왔다
- [ ] 설계 결정이 있었다면 `docs/adr/`에 기록했다

## 스크린샷

<!-- 실기기 캡처 -->
