/*
 * 파일 목적: FriendsViewModel 의 친구 신청이 409(상대가 먼저 신청함)를 받았을 때, 자동 수락 없이
 * 목록을 다시 읽고 안내 문구를 보여 주는지, 그리고 초대 링크를 만들고 받는 흐름을 확인한다.
 */
package com.praylist.android.ui.friends

import com.praylist.android.R
import com.praylist.android.data.auth.AccountApi
import com.praylist.android.data.friend.FriendRepository
import com.praylist.android.data.friend.PendingInvite
import com.praylist.android.data.friend.Relation
import com.praylist.android.data.friend.UserSearchResponse
import com.praylist.android.data.friend.UserSummary
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class FriendsViewModelTest {
    private val repository = mockk<FriendRepository>()
    private val accountApi = mockk<AccountApi>()
    private val pendingInvite = PendingInvite()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { repository.feed } returns MutableStateFlow(null)
        every { repository.friends } returns MutableStateFlow(null)
        every { repository.requests } returns MutableStateFlow(null)
    }

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `상대가 먼저 신청해 409 가 오면 수락하지 않고 목록을 다시 읽어 안내한다`() = runTest {
        coEvery { repository.request("minsu") } throws HttpException(Response.error<Any>(409, "".toResponseBody()))
        coEvery { repository.refresh() } returns Unit
        val viewModel = FriendsViewModel(repository, pendingInvite)

        viewModel.requestFriend("minsu")

        assertEquals(R.string.friend_request_conflict, viewModel.uiState.first { it.message != null }.message)
        coVerify(exactly = 1) { repository.refresh() }
        coVerify(exactly = 0) { repository.accept(any()) }
    }

    @Test
    fun `초대 창을 열면 서버의 내 아이디로 만든 링크가 나오고 닫으면 사라진다`() = runTest {
        coEvery { accountApi.me() } returns mockk { every { handle } returns "jihye" }
        val viewModel = InviteViewModel(accountApi)

        viewModel.open()
        assertTrue(viewModel.uiState.value.link!!.endsWith("/invite/jihye"))

        viewModel.close()
        assertNull(viewModel.uiState.value.link)
    }

    @Test
    fun `초대 링크로 들어오면 초대한 사람을 찾아만 주고 신청은 하지 않는다`() = runTest {
        val minsu = UserSearchResponse(UserSummary("u3", "minsu", "민수"), Relation.NONE)
        coEvery { repository.search("minsu") } returns minsu
        pendingInvite.offer("https://praylist.jindocard.com/invite/minsu?utm=kakao")
        val viewModel = FriendsViewModel(repository, pendingInvite)

        viewModel.showInviter(viewModel.inviterHandle.value!!)

        assertEquals(minsu, viewModel.uiState.first { it.search.result != null }.search.result)
        assertNull(viewModel.inviterHandle.value)
        coVerify(exactly = 0) { repository.request(any()) }
    }

    @Test
    fun `초대 링크가 아닌 주소는 무시한다`() {
        listOf(null, "https://praylist.jindocard.com/privacy", "https://praylist.jindocard.com/invite/AB", "https://x.com/invite/a/b")
            .forEach(pendingInvite::offer)
        assertNull(pendingInvite.handle.value)
    }
}
