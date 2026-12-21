/*
 * 파일 목적: 앱 프로세스가 시작될 때 가장 먼저 만들어지는 Application 클래스. Hilt 의존성 그래프의 뿌리다.
 *
 * 이 파일이 존재하는 이유:
 *  - Hilt는 @HiltAndroidApp이 붙은 Application을 기준으로 앱 전역(Singleton) 컴포넌트를 생성한다.
 *    이 클래스가 없으면 @AndroidEntryPoint 액티비티·@HiltViewModel 이 동작하지 않는다.
 *  - AndroidManifest.xml 의 android:name=".PraylistApplication" 과 짝을 이룬다.
 *  - 앱 전역 초기화(알림 채널 생성 Sprint 4, 홈 위젯 동기화 시작)도 여기서 한다.
 */
package com.praylist.android

import android.app.Application
import com.praylist.android.notification.AppNotifications
import com.praylist.android.widget.WidgetSync
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * 프레이리스트 앱의 [Application].
 *
 * 현재(Sprint 0)는 Hilt 진입점 역할만 한다. 초기화 코드를 추가할 때는 앱 시작 시간을 늦추지 않도록
 * 반드시 필요한 것만 두고, 나머지는 첫 화면 이후로 미룬다.
 */
@HiltAndroidApp
class PraylistApplication : Application() {
    /** 홈 위젯 동기화(Hilt 주입). 기도제목 캐시가 바뀔 때마다 위젯을 다시 그린다. */
    @Inject
    lateinit var widgetSync: WidgetSync

    override fun onCreate() {
        super.onCreate()
        // 알림 채널은 앱이 켜질 때마다 보장한다(있으면 그대로). 리마인더·푸시 둘 다 이 채널을 쓴다.
        AppNotifications.ensureChannels(this)
        widgetSync.start()
    }
}
