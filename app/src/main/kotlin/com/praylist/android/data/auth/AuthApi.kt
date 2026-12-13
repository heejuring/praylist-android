/*
 * 파일 목적: 서버의 로그인·재발급·내 계정 API(praylist-server AuthController·MeController)를 Retrofit 인터페이스로 옮긴 것.
 *
 * 이 파일이 존재하는 이유:
 *  - 요청·응답 JSON 모양을 서버와 한곳에서 맞춘다. 서버 DTO(LoginRequest·TokenResponse·ProfileResponse 등)와
 *    필드 이름이 같아야 한다.
 *  - 기획서 07 "인증": POST /api/v1/auth/{provider}, POST /api/v1/auth/refresh. 기획서 02 "프로필·설정": /api/v1/me.
 */
package com.praylist.android.data.auth

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

/** 프레이리스트가 지원하는 소셜 로그인 회사. v1 은 구글만. [pathValue]는 서버 URL의 `{provider}` 값이다. */
enum class SocialProvider(
    /** 서버 URL·로그에 쓰는 소문자 이름. */
    val pathValue: String,
) {
    /** 구글 로그인(Credential Manager 계정 선택 창). */
    GOOGLE("google"),
}

/**
 * 로그인 요청 본문.
 *
 * @property idToken 구글 Credential Manager가 준 ID 토큰. 서버가 서명을 직접 검증한다.
 */
@Serializable
data class LoginRequest(val idToken: String)

/**
 * 재발급 요청 본문.
 *
 * @property refreshToken 보관 중인 refresh 토큰.
 */
@Serializable
data class RefreshRequest(val refreshToken: String)

/**
 * 로그인한 사용자 요약.
 *
 * @property id 서버의 사용자 UUID.
 * @property handle @아이디. 첫 로그인 때 서버가 이메일에서 만들어 준다.
 * @property displayName 닉네임.
 */
@Serializable
data class UserResponse(val id: String, val handle: String, val displayName: String)

/**
 * 로그인·재발급 응답.
 *
 * @property accessToken API 호출용 토큰(30분).
 * @property accessTokenExpiresIn access 토큰 남은 수명(초).
 * @property refreshToken 다음 재발급용 토큰(30일). 받는 즉시 이전 refresh 토큰은 무효가 된다.
 * @property user 토큰 주인.
 */
@Serializable
data class TokenResponse(val accessToken: String, val accessTokenExpiresIn: Long, val refreshToken: String, val user: UserResponse)

/**
 * 내 프로필(GET /me).
 *
 * @property id 사용자 UUID.
 * @property handle @아이디.
 * @property displayName 닉네임.
 * @property avatarUrl 프로필 사진. 없으면 null.
 * @property email 구글 이메일.
 * @property reminderEnabled 데일리 리마인더 on/off.
 * @property reminderTime 리마인더 시각("21:00:00").
 * @property createdAt 가입 시각(ISO-8601).
 * @property notifPrefs 알림 종류별 on/off(prayed · answered · comment · friend). 없는 키는 on.
 */
@Serializable
data class ProfileResponse(
    val id: String,
    val handle: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val email: String,
    val reminderEnabled: Boolean,
    val reminderTime: String,
    val createdAt: String,
    val notifPrefs: Map<String, Boolean> = emptyMap(),
)

/**
 * 프로필 수정(PATCH /me). null 인 필드는 보내지 않아 바뀌지 않는다.
 *
 * @property handle 새 @아이디.
 * @property displayName 새 닉네임.
 * @property reminderEnabled 리마인더 on/off.
 * @property reminderTime 리마인더 시각("07:30").
 * @property notifPrefs 바꿀 알림 종류만 담은 맵. 서버가 기존 값과 합친다.
 */
@Serializable
data class UpdateProfileRequest(
    val handle: String? = null,
    val displayName: String? = null,
    val reminderEnabled: Boolean? = null,
    val reminderTime: String? = null,
    val notifPrefs: Map<String, Boolean>? = null,
)

/** 인증 없이 부르는 로그인·재발급 API. 실패하면 Retrofit이 HttpException(401 등)이나 IOException을 던진다. */
interface AuthApi {
    /**
     * 소셜 ID 토큰으로 로그인한다. 처음이면 서버가 그 자리에서 가입시킨다.
     *
     * @param provider `google`.
     * @param request ID 토큰.
     * @return 프레이리스트 토큰 한 쌍.
     */
    @POST("api/v1/auth/{provider}")
    suspend fun login(@Path("provider") provider: String, @Body request: LoginRequest): TokenResponse

    /**
     * refresh 토큰으로 새 토큰 한 쌍을 받는다. access 토큰이 만료돼 401을 받았을 때 TokenAuthenticator가 부른다.
     *
     * @param request refresh 토큰.
     * @return 새 토큰 한 쌍. 이전 refresh 토큰은 이 순간 무효가 된다.
     */
    @POST("api/v1/auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): TokenResponse
}

/** 로그인한 사용자 자신에 대한 API. access 토큰은 AuthInterceptor가 붙인다. */
interface AccountApi {
    /** @return 내 프로필. */
    @GET("api/v1/me")
    suspend fun me(): ProfileResponse

    /**
     * 프로필을 고친다. 아이디가 남과 겹치면 409.
     *
     * @param request 바꿀 값.
     * @return 수정된 프로필.
     */
    @PATCH("api/v1/me")
    suspend fun updateMe(@Body request: UpdateProfileRequest): ProfileResponse

    /** 회원 탈퇴 접수(204). 서버는 30일 뒤 완전히 지운다. */
    @DELETE("api/v1/me")
    suspend fun deleteMe()
}
