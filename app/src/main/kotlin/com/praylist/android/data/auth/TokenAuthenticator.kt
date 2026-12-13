/*
 * 파일 목적: 로그인이 필요한 API 요청에 access 토큰을 붙이고, 만료돼 401을 받으면 한 번 재발급해 다시 보낸다.
 *
 * 이 파일이 존재하는 이유:
 *  - access 토큰은 30분이면 만료된다(기획서 07). 화면 코드가 매번 "만료됐나? 재발급할까?"를 따지지 않도록
 *    HTTP 클라이언트(OkHttp) 단계에서 자동으로 처리한다.
 *  - 재발급마저 401이면(30일이 지났거나 다른 기기에서 이미 쓴 토큰) 토큰을 지운다.
 *    그러면 TokenStore.isLoggedIn이 false가 되어 앱이 로그인 화면으로 돌아간다.
 *  - 서버 약속: 401 = 인증 문제(재발급 시도), 403 = 권한 문제(재시도 안 함). SecurityConfig 참조.
 */
package com.praylist.android.data.auth

import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import retrofit2.HttpException

/**
 * 모든 요청에 `Authorization: Bearer <access 토큰>`을 붙인다.
 *
 * OkHttp는 네트워크 전용 스레드에서 이 코드를 부르므로, DataStore를 읽을 때 runBlocking으로 기다려도 화면이 멈추지 않는다.
 *
 * @param tokenStore 토큰 보관소.
 */
class AuthInterceptor
@Inject
constructor(private val tokenStore: TokenStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = runBlocking { tokenStore.accessToken() }
        val request =
            if (token == null) chain.request() else chain.request().newBuilder().header(AUTHORIZATION, bearer(token)).build()
        return chain.proceed(request)
    }
}

/**
 * 401을 받으면 refresh 토큰으로 새 토큰을 받아 원래 요청을 한 번 더 보낸다.
 *
 * @param authApi 재발급 API. 이 Authenticator가 붙지 않은 별도 클라이언트를 쓴다(재발급 요청이 다시 여기로 오면 무한 반복).
 * @param tokenStore 토큰 보관소.
 */
@Singleton
class TokenAuthenticator
@Inject
constructor(private val authApi: AuthApi, private val tokenStore: TokenStore) : Authenticator {
    /**
     * @param route 연결 경로(쓰지 않음).
     * @param response 401 응답.
     * @return 새 토큰을 붙인 재요청. 재발급할 수 없으면 null(OkHttp가 401을 그대로 돌려준다).
     */
    override fun authenticate(route: Route?, response: Response): Request? {
        val sentToken = response.request.header(AUTHORIZATION)?.removePrefix(BEARER_PREFIX)
        // 토큰을 붙이지 않은 요청이었거나, 이미 재발급 후 다시 보낸 요청도 401이면 더 시도하지 않는다.
        if (sentToken == null || response.priorResponse != null) return null

        // 여러 요청이 동시에 401을 받으면 재발급은 한 번만 한다. refresh 토큰은 한 번 쓰면 무효라서
        // 두 요청이 같은 토큰으로 재발급하면 늦은 쪽이 401을 받아 로그아웃되기 때문이다.
        val newToken =
            synchronized(this) {
                val current = runBlocking { tokenStore.accessToken() }
                if (current != null && current != sentToken) current else runBlocking { refreshAccessToken() }
            }
        return newToken?.let { response.request.newBuilder().header(AUTHORIZATION, bearer(it)).build() }
    }

    /** @return 새 access 토큰. 재발급이 거절되면 토큰을 지우고 null, 네트워크 오류면 토큰을 남겨 두고 null. */
    private suspend fun refreshAccessToken(): String? {
        val refreshToken = tokenStore.refreshToken() ?: return null
        return try {
            val renewed = authApi.refresh(RefreshRequest(refreshToken))
            // 응답이 오는 사이 로그아웃됐으면 저장하지 않고 포기한다(기기가 다시 로그인 상태가 되는 것을 막는다).
            if (tokenStore.saveIfCurrent(refreshToken, renewed)) renewed.accessToken else null
        } catch (e: HttpException) {
            if (e.code() == HTTP_UNAUTHORIZED) tokenStore.clear()
            null
        } catch (_: IOException) {
            null // 잠깐 끊긴 것일 수 있으니 로그인은 유지한다. 다음 요청 때 다시 시도한다.
        }
    }
}

private const val AUTHORIZATION = "Authorization"
private const val BEARER_PREFIX = "Bearer "
private const val HTTP_UNAUTHORIZED = 401

private fun bearer(token: String) = BEARER_PREFIX + token
