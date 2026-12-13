/*
 * 파일 목적: 로그인 화면 상태가 성공·취소·실패에 따라 올바르게 바뀌는지 확인한다.
 *
 * 소셜 로그인 창과 저장소는 MockK 가짜로 바꾼다. 실제 구글 창은 기기에서만 뜬다.
 */
package com.praylist.android.ui.login

import android.app.Activity
import com.praylist.android.data.auth.AuthRepository
import com.praylist.android.data.auth.SocialLoginCancelledException
import com.praylist.android.data.auth.SocialLoginClient
import com.praylist.android.data.auth.SocialLoginFailedException
import com.praylist.android.data.auth.SocialProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val activity = mockk<Activity>()
    private val socialLoginClient = mockk<SocialLoginClient>()
    private val authRepository = mockk<AuthRepository>(relaxed = true)
    private lateinit var viewModel: LoginViewModel

    @BeforeEach
    fun setUp() {
        // viewModelScope는 Main 디스패처를 쓴다. JVM 테스트에는 Main이 없으므로 테스트 디스패처로 바꾼다.
        Dispatchers.setMain(dispatcher)
        viewModel = LoginViewModel(socialLoginClient, authRepository)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `로그인 중에는 누른 버튼이 진행 중이고, 성공하면 오류 없이 끝나며 서버 로그인을 부른다`() = runTest(dispatcher) {
        coEvery { socialLoginClient.requestIdToken(activity, SocialProvider.GOOGLE) } returns "id-token"

        viewModel.login(activity, SocialProvider.GOOGLE)
        assertEquals(LoginUiState(loadingProvider = SocialProvider.GOOGLE), viewModel.uiState.value)
        advanceUntilIdle()

        assertEquals(LoginUiState(), viewModel.uiState.value)
        coVerify(exactly = 1) { authRepository.login(SocialProvider.GOOGLE, "id-token") }
    }

    @Test
    fun `사용자가 로그인 창을 닫으면 오류 문구를 띄우지 않는다`() = runTest(dispatcher) {
        coEvery { socialLoginClient.requestIdToken(activity, SocialProvider.GOOGLE) } throws SocialLoginCancelledException()

        viewModel.login(activity, SocialProvider.GOOGLE)
        advanceUntilIdle()

        assertEquals(LoginUiState(), viewModel.uiState.value)
        coVerify(exactly = 0) { authRepository.login(any(), any()) }
    }

    @Test
    fun `서버에 연결하지 못하면 네트워크 오류 문구를 띄운다`() = runTest(dispatcher) {
        coEvery { socialLoginClient.requestIdToken(activity, SocialProvider.GOOGLE) } returns "id-token"
        coEvery { authRepository.login(any(), any()) } throws IOException("offline")

        viewModel.login(activity, SocialProvider.GOOGLE)
        advanceUntilIdle()

        assertEquals(LoginUiState(error = LoginError.NETWORK), viewModel.uiState.value)
    }

    @Test
    fun `서버가 거절하거나 소셜 로그인이 실패하면 실패 문구를 띄운다`() = runTest(dispatcher) {
        coEvery { socialLoginClient.requestIdToken(activity, SocialProvider.GOOGLE) } returns "id-token"
        coEvery { authRepository.login(any(), any()) } throws HttpException(Response.error<Unit>(401, "".toResponseBody()))
        coEvery { socialLoginClient.requestIdToken(activity, SocialProvider.GOOGLE) } throws SocialLoginFailedException("sdk")

        viewModel.login(activity, SocialProvider.GOOGLE)
        advanceUntilIdle()
        assertEquals(LoginUiState(error = LoginError.FAILED), viewModel.uiState.value)

        viewModel.login(activity, SocialProvider.GOOGLE)
        advanceUntilIdle()
        assertEquals(LoginUiState(error = LoginError.FAILED), viewModel.uiState.value)
    }

    @Test
    fun `로그인이 진행 중일 때 다른 버튼을 눌러도 무시한다`() = runTest(dispatcher) {
        coEvery { socialLoginClient.requestIdToken(activity, any()) } returns "id-token"

        viewModel.login(activity, SocialProvider.GOOGLE)
        viewModel.login(activity, SocialProvider.GOOGLE)
        advanceUntilIdle()

        coVerify(exactly = 1) { socialLoginClient.requestIdToken(activity, any()) }
    }
}
