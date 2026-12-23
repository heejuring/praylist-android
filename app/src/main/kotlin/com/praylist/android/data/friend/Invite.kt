/*
 * 파일 목적: 친구 초대 링크(`https://{서버}/invite/{아이디}`)를 만들고 읽는 규칙, 그리고 링크로 앱이 열렸을 때
 * 초대한 사람의 아이디를 친구 탭까지 전달하는 보관함.
 */
package com.praylist.android.data.friend

import com.praylist.android.BuildConfig
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 초대 링크에서 아이디를 꺼내는 형식. 메신저가 뒤에 붙이는 ?... 는 무시한다. 서버 InviteController 와 같은 아이디 규칙. */
private val INVITE_LINK = Regex("""^https?://[^/]+/invite/([a-z0-9_]{3,30})/?(?:[?#].*)?$""")

/**
 * @param handle 내 아이디.
 * @return 친구에게 보낼 초대 링크.
 */
fun inviteLinkOf(handle: String): String = BuildConfig.API_BASE_URL.trimEnd('/') + "/invite/" + handle

/**
 * @param link 앱을 연 주소.
 * @return 초대한 사람의 아이디. 초대 링크가 아니면 null.
 */
fun inviteHandleFrom(link: String): String? = INVITE_LINK.matchEntire(link)?.groupValues?.get(1)

/**
 * 아직 처리하지 않은 초대. 로그인 전에 링크를 눌러도 로그인이 끝날 때까지 기억하도록 화면이 아닌 앱 전체에서 하나만 둔다.
 */
@Singleton
class PendingInvite
@Inject
constructor() {
    private val _handle = MutableStateFlow<String?>(null)

    /** 초대한 사람의 아이디. 처리할 초대가 없으면 null. */
    val handle: StateFlow<String?> = _handle.asStateFlow()

    /** @param link 앱을 연 주소. 초대 링크가 아니면(그냥 실행 등) 아무 일도 하지 않는다. */
    fun offer(link: String?) {
        link?.let(::inviteHandleFrom)?.let { _handle.value = it }
    }

    /** 친구 탭이 초대한 사람을 찾기 시작하면 부른다. */
    fun clear() {
        _handle.value = null
    }
}
