/*
 * 파일 목적: 홈(오늘의 기도, S2) 화면의 상태와 동작 — 내 목록·친구 피드 읽기, 전체/친구/개인/중보 필터, 오늘 체크 토글, 함께 기도하기.
 *
 * 이 파일이 존재하는 이유:
 *  - 화면은 상태(UiState)만 그리고 이벤트만 올린다. 서버 호출·필터링·오류 처리는 여기서 한다(기획서 07 "앱 아키텍처").
 *  - 친구 기도제목은 FriendRepository 의 피드를 그대로 쓴다(친구 탭과 같은 데이터, 같은 "함께 기도 중" 표시).
 */
package com.praylist.android.ui.home

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.praylist.android.R
import com.praylist.android.data.friend.FeedItem
import com.praylist.android.data.friend.FriendRepository
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 홈의 분류 필터. 화면의 세그먼트 순서와 같다. */
enum class HomeFilter {
    /** 내 기도제목 전부 + 친구 기도제목. */
    ALL,

    /** 친구 기도제목만. */
    FRIENDS,

    /** 내 개인 기도만. */
    PERSONAL,

    /** 내 중보 기도만. */
    INTERCESSION,
}

/**
 * 홈 화면 상태.
 *
 * @property prayers 필터가 적용된 내 기도 중 목록. 아직 읽기 전이면 null(로딩). 친구 탭에서는 빈 목록.
 * @property friendPrayers 필터가 적용된 친구 기도제목. 피드를 읽기 전이면 null. 개인·중보 탭에서는 빈 목록.
 * @property totalCount 필터와 상관없는 오늘의 내 기도 개수(진행률 분모). 친구 것은 세지 않는다.
 * @property checkedCount 그중 오늘 체크한 개수.
 * @property filter 현재 필터.
 * @property loadFailed 내 목록 읽기에 실패했는지.
 * @property feedFailed 친구 피드 읽기에 실패했는지.
 * @property checkFailed 체크 저장에 실패했는지(스낵바용, 표시 후 [HomeViewModel.consumeCheckFailed]).
 * @property message 함께 기도하기 결과 스낵바 문구. 보여 준 뒤 [HomeViewModel.consumeMessage].
 */
data class HomeUiState(
    val prayers: List<Prayer>? = null,
    val friendPrayers: List<FeedItem>? = null,
    val totalCount: Int = 0,
    val checkedCount: Int = 0,
    val filter: HomeFilter = HomeFilter.ALL,
    val loadFailed: Boolean = false,
    val feedFailed: Boolean = false,
    val checkFailed: Boolean = false,
    @StringRes val message: Int? = null,
)

/**
 * 목록 밖의 작은 상태들(오류 플래그·스낵바). combine 인자 수를 줄이려고 한 덩어리로 묶는다.
 *
 * @property loadFailed 내 목록 읽기 실패.
 * @property feedFailed 친구 피드 읽기 실패.
 * @property checkFailed 체크 저장 실패.
 * @property message 스낵바 문구.
 */
private data class HomeFlags(
    val loadFailed: Boolean = false,
    val feedFailed: Boolean = false,
    val checkFailed: Boolean = false,
    @StringRes val message: Int? = null,
)

/**
 * 홈 ViewModel.
 *
 * @param repository 내 기도제목 저장소.
 * @param friendRepository 친구 피드(친구 기도제목)와 함께 기도하기.
 */
