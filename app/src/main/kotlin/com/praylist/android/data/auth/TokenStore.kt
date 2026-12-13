/*
 * 파일 목적: 서버가 준 access·refresh 토큰을 기기에 보관한다. 앱을 껐다 켜도 로그인이 유지되는 이유다.
 *
 * 이 파일이 존재하는 이유:
 *  - "로그인 상태인가?"를 화면이 직접 판단하지 않고 이 저장소의 Flow를 구독하게 한다.
 *    토큰을 지우기만 하면(로그아웃·재발급 실패) 앱이 알아서 로그인 화면으로 돌아간다.
 *  - 보관 위치는 앱 전용 DataStore 파일이다. 다른 앱은 읽을 수 없고, AndroidManifest의 allowBackup=false로
 *    클라우드 백업에도 실리지 않는다. (기획서 07 "인증")
 */
package com.praylist.android.data.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * 로그인한 계정 요약.
 *
 * @property provider 로그인한 회사.
 * @property handle @아이디.
 * @property displayName 닉네임.
 */
data class Account(val provider: SocialProvider, val handle: String, val displayName: String)

/** 앱 전체에서 하나만 있어야 하는 DataStore 인스턴스. 같은 파일을 두 인스턴스가 열면 DataStore가 예외를 던진다. */
private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "auth")

/**
 * 로그인 토큰 저장소.
 *
 * @param context 앱 Context. 액티비티 Context를 받으면 화면이 사라진 뒤에도 붙잡혀 메모리가 샌다.
 */
@Singleton
class TokenStore
@Inject
constructor(@param:ApplicationContext private val context: Context) {
    /** refresh 토큰이 있으면 로그인 상태다. access 토큰은 만료돼도 재발급하면 되므로 기준으로 삼지 않는다. */
    val isLoggedIn: Flow<Boolean> = context.authDataStore.data.map { it[REFRESH_TOKEN] != null }

    /** 로그인한 계정(마이 화면). 로그아웃 상태면 null. */
    val account: Flow<Account?> =
        context.authDataStore.data.map { prefs ->
            prefs[PROVIDER]?.let { value ->
                SocialProvider.entries.firstOrNull { it.pathValue == value }?.let {
                    Account(it, prefs[HANDLE].orEmpty(), prefs[DISPLAY_NAME].orEmpty())
                }
            }
        }

    /**
     * 로그인·재발급으로 받은 토큰을 저장한다. 값들을 한 번에 써서 일부만 바뀐 상태가 생기지 않게 한다.
     *
     * @param tokens 서버 응답.
     * @param provider 로그인한 회사. 로그인할 때만 넘기고, 재발급 때는 null(기존 값 유지).
     */
    suspend fun save(tokens: TokenResponse, provider: SocialProvider? = null) {
        context.authDataStore.edit {
            it[ACCESS_TOKEN] = tokens.accessToken
            it[REFRESH_TOKEN] = tokens.refreshToken
            it[USER_ID] = tokens.user.id
            provider?.let { p -> it[PROVIDER] = p.pathValue }
            it[HANDLE] = tokens.user.handle
            it[DISPLAY_NAME] = tokens.user.displayName
        }
    }

    /**
     * 재발급으로 받은 토큰을 저장한다. 단, 저장돼 있는 refresh 토큰이 재발급에 쓴 것과 같을 때만.
     *
     * 왜 비교하는가: 재발급 요청이 날아간 사이에 사용자가 로그아웃하면(토큰이 지워지면) 늦게 도착한 응답이
     * 기기를 다시 로그인 상태로 되돌려 버린다. DataStore 의 edit 는 한 번에 실행되므로 그 안에서 비교하면 안전하다.
     *
     * @param usedRefreshToken 재발급 요청에 보낸 refresh 토큰.
     * @param tokens 서버 응답.
     * @return 저장했으면 true. 그사이 로그아웃·다른 재발급이 있었으면 false(아무것도 바꾸지 않음).
     */
    suspend fun saveIfCurrent(usedRefreshToken: String, tokens: TokenResponse): Boolean {
        var saved = false
        context.authDataStore.edit {
            if (it[REFRESH_TOKEN] == usedRefreshToken) {
                it[ACCESS_TOKEN] = tokens.accessToken
                it[REFRESH_TOKEN] = tokens.refreshToken
                it[USER_ID] = tokens.user.id
                it[HANDLE] = tokens.user.handle
                it[DISPLAY_NAME] = tokens.user.displayName
                saved = true
            }
        }
        return saved
    }

    /** @return API 호출에 붙일 access 토큰. 로그아웃 상태면 null. */
    suspend fun accessToken(): String? = context.authDataStore.data.first()[ACCESS_TOKEN]

    /** @return 재발급에 쓸 refresh 토큰. 로그아웃 상태면 null. */
    suspend fun refreshToken(): String? = context.authDataStore.data.first()[REFRESH_TOKEN]

    /** @return 로그인한 사용자의 서버 UUID. 다른 계정으로 바꿔 로그인했는지 알아챌 때 쓴다(PrayerRepository). */
    suspend fun userId(): String? = context.authDataStore.data.first()[USER_ID]

    /** 토큰을 모두 지운다. [isLoggedIn]이 false가 되어 로그인 화면이 다시 나온다. */
    suspend fun clear() {
        context.authDataStore.edit { it.clear() }
    }

    private companion object {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val USER_ID = stringPreferencesKey("user_id")
        val PROVIDER = stringPreferencesKey("provider")
        val HANDLE = stringPreferencesKey("handle")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
    }
}
