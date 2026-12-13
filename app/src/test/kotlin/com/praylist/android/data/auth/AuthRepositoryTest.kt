/*
 * 파일 목적: 로그인하면 서버에 올바른 회사·ID 토큰을 보내고 받은 토큰을 저장하는지,
 * 탈퇴하면 서버 삭제가 끝난 뒤에만 연결 끊기·토큰 지우기를 하는지 확인한다.
 */
package com.praylist.android.data.auth

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AuthRepositoryTest {
    private val authApi = mockk<AuthApi>()
    private val accountApi = mockk<AccountApi>(relaxed = true)
    private val tokenStore = mockk<TokenStore>(relaxed = true)
    private val socialLoginClient = mockk<SocialLoginClient>(relaxed = true)
    private val repository = AuthRepository(authApi, accountApi, tokenStore, socialLoginClient)

    @Test
    fun `로그인하면 회사 이름과 ID 토큰을 서버에 보내고 받은 토큰을 저장한다`() = runTest {
        val response = TokenResponse("access", 1800, "refresh", UserResponse(id = "user-1", handle = "apple", displayName = "사과"))
        coEvery { authApi.login("google", LoginRequest("id-token")) } returns response

        repository.login(SocialProvider.GOOGLE, "id-token")

        coVerify(exactly = 1) { tokenStore.save(response, SocialProvider.GOOGLE) }
    }

    @Test
    fun `서버 호출이 실패하면 토큰을 저장하지 않고 예외를 그대로 올린다`() = runTest {
        coEvery { authApi.login(any(), any()) } throws IOException("offline")

        val result = runCatching { repository.login(SocialProvider.GOOGLE, "t") }

        assertTrue(result.exceptionOrNull() is IOException)

        coVerify(exactly = 0) { tokenStore.save(any(), any()) }
    }

    @Test
    fun `탈퇴하면 서버에서 지운 다음 구글 로그인 상태를 지우고 토큰을 지운다`() = runTest {
        every { tokenStore.account } returns flowOf(Account(SocialProvider.GOOGLE, "apple", "사과"))

        val events = mutableListOf<String>()

        repository.withdraw(clearLocalData = { events += "local" })

        coVerifyOrder {
            accountApi.deleteMe()
            socialLoginClient.unlink(SocialProvider.GOOGLE)
            tokenStore.clear()
        }
        assertEquals(listOf("local"), events)
    }

    @Test
    fun `서버 삭제가 실패하면 로그인 상태를 그대로 둔다`() = runTest {
        every { tokenStore.account } returns flowOf(Account(SocialProvider.GOOGLE, "jinsung", "진성"))
        coEvery { accountApi.deleteMe() } throws IOException("offline")

        assertTrue(runCatching { repository.withdraw(clearLocalData = {}) }.exceptionOrNull() is IOException)

        coVerify(exactly = 0) { tokenStore.clear() }
        coVerify(exactly = 0) { socialLoginClient.unlink(any()) }
    }
}
