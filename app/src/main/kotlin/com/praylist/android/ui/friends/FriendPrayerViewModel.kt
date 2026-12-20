/*
 * 파일 목적: 친구 기도제목 상세(피드에서 탭)의 상태. 내 것이 아니므로 PrayerRepository 캐시(홈 목록)에 넣지 않고 서버에서 바로 읽는다.
 */
package com.praylist.android.ui.friends

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.praylist.android.R
import com.praylist.android.data.friend.FriendRepository
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerApi
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.data.safety.BlockRequest
import com.praylist.android.data.safety.ReportReason
import com.praylist.android.data.safety.ReportRequest
import com.praylist.android.data.safety.SafetyApi
import com.praylist.android.ui.FriendPrayerDestination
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

/**
 * 친구 기도제목 상세 상태.
 *
 * @property prayer 기도제목. 로딩 전 null.
 * @property ownerId 주인 사용자 ID(프로필로 갈 때).
 * @property ownerHandle 주인 @아이디.
 * @property ownerDisplayName 주인 닉네임.
 * @property coPraying 내가 이미 함께 기도 중인지.
 * @property notFound 볼 수 없음(친구 아님·삭제됨).
 * @property loadFailed 네트워크 실패.
 * @property message 스낵바 문구.
 */
data class FriendPrayerUiState(
    val prayer: Prayer? = null,
    val ownerId: String = "",
    val ownerHandle: String = "",
    val ownerDisplayName: String = "",
    val coPraying: Boolean = false,
    val notFound: Boolean = false,
    val loadFailed: Boolean = false,
    @StringRes val message: Int? = null,
)

/**
 * 친구 기도제목 상세 ViewModel.
 *
 * @param savedStateHandle 경로 인자.
 * @param prayerApi 상세를 서버에서 직접 읽는다(캐시 우회).
 * @param prayerRepository 날짜 기준.
 * @param friendRepository 함께 기도하기 실행과 coPraying 여부.
 * @param safetyApi 신고·차단.
 */
@HiltViewModel
class FriendPrayerViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val prayerApi: PrayerApi,
    private val prayerRepository: PrayerRepository,
    private val friendRepository: FriendRepository,
    private val safetyApi: SafetyApi,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<FriendPrayerDestination>()
    private val local =
        MutableStateFlow(
            FriendPrayerUiState(ownerId = route.ownerId, ownerHandle = route.ownerHandle, ownerDisplayName = route.ownerDisplayName),
        )

    /** 화면 상태. coPraying 은 피드 상태를 따라간다(피드에 없으면 로컬 값). */
    val uiState: StateFlow<FriendPrayerUiState> =
        combine(local, friendRepository.feed) { state, feed ->
            val inFeed = feed?.firstOrNull { it.prayer.id == route.prayerId }
            state.copy(coPraying = state.coPraying || (inFeed?.coPraying ?: false))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), local.value)

    init {
        load()
    }

    /** 서버에서 기도제목을 읽는다. */
    fun load() {
        viewModelScope.launch {
            try {
                local.value =
                    local.value.copy(prayer = prayerApi.get(route.prayerId, prayerRepository.today.toString()), loadFailed = false)
            } catch (e: HttpException) {
                local.value = local.value.copy(notFound = e.code() == HTTP_NOT_FOUND, loadFailed = e.code() != HTTP_NOT_FOUND)
            } catch (_: IOException) {
                local.value = local.value.copy(loadFailed = true)
            }
        }
    }

    /** 내 리스트로 가져오기. */
    fun coPray() {
        if (local.value.coPraying) return
        viewModelScope.launch {
            val ok = runServerCall("함께 기도하기") { friendRepository.coPray(route.prayerId) }
            local.value = local.value.copy(coPraying = ok, message = if (ok) R.string.co_pray_done else R.string.co_pray_failed)
        }
    }

    /**
     * "오늘 기도했어요"(함께 기도하기 없이 체크만). 성공하면 화면의 체크 상태·횟수를 맞추고, 홈·친구 탭 피드도 함께 바뀐다.
     *
     * @param checked 새 값.
     */
    fun setChecked(checked: Boolean) {
        viewModelScope.launch {
            val ok = runServerCall("친구 기도 체크") { friendRepository.setFriendChecked(route.prayerId, checked) }
            val prayer = local.value.prayer
            local.value =
                when {
                    !ok -> local.value.copy(message = R.string.check_failed)
                    prayer == null || prayer.checkedToday == checked -> local.value
                    else -> {
                        val delta = if (checked) 1 else -1
                        local.value.copy(
                            prayer =
                            prayer.copy(
                                checkedToday = checked,
                                weekCheckCount = (prayer.weekCheckCount + delta).coerceAtLeast(0),
                                totalCheckCount = (prayer.totalCheckCount + delta).coerceAtLeast(0),
                            ),
                        )
                    }
                }
        }
    }

    /** 함께 기도 취소. 내 사본이 지워지고 버튼이 [함께 기도하기] 로 돌아간다. */
    fun cancelCoPray() {
        viewModelScope.launch {
            val ok = runServerCall("함께 기도 취소") { friendRepository.cancelCoPray(route.prayerId) }
            local.value =
                local.value.copy(
                    coPraying = if (ok) false else local.value.coPraying,
                    message = if (ok) R.string.co_pray_cancel_done else R.string.co_pray_cancel_failed,
                )
        }
    }

    /**
     * 이 기도제목을 신고한다.
     *
     * @param reason 사유.
     * @param detail 설명.
     */
    fun report(reason: ReportReason, detail: String) {
        viewModelScope.launch {
            val ok =
                runServerCall("기도제목 신고") {
                    safetyApi.report(
                        ReportRequest(
                            route.ownerId,
                            prayerId = route.prayerId,
                            reason = reason,
                            detail = detail.ifBlank {
                                null
                            },
                        ),
                    )
                }
            showMessage(if (ok) R.string.report_done else R.string.friend_action_failed)
        }
    }

    /** 주인을 차단한다. 친구 관계와 함께 기도 연결이 끊기므로 친구 목록·피드를 다시 읽는다. */
    fun blockOwner() {
        viewModelScope.launch {
            if (runServerCall("차단") { safetyApi.block(BlockRequest(route.ownerId)) }) friendRepository.refresh()
        }
    }

    /** @param messageRes 스낵바에 보여 줄 문구(댓글 영역도 쓴다). */
    fun showMessage(@StringRes messageRes: Int) {
        local.value = local.value.copy(message = messageRes)
    }

    /** 스낵바를 보여 준 뒤 부른다. */
    fun consumeMessage() {
        local.value = local.value.copy(message = null)
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val HTTP_NOT_FOUND = 404
    }
}
