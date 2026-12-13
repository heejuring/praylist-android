/*
 * 파일 목적: 알람이 울렸을 때(ReminderReceiver)와 재부팅 뒤(BootReceiver) 리마인더를 띄우고 다음 예약을 건다.
 */
package com.praylist.android.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.praylist.android.notification.AppNotifications
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** 예약 시각에 울린다: 알림을 띄우고 내일 같은 시각을 다시 예약한다. */
@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    /** 예약기(Hilt 주입). */
    @Inject
    lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (scheduler.enabled) AppNotifications.showReminder(context)
        scheduler.reschedule()
    }
}

/** 재부팅하면 알람이 모두 사라지므로 저장된 설정으로 다시 예약한다. */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    /** 예약기(Hilt 주입). */
    @Inject
    lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) scheduler.reschedule()
    }
}
