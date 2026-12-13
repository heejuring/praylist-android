/*
 * 파일 목적: 기기 알림(상단 알림창)을 띄우는 공통 도구. 채널 두 개 — 리마인더("오늘의 기도") · 소식(친구 활동·댓글).
 * 알림을 탭하면 MainActivity 가 열리고, 소식 알림은 extras 로 "알림 화면을 열어라"를 전달한다.
 */
package com.praylist.android.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.praylist.android.MainActivity
import com.praylist.android.R

/** 기기 알림 도우미. */
object AppNotifications {
    /** 리마인더 채널. */
    const val CHANNEL_REMINDER = "reminder"

    /** 친구 활동·댓글 채널. */
    const val CHANNEL_SOCIAL = "social"

    /** MainActivity 가 읽는 extras 키: 열어야 할 화면. 값은 [TARGET_NOTIFICATIONS]. */
    const val EXTRA_TARGET = "praylist.target"

    /** 알림 화면을 열라는 값. */
    const val TARGET_NOTIFICATIONS = "notifications"

    private const val ID_REMINDER = 1
    private const val ID_SOCIAL_BASE = 1000

    /**
     * 채널을 만든다(이미 있으면 설정만 유지된다). Application.onCreate 에서 한 번 부른다.
     *
     * @param context 앱 컨텍스트.
     */
    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_REMINDER,
                context.getString(R.string.channel_reminder),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.channel_reminder_desc)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_SOCIAL, context.getString(R.string.channel_social), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_social_desc)
            },
        )
    }

    /**
     * @param context 컨텍스트.
     * @return Android 13+ 에서 알림 권한이 있는지(그 아래는 항상 true).
     */
    fun canPost(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /**
     * 데일리 리마인더 알림.
     *
     * @param context 컨텍스트.
     */
    fun showReminder(context: Context) {
        if (!canPost(context)) return
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_REMINDER)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.reminder_title))
                .setContentText(context.getString(R.string.reminder_body))
                .setContentIntent(openApp(context, target = null))
                .setAutoCancel(true)
                .build()
        NotificationManagerCompat.from(context).notify(ID_REMINDER, notification)
    }

    /**
     * 친구 활동·댓글 알림(푸시로 받은 내용). 탭하면 알림 화면으로.
     *
     * @param context 컨텍스트.
     * @param title 제목.
     * @param body 본문.
     */
    fun showSocial(context: Context, title: String, body: String) {
        if (!canPost(context)) return
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_SOCIAL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(openApp(context, target = TARGET_NOTIFICATIONS))
                .setAutoCancel(true)
                .build()
        // 같은 ID 면 덮어쓰므로 시각으로 다른 ID 를 만든다(여러 소식이 쌓이게).
        val id = ID_SOCIAL_BASE + (System.currentTimeMillis() % ID_SOCIAL_BASE).toInt()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    private fun openApp(context: Context, target: String?): PendingIntent {
        val intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                target?.let { putExtra(EXTRA_TARGET, it) }
            }
        val requestCode = if (target == null) 0 else 1
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
