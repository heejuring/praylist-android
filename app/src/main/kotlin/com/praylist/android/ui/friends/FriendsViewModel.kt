/*
 * 파일 목적: 친구 탭(S6) 의 상태와 동작 — 아이디 검색, 신청·수락·거절·취소·끊기, 피드의 "함께 기도하기".
 */
package com.praylist.android.ui.friends

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.praylist.android.R
import com.praylist.android.data.friend.FeedItem
import com.praylist.android.data.friend.FriendRepository
import com.praylist.android.data.friend.FriendRequestResponse
import com.praylist.android.data.friend.FriendResponse
import com.praylist.android.data.friend.PendingInvite
import com.praylist.android.data.friend.UserSearchResponse
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import retrofit2.HttpException

/** 친구 탭의 두 하위 화면. */
enum class FriendsTab {
    /** 친구들의 공개 기도제목. */
    FEED,

    /** 친구 목록. */
    LIST,
}

/**
 * 검색 영역 상태.
 *
 * @property query 입력 중인 아이디.
 * @property result 마지막 검색 결과. 없으면 null.
 * @property notFound 마지막 검색이 404 였는지.
 * @property searching 검색 중.
 */
data class SearchState(
    val query: String = "",
    val result: UserSearchResponse? = null,
    val notFound: Boolean = false,
    val searching: Boolean = false,
)

/**
 * 친구 화면 상태.
 *
 * @property feed 피드. 로딩 전 null.
 * @property friends 친구 목록. 로딩 전 null.
 * @property requests 받은·보낸 신청. 로딩 전 null.
 * @property search 검색 영역.
 * @property tab 선택된 하위 탭.
 * @property loadFailed 첫 로딩 실패.
 * @property message 스낵바로 보여 줄 문구(리소스). 보여 준 뒤 [FriendsViewModel.consumeMessage].
 */
data class FriendsUiState(
    val feed: List<FeedItem>? = null,
    val friends: List<FriendResponse>? = null,
    val requests: List<FriendRequestResponse>? = null,
    val search: SearchState = SearchState(),
    val tab: FriendsTab = FriendsTab.FEED,
    val loadFailed: Boolean = false,
    @StringRes val message: Int? = null,
)

/**
 * 친구 탭 ViewModel.
 *
 * @param repository 친구 저장소.
 * @param pendingInvite 초대 링크로 앱이 열렸을 때 초대한 사람.
 */
