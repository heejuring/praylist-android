/*
 * 파일 목적: PrayerRepository 의 캐시 규칙을 확인한다 — 정렬(고정 먼저·최신순), 응답 처리 시 목록 이동,
 * 체크의 낙관적 반영과 실패 시 되돌림, 계정이 바뀌면 캐시를 비우는지.
 *
 * 서버(PrayerApi)와 토큰 저장소는 MockK 가짜다.
 */
package com.praylist.android.data.prayer

import com.praylist.android.data.auth.TokenStore
import com.praylist.android.data.media.MediaApi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class PrayerRepositoryTest {
    private val api = mockk<PrayerApi>()
    private val mediaApi = mockk<MediaApi>()
    private val dao = FakePrayerDao()
    private val tokenStore = mockk<TokenStore>()

    // 2026-12-14 (일) 정오, 한국 시간. today 가 이 날짜를 돌려준다.
    private val clock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Seoul"))
    private lateinit var repository: PrayerRepository

    @BeforeEach
    fun setUp() {
        coEvery { tokenStore.userId() } returns "user-1"
        repository = PrayerRepository(api, mediaApi, dao, Json { ignoreUnknownKeys = true }, tokenStore, clock)
    }

    @Test
    fun `서버에서 읽은 목록은 디스크 캐시에도 남고, 다음 저장소는 서버 전에 그 캐시부터 보여 준다`() = runTest {
        stubLists(praying = listOf(prayer("a")), answered = listOf(prayer("z", status = PrayerStatus.ANSWERED)))
        repository.refresh()
        assertEquals(setOf("a", "z"), dao.rows.keys)

        // 앱을 다시 켠 상황: 새 저장소 인스턴스, 서버는 꺼져 있다.
        val offline = PrayerRepository(api, mediaApi, dao, Json { ignoreUnknownKeys = true }, tokenStore, clock)
        coEvery { api.list(any(), any()) } throws IOException("offline")
        runCatching { offline.refresh() }

        assertEquals(listOf("a"), offline.praying.value!!.map { it.id })
        assertEquals(listOf("z"), offline.answered.value!!.map { it.id })
    }

    @Test
    fun `loadCache 는 서버 없이 디스크 캐시만 올리고, 로그인 전이면 null 을 돌려준다`() = runTest {
        stubLists(praying = listOf(prayer("a")))
        repository.refresh()

        // 위젯이 프로세스를 새로 띄운 상황: 서버는 부르지 않는다.
        val cold = PrayerRepository(api, mediaApi, dao, Json { ignoreUnknownKeys = true }, tokenStore, clock)
        coEvery { api.list(any(), any()) } throws IllegalStateException("서버를 부르면 안 된다")
        assertEquals("user-1", cold.loadCache())
        assertEquals(listOf("a"), cold.praying.value!!.map { it.id })

        coEvery { tokenStore.userId() } returns null
        val loggedOut = PrayerRepository(api, mediaApi, dao, Json { ignoreUnknownKeys = true }, tokenStore, clock)
        assertEquals(null, loggedOut.loadCache())
        assertEquals(null, loggedOut.praying.value)
    }

    @Test
    fun `서버 응답을 기다리는 사이 로그아웃되면 그 목록을 캐시에 남기지 않는다`() = runTest {
        coEvery { api.list("praying", any()) } coAnswers {
            coEvery { tokenStore.userId() } returns null // 응답이 오기 전에 로그아웃
            listOf(prayer("a"))
        }
        coEvery { api.list("answered", any()) } returns emptyList()

        repository.refresh()

        assertEquals(null, repository.praying.value)
        assertEquals(emptySet<String>(), dao.rows.keys)
    }

    @Test
    fun `로그아웃하면 디스크 캐시도 비운다`() = runTest {
        stubLists(praying = listOf(prayer("a")))
        repository.refresh()

        repository.clear()

        assertTrue(dao.rows.isEmpty())
        assertNull(repository.praying.value)
    }

    @Test
    fun `첨부를 지우면 캐시의 기도제목에서도 바로 빠진다`() = runTest {
        val media = PrayerMedia("m1", MediaKind.IMAGE, "http://x/media/m1.img", "image/jpeg", 10)
        stubLists(praying = listOf(prayer("a").copy(media = listOf(media))))
        repository.refresh()
        coEvery { mediaApi.delete("a", "m1") } returns Unit

        repository.deleteMedia("a", "m1")

        assertTrue(repository.cached("a")!!.media.isEmpty())
    }

    @Test
    fun `오늘 날짜는 시계 기준이고 ISO 형식으로 서버에 보낸다`() = runTest {
        coEvery { api.list("praying", "2026-12-14") } returns emptyList()
        coEvery { api.list("answered", "2026-12-14") } returns emptyList()

        repository.refresh()

        assertEquals("2026-12-14", repository.today.toString())
        coVerify { api.list("praying", "2026-12-14") }
    }

    @Test
    fun `새로 만든 기도제목은 고정 먼저, 그다음 최신순으로 들어간다`() = runTest {
        stubLists(
            praying = listOf(
                prayer("old", createdAt = "2026-12-01T00:00:00Z"),
                prayer("pinned", pinned = true, createdAt = "2026-11-01T00:00:00Z"),
            ),
        )
        repository.refresh()
        val created = prayer("new", createdAt = "2026-12-14T00:00:00Z")
        coEvery { api.create(any()) } returns created

        repository.create(CreatePrayerRequest("새 기도", null, PrayerCategory.PERSONAL, PrayerVisibility.PRIVATE))

        assertEquals(listOf("pinned", "new", "old"), repository.praying.value!!.map { it.id })
    }

    @Test
    fun `응답 처리하면 기도 중에서 빠지고 보관함에 들어간다`() = runTest {
        stubLists(praying = listOf(prayer("a"), prayer("b")))
        repository.refresh()
        coEvery { api.answer("a", AnswerPrayerRequest("합격!"), "2026-12-14") } returns
            prayer("a", status = PrayerStatus.ANSWERED, answeredAt = "2026-12-14T03:00:00Z")

        repository.answer("a", "합격!")

        assertEquals(listOf("b"), repository.praying.value!!.map { it.id })
        assertEquals(listOf("a"), repository.answered.value!!.map { it.id })
    }

    @Test
    fun `체크는 즉시 반영되고 횟수도 함께 늘어난다`() = runTest {
        stubLists(praying = listOf(prayer("a", week = 2, total = 10)))
        repository.refresh()
        coEvery { api.check("a", "2026-12-14") } returns Unit

        repository.setCheckedToday("a", true)

        val after = repository.cached("a")!!
        assertTrue(after.checkedToday)
        assertEquals(3, after.weekCheckCount)
        assertEquals(11, after.totalCheckCount)
    }

    @Test
    fun `체크 서버 반영이 실패하면 원래대로 되돌리고 예외를 올린다`() = runTest {
        stubLists(praying = listOf(prayer("a", week = 2, total = 10)))
        repository.refresh()
        coEvery { api.check("a", any()) } throws IOException("offline")

        val thrown = runCatching { repository.setCheckedToday("a", true) }.exceptionOrNull()

        assertTrue(thrown is IOException)
        val after = repository.cached("a")!!
        assertFalse(after.checkedToday)
        assertEquals(2, after.weekCheckCount)
        assertEquals(10, after.totalCheckCount)
    }

    @Test
    fun `이미 체크된 상태에서 다시 체크해도 횟수는 그대로다`() = runTest {
        stubLists(praying = listOf(prayer("a", checked = true, week = 3, total = 11)))
        repository.refresh()
        coEvery { api.check("a", any()) } returns Unit

        repository.setCheckedToday("a", true)

        assertEquals(3, repository.cached("a")!!.weekCheckCount)
    }

    @Test
    fun `다른 계정으로 로그인하면 이전 캐시를 비운 뒤 새로 읽는다`() = runTest {
        stubLists(praying = listOf(prayer("mine")))
        repository.refresh()
        assertEquals(1, repository.praying.value!!.size)

        coEvery { tokenStore.userId() } returns "user-2"
        coEvery { api.list("praying", any()) } throws IOException("offline")

        runCatching { repository.refresh() }

        // 서버에 닿지 못했어도 다른 사람의 기도제목이 남아 있으면 안 된다.
        assertNull(repository.praying.value)
    }

    @Test
    fun `삭제하면 두 목록 모두에서 사라진다`() = runTest {
        stubLists(praying = listOf(prayer("a"), prayer("b")))
        repository.refresh()
        coEvery { api.delete("a") } returns Unit

        repository.delete("a")

        assertEquals(listOf("b"), repository.praying.value!!.map { it.id })
        assertNull(repository.cached("a"))
    }

    private fun stubLists(praying: List<Prayer> = emptyList(), answered: List<Prayer> = emptyList()) {
        coEvery { api.list("praying", any()) } returns praying
        coEvery { api.list("answered", any()) } returns answered
    }

    private fun prayer(
        id: String,
        pinned: Boolean = false,
        checked: Boolean = false,
        week: Int = 0,
        total: Int = 0,
        status: PrayerStatus = PrayerStatus.PRAYING,
        answeredAt: String? = null,
        createdAt: String = "2026-12-01T00:00:00Z",
    ) = Prayer(
        id = id,
        title = "기도 $id",
        category = PrayerCategory.PERSONAL,
        visibility = PrayerVisibility.PRIVATE,
        isPinned = pinned,
        status = status,
        answeredAt = answeredAt,
        createdAt = createdAt,
        updatedAt = createdAt,
        checkedToday = checked,
        weekCheckCount = week,
        totalCheckCount = total,
    )
}
