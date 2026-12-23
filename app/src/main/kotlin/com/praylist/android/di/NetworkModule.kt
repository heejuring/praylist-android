/*
 * 파일 목적: 서버 통신 객체(OkHttp·Retrofit·API 인터페이스)를 Hilt로 앱 전체에 하나씩 만들어 준다.
 *
 * 이 파일이 존재하는 이유:
 *  - HTTP 클라이언트는 연결 풀·스레드를 가지므로 화면마다 새로 만들면 낭비다. 싱글턴을 공유한다.
 *  - 서버 주소는 BuildConfig.API_BASE_URL(빌드 타입별, app/build.gradle.kts)에서 온다.
 *  - 클라이언트가 두 개다.
 *     · 기본: 로그인·재발급 API용. 토큰을 붙이지 않는다.
 *     · [Authorized]: 기도제목·계정 API용. access 토큰을 붙이고 401이면 재발급한다(TokenAuthenticator).
 *    재발급 요청이 다시 재발급 로직을 타며 무한 반복하지 않도록 둘을 나눈다.
 */
package com.praylist.android.di

import com.praylist.android.BuildConfig
import com.praylist.android.data.auth.AccountApi
import com.praylist.android.data.auth.AuthApi
import com.praylist.android.data.auth.AuthInterceptor
import com.praylist.android.data.auth.TokenAuthenticator
import com.praylist.android.data.comment.CommentApi
import com.praylist.android.data.friend.FriendApi
import com.praylist.android.data.media.MediaApi
import com.praylist.android.data.notification.NotificationApi
import com.praylist.android.data.prayer.PrayerApi
import com.praylist.android.data.safety.SafetyApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** 로그인이 필요한 API용 클라이언트·Retrofit을 구분하는 표시. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class Authorized

/** 네트워크 의존성 제공 모듈. API 인터페이스 하나마다 제공 함수가 하나라 개수 규칙은 의미가 없어 끈다. */
@Suppress("TooManyFunctions")
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    /** 서버 무료 VM(기획서 07)이 잠깐 느릴 수 있어 기본 10초보다 조금 넉넉히 기다린다. */
    private const val TIMEOUT_SECONDS = 20L

    /** @return 서버 JSON 해석기. 서버가 필드를 추가해도 구버전 앱이 깨지지 않게 모르는 필드는 무시한다. */
    @Provides
    @Singleton
    fun provideJson(): Json = Json { ignoreUnknownKeys = true }

    /** @return 토큰을 붙이지 않는 기본 HTTP 클라이언트(로그인·재발급용). */
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient
        .Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    /**
     * 기본 클라이언트를 바탕으로(연결 풀 공유) 토큰 첨부·자동 재발급을 더한 클라이언트.
     *
     * 요청 대기열(Dispatcher)은 기본 클라이언트와 나눈다. 한 서버로 동시에 5개까지만 나가는데, 토큰이 만료된 요청 5개가
     * 자리를 다 차지한 채 재발급을 기다리면 같은 대기열의 재발급 요청이 나가지 못해 모두 영원히 멈춘다(무한 로딩).
     *
     * @param base 기본 클라이언트.
     * @param authInterceptor access 토큰 첨부.
     * @param tokenAuthenticator 401 시 재발급.
     * @return 로그인이 필요한 API용 클라이언트.
     */
    @Provides
    @Singleton
    @Authorized
    fun provideAuthorizedOkHttpClient(
        base: OkHttpClient,
        authInterceptor: AuthInterceptor,
        tokenAuthenticator: TokenAuthenticator,
    ): OkHttpClient = base
        .newBuilder()
        .dispatcher(Dispatcher())
        .addInterceptor(authInterceptor)
        .authenticator(tokenAuthenticator)
        .build()

    /**
     * @param okHttpClient 기본 클라이언트.
     * @param json JSON 해석기.
     * @return 로그인·재발급 API 구현체.
     */
    @Provides
    @Singleton
    fun provideAuthApi(okHttpClient: OkHttpClient, json: Json): AuthApi = retrofit(okHttpClient, json).create(AuthApi::class.java)

    /**
     * @param okHttpClient 토큰을 붙이는 클라이언트.
     * @param json JSON 해석기.
     * @return 기도제목 API 구현체.
     */
    @Provides
    @Singleton
    fun providePrayerApi(@Authorized okHttpClient: OkHttpClient, json: Json): PrayerApi =
        retrofit(okHttpClient, json).create(PrayerApi::class.java)

    /**
     * @param okHttpClient 토큰을 붙이는 클라이언트.
     * @param json JSON 해석기.
     * @return 내 계정 API 구현체.
     */
    @Provides
    @Singleton
    fun provideAccountApi(@Authorized okHttpClient: OkHttpClient, json: Json): AccountApi =
        retrofit(okHttpClient, json).create(AccountApi::class.java)

    /**
     * @param okHttpClient 토큰을 붙이는 클라이언트.
     * @param json 변환기.
     * @return 사진·영상 첨부 API.
     */
    @Provides
    @Singleton
    fun provideMediaApi(@Authorized okHttpClient: OkHttpClient, json: Json): MediaApi =
        retrofit(okHttpClient, json).create(MediaApi::class.java)

    /**
     * @param okHttpClient 토큰을 붙이는 클라이언트.
     * @param json 변환기.
     * @return 친구·피드 API.
     */
    @Provides
    @Singleton
    fun provideFriendApi(@Authorized okHttpClient: OkHttpClient, json: Json): FriendApi =
        retrofit(okHttpClient, json).create(FriendApi::class.java)

    /**
     * @param okHttpClient 토큰을 붙이는 클라이언트.
     * @param json 직렬화 설정.
     * @return 댓글 API.
     */
    @Provides
    @Singleton
    fun provideCommentApi(@Authorized okHttpClient: OkHttpClient, json: Json): CommentApi =
        retrofit(okHttpClient, json).create(CommentApi::class.java)

    /**
     * @param okHttpClient 토큰을 붙이는 클라이언트.
     * @param json 직렬화 설정.
     * @return 차단·신고 API.
     */
    @Provides
    @Singleton
    fun provideSafetyApi(@Authorized okHttpClient: OkHttpClient, json: Json): SafetyApi =
        retrofit(okHttpClient, json).create(SafetyApi::class.java)

    /**
     * @param okHttpClient 토큰을 붙이는 클라이언트.
     * @param json 직렬화 설정.
     * @return 알림·푸시 토큰 API.
     */
    @Provides
    @Singleton
    fun provideNotificationApi(@Authorized okHttpClient: OkHttpClient, json: Json): NotificationApi =
        retrofit(okHttpClient, json).create(NotificationApi::class.java)

    private fun retrofit(okHttpClient: OkHttpClient, json: Json): Retrofit = Retrofit
        .Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
