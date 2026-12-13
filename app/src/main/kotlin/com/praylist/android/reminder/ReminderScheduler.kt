/*
 * 파일 목적: 데일리 기도 리마인더 예약(기획서 05 "리마인더"). 서버는 설정값만 보관하고, 실제 알림은 폰이 AlarmManager 로 띄운다.
 *
 * 동작: 다음 예정 시각 하나만 예약한다(setAndAllowWhileIdle). 알림이 울리면 ReminderReceiver 가 다음 날 같은 시각을 다시 예약한다.
 * 재부팅하면 알람이 사라지므로 BootReceiver 가 [reschedule] 로 복구한다. 설정값은 SharedPreferences 에 두어 오프라인·부팅 직후에도 읽을 수 있다.
 * 정확 알람 권한(SCHEDULE_EXACT_ALARM)은 쓰지 않는다 — 몇 분 어긋나도 되는 알림이고, 권한 요청 UX 가 복잡해서다.
 */
package com.praylist.android.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 리마인더 예약기.
 *
 * @param context 앱 컨텍스트.
 */
@Singleton
class ReminderScheduler
@Inject
constructor(@ApplicationContext private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val alarmManager: AlarmManager get() = context.getSystemService(AlarmManager::class.java)

    /** 저장된 on/off. 없으면 서버 기본값과 같은 true. */
    val enabled: Boolean get() = prefs.getBoolean(KEY_ENABLED, true)

    /** 저장된 시각. 없으면 서버 기본값과 같은 21:00. */
    val time: LocalTime get() = LocalTime.parse(prefs.getString(KEY_TIME, DEFAULT_TIME) ?: DEFAULT_TIME)

    /**
     * 설정을 저장하고 알람을 다시 건다(끄면 취소).
     *
     * @param enabled on/off.
     * @param time 시각.
     */
    fun apply(enabled: Boolean, time: LocalTime) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).putString(KEY_TIME, time.toString()).apply()
        reschedule()
    }

    /** 저장된 설정대로 다음 알림을 예약한다(부팅 후·알림 울린 뒤·로그인 때). 꺼져 있으면 취소만. */
    fun reschedule() {
        if (!enabled) {
            cancel()
            return
        }
        val at = nextTrigger(ZonedDateTime.now(), time)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pendingIntent())
    }

    /** 예약을 취소한다(로그아웃·설정 끔). */
    fun cancel() {
        alarmManager.cancel(pendingIntent())
    }

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** 상수와 순수 계산. */
    companion object {
        private const val PREFS = "reminder"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_TIME = "time"
        private const val DEFAULT_TIME = "21:00"
        private const val REQUEST_CODE = 7

        /**
         * 다음 알림 시각. 오늘 그 시각이 아직 안 지났으면 오늘, 지났으면(같은 분 포함) 내일.
         *
         * @param now 지금(기기 시간대).
         * @param time 알림 시각.
         * @return 다음 울릴 순간.
         */
        fun nextTrigger(now: ZonedDateTime, time: LocalTime): Instant {
            val todayAt = now.toLocalDate().atTime(time).atZone(now.zone)
            return (if (todayAt.isAfter(now)) todayAt else todayAt.plusDays(1)).toInstant()
        }
    }
}