@HiltViewModel
class HomeViewModel
@Inject
constructor(private val repository: PrayerRepository, private val friendRepository: FriendRepository) :
    ViewModel() {
    private val filter = MutableStateFlow(HomeFilter.ALL)
    private val flags = MutableStateFlow(HomeFlags())

    /** 화면이 구독하는 상태. 내 목록·친구 피드·필터·오류를 합친다. */
    val uiState: StateFlow<HomeUiState> =
        combine(repository.praying, friendRepository.feed, filter, flags) { all, feed, filter, flags ->
            HomeUiState(
                prayers = all?.filter { it.matches(filter) },
                friendPrayers = if (filter == HomeFilter.ALL || filter == HomeFilter.FRIENDS) feed else emptyList(),
                totalCount = all?.size ?: 0,
                checkedCount = all?.count { it.checkedToday } ?: 0,
                filter = filter,
                loadFailed = flags.loadFailed,
                feedFailed = flags.feedFailed,
                checkFailed = flags.checkFailed,
                message = flags.message,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HomeUiState())

    init {
        refresh()
    }

    /** 내 목록과 친구 피드를 서버에서 다시 읽는다. 화면이 보일 때마다(재진입 포함) 부른다. 둘은 따로 실패한다. */
    fun refresh() {
        viewModelScope.launch {
            val ok = runServerCall("기도제목 목록") { repository.refresh() }
            flags.update { it.copy(loadFailed = !ok) }
        }
        viewModelScope.launch {
            val ok = runServerCall("친구 피드") { friendRepository.refresh() }
            flags.update { it.copy(feedFailed = !ok) }
        }
    }

    /**
     * 필터를 바꾼다.
     *
     * @param value 새 필터.
     */
    fun setFilter(value: HomeFilter) {
        filter.value = value
    }

    /**
     * 오늘 체크를 켜거나 끈다. 화면은 즉시 바뀌고(낙관적), 실패하면 되돌아오며 [HomeUiState.checkFailed] 가 켜진다.
     *
     * @param prayerId 기도제목.
     * @param checked 새 값.
     */
    fun setChecked(prayerId: String, checked: Boolean) {
        viewModelScope.launch {
            if (!runServerCall("기도 체크") { repository.setCheckedToday(prayerId, checked) }) {
                flags.update { it.copy(checkFailed = true) }
            }
        }
    }

    /**
     * 친구 카드의 "오늘 기도했어요"(함께 기도하기 없이 체크만). 실패하면 [HomeUiState.checkFailed] 가 켜진다.
     *
     * @param prayerId 친구의 기도제목.
     * @param checked 새 값.
     */
    fun setFriendChecked(prayerId: String, checked: Boolean) {
        viewModelScope.launch {
            if (!runServerCall("친구 기도 체크") { friendRepository.setFriendChecked(prayerId, checked) }) {
                flags.update { it.copy(checkFailed = true) }
            }
        }
    }

    /**
     * 친구 기도제목을 내 리스트로 가져온다(함께 기도하기). 성공하면 내 목록에 사본이 생겨 전체 탭에 바로 보인다.
     *
     * @param prayerId 친구의 원본 기도제목.
     */
    fun coPray(prayerId: String) {
        viewModelScope.launch {
            val ok = runServerCall("함께 기도하기") { friendRepository.coPray(prayerId) }
            flags.update { it.copy(message = if (ok) R.string.co_pray_done else R.string.co_pray_failed) }
        }
    }

    /**
     * 함께 기도 취소. 내 사본이 목록에서 빠지고 친구 카드가 [함께 기도하기] 로 돌아간다.
     *
     * @param prayerId 친구의 원본 기도제목.
     */
    fun cancelCoPray(prayerId: String) {
        viewModelScope.launch {
            val ok = runServerCall("함께 기도 취소") { friendRepository.cancelCoPray(prayerId) }
            flags.update { it.copy(message = if (ok) R.string.co_pray_cancel_done else R.string.co_pray_cancel_failed) }
        }
    }

    /** 체크 실패 안내를 보여 준 뒤 부른다. */
    fun consumeCheckFailed() {
        flags.update { it.copy(checkFailed = false) }
    }

    /** 스낵바를 보여 준 뒤 부른다. */
    fun consumeMessage() {
        flags.update { it.copy(message = null) }
    }

    /** 이 기도제목이 [filter] 에 들어가는지. 친구 탭에는 내 것이 들어가지 않는다. */
    private fun Prayer.matches(filter: HomeFilter): Boolean = when (filter) {
        HomeFilter.ALL -> true
        HomeFilter.FRIENDS -> false
        HomeFilter.PERSONAL -> category == PrayerCategory.PERSONAL
        HomeFilter.INTERCESSION -> category == PrayerCategory.INTERCESSION
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
