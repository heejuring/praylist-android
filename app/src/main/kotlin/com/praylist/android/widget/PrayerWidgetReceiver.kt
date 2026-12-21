/*
 * 파일 목적: 런처가 보내는 위젯 이벤트(배치·주기 갱신)를 받아 Glance 위젯에 넘기고, 서버 새로고침을 건다.
 */
package com.praylist.android.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** "오늘의 기도" 위젯 리시버. AndroidManifest.xml 에 APPWIDGET_UPDATE 로 등록되어 있다. */
class PrayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PrayerWidget()

    /**
     * 위젯을 처음 놓거나 30분 주기가 돌아올 때. 캐시로 먼저 그리고(super), 서버에서 최신 목록을 읽어 다시 그린다.
     * 자정이 지난 뒤 "오늘" 체크 상태가 새로 계산되는 것도 이 경로다.
     */
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetEntryPoint.from(context).widgetSync().refresh()
    }
}
