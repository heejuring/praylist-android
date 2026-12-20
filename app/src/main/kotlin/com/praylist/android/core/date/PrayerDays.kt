/*
 * 파일 목적: 기도제목의 "D+n" 경과 일수와 날짜 경계를 계산하는 순수 함수 모음.
 *
 * 이 파일이 존재하는 이유:
 *  - 홈(S2)·상세(S4)·보관함(S8) 세 화면이 모두 "기도 시작일로부터 며칠째인지"를 보여 준다(기획서 03).
 *    같은 계산이 세 군데 흩어지면 하루 어긋나는 버그가 화면마다 다르게 난다. 한곳에 두고 테스트로 고정한다.
 *  - Android 프레임워크에 의존하지 않는 순수 Kotlin이라 JVM 단위 테스트로 빠르게 검증할 수 있다.
 *
 * 날짜 기준:
 *  - "하루"의 경계는 기기의 로컬 시간대(한국 사용자는 KST)다. 서버는 UTC 시각을 주고, 앱이 로컬 날짜로 바꿔 센다.
 *    자정 직후 기도한 사용자가 "어제 것"으로 기록되는 혼란을 막기 위함이다.
 */
package com.praylist.android.core.date

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 기도 시작일 관련 계산기.
 *
 * 모든 함수는 `today`와 `zone`을 매개변수로 받아 현재 시각·시간대에 의존하지 않는다.
 * 그래야 테스트에서 "2026-09-22 KST"처럼 날짜를 고정해 검증할 수 있다.
 */
object PrayerDays {
    /**
     * 기도 시작일부터 오늘까지 며칠째인지 센다. 시작 당일은 D+0, 다음 날은 D+1.
     *
     * 시작일이 오늘보다 미래인 비정상 데이터는 0으로 자른다. 서버 시계와 기기 시계가 몇 분 어긋나
     * 방금 만든 기도제목이 "내일 시작"으로 잡히는 경우가 실제로 있기 때문이다.
     *
     * @param startedAt 기도제목 생성 시각(서버가 준 UTC 시각).
     * @param today 오늘 날짜(기기 로컬). 기본값 대신 항상 넘겨 테스트 가능하게 한다.
     * @param zone 날짜 경계를 판단할 시간대. 보통 [ZoneId.systemDefault].
     * @return 0 이상의 경과 일수.
     */
    fun daysSince(startedAt: Instant, today: LocalDate, zone: ZoneId): Long {
        val startDate = startedAt.atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(startDate, today).coerceAtLeast(0)
    }

    /**
     * 화면에 표시할 "D+n" 문자열. 표기 규칙을 한곳에 고정하기 위한 얇은 래퍼.
     *
     * @param startedAt 기도제목 생성 시각.
     * @param today 오늘 날짜(기기 로컬).
     * @param zone 날짜 경계 시간대.
     * @return 예: "D+41".
     */
    fun label(startedAt: Instant, today: LocalDate, zone: ZoneId): String = "D+${daysSince(startedAt, today, zone)}"

    /**
     * 응답까지 걸린 일수. 응답 보관함(S8)의 "28일 만에 응답" 표기에 쓴다.
     *
     * 시작과 응답이 같은 날이면 0 이다. 화면은 0 을 "N일 만에"가 아니라 "당일 응답"으로 따로 보여 준다
     * (예전엔 1 로 올려 "1일 만에 응답"으로 적었는데, 당일 응답한 사용자에게 하루 걸린 것처럼 보여 바꿨다).
     *
     * @param startedAt 기도 시작 시각.
     * @param answeredAt 응답 처리 시각.
     * @param zone 날짜 경계 시간대.
     * @return 0 이상의 일수. 응답 시각이 시작보다 앞선 비정상 데이터는 0 으로 자른다.
     */
    fun daysUntilAnswered(startedAt: Instant, answeredAt: Instant, zone: ZoneId): Long {
        val start = startedAt.atZone(zone).toLocalDate()
        val end = answeredAt.atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(start, end).coerceAtLeast(0)
    }
}
