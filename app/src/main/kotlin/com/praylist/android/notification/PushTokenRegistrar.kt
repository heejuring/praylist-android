/*
 * 파일 목적: FCM 등록 토큰을 서버에 올리고(로그인·토큰 갱신 때) 로그아웃 때 내린다.
 *
 * Firebase 는 google-services.json 이 있을 때만 초기화된다(app/build.gradle.kts 가 파일이 있을 때만 플러그인을 적용).
 * 파일이 없는 빌드(지금 상태)에서는 [available] 이 false 라 아무 일도 하지 않고, 알림은 앱 안의 알림 화면으로만 받는다.
 */
package com.praylist.android.notification

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.praylist.android.data.auth.TokenStore
import com.praylist.android.data.notification.NotificationApi
import com.praylist.android.data.notification.PushTokenRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import retrofit2.HttpException

/**
 * 푸시 토큰 등록기.
 *
 * @param context 앱 컨텍스트(Firebase 초기화 여부·마지막 토큰 저장).
 * @param api 알림 API.
 * @param tokenStore 로그인 여부.
 */
@Singleton
class PushTokenRegistrar
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val api: NotificationApi,
    private val tokenStore: TokenStore,
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Firebase 가 초기화돼 있는지(google-services.json 이 빌드에 들어 있는지). */
    val available: Boolean get() = FirebaseApp.getApps(context).isNotEmpty()

    /** 로그인 직후: 현재 토큰을 받아 서버에 올린다. Firebase 가 없거나 로그아웃 상태면 조용히 끝낸다. */
    suspend fun sync() {
        if (!available || tokenStore.userId() == null) return
        currentToken()?.let { register(it) }
    }

    /**
     * 토큰을 서버에 올린다(FirebaseMessagingService.onNewToken 도 부른다). 실패해도 다음 sync 때 다시 시도한다.
     *
     * @param token FCM 토큰.
     */
    suspend fun register(token: String) {
        if (tokenStore.userId() == null) return
        try {
            api.registerToken(PushTokenRequest(token))
            prefs.edit().putString(KEY_TOKEN, token).apply()
        } catch (_: IOException) {
            // 오프라인. 다음 로그인·토큰 갱신 때 다시.
        } catch (_: HttpException) {
            // 401 등. 토큰 재발급 뒤 다시.
        }
    }

    /** @return 지금 로그인돼 있는지. 로그아웃 뒤 늦게 도착한 푸시를 화면에 띄우지 않기 위해 쓴다. */
    suspend fun loggedIn(): Boolean = tokenStore.userId() != null

    /**
     * 로그아웃·탈퇴 직전: 서버에서 이 폰의 토큰을 지운다(다음 사람이 내 알림을 받지 않게).
     * 서버가 지웠다고 확인한 뒤에만 로컬 기록을 지운다. 실패하면 남겨 두고, 다음 로그인의 [register] 가 주인을 바꾼다.
     * 토큰 재발급 실패로 강제 로그아웃될 때는 이미 access 토큰이 없어 부를 수 없다 — 그 경우도 다음 로그인이 주인을 바꾸고,
     * 그 사이 도착한 푸시는 [loggedIn] 검사로 화면에 띄우지 않는다.
     */
    suspend fun unregister() {
        val token = prefs.getString(KEY_TOKEN, null) ?: return
        try {
            api.removeToken(token)
            prefs.edit().remove(KEY_TOKEN).apply()
        } catch (_: IOException) {
            // 서버가 안 닿아도 로그아웃은 진행한다.
        } catch (_: HttpException) {
            // 같은 이유.
        }
    }

    private suspend fun currentToken(): String? = suspendCancellableCoroutine { cont ->
        FirebaseMessaging
            .getInstance()
            .token
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resume(null) }
    }

    private companion object {
        const val PREFS = "push"
        const val KEY_TOKEN = "token"
    }
}
