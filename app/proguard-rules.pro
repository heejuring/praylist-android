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

# Glance 위젯 버튼 동작(ActionCallback)은 클래스 이름으로 찾아 기본 생성자로 만들어진다(리플렉션).
# Glance 자체 규칙은 클래스 이름만 지키므로, 생성자까지 지켜야 스토어 빌드에서 체크 버튼이 눌린다.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }

# Glance 는 위젯을 WorkManager 작업으로 그리고, WorkManager 는 InputMerger 를 이름으로 찾아 기본 생성자로 만든다(리플렉션).
# 생성자가 지워지면 스토어 빌드에서 위젯이 로딩 화면에 멈춘다.
-keep class * extends androidx.work.InputMerger { <init>(); }
