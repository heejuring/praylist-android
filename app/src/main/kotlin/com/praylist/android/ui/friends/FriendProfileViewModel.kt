/*
 * 파일 목적: 친구 프로필 화면의 상태 — 친구 한 명의 공개 기도제목 목록과 그 위에서의 함께 기도하기·취소·"오늘 기도했어요".
 *
 * 목록은 서버에서 바로 읽는다(FriendRepository 피드는 친구 전체가 섞여 있고 개수 제한이 있다). 함께 기도하기·취소는
 * FriendRepository 를 거쳐 홈 목록·피드도 같이 맞춘 뒤, 이 화면의 목록은 다시 읽는다.
 */
package com.praylist.android.ui.friends

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.praylist.android.R
import com.praylist.android.data.friend.FeedItem
import com.praylist.android.data.friend.FriendApi
import com.praylist.android.data.friend.FriendRepository
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.friend.withChecked
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.ui.FriendProfileDestination
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

/**
 * 친구 프로필 상태.
 *
 * @property user 친구(경로에서 받은 값).
 * @property prayers 공개 기도제목. 읽기 전이면 null.
 * @property notFriend 더 이상 친구가 아니라 볼 수 없음(404).
 * @property loadFailed 네트워크 실패.
 * @property message 스낵바 문구. 보여 준 뒤 [FriendProfileViewModel.consumeMessage].
 */
data class FriendProfileUiState(
    val user: UserSummary,
    val prayers: List<FeedItem>? = null,
    val notFriend: Boolean = false,
    val loadFailed: Boolean = false,
    @StringRes val message: Int? = null,
)

/**
 * 친구 프로필 ViewModel.
 *
 * @param savedStateHandle 경로 인자.
 * @param api 친구 API(그 친구의 기도제목).
 * @param friendRepository 함께 기도하기·취소·체크.
 * @param prayerRepository 오늘 날짜(체크 집계 기준).
 */
@HiltViewModel
class FriendProfileViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val api: FriendApi,
    private val friendRepository: FriendRepository,
    private val prayerRepository: PrayerRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<FriendProfileDestination>()
    private val state =
        MutableStateFlow(FriendProfileUiState(user = UserSummary(route.userId, route.handle, route.displayName)))

    /** 화면이 구독하는 상태. */
    val uiState: StateFlow<FriendProfileUiState> = state.asStateFlow()

    init {
        load()
    }

    /** 그 친구의 공개 기도제목을 서버에서 읽는다. */
    fun load() {
        viewModelScope.launch {
            try {
                val prayers = api.prayersOf(route.userId, prayerRepository.today.toString())
                state.update { it.copy(prayers = prayers, notFriend = false, loadFailed = false) }
            } catch (e: HttpException) {
                state.update { it.copy(notFriend = e.code() == HTTP_NOT_FOUND, loadFailed = e.code() != HTTP_NOT_FOUND) }
            } catch (_: IOException) {
                state.update { it.copy(loadFailed = true) }
            }
        }
    }

    /** @param prayerId 함께 기도하기(원본 id). 성공하면 목록을 다시 읽어 버튼 상태·인원수를 맞춘다. */
    fun coPray(prayerId: String) {
        viewModelScope.launch {
            val ok = runServerCall("함께 기도하기") { friendRepository.coPray(prayerId) }
            state.update { it.copy(message = if (ok) R.string.co_pray_done else R.string.co_pray_failed) }
            if (ok) load()
        }
    }

    /**
     * 카드의 "오늘 기도했어요"(함께 기도하기 없이 체크만). 성공하면 이 화면의 목록에서 그 카드만 바꾼다.
     *
     * @param prayerId 친구의 기도제목.
     * @param checked 새 값.
     */
    fun setChecked(prayerId: String, checked: Boolean) {
        viewModelScope.launch {
            if (runServerCall("친구 기도 체크") { friendRepository.setFriendChecked(prayerId, checked) }) {
                state.update { s -> s.copy(prayers = s.prayers?.map { if (it.prayer.id == prayerId) it.withChecked(checked) else it }) }
            } else {
                state.update { it.copy(message = R.string.check_failed) }
            }
        }
    }

    /** @param prayerId 함께 기도 취소(원본 id). */
    fun cancelCoPray(prayerId: String) {
        viewModelScope.launch {
            val ok = runServerCall("함께 기도 취소") { friendRepository.cancelCoPray(prayerId) }
            state.update { it.copy(message = if (ok) R.string.co_pray_cancel_done else R.string.co_pray_cancel_failed) }
            if (ok) load()
        }
    }

    /** 스낵바를 보여 준 뒤 부른다. */
    fun consumeMessage() {
        state.update { it.copy(message = null) }
    }

    private companion object {
        const val HTTP_NOT_FOUND = 404
    }
}
