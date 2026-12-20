/*
 * 파일 목적: PrayerDays의 날짜 경계 규칙을 고정하는 단위 테스트.
 * 자정·시간대·미래 시작일 같은 경계 조건이 화면 세 군데에서 동일하게 동작함을 보장한다.
 */
package com.praylist.android.core.date

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PrayerDaysTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    @Test
    fun `시작 당일은 D+0이다`() {
        val started = Instant.parse("2026-09-22T03:00:00Z") // KST 12:00
        val today = LocalDate.of(2026, 9, 22)
        assertEquals(0, PrayerDays.daysSince(started, today, seoul))
        assertEquals("D+0", PrayerDays.label(started, today, seoul))
    }

    @Test
    fun `UTC로는 어제지만 KST로는 오늘이면 D+0으로 센다`() {
        // UTC 2026-09-21 16:00 = KST 2026-09-22 01:00. 한국 사용자는 "오늘 만든 기도"로 본다.
        val started = Instant.parse("2026-09-21T16:00:00Z")
        val today = LocalDate.of(2026, 9, 22)
        assertEquals(0, PrayerDays.daysSince(started, today, seoul))
    }

    @Test
    fun `41일 뒤에는 D+41이다`() {
        val started = Instant.parse("2026-08-01T00:00:00Z")
        val today = LocalDate.of(2026, 9, 11)
        assertEquals(41, PrayerDays.daysSince(started, today, seoul))
    }

    @Test
    fun `시작일이 미래면 음수가 아니라 0이다`() {
        val started = Instant.parse("2026-09-23T00:00:00Z")
        val today = LocalDate.of(2026, 9, 22)
        assertEquals(0, PrayerDays.daysSince(started, today, seoul))
    }

    @Test
    fun `당일 응답은 0이다(화면이 "당일 응답"으로 보여 준다)`() {
        val started = Instant.parse("2026-09-22T01:00:00Z")
        val answered = Instant.parse("2026-09-22T09:00:00Z")
        assertEquals(0, PrayerDays.daysUntilAnswered(started, answered, seoul))
    }

    @Test
    fun `UTC로는 같은 날이지만 KST로는 다음 날 응답이면 1이다`() {
        // UTC 09-22 10:00 시작 → UTC 09-22 16:00 응답 = KST 09-23 01:00. 한국 사용자에겐 다음 날 응답이다.
        val started = Instant.parse("2026-09-22T10:00:00Z")
        val answered = Instant.parse("2026-09-22T16:00:00Z")
        assertEquals(1, PrayerDays.daysUntilAnswered(started, answered, seoul))
    }

    @Test
    fun `28일 뒤 응답은 28이다`() {
        val started = Instant.parse("2026-05-02T00:00:00Z")
        val answered = Instant.parse("2026-05-30T00:00:00Z")
        assertEquals(28, PrayerDays.daysUntilAnswered(started, answered, seoul))
    }
}
