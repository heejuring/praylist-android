/*
 * 파일 목적: access 토큰이 만료된 채 요청 여러 개가 동시에 나가도 재발급이 막히지 않고 모두 끝나는지 확인한다.
 *
 * 왜 따로 두는가: OkHttp 는 한 서버로 동시에 5개까지만 보낸다. 5개가 모두 401 을 받고 재발급을 기다리는데, 재발급
 * 요청도 같은 대기열을 쓰면 차례가 영영 오지 않아 화면이 무한 로딩에 빠졌다(2026-12-23 에뮬레이터에서 발견).
 * 앱이 실제로 쓰는 NetworkModule 의 클라이언트 구성을 그대로 시험한다.
 */
package com.praylist.android.data.auth

import com.praylist.android.di.NetworkModule
import io.mockk.coEvery
import io.mockk.mockk
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.Response
import okio.IOException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class ConcurrentTokenRefreshTest {
    @Test
    fun `토큰이 만료된 채 요청 8개가 동시에 나가도 재발급은 한 번이고 모두 성공한다`() {
        val refreshCount = AtomicInteger()
        val server = MockWebServer()
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse = when {
                    request.url.encodedPath.endsWith("/refresh") -> {
                        refreshCount.incrementAndGet()
                        MockResponse.Builder().addHeader("Content-Type", "application/json").body(RENEWED).build()
                    }
                    request.headers["Authorization"] == "Bearer new" -> MockResponse.Builder().code(OK).build()
                    // 5개가 모두 401 을 받을 때까지 겹치도록 조금 늦게 답한다.
                    else -> MockResponse.Builder().code(UNAUTHORIZED).headersDelay(DELAY_MILLIS, TimeUnit.MILLISECONDS).build()
                }
            }
        server.start()

        val accessToken = AtomicReference("old")
        val tokenStore = mockk<TokenStore>()
        coEvery { tokenStore.accessToken() } answers { accessToken.get() }
        coEvery { tokenStore.refreshToken() } returns "refresh-1"
        coEvery { tokenStore.saveIfCurrent("refresh-1", any()) } answers {
            accessToken.set(secondArg<TokenResponse>().accessToken)
            true
        }
        val base = NetworkModule.provideOkHttpClient()
        val authApi =
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .client(base)
                .addConverterFactory(NetworkModule.provideJson().asConverterFactory("application/json".toMediaType()))
                .build()
                .create(AuthApi::class.java)
        val client =
            NetworkModule.provideAuthorizedOkHttpClient(base, AuthInterceptor(tokenStore), TokenAuthenticator(authApi, tokenStore))

        val done = CountDownLatch(REQUESTS)
        val succeeded = AtomicInteger()
        repeat(REQUESTS) {
            client.newCall(Request.Builder().url(server.url("/api/v1/feed")).build()).enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) = done.countDown()

                    override fun onResponse(call: Call, response: Response) {
                        response.use { if (it.code == OK) succeeded.incrementAndGet() }
                        done.countDown()
                    }
                },
            )
        }

        assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS), "재발급이 막혀 요청이 끝나지 않는다")
        assertEquals(REQUESTS, succeeded.get())
        assertEquals(1, refreshCount.get())
        server.close()
    }

    private companion object {
        const val REQUESTS = 8
        const val OK = 200
        const val UNAUTHORIZED = 401
        const val DELAY_MILLIS = 200L
        const val WAIT_SECONDS = 10L
        const val RENEWED =
            """{"accessToken":"new","accessTokenExpiresIn":1800,"refreshToken":"refresh-2",""" +
                """"user":{"id":"user-1","handle":"jinsung","displayName":"진성"}}"""
    }
}
