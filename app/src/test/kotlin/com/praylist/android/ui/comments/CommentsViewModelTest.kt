/*
 * 파일 목적: CommentsViewModel 단위 테스트. 댓글 API·신고 API 는 MockK 로 바꿔 끼우고,
 * 목록 읽기 · 작성(공개 범위 반영) · 삭제 · 작성자 차단 뒤 목록이 기대대로 바뀌는지 본다.
 */
package com.praylist.android.ui.comments

import androidx.lifecycle.SavedStateHandle
import com.praylist.android.R
import com.praylist.android.data.comment.Comment
import com.praylist.android.data.comment.CommentApi
import com.praylist.android.data.comment.CommentVisibility
import com.praylist.android.data.comment.CreateCommentRequest
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.safety.BlockRequest
import com.praylist.android.data.safety.SafetyApi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CommentsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val api = mockk<CommentApi>()
    private val safetyApi = mockk<SafetyApi>()

    private val me = UserSummary("u1", "me", "나")
    private val jihye = UserSummary("u2", "jihye", "지혜")

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // SavedStateHandle 은 안드로이드 Bundle 위에서 동작해 JVM 테스트에서 직접 만들 수 없으므로 MockK 로 경로 인자만 흉내 낸다.
    private val savedStateHandle = mockk<SavedStateHandle> { every { get<String>("prayerId") } returns "p1" }

    private fun viewModel() = CommentsViewModel(savedStateHandle, api, safetyApi)

    private fun comment(id: String, author: UserSummary, mine: Boolean) =
        Comment(id, "p1", author, "함께 기도해요", CommentVisibility.EVERYONE, "2026-12-14T03:00:00Z", mine = mine, deletable = mine)

    @Test
    fun `처음 열면 댓글을 읽고, 보내면 선택한 공개 범위로 올리고 목록 끝에 붙인다`() = runTest(dispatcher) {
        coEvery { api.list("p1") } returns listOf(comment("c1", jihye, mine = false))
        val created = comment("c2", me, mine = true).copy(visibility = CommentVisibility.OWNER_ONLY)
        coEvery { api.create("p1", CreateCommentRequest("아멘", CommentVisibility.OWNER_ONLY)) } returns created
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(listOf("c1"), viewModel.uiState.value.comments!!.map { it.id })

        viewModel.setVisibility(CommentVisibility.OWNER_ONLY)
        viewModel.send("  아멘 ")
        advanceUntilIdle()

        assertEquals(listOf("c1", "c2"), viewModel.uiState.value.comments!!.map { it.id })
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `보내기가 실패하면 목록은 그대로고 실패 문구가 켜진다`() = runTest(dispatcher) {
        coEvery { api.list("p1") } returns emptyList()
        coEvery { api.create("p1", any()) } throws IOException("offline")
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.send("아멘")
        advanceUntilIdle()

        assertEquals(emptyList<Comment>(), viewModel.uiState.value.comments)
        assertEquals(R.string.comment_send_failed, viewModel.uiState.value.message)
    }

    @Test
    fun `삭제하면 그 댓글만, 작성자를 차단하면 그 사람 댓글이 모두 사라진다`() = runTest(dispatcher) {
        coEvery { api.list("p1") } returns
            listOf(comment("c1", jihye, mine = false), comment("c2", me, mine = true), comment("c3", jihye, mine = false))
        coEvery { api.delete("c2") } returns Unit
        coEvery { safetyApi.block(BlockRequest("u2")) } returns Unit
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.delete("c2")
        advanceUntilIdle()
        assertEquals(listOf("c1", "c3"), viewModel.uiState.value.comments!!.map { it.id })

        viewModel.blockAuthor(comment("c1", jihye, mine = false))
        advanceUntilIdle()
        assertEquals(emptyList<Comment>(), viewModel.uiState.value.comments)
        assertEquals(R.string.block_done, viewModel.uiState.value.message)
        coVerify(exactly = 1) { safetyApi.block(BlockRequest("u2")) }
    }
}
