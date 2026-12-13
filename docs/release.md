# 릴리스 절차 (Sprint 6)

> 이 문서는 "스토어에 올릴 수 있는 서명된 빌드"를 만들고 Play Console 에 등록하는 순서다. 코드 변경은 끝났고, 아래 항목은 **계정·키·도메인이 필요해 사용자가 직접** 한다.

## 0. 준비물 (한 번만)

| 항목 | 어디서 | 넣는 곳 |
|---|---|---|
| 프레이리스트 전용 Google Cloud 프로젝트 + OAuth 클라이언트 2개 | console.cloud.google.com → API 및 서비스 → 사용자 인증 정보 | 웹 클라이언트 ID → `local.properties` `google.webClientId` + 서버 `.env` `GOOGLE_CLIENT_ID`. Android 클라이언트는 패키지 `com.praylist.android`(릴리스)와 `com.praylist.android.debug`(디버그) 각각 SHA-1 등록 |
| Firebase 프로젝트 | console.firebase.google.com (위 Google Cloud 프로젝트에 붙이기) | `app/google-services.json`(Git 제외) + 서비스 계정 키 → 서버 `deploy/secrets/fcm-service-account.json` |
| 업로드 키스토어 | 아래 1번 | `keystore.properties`(Git 제외) |
| 도메인 + Oracle VM | 서버 README "운영 배포" | `local.properties` `api.releaseBaseUrl=https://<도메인>/`, `privacy.url=https://<도메인>/privacy`, `support.email` |
| Cloudflare R2 버킷 2개(media·backup) | dash.cloudflare.com | 서버 `.env` `R2_*` |

## 1. 업로드 키 만들기

```bash
keytool -genkeypair -v -keystore praylist-upload.jks -alias praylist -keyalg RSA -keysize 2048 -validity 10000
```

- `praylist-upload.jks` 는 저장소 **밖**(예: `C:\Users\asus\praylist\signing\`)에 두고 백업한다. 잃으면 같은 앱으로 업데이트할 수 없다(Play 앱 서명을 쓰면 Google 에 재설정 요청은 가능).
- 저장소 루트에 `keystore.properties` 를 만든다(Git 제외):

```properties
storeFile=C:/Users/asus/praylist/signing/praylist-upload.jks
storePassword=...
keyAlias=praylist
keyPassword=...
```

## 2. 릴리스 빌드

```bash
./gradlew bundleRelease     # Play 업로드용 AAB: app/build/outputs/bundle/release/app-release.aab
./gradlew assembleRelease   # 직접 설치해 볼 서명 APK: app/build/outputs/apk/release/app-release.apk
```

- R8 축소·난독화가 켜져 있다. 크래시 줄 번호 복원용 `app/build/outputs/mapping/release/mapping.txt` 를 버전마다 보관한다.
- 릴리스는 HTTPS 만 허용한다(`usesCleartextTraffic=false`). 서버 도메인에 인증서가 붙어 있어야 로그인이 된다.
- 버전 올리기: `app/build.gradle.kts` 의 `versionCode`(정수, 매번 +1) 와 `versionName`.

## 3. 릴리스 전 점검표

- [ ] 릴리스 APK 로 Google 로그인 → 기도제목 작성 → 사진 첨부 → 친구 신청·수락 → 함께 기도 → 댓글 → 알림까지 한 바퀴
- [ ] 마이 › 알림·리마인더 켜고 다음 날 알림이 오는지(폰 배터리 최적화 예외 필요할 수 있음)
- [ ] 마이 › 개인정보처리방침 링크가 열리는지, 문의 메일 줄이 보이는지
- [ ] 계정 삭제 → 다시 로그인하면 복구되는지(30일 유예)
- [ ] 서버 `/actuator/health` 가 UP, Swagger 가 꺼져 있는지

## 4. Play Console

1. 앱 만들기 → 기본 언어 한국어, 앱(게임 아님), 무료.
2. **스토어 등록정보**: `docs/store-listing.md` 의 문안. 스크린샷은 폰 8장 이하(1080×1920 권장), 그래픽 이미지 1024×500.
3. **앱 콘텐츠**: 개인정보처리방침 URL `https://<도메인>/privacy`, 데이터 보안 설문(`docs/store-listing.md` 뒤쪽 표), 계정 삭제 URL `https://<도메인>/delete-account`, 타겟 연령 14세 이상, 광고 없음, 사용자 제작 콘텐츠(UGC) "예" — 신고·차단 기능 있음.
4. **테스트**: 내부 테스트 트랙에 AAB 업로드 → 테스터 이메일 등록. 개인 개발자 계정은 **비공개 테스트 테스터 12명·14일**을 거쳐야 프로덕션 신청이 열린다(기획서 09 일정).
5. 프로덕션 출시 → 심사(보통 수 일).

## 5. 다음 버전

`git pull` → 버전 올리기 → `bundleRelease` → Play Console 새 버전 업로드. 서버가 바뀌었으면 VM 에서 `docker compose -f docker-compose.prod.yml up -d --build server` 를 먼저 한다(앱은 서버가 새 API 를 갖춘 뒤에 올린다).
