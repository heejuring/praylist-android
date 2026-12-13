/*
 * 파일 목적: access 토큰 첨부와 401 자동 재발급이 약속대로 동작하는지 가짜 HTTP 서버(MockWebServer)로 확인한다.
 *
 * 확인하는 것:
 *  - 401을 받으면 refresh 토큰으로 재발급하고, 새 토큰으로 원래 요청을 한 번 더 보낸다.
 *  - 재발급마저 401이면 토큰을 지워(로그아웃) 더 시도하지 않는다.
 *  - 다른 요청이 이미 재발급했으면 또 재발급하지 않고 그 토큰을 쓴다(refresh 토큰은 한 번만 쓸 수 있다).
 */
package com.praylist.android.data.auth

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import retrofit2.HttpException
import retrofit2.Response

class TokenAuthenticatorTest {
    private val server = MockWebServer()
    private val tokenStore = mockk<TokenStore>(relaxed = true)
    private val authApi = mockk<AuthApi>()
    private val client =
        OkHttpClient
            .Builder()
            .addInterceptor(AuthInterceptor(tokenStore))
            .authenticator(TokenAuthenticator(authApi, tokenStore))
            .build()

    @BeforeEach
    fun setUp() {
        server.start()
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    @Test
    fun `401을 받으면 재발급하고 새 토큰으로 다시 보낸다`() {
        coEvery { tokenStore.accessToken() } returns "old"
        coEvery { tokenStore.refreshToken() } returns "refresh-1"
        val renewed = TokenResponse("new", 1800, "refresh-2", UserResponse("user-1", "jinsung", "진성"))
        coEvery { authApi.refresh(RefreshRequest("refresh-1")) } returns renewed
        coEvery { tokenStore.saveIfCurrent("refresh-1", renewed) } returns true
        server.enqueue(MockResponse.Builder().code(401).build())
        server.enqueue(MockResponse.Builder().code(200).body("ok").build())

        val code = call()

        assertEquals(200, code)
        assertEquals("Bearer old", server.takeRequest().headers["Authorization"])
        assertEquals("Bearer new", server.takeRequest().headers["Authorization"])
        coVerify(exactly = 1) { tokenStore.saveIfCurrent("refresh-1", renewed) }
    }

    @Test
    fun `재발급이 401이면 토큰을 지우고 더 시도하지 않는다`() {
        coEvery { tokenStore.accessToken() } returns "old"
        coEvery { tokenStore.refreshToken() } returns "expired"
        coEvery { authApi.refresh(any()) } throws HttpException(Response.error<Unit>(401, "".toResponseBody()))
        server.enqueue(MockResponse.Builder().code(401).build())

        val code = call()

        assertEquals(401, code)
        assertEquals(1, server.requestCount)
        coVerify(exactly = 1) { tokenStore.clear() }
    }

    @Test
    fun `다른 요청이 이미 재발급했으면 다시 재발급하지 않고 그 토큰을 쓴다`() {
        // 첫 값은 요청에 붙인 토큰, 두 번째 값은 401을 받은 뒤 다시 읽었을 때(그새 다른 요청이 바꿔 둠)의 토큰.
        coEvery { tokenStore.accessToken() } returnsMany listOf("old", "already-renewed")
        server.enqueue(MockResponse.Builder().code(401).build())
        server.enqueue(MockResponse.Builder().code(200).build())

        val code = call()

        assertEquals(200, code)
        server.takeRequest()
        assertEquals("Bearer already-renewed", server.takeRequest().headers["Authorization"])
        coVerify(exactly = 0) { authApi.refresh(any()) }
    }

    @Test
    fun `재발급 응답이 오기 전에 로그아웃됐으면 토큰을 저장하지 않고 포기한다`() {
        coEvery { tokenStore.accessToken() } returns "old"
        coEvery { tokenStore.refreshToken() } returns "refresh-1"
        val renewed = TokenResponse("new", 1800, "refresh-2", UserResponse("user-1", "jinsung", "진성"))
        coEvery { authApi.refresh(RefreshRequest("refresh-1")) } returns renewed
        coEvery { tokenStore.saveIfCurrent("refresh-1", renewed) } returns false // 그사이 clear() 됨
        server.enqueue(MockResponse.Builder().code(401).build())

        val response = client.newCall(Request.Builder().url(server.url("/api/v1/prayers")).build()).execute()

        assertEquals(401, response.code)
        assertEquals(1, server.requestCount) // 재시도 없음
        coVerify(exactly = 0) { tokenStore.clear() } // 로그아웃은 이미 됐으니 다시 지울 필요 없음
    }

    @Test
    fun `재발급 후에도 401이면 한 번만 다시 보내고 멈춘다`() {
        coEvery { tokenStore.accessToken() } returns "old"
        coEvery { tokenStore.refreshToken() } returns "refresh-1"
        coEvery { authApi.refresh(any()) } returns TokenResponse("new", 1800, "refresh-2", UserResponse("user-1", "jinsung", "진성"))
        coEvery { tokenStore.saveIfCurrent(any(), any()) } returns true
        server.enqueue(MockResponse.Builder().code(401).build())
        server.enqueue(MockResponse.Builder().code(401).build())

        val code = call()

        assertEquals(401, code)
        assertEquals(2, server.requestCount)
    }

    private fun call(): Int = client
        .newCall(Request.Builder().url(server.url("/api/v1/cards")).build())
        .execute()
        .use { it.code }
}
