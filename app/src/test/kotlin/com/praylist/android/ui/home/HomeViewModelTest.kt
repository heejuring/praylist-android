/*
 * 파일 목적: 홈 ViewModel 이 내 목록과 친구 피드를 필터·집계해 화면 상태로 바꾸고, 실패를 플래그로 알리는지 확인한다.
 *
 * 저장소는 실제 PrayerRepository·FriendRepository 를 쓰고 그 아래 서버(PrayerApi·FriendApi)만 가짜로 바꾼다. 그래야
 * "체크 → 진행률 변화"처럼 두 층을 가로지르는 동작을 그대로 검증할 수 있다.
 */
package com.praylist.android.ui.home

import com.praylist.android.data.auth.TokenStore
import com.praylist.android.data.friend.FeedItem
import com.praylist.android.data.friend.FriendApi
import com.praylist.android.data.friend.FriendRepository
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.media.MediaApi
import com.praylist.android.data.prayer.FakePrayerDao
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerApi
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.data.prayer.PrayerStatus
import com.praylist.android.data.prayer.PrayerVisibility
import io.mockk.coEvery
import io.mockk.mockk
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val api = mockk<PrayerApi>()
    private val friendApi = mockk<FriendApi>()
    private val tokenStore = mockk<TokenStore>()
    private val clock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Seoul"))
    private lateinit var repository: PrayerRepository
    private lateinit var friendRepository: FriendRepository

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { tokenStore.userId() } returns "user-1"
        repository = PrayerRepository(api, mockk<MediaApi>(), FakePrayerDao(), Json { ignoreUnknownKeys = true }, tokenStore, clock)
        friendRepository = FriendRepository(friendApi, api, repository)
        stubFeed()
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `목록을 읽으면 전체 개수와 오늘 체크 개수를 집계한다`() = runTest(dispatcher) {
        stubLists(prayer("a", checked = true), prayer("b"), prayer("c", PrayerCategory.INTERCESSION, checked = true))
        val viewModel = HomeViewModel(repository, friendRepository)
        val collector = collect(viewModel)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(3, state.totalCount)
        assertEquals(2, state.checkedCount)
        assertEquals(3, state.prayers!!.size)
        assertFalse(state.loadFailed)
        collector.cancel()
    }

    @Test
    fun `필터를 바꾸면 목록만 좁아지고 집계는 전체 기준이다`() = runTest(dispatcher) {
        stubLists(prayer("a"), prayer("b", PrayerCategory.INTERCESSION))
        val viewModel = HomeViewModel(repository, friendRepository)
        val collector = collect(viewModel)
        advanceUntilIdle()

        viewModel.setFilter(HomeFilter.INTERCESSION)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("b"), state.prayers!!.map { it.id })
        assertEquals(2, state.totalCount)
        assertEquals(HomeFilter.INTERCESSION, state.filter)
        collector.cancel()
    }

    @Test
    fun `전체 탭에는 친구 피드가 함께 오고, 친구 탭에는 친구 것만, 개인 탭에는 내 것만 온다`() = runTest(dispatcher) {
        stubLists(prayer("a"))
        stubFeed(feedItem("f1"))
        val viewModel = HomeViewModel(repository, friendRepository)
        val collector = collect(viewModel)
        advanceUntilIdle()

        assertEquals(listOf("a"), viewModel.uiState.value.prayers!!.map { it.id })
        assertEquals(listOf("f1"), viewModel.uiState.value.friendPrayers!!.map { it.prayer.id })
        assertEquals(1, viewModel.uiState.value.totalCount)

        viewModel.setFilter(HomeFilter.FRIENDS)
        advanceUntilIdle()
        assertEquals(emptyList<String>(), viewModel.uiState.value.prayers!!.map { it.id })
        assertEquals(listOf("f1"), viewModel.uiState.value.friendPrayers!!.map { it.prayer.id })

        viewModel.setFilter(HomeFilter.PERSONAL)
        advanceUntilIdle()
        assertEquals(listOf("a"), viewModel.uiState.value.prayers!!.map { it.id })
        assertEquals(emptyList<FeedItem>(), viewModel.uiState.value.friendPrayers)
        collector.cancel()
    }

    @Test
    fun `친구 피드만 실패하면 feedFailed 가 켜지고 내 목록은 그대로 온다`() = runTest(dispatcher) {
        stubLists(prayer("a"))
        coEvery { friendApi.feed(any()) } throws IOException("offline")
        val viewModel = HomeViewModel(repository, friendRepository)
        val collector = collect(viewModel)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.feedFailed)
        assertFalse(state.loadFailed)
        assertEquals(listOf("a"), state.prayers!!.map { it.id })
        assertEquals(null, state.friendPrayers)
        collector.cancel()
    }

    @Test
    fun `함께 기도하기가 성공하면 사본이 내 목록에 들어오고 안내 문구가 켜진다`() = runTest(dispatcher) {
        stubLists(prayer("a"))
        stubFeed(feedItem("f1"))
        coEvery { api.coPray("f1", any()) } returns prayer("copy-of-f1")
        val viewModel = HomeViewModel(repository, friendRepository)
        val collector = collect(viewModel)
        advanceUntilIdle()

        viewModel.coPray("f1")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.prayers!!.any { it.id == "copy-of-f1" })
        assertTrue(state.friendPrayers!!.single().coPraying)
        assertEquals(com.praylist.android.R.string.co_pray_done, state.message)
        viewModel.consumeMessage()
        advanceUntilIdle()
        assertEquals(null, viewModel.uiState.value.message)
        collector.cancel()
    }

    @Test
    fun `함께 기도 취소가 성공하면 사본이 내 목록에서 빠지고 친구 카드가 되돌아온다`() = runTest(dispatcher) {
        stubLists(prayer("a"), prayer("copy-of-f1").copy(sourcePrayerId = "f1"))
        stubFeed(feedItem("f1").copy(coPraying = true))
        coEvery { api.cancelCoPray("f1") } returns Unit
        val viewModel = HomeViewModel(repository, friendRepository)
        val collector = collect(viewModel)
        advanceUntilIdle()

        viewModel.cancelCoPray("f1")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("a"), state.prayers!!.map { it.id })
        assertFalse(state.friendPrayers!!.single().coPraying)
        assertEquals(com.praylist.android.R.string.co_pray_cancel_done, state.message)
        collector.cancel()
    }

    @Test
    fun `서버에 닿지 못하면 loadFailed 가 켜진다`() = runTest(dispatcher) {
        coEvery { api.list(any(), any()) } throws IOException("offline")
        val viewModel = HomeViewModel(repository, friendRepository)
        val collector = collect(viewModel)

        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.loadFailed)
        assertEquals(null, viewModel.uiState.value.prayers)
        collector.cancel()
    }

    @Test
    fun `체크하면 진행률이 바로 올라가고, 실패하면 되돌아오며 checkFailed 가 켜진다`() = runTest(dispatcher) {
        stubLists(prayer("a"), prayer("b"))
        val viewModel = HomeViewModel(repository, friendRepository)
        val collector = collect(viewModel)
        advanceUntilIdle()
        coEvery { api.check("a", any()) } returns Unit
        coEvery { api.check("b", any()) } throws IOException("offline")

        viewModel.setChecked("a", true)
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.checkedCount)

        viewModel.setChecked("b", true)
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.checkedCount)
        assertTrue(viewModel.uiState.value.checkFailed)

        viewModel.consumeCheckFailed()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.checkFailed)
        collector.cancel()
    }

    /** uiState 는 WhileSubscribed 라 구독자가 있어야 값이 흐른다. 테스트 동안 구독을 유지한다. */
    private fun kotlinx.coroutines.test.TestScope.collect(viewModel: HomeViewModel): Job =
        backgroundScope.launch { viewModel.uiState.collect {} }

    /** 친구 피드·친구 목록·신청을 주어진 피드로 고정한다. 기본은 모두 빈 목록. */
    private fun stubFeed(vararg feed: FeedItem) {
        coEvery { friendApi.feed(any()) } returns feed.toList()
        coEvery { friendApi.friends() } returns emptyList()
        coEvery { friendApi.pendingRequests() } returns emptyList()
    }

    private fun feedItem(id: String) = FeedItem(
        prayer = prayer(id, PrayerCategory.INTERCESSION),
        owner = UserSummary(id = "user-2", handle = "minsu", displayName = "민수"),
        coPraying = false,
    )

    private fun stubLists(vararg praying: Prayer) {
        coEvery { api.list("praying", any()) } returns praying.toList()
        coEvery { api.list("answered", any()) } returns emptyList()
    }

    private fun prayer(id: String, category: PrayerCategory = PrayerCategory.PERSONAL, checked: Boolean = false) = Prayer(
        id = id,
        title = "기도 $id",
        category = category,
        visibility = PrayerVisibility.PRIVATE,
        isPinned = false,
        status = PrayerStatus.PRAYING,
        createdAt = "2026-12-01T00:00:00Z",
        updatedAt = "2026-12-01T00:00:00Z",
        checkedToday = checked,
        weekCheckCount = 0,
        totalCheckCount = 0,
    )
}
