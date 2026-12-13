# R8(코드 축소·난독화) 예외 규칙. 릴리스 빌드에서만 적용된다.
# 라이브러리 대부분은 자체 규칙을 포함하므로 여기에는 우리 코드에 필요한 것만 적는다.

# 크래시 리포트(Sentry, Sprint 5)에서 줄 번호를 보기 위해 소스 파일·줄 번호 정보를 남긴다.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization: @Serializable 클래스의 생성된 serializer 를 R8 이 지우지 않게 한다(공식 권장 규칙).
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> { static <1>$Companion Companion; }
-if @kotlinx.serialization.Serializable class ** { static **$* *; }
-keepclassmembers class <2>$<3> { kotlinx.serialization.KSerializer serializer(...); }
-if @kotlinx.serialization.Serializable class ** { public static ** INSTANCE; }
-keepclassmembers class <1> { public static <1> INSTANCE; kotlinx.serialization.KSerializer serializer(...); }
