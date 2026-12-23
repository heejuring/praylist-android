/*
 * 파일 목적: 앱의 유일한 액티비티. Compose 트리를 띄우는 껍데기 역할만 한다.
 *
 * 이 파일이 존재하는 이유:
 *  - 단일 액티비티 구조(Single-Activity): 화면 이동은 액티비티 전환이 아니라 Navigation Compose가
 *    Composable을 바꿔 끼우는 방식으로 한다. 상태 관리와 애니메이션이 단순해진다.
 *  - 무엇을 보여 줄지(로그인 / 메인)는 ui/PraylistApp.kt 가 로그인 상태로 정한다.
 */
package com.praylist.android

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.praylist.android.data.friend.PendingInvite
import com.praylist.android.notification.AppNotifications
import com.praylist.android.ui.PraylistApp
import com.praylist.android.ui.theme.PraylistTheme
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject

/**
 * 앱의 진입 액티비티.
 *
 * [AndroidEntryPoint]가 있어야 이 액티비티(와 그 안의 Composable)에서 `hiltViewModel()`로
 * Hilt가 만든 ViewModel을 받을 수 있다.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** 초대 링크로 열렸을 때 초대한 사람을 친구 탭에 전달한다. */
    @Inject
    lateinit var pendingInvite: PendingInvite

    /**
     * 앱 안의 글은 모두 한국어 리소스뿐인데, Material 3 가 자기 리소스로 그리는 글(시간 입력의 "Hour/Minute" 라벨 등)은
     * 기기 언어를 따라가서 기기가 영어면 영어로 섞여 나왔다. 액티비티의 리소스 로케일을 한국어로 고정해 라이브러리 글도 한국어로 맞춘다.
     *
     * @param newBase 시스템이 주는 기본 컨텍스트.
     */
    override fun attachBaseContext(newBase: Context) {
        val config = Configuration(newBase.resources.configuration).apply { setLocale(Locale.KOREAN) }
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    /**
     * 액티비티 생성 시 Compose 콘텐츠를 설정한다.
     *
     * [enableEdgeToEdge]는 상태 바·내비게이션 바 뒤까지 콘텐츠를 그리게 한다(Android 15부터 기본 동작).
     * 시스템 바 영역과 겹치지 않게 하는 여백 처리는 각 화면의 Scaffold가 담당한다.
     *
     * @param savedInstanceState 프로세스 재생성 시 복원할 상태. Compose가 rememberSaveable로 처리하므로 직접 쓰지 않는다.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 화면 회전 등으로 다시 만들어질 때는 같은 링크를 또 처리하지 않는다.
        if (savedInstanceState == null) pendingInvite.offer(intent.dataString)
        setContent {
            PraylistTheme {
                PraylistApp(openNotifications = openNotifications)
            }
        }
    }

    /**
     * 알림창의 소식 알림을 탭해 열렸을 때 true. [PraylistApp] 이 알림 화면을 바로 띄운다.
     * 액티비티가 이미 떠 있을 때 탭하면 onNewIntent 로 들어오므로 거기서도 갱신한다.
     */
    private val openNotifications = mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingInvite.offer(intent.dataString)
        openNotifications.value = intent.getStringExtra(AppNotifications.EXTRA_TARGET) == AppNotifications.TARGET_NOTIFICATIONS
    }

    override fun onResume() {
        super.onResume()
        openNotifications.value = intent?.getStringExtra(AppNotifications.EXTRA_TARGET) == AppNotifications.TARGET_NOTIFICATIONS
    }
}
