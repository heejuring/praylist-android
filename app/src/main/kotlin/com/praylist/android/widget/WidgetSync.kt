/*
 * 파일 목적: 앱 안의 기도제목 캐시와 홈 위젯을 같은 상태로 유지한다.
 *
 * 동작:
 *  - start(): PrayerRepository.praying(기도 중 목록)과 로그인 상태를 구독해, 바뀔 때마다 위젯을 다시 그린다.
 *    홈에서 체크하거나 새 기도제목을 적거나 로그아웃하면 위젯이 곧바로 따라온다. 위젯이 하나도 없으면 updateAll 은 바로 끝난다.
 *  - refresh(): 서버에서 목록을 다시 읽는다(위젯 배치·30분 주기 갱신 때). 성공하면 위 구독이 위젯을 다시 그린다.
 *    실패(오프라인)해도 캐시는 그대로라 위젯은 마지막 상태를 유지한다.
 *
 * 왜 WorkManager 를 안 쓰나: 목록 한 번 읽기는 1~2초면 끝나고, 실패해도 다음 주기에 다시 시도되므로
 * 재시도 보장이 필요 없다. 라이브러리 하나를 더 들이지 않는다.
 */
package com.praylist.android.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.praylist.android.data.auth.TokenStore
import com.praylist.android.data.prayer.PrayerRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * 홈 위젯 동기화기. [com.praylist.android.PraylistApplication] 이 앱 시작 때 [start] 를 한 번 부른다.
 *
 * @param context 앱 컨텍스트(위젯 갱신에 필요).
 * @param repository 기도제목 저장소.
 * @param tokenStore 로그인 상태.
 */
@Singleton
class WidgetSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: PrayerRepository,
    private val tokenStore: TokenStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    /** 캐시·로그인 상태 구독을 시작한다. 두 번 불러도 한 번만 구독한다. */
    fun start() {
        if (started) return
        started = true
        scope.launch {
            combine(repository.praying, tokenStore.isLoggedIn) { praying, loggedIn -> praying to loggedIn }
                .drop(1) // 구독 직후의 현재 값은 건너뛴다. 위젯은 이미 그 상태다.
                .collectLatest {
                    // 체크를 연달아 누르면 마지막 상태만 그린다(RemoteViews 갱신은 비싸다).
                    delay(REDRAW_DELAY_MS)
                    PrayerWidget().updateAll(context)
                }
        }
    }

    /** 서버에서 목록을 다시 읽는다. 실패는 삼킨다(캐시 유지). */
    fun refresh() {
        scope.launch { runCatching { repository.refresh() } }
    }

    private companion object {
        const val REDRAW_DELAY_MS = 250L
    }
}
