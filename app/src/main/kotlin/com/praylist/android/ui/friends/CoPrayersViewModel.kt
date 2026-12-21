/*
 * 파일 목적: "n명이 함께 기도하고 있어요" 를 눌렀을 때 뜨는 사람 목록 창의 상태. 창이 열릴 때마다 서버에서 읽는다.
 *
 * 홈·친구 탭·상세 화면 어디서든 CoPrayerCount 가 쓰므로 화면(NavBackStackEntry)당 하나를 공유한다. 창은 한 번에 하나만 열리기
 * 때문에 "지금 보고 있는 기도제목" 하나의 상태만 들면 된다.
 */
package com.praylist.android.ui.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.praylist.android.data.auth.TokenStore
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.prayer.PrayerApi
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 목록 창 상태.
 *
 * @property prayerId 지금 읽은 기도제목.
 * @property people 함께 기도하는 사람들. 읽기 전이면 null.
 * @property failed 읽기 실패.
 * @property myId 내 사용자 id. 목록에 내가 있으면(친구 기도제목을 함께 기도 중) 내 줄은 프로필로 보내지 않는다.
 */
data class CoPrayersUiState(
    val prayerId: String? = null,
    val people: List<UserSummary>? = null,
    val failed: Boolean = false,
    val myId: String? = null,
)

/**
 * 함께 기도하는 사람 목록 ViewModel.
 *
 * @param api 기도제목 API.
 * @param tokenStore 내 id 를 알기 위해.
 */
@HiltViewModel
class CoPrayersViewModel
@Inject
constructor(private val api: PrayerApi, private val tokenStore: TokenStore) : ViewModel() {
    private val state = MutableStateFlow(CoPrayersUiState())

    /** 창이 구독하는 상태. */
    val uiState: StateFlow<CoPrayersUiState> = state.asStateFlow()

    /**
     * 목록을 읽는다. 다른 기도제목으로 바뀌면 이전 목록은 바로 비운다.
     *
     * @param prayerId 원본.
     */
    fun load(prayerId: String) {
        state.value = CoPrayersUiState(prayerId = prayerId)
        viewModelScope.launch {
            val myId = tokenStore.userId()
            var people: List<UserSummary>? = null
            val ok = runServerCall("함께 기도하는 사람") { people = api.coPrayers(prayerId) }
            if (state.value.prayerId == prayerId) state.value = CoPrayersUiState(prayerId, people, failed = !ok, myId = myId)
        }
    }
}
