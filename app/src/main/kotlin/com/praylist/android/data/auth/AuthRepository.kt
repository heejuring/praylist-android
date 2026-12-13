/*
 * 파일 목적: 화면(ViewModel)이 로그인·로그아웃을 요청하는 단일 창구.
 *
 * 이 파일이 존재하는 이유:
 *  - ViewModel은 "서버에 보내고 토큰을 저장한다"는 순서를 몰라도 된다. 서버 API와 토큰 저장소를 여기서 묶는다.
 *  - 기획서 07 "아키텍처": 화면 → ViewModel → Repository.
 */
package com.praylist.android.data.auth

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * 로그인 저장소.
 *
 * @param authApi 서버 로그인 API.
 * @param accountApi 회원 탈퇴 API(로그인 필요).
 * @param tokenStore 기기 토큰 보관소.
 * @param socialLoginClient 탈퇴할 때 기기의 구글 로그인 상태 지우기.
 */
@Singleton
class AuthRepository
@Inject
constructor(
    private val authApi: AuthApi,
    private val accountApi: AccountApi,
    private val tokenStore: TokenStore,
    private val socialLoginClient: SocialLoginClient,
) {
    /** 로그인 상태. 앱 첫 화면(로그인 / 홈)을 고르는 데 쓴다. */
    val isLoggedIn: Flow<Boolean> = tokenStore.isLoggedIn

    /** 로그인한 계정(설정 화면). */
    val account: Flow<Account?> = tokenStore.account

    /**
     * 소셜 ID 토큰을 서버에 보내 프레이리스트 토큰으로 바꾸고 저장한다.
     *
     * @param provider 로그인한 회사.
     * @param idToken 회사가 준 ID 토큰.
     * @throws retrofit2.HttpException 서버가 거절했을 때(401: ID 토큰 무효).
     * @throws java.io.IOException 서버에 연결하지 못했을 때.
     */
    suspend fun login(provider: SocialProvider, idToken: String) {
        tokenStore.save(authApi.login(provider.pathValue, LoginRequest(idToken)), provider)
    }

    /** 기기의 토큰과 구글 로그인 상태를 지운다. 서버의 refresh 토큰은 30일 뒤 만료된다(서버 로그아웃 API는 기획서에 없음). */
    suspend fun logout() {
        val provider = tokenStore.account.first()?.provider
        tokenStore.clear()
        provider?.let { socialLoginClient.unlink(it) }
    }

    /**
     * 회원 탈퇴. 서버가 탈퇴를 접수한 뒤에만 기기의 토큰을 지운다(서버 호출이 실패하면 로그인 상태 유지).
     * 구글 로그인 상태 지우기는 그 뒤에 하고, 실패해도 탈퇴는 끝난 것으로 본다.
     *
     * @param clearLocalData 서버 삭제가 끝난 뒤, 토큰을 지우기 전에 부른다(기기의 기도제목 지우기).
     *  토큰을 지우는 순간 화면이 로그인으로 바뀌며 설정 화면이 사라지므로 그 전에 끝내야 한다.
     * @throws retrofit2.HttpException 서버가 거절했을 때.
     * @throws java.io.IOException 서버에 연결하지 못했을 때.
     */
    suspend fun withdraw(clearLocalData: suspend () -> Unit) {
        val provider = tokenStore.account.first()?.provider
        accountApi.deleteMe()
        provider?.let { socialLoginClient.unlink(it) }
        clearLocalData()
        tokenStore.clear()
    }
}
