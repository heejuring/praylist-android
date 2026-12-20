/*
 * 파일 목적: FriendRepository 단위 테스트. 서버(FriendApi·PrayerApi)는 MockK 로 바꿔 끼우고,
 * 신청·수락·거절·끊기·함께 기도하기 뒤에 메모리 목록이 기대대로 바뀌는지 본다.
 */
package com.praylist.android.data.friend

import com.praylist.android.data.auth.TokenStore
import com.praylist.android.data.media.MediaApi
import com.praylist.android.data.prayer.FakePrayerDao
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerApi
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.data.prayer.PrayerStatus
import com.praylist.android.data.prayer.PrayerVisibility
import com.praylist.android.data.prayer.SourceInfo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class FriendRepositoryTest {
    private val api = mockk<FriendApi>()
    private val prayerApi = mockk<PrayerApi>()
    private val tokenStore = mockk<TokenStore>()
    private val clock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Seoul"))
    private lateinit var prayers: PrayerRepository
    private lateinit var repository: FriendRepository

    private val jihye = UserSummary("u2", "jihye", "지혜")
    private val minsu = UserSummary("u3", "minsu", "민수")

    @BeforeEach
    fun setUp() {
        coEvery { tokenStore.userId() } returns "user-1"
        prayers = PrayerRepository(prayerApi, mockk<MediaApi>(), FakePrayerDao(), Json { ignoreUnknownKeys = true }, tokenStore, clock)
        repository = FriendRepository(api, prayerApi, prayers)
        coEvery { api.feed("2026-12-14") } returns listOf(FeedItem(prayer("p1"), jihye, coPraying = false))
        coEvery { api.friends() } returns listOf(FriendResponse(jihye, "2026-12-01T00:00:00Z"))
        coEvery { api.pendingRequests() } returns
            listOf(FriendRequestResponse("r1", minsu, incoming = true, createdAt = "2026-12-13T00:00:00Z"))
    }

    @Test
    fun `refresh 는 피드·친구·신청을 함께 읽고, 로그아웃(clear)하면 모두 null 로 돌아간다`() = runTest {
        assertNull(repository.feed.value)
        repository.refresh()
        assertEquals(listOf("p1"), repository.feed.value!!.map { it.prayer.id })
        assertEquals(listOf("jihye"), repository.friends.value!!.map { it.user.handle })
        assertEquals(listOf("r1"), repository.requests.value!!.map { it.id })

        repository.clear()
        assertNull(repository.feed.value)
        assertNull(repository.friends.value)
        assertNull(repository.requests.value)
    }

    @Test
    fun `수락하면 신청 목록에서 빠지고 친구 목록 맨 앞에 들어오며 피드를 다시 읽는다`() = runTest {
        repository.refresh()
        coEvery { api.accept("r1") } returns FriendResponse(minsu, "2026-12-14T03:00:00Z")
        coEvery { api.feed("2026-12-14") } returns
            listOf(FeedItem(prayer("p1"), jihye, coPraying = false), FeedItem(prayer("p9"), minsu, coPraying = false))

        repository.accept("r1")

        assertTrue(repository.requests.value!!.isEmpty())
        assertEquals(listOf("minsu", "jihye"), repository.friends.value!!.map { it.user.handle })
        assertEquals(listOf("p1", "p9"), repository.feed.value!!.map { it.prayer.id })
    }

    @Test
    fun `거절은 신청만 지우고, 친구 끊기는 친구와 그 사람의 피드 글을 함께 지운다`() = runTest {
        repository.refresh()
        coEvery { api.decline("r1") } returns Unit
        repository.decline("r1")
        assertTrue(repository.requests.value!!.isEmpty())
        assertEquals(1, repository.friends.value!!.size)

        coEvery { api.unfriend("u2") } returns Unit
        repository.unfriend("u2")
        assertTrue(repository.friends.value!!.isEmpty())
        assertTrue(repository.feed.value!!.isEmpty())
    }

    @Test
    fun `함께 기도하기는 내 홈 목록에 사본을 넣고 피드 항목을 coPraying 으로 바꾼다`() = runTest {
        repository.refresh()
        val copy =
            prayer("c1").copy(
                source = SourceInfo("p1", "u-jihye", "jihye", "지혜", PrayerStatus.PRAYING),
                category = PrayerCategory.INTERCESSION,
            )
        coEvery { prayerApi.coPray("p1", "2026-12-14") } returns copy

        repository.coPray("p1")

        assertEquals(listOf("c1"), prayers.praying.value!!.map { it.id })
        assertEquals("p1", prayers.praying.value!!.single().source?.prayerId)
        assertTrue(repository.feed.value!!.single().coPraying)
        coVerify(exactly = 1) { prayerApi.coPray("p1", "2026-12-14") }
    }

    @Test
    fun `친구 기도제목에 오늘 기도했어요를 누르면 체크 API 를 부르고 피드 항목의 체크 상태·횟수만 바뀐다`() = runTest {
        repository.refresh()
        coEvery { prayerApi.check("p1", "2026-12-14") } returns Unit
        coEvery { prayerApi.uncheck("p1", "2026-12-14") } returns Unit

        repository.setFriendChecked("p1", true)
        val checked = repository.feed.value!!.single()
        assertTrue(checked.prayer.checkedToday)
        assertEquals(1, checked.prayer.totalCheckCount)
        assertEquals(false, checked.coPraying) // 함께 기도하기(사본)가 생기진 않는다.
        assertTrue(prayers.praying.value.isNullOrEmpty())

        repository.setFriendChecked("p1", false)
        val unchecked = repository.feed.value!!.single()
        assertEquals(false, unchecked.prayer.checkedToday)
        assertEquals(0, unchecked.prayer.totalCheckCount)
        coVerify(exactly = 1) { prayerApi.check("p1", "2026-12-14") }
        coVerify(exactly = 1) { prayerApi.uncheck("p1", "2026-12-14") }
    }

    private fun prayer(id: String) = Prayer(
        id = id,
        title = "기도 $id",
        category = PrayerCategory.PERSONAL,
        visibility = PrayerVisibility.FRIENDS,
        isPinned = false,
        status = PrayerStatus.PRAYING,
        createdAt = "2026-12-01T00:00:00Z",
        updatedAt = "2026-12-01T00:00:00Z",
        checkedToday = false,
        weekCheckCount = 0,
        totalCheckCount = 0,
    )
}
