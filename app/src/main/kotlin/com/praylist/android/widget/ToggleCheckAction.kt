/*
 * 파일 목적: 위젯의 체크 원을 눌렀을 때 "오늘 기도했어요"를 켜고 끈다.
 */
package com.praylist.android.widget

import android.content.Context
import android.widget.Toast
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.praylist.android.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 체크 토글 액션. 앱 프로세스 안에서 돌므로 홈 화면과 같은 저장소([com.praylist.android.data.prayer.PrayerRepository])를 쓴다.
 * 저장소가 낙관적으로 캐시를 바꾸면 위젯이 구독 중인 Flow 로 바로 다시 그려지고, 서버 반영이 실패하면 되돌린 뒤 토스트로 알린다.
 */
class ToggleCheckAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val prayerId = parameters[PRAYER_ID] ?: return
        val checked = parameters[CHECKED] ?: return
        val repository = WidgetEntryPoint.from(context).prayerRepository()
        val result =
            runCatching {
                // 프로세스가 막 살아난 경우 메모리 캐시가 비어 있다. Room 에서 채워야 setCheckedToday 가 대상을 찾는다.
                repository.loadCache()
                repository.setCheckedToday(prayerId, checked)
            }
        if (result.isFailure) {
            withContext(Dispatchers.Main) { Toast.makeText(context, R.string.check_failed, Toast.LENGTH_SHORT).show() }
            PrayerWidget().update(context, glanceId) // 되돌린 상태를 바로 그린다.
        }
    }

    /** 액션 파라미터 키. */
    companion object {
        /** 액션 파라미터: 기도제목 id. */
        val PRAYER_ID = ActionParameters.Key<String>("prayerId")

        /** 액션 파라미터: 바꿀 값(true = 체크). */
        val CHECKED = ActionParameters.Key<Boolean>("checked")
    }
}
