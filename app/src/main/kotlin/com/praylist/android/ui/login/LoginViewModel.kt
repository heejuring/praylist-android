/*
 * 파일 목적: 로그인 화면의 상태(어느 버튼이 진행 중인지, 오류 문구)와 로그인 흐름을 담당한다.
 *
 * 흐름(기획서 03 "로그인"): 버튼 탭 → 소셜 로그인 창 → ID 토큰 → 서버 로그인 → 토큰 저장.
 * 토큰이 저장되면 TokenStore.isLoggedIn이 true가 되어 앱이 알아서 홈으로 넘어간다.
 * 그래서 이 ViewModel은 "성공 후 이동"을 직접 다루지 않는다.
 */
package com.praylist.android.ui.login

import android.app.Activity
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.praylist.android.R
import com.praylist.android.data.auth.AuthRepository
import com.praylist.android.data.auth.SocialLoginCancelledException
import com.praylist.android.data.auth.SocialLoginClient
import com.praylist.android.data.auth.SocialLoginFailedException
import com.praylist.android.data.auth.SocialProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

/** 로그인 실패 종류와 사용자에게 보여 줄 문구. */
enum class LoginError(
    /** strings.xml의 문구. */
    @param:StringRes val messageRes: Int,
) {
    /** 서버에 닿지 못함(인터넷 끊김, 서버 꺼짐). */
    NETWORK(R.string.login_error_network),

    /** 소셜 로그인 또는 서버 검증 실패. */
    FAILED(R.string.login_error_failed),
}

/**
 * 로그인 화면 상태.
 *
 * @property loadingProvider 진행 중인 로그인. null이 아니면 버튼을 모두 막아 두 번 눌리지 않게 한다.
 * @property error 직전 시도의 실패. 다시 시도하면 지워진다.
 */
data class LoginUiState(val loadingProvider: SocialProvider? = null, val error: LoginError? = null)

/**
 * 로그인 화면 ViewModel.
 *
 * @param socialLoginClient 구글 로그인 창.
 * @param authRepository 서버 로그인과 토큰 저장.
 */
@HiltViewModel
class LoginViewModel
@Inject
constructor(private val socialLoginClient: SocialLoginClient, private val authRepository: AuthRepository) :
    ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())

    /** 화면이 구독하는 상태. */
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    /**
     * 로그인 버튼을 눌렀을 때 부른다. 이미 진행 중이면 무시한다.
     *
     * @param activity 로그인 창을 띄울 화면. 로그인이 끝날 때까지(수 초)만 참조하고 저장하지 않는다.
     * @param provider 누른 버튼의 회사.
     */
    fun login(activity: Activity, provider: SocialProvider) {
        if (_uiState.value.loadingProvider != null) return
        _uiState.value = LoginUiState(loadingProvider = provider)
        viewModelScope.launch {
            val error =
                try {
                    val idToken = socialLoginClient.requestIdToken(activity, provider)
                    authRepository.login(provider, idToken)
                    null
                } catch (_: SocialLoginCancelledException) {
                    null // 사용자가 직접 닫았으므로 아무 문구도 띄우지 않는다.
                } catch (e: IOException) {
                    Log.w(TAG, "서버 연결 실패", e)
                    LoginError.NETWORK
                } catch (e: HttpException) {
                    Log.w(TAG, "서버가 로그인을 거절함: HTTP ${e.code()}", e)
                    LoginError.FAILED
                } catch (e: SocialLoginFailedException) {
                    // 원인(예: 카카오 OpenID Connect 꺼짐)은 Logcat에서 "PraylistLogin"으로 찾는다.
                    Log.w(TAG, e.message, e)
                    LoginError.FAILED
                }
            _uiState.value = LoginUiState(error = error)
        }
    }

    private companion object {
        const val TAG = "PraylistLogin"
    }
}
