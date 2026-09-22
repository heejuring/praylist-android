# R8(코드 축소·난독화) 예외 규칙. 릴리스 빌드에서만 적용된다.
# 라이브러리 대부분은 자체 규칙을 포함하므로 여기에는 우리 코드에 필요한 것만 적는다.

# 크래시 리포트(Sentry, Sprint 5)에서 줄 번호를 보기 위해 소스 파일·줄 번호 정보를 남긴다.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Sprint 1: Retrofit/kotlinx.serialization DTO 관련 규칙은 라이브러리 도입 시 함께 추가한다.
