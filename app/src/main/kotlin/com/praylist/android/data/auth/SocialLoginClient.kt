/*
 * 파일 목적: 구글 Credential Manager의 로그인 창을 띄워 ID 토큰을 받아 온다.
 *
 * 이 파일이 존재하는 이유:
 *  - SDK 호출 결과를 "ID 토큰 하나 / 취소 / 실패" 세 가지로 통일해 ViewModel이 같은 흐름으로 처리하게 한다.
 *  - 인터페이스로 분리해 ViewModel 단위 테스트에서 가짜로 바꿔 끼울 수 있게 한다.
 *  - 받은 ID 토큰은 서버가 서명을 검증한다(기획서 07). 앱은 내용을 해석하지 않고 그대로 넘긴다.
 *  - 진도카드 앱에서 가져왔다(카카오 제거). 실기기에서 동작이 확인된 흐름이다.
 */
package com.praylist.android.data.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.praylist.android.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** 사용자가 로그인 창을 닫았다. 오류가 아니므로 화면에 메시지를 띄우지 않는다. */
class SocialLoginCancelledException(cause: Throwable? = null) : Exception("사용자가 소셜 로그인을 취소함", cause)

/** 소셜 로그인이 실패했다(SDK 오류, 설정 누락 등). 원인은 [cause]에 담긴다. */
class SocialLoginFailedException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** 소셜 로그인 창을 띄워 ID 토큰을 받는 클라이언트. */
interface SocialLoginClient {
    /**
     * 로그인 창을 띄우고 사용자가 로그인을 마치면 ID 토큰을 돌려준다.
     *
     * @param activity 로그인 창을 띄울 화면. Credential Manager 는 액티비티가 있어야 창을 띄울 수 있다.
     * @param provider 로그인할 회사.
     * @return 회사가 발급한 ID 토큰(JWT).
     * @throws SocialLoginCancelledException 사용자가 창을 닫았을 때.
     * @throws SocialLoginFailedException 그 밖의 이유로 토큰을 받지 못했을 때.
     */
    suspend fun requestIdToken(activity: Activity, provider: SocialProvider): String

    /**
     * 회원 탈퇴·로그아웃 때 기기의 구글 로그인 상태를 지운다. 실패해도 예외를 던지지 않는다(로그만 남긴다).
     * 지우지 않으면 다음 로그인 때 계정 선택 없이 같은 계정으로 바로 들어가 버린다.
     *
     * @param provider 로그인했던 회사.
     */
    suspend fun unlink(provider: SocialProvider)
}

/** 실제 Credential Manager를 쓰는 구현. */
class SdkSocialLoginClient
@Inject
constructor(@param:ApplicationContext private val context: Context) : SocialLoginClient {
    override suspend fun requestIdToken(activity: Activity, provider: SocialProvider): String = when (provider) {
        SocialProvider.GOOGLE -> googleIdToken(activity)
    }

    override suspend fun unlink(provider: SocialProvider) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            Log.w(LOG_TAG, "구글 로그인 상태 지우기 실패", e)
        }
    }

    /** 구글 계정 선택 창(Sign in with Google 버튼 흐름)을 띄운다. serverClientId가 ID 토큰의 aud가 된다. */
    private suspend fun googleIdToken(activity: Activity): String {
        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) {
            // local.properties 의 google.webClientId 가 비어 있으면 창을 띄워도 반드시 실패한다. 원인을 바로 알 수 있게 한다.
            throw SocialLoginFailedException("GOOGLE_WEB_CLIENT_ID 가 비어 있음: local.properties 의 google.webClientId 를 채우고 다시 빌드")
        }
        val credential = googleCredential(activity)
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw SocialLoginFailedException("예상하지 못한 구글 자격 증명 형식: ${credential.type}")
        }
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    /** Credential Manager 창을 띄우고, 그 오류를 우리 예외 두 가지(취소 / 실패)로 바꾼다. */
    private suspend fun googleCredential(activity: Activity): Credential {
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            CredentialManager.create(activity).getCredential(activity, request).credential
        } catch (e: GetCredentialCancellationException) {
            throw SocialLoginCancelledException(e)
        } catch (e: GetCredentialException) {
            throw SocialLoginFailedException("구글 로그인 실패", e)
        }
    }

    private companion object {
        const val LOG_TAG = "PraylistAuth"
    }
}
