/*
 * 파일 목적: FCM 수신 서비스. 토큰이 새로 발급되면 서버에 올리고, 앱이 켜져 있을 때 온 푸시는 직접 알림창에 띄운다.
 * (앱이 꺼져 있을 때의 푸시는 시스템이 notification 필드로 자동 표시하고, 탭하면 MainActivity 가 열린다.)
 */
package com.praylist.android.notification

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.praylist.android.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** FCM 서비스. AndroidManifest 에 등록되어 있다. */
@AndroidEntryPoint
class PraylistMessagingService : FirebaseMessagingService() {
    /** 토큰 등록기(Hilt 주입). */
    @Inject
    lateinit var registrar: PushTokenRegistrar

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        scope.launch { registrar.register(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: getString(R.string.app_name)
        val body = message.notification?.body ?: message.data["body"] ?: return
        // 로그아웃된 폰에 이전 사용자의 알림이 늦게 도착하면 보여 주지 않는다(서버 토큰 삭제가 실패했거나 강제 로그아웃된 경우).
        scope.launch { if (registrar.loggedIn()) AppNotifications.showSocial(this@PraylistMessagingService, title, body) }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
