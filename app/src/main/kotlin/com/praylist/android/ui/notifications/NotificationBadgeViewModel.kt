/*
 * 파일 목적: 홈 헤더 🔔 의 안 읽은 알림 개수. 홈이 보일 때마다 서버에서 다시 읽는다.
 */
package com.praylist.android.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.praylist.android.data.notification.NotificationRepository
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 배지 ViewModel.
 *
 * @param repository 알림 저장소(알림 화면과 같은 StateFlow 를 본다).
 */
@HiltViewModel
class NotificationBadgeViewModel
@Inject
constructor(private val repository: NotificationRepository) : ViewModel() {
    /** 안 읽은 개수. 아직 안 읽었으면 0. */
    val unreadCount: StateFlow<Long> =
        repository.list
            .map { it?.unreadCount ?: 0L }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0L)

    /** 서버에서 다시 읽는다. 실패하면 이전 값을 그대로 둔다. */
    fun refresh() {
        viewModelScope.launch { runServerCall("알림 배지") { repository.refresh() } }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
