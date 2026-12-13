/*
 * 파일 목적: 알림 목록을 메모리에 들고(홈의 배지 + 알림 화면이 함께 본다) 읽음 처리를 한다.
 */
package com.praylist.android.data.notification

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 알림 저장소.
 *
 * @param api 알림 API.
 */
@Singleton
class NotificationRepository
@Inject
constructor(private val api: NotificationApi) {
    private val _list = MutableStateFlow<NotificationList?>(null)

    /** 알림 목록 + 안 읽은 개수. 첫 로딩 전엔 null. */
    val list: StateFlow<NotificationList?> = _list.asStateFlow()

    /** 서버에서 다시 읽는다. 홈을 열 때·알림 화면을 열 때·푸시가 왔을 때. */
    suspend fun refresh() {
        _list.value = api.list()
    }

    /** 모두 읽음 처리. 화면은 바로 배지 0 으로 바뀌고, 서버에도 반영한다. */
    suspend fun markAllRead() {
        _list.update { current -> current?.copy(items = current.items.map { it.copy(read = true) }, unreadCount = 0) }
        api.readAll()
    }

    /** 로그아웃 시 비운다. */
    fun clear() {
        _list.value = null
    }
}