@HiltViewModel
class FriendsViewModel
@Inject
constructor(private val repository: FriendRepository, private val pendingInvite: PendingInvite) :
    ViewModel() {
    /** 초대 링크를 눌러 들어왔을 때 초대한 사람의 아이디. 처리했으면 null. */
    val inviterHandle: StateFlow<String?> = pendingInvite.handle

    private val search = MutableStateFlow(SearchState())
    private val tab = MutableStateFlow(FriendsTab.FEED)
    private val loadFailed = MutableStateFlow(false)
    private val message = MutableStateFlow<Int?>(null)

    /** 화면이 구독하는 상태. */
    val uiState: StateFlow<FriendsUiState> =
        combine(repository.feed, repository.friends, repository.requests, search, tab, loadFailed, message) { values ->
            @Suppress("UNCHECKED_CAST")
            FriendsUiState(
                feed = values[0] as List<FeedItem>?,
                friends = values[1] as List<FriendResponse>?,
                requests = values[2] as List<FriendRequestResponse>?,
                search = values[3] as SearchState,
                tab = values[4] as FriendsTab,
                loadFailed = values[5] as Boolean,
                message = values[6] as Int?,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), FriendsUiState())

    /** 피드·친구·신청을 다시 읽는다. 화면이 보일 때마다 [FriendsRoute] 가 부른다(init 에서 부르면 첫 진입에 두 번 읽게 된다). */
    fun refresh() {
        viewModelScope.launch { loadFailed.value = !runServerCall("친구 목록") { repository.refresh() } }
    }

    /** @param value 선택한 하위 탭. */
    fun selectTab(value: FriendsTab) {
        tab.value = value
    }

    /** @param value 검색창 입력. 바뀌면 이전 결과는 지운다. */
    fun setQuery(value: String) {
        search.value = SearchState(query = value)
    }

    /**
     * 초대 링크를 눌러 들어온 경우: 초대한 사람을 검색해 보여 준다. 신청은 자동으로 하지 않고 본인이 버튼을 눌러야 한다.
     *
     * @param handle 초대한 사람의 아이디.
     */
    fun showInviter(handle: String) {
        pendingInvite.clear()
        setQuery(handle)
        search()
    }

    /** 입력된 아이디로 한 사람을 찾는다. */
    fun search() {
        val query = search.value.query.trim().removePrefix("@")
        if (query.isBlank() || search.value.searching) return
        search.value = search.value.copy(searching = true, notFound = false, result = null)
        viewModelScope.launch {
            try {
                search.value = search.value.copy(result = repository.search(query), searching = false)
            } catch (e: HttpException) {
                search.value = search.value.copy(searching = false, notFound = e.code() == HTTP_NOT_FOUND)
                if (e.code() != HTTP_NOT_FOUND) message.value = R.string.friends_search_failed
            } catch (_: IOException) {
                search.value = search.value.copy(searching = false)
                message.value = R.string.friends_search_failed
            }
        }
    }

    /**
     * 검색 결과의 사람에게 친구 신청. 끝나면 같은 아이디를 다시 검색해 버튼 상태를 맞춘다.
     * 검색해 둔 사이 상대가 먼저 신청했으면 서버가 409 를 준다. 자동으로 친구가 되지 않으므로, 목록을 다시 읽어
     * 받은 신청의 [수락]·[거절] 을 보여 주고 직접 고르게 한다.
     */
    fun requestFriend(handle: String) {
        act {
            try {
                repository.request(handle)
            } catch (e: HttpException) {
                if (e.code() != HTTP_CONFLICT) throw e
                message.value = R.string.friend_request_conflict
                repository.refresh()
            }
        }.invokeOnCompletion { search() }
    }

    /** @param requestId 받은 신청 수락. */
    fun accept(requestId: String) {
        act { repository.accept(requestId) }.invokeOnCompletion { if (search.value.result != null) search() }
    }

    /** @param requestId 받은 신청 거절 또는 보낸 신청 취소. */
    fun decline(requestId: String) {
        act { repository.decline(requestId) }.invokeOnCompletion { if (search.value.result != null) search() }
    }

    /** @param userId 친구 끊기. */
    fun unfriend(userId: String) {
        act { repository.unfriend(userId) }
    }

    /** @param prayerId 피드의 기도제목을 내 리스트로(함께 기도하기). */
    fun coPray(prayerId: String) {
        viewModelScope.launch {
            val ok = runServerCall("함께 기도하기") { repository.coPray(prayerId) }
            message.value = if (ok) R.string.co_pray_done else R.string.co_pray_failed
        }
    }

    /**
     * 피드 카드의 "오늘 기도했어요"(함께 기도하기 없이 체크만).
     *
     * @param prayerId 친구의 기도제목.
     * @param checked 새 값.
     */
    fun setChecked(prayerId: String, checked: Boolean) {
        viewModelScope.launch {
            if (!runServerCall("친구 기도 체크") { repository.setFriendChecked(prayerId, checked) }) message.value = R.string.check_failed
        }
    }

    /** @param prayerId 피드의 기도제목에 대한 함께 기도 취소(내 사본 삭제). */
    fun cancelCoPray(prayerId: String) {
        viewModelScope.launch {
            val ok = runServerCall("함께 기도 취소") { repository.cancelCoPray(prayerId) }
            message.value = if (ok) R.string.co_pray_cancel_done else R.string.co_pray_cancel_failed
        }
    }

    /** 스낵바를 보여 준 뒤 부른다. */
    fun consumeMessage() {
        message.value = null
    }

    /** 서버 호출 한 번. 실패하면 공통 실패 문구. */
    private fun act(block: suspend () -> Unit) = viewModelScope.launch {
        if (!runServerCall("친구") { block() }) message.value = R.string.friend_action_failed
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val HTTP_NOT_FOUND = 404
        const val HTTP_CONFLICT = 409
    }
}
