/*
 * 파일 목적: ReminderScheduler.nextTrigger(다음 알림 시각 계산) 단위 테스트. AlarmManager 는 기기 없이 못 쓰므로 순수 계산만 본다.
 */
package com.praylist.android.reminder

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ReminderSchedulerTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    @Test
    fun `오늘 그 시각이 아직 안 지났으면 오늘 울린다`() {
        val now = ZonedDateTime.of(2026, 12, 14, 9, 0, 0, 0, seoul)
        val at = ReminderScheduler.nextTrigger(now, LocalTime.of(21, 0))
        assertEquals(Instant.parse("2026-12-14T12:00:00Z"), at) // 21:00 KST = 12:00Z
    }

    @Test
    fun `오늘 그 시각이 지났거나 같은 분이면 내일 울린다`() {
        val passed = ZonedDateTime.of(2026, 12, 14, 21, 30, 0, 0, seoul)
        assertEquals(Instant.parse("2026-12-15T12:00:00Z"), ReminderScheduler.nextTrigger(passed, LocalTime.of(21, 0)))

        val sameMinute = ZonedDateTime.of(2026, 12, 14, 21, 0, 0, 0, seoul)
        assertEquals(Instant.parse("2026-12-15T12:00:00Z"), ReminderScheduler.nextTrigger(sameMinute, LocalTime.of(21, 0)))
    }
}
