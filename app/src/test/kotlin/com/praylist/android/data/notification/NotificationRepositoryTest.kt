/*
 * 파일 목적: NotificationRepository 단위 테스트. 서버(NotificationApi)는 MockK 로 바꿔 끼우고,
 * 읽기 · 모두 읽음(낙관적 갱신) · 로그아웃 비우기가 기대대로 동작하는지 본다.
 */
package com.praylist.android.data.notification

import com.praylist.android.data.friend.UserSummary
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NotificationRepositoryTest {
    private val api = mockk<NotificationApi>()
    private val repository = NotificationRepository(api)

    private val jihye = UserSummary("u2", "jihye", "지혜")
    private val unread =
        NotificationItem("n1", NotificationKind.PRAYED, jihye, "p1", "지혜님이 함께 기도했어요", read = false, createdAt = "2026-12-14T03:00:00Z")
    private val read =
        NotificationItem("n2", NotificationKind.FRIEND_ACCEPTED, jihye, null, "친구가 됐어요", read = true, createdAt = "2026-12-13T03:00:00Z")

    @Test
    fun `refresh 는 목록과 안 읽은 개수를 그대로 들고, clear 하면 null 로 돌아간다`() = runTest {
        coEvery { api.list() } returns NotificationList(listOf(unread, read), unreadCount = 1)
        assertNull(repository.list.value)

        repository.refresh()
        assertEquals(listOf("n1", "n2"), repository.list.value!!.items.map { it.id })
        assertEquals(1L, repository.list.value!!.unreadCount)

        repository.clear()
        assertNull(repository.list.value)
    }

    @Test
    fun `markAllRead 는 서버를 부르고 메모리의 모든 항목을 읽음으로 바꾼다`() = runTest {
        coEvery { api.list() } returns NotificationList(listOf(unread, read), unreadCount = 1)
        coEvery { api.readAll() } returns Unit
        repository.refresh()

        repository.markAllRead()

        assertEquals(0L, repository.list.value!!.unreadCount)
        assertTrue(repository.list.value!!.items.all { it.read })
        coVerify(exactly = 1) { api.readAll() }
    }
}
