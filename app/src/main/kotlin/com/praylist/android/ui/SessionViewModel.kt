/*
 * 파일 목적: 앱 루트(PraylistApp)가 구독하는 로그인 상태와 로그아웃 동작.
 *
 * 로그인 여부는 TokenStore 한곳에서만 정해지고, 이 ViewModel은 그 값을 화면 수명에 맞게 전달한다.
 */
package com.praylist.android.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.praylist.android.data.auth.AuthRepository
import com.praylist.android.data.friend.FriendRepository
import com.praylist.android.data.friend.PendingInvite
import com.praylist.android.data.notification.NotificationRepository
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.notification.PushTokenRegistrar
import com.praylist.android.reminder.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 앱 루트의 로그인 상태 ViewModel.
 *
 * @param authRepository 로그인 상태와 로그아웃.
 * @param prayerRepository 로그아웃할 때 기도제목 캐시를 비운다.
 * @param friendRepository 로그아웃할 때 친구·피드 데이터를 비운다.
 * @param notificationRepository 로그아웃할 때 알림 목록을 비운다.
 * @param pushTokenRegistrar 로그인하면 푸시 토큰을 올리고, 로그아웃 직전에 내린다.
 * @param reminderScheduler 로그인하면 리마인더를 예약하고, 로그아웃하면 취소한다.
 * @param pendingInvite 초대 링크로 열렸는지.
 */
@HiltViewModel
class SessionViewModel
@Inject
constructor(
    private val authRepository: AuthRepository,
    private val prayerRepository: PrayerRepository,
    private val friendRepository: FriendRepository,
    private val notificationRepository: NotificationRepository,
    private val pushTokenRegistrar: PushTokenRegistrar,
    private val reminderScheduler: ReminderScheduler,
    pendingInvite: PendingInvite,
) : ViewModel() {
    /** 초대 링크로 열렸으면 초대한 사람의 아이디. 친구 탭으로 옮겨 가는 신호로만 쓰고, 처리는 친구 탭이 한다. */
    val inviteHandle: StateFlow<String?> = pendingInvite.handle

    /**
     * 로그인 상태. 저장소를 처음 읽기 전에는 null(아무것도 그리지 않아 로그인 화면이 깜빡이지 않게 한다).
     *
     * 로그아웃 상태가 되면(직접 로그아웃이든, 재발급 실패로 강제 로그아웃이든) 기도제목 캐시를 함께 비운다.
     * 다음 사람이 같은 폰에서 로그인해도 이전 사람의 기도제목이 한순간도 보이지 않게 하기 위해서다.
     */
    val isLoggedIn: StateFlow<Boolean?> =
        authRepository.isLoggedIn
            .onEach { loggedIn ->
                if (loggedIn) {
                    pushTokenRegistrar.sync()
                    reminderScheduler.reschedule()
                } else {
                    prayerRepository.clear()
                    friendRepository.clear()
                    notificationRepository.clear()
                    reminderScheduler.cancel()
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** 토큰을 지워 로그인 화면으로 돌아간다. 캐시는 [isLoggedIn] 이 false 가 되는 순간 함께 지워진다. */
    fun logout() {
        viewModelScope.launch {
            pushTokenRegistrar.unregister()
            authRepository.logout()
        }
    }

    private companion object {
        /** 화면 회전처럼 잠깐 구독이 끊길 때 저장소 구독을 유지하는 시간. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
