/*
 * 파일 목적: 위젯 코드가 Hilt 의존성을 꺼내 오는 통로.
 *
 * 이 파일이 존재하는 이유:
 *  - Glance 의 GlanceAppWidget·ActionCallback 은 액티비티·리시버 같은 안드로이드 컴포넌트가 아니라서
 *    @AndroidEntryPoint 로 주입받을 수 없다. Hilt 가 공식으로 안내하는 방법이 @EntryPoint 인터페이스다.
 */
package com.praylist.android.widget

import android.content.Context
import com.praylist.android.data.auth.TokenStore
import com.praylist.android.data.prayer.PrayerRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** 위젯이 쓰는 앱 전역 의존성. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    /** @return 기도제목 저장소(메모리·Room 캐시 + 서버). */
    fun prayerRepository(): PrayerRepository

    /** @return 로그인 상태 저장소. */
    fun tokenStore(): TokenStore

    /** @return 위젯 동기화기(백그라운드 새로고침용). */
    fun widgetSync(): WidgetSync

    /** 진입점을 꺼내는 도우미. */
    companion object {
        /**
         * @param context 아무 컨텍스트. 내부에서 applicationContext 로 바꾼다.
         * @return 앱 전역 Hilt 컴포넌트에서 꺼낸 진입점.
         */
        fun from(context: Context): WidgetEntryPoint =
            EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
    }
}
