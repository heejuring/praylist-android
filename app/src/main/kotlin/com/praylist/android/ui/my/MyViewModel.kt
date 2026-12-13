/*
 * 파일 목적: 마이 화면(S11)의 상태 — 프로필, 기도 통계, 프로필 편집, 로그아웃·계정 삭제.
 */
package com.praylist.android.ui.my

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.praylist.android.data.auth.AccountApi
import com.praylist.android.data.auth.AuthRepository
import com.praylist.android.data.auth.ProfileResponse
import com.praylist.android.data.auth.UpdateProfileRequest
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import retrofit2.HttpException

/** 프로필 편집 결과. */
enum class EditResult {
    /** 저장됨. */
    SAVED,

    /** 아이디가 이미 쓰이고 있음(409). */
    HANDLE_TAKEN,

    /** 형식 오류(400). */
    INVALID,

    /** 네트워크 등 그 밖의 실패. */
    FAILED,
}

/**
 * 마이 화면 상태.
 *
 * @property profile 서버 프로필. 읽기 전이면 null.
 * @property prayingCount 기도 중 개수.
 * @property answeredCount 응답받은 개수.
 * @property totalChecks 지금까지 기도 체크 횟수 합계.
 * @property editResult 직전 프로필 편집 결과(표시 후 [MyViewModel.consumeEditResult]).
 * @property withdrawFailed 계정 삭제 실패.
 */
data class MyUiState(
    val profile: ProfileResponse? = null,
    val prayingCount: Int = 0,
    val answeredCount: Int = 0,
    val totalChecks: Int = 0,
    val editResult: EditResult? = null,
    val withdrawFailed: Boolean = false,
)

/**
 * 마이 ViewModel.
 *
 * @param accountApi 프로필 API.
 * @param authRepository 로그아웃·탈퇴.
 * @param prayerRepository 통계와 로그아웃 시 캐시 비우기.
 */
@HiltViewModel
class MyViewModel
@Inject
constructor(
    private val accountApi: AccountApi,
    private val authRepository: AuthRepository,
    private val prayerRepository: PrayerRepository,
) : ViewModel() {
    private val profile = MutableStateFlow<ProfileResponse?>(null)
    private val editResult = MutableStateFlow<EditResult?>(null)
    private val withdrawFailed = MutableStateFlow(false)

    /** 화면이 구독하는 상태. */
    val uiState: StateFlow<MyUiState> =
        combine(profile, prayerRepository.praying, prayerRepository.answered, editResult, withdrawFailed) {
                p,
                praying,
                answered,
                edit,
                wf,
            ->
            val all = praying.orEmpty() + answered.orEmpty()
            MyUiState(
                profile = p,
                prayingCount = praying?.size ?: 0,
                answeredCount = answered?.size ?: 0,
                totalChecks = all.sumOf { it.totalCheckCount },
                editResult = edit,
                withdrawFailed = wf,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MyUiState())

    init {
        refresh()
    }

    /** 프로필과 통계를 서버에서 다시 읽는다. */
    fun refresh() {
        viewModelScope.launch {
            runServerCall("프로필") { profile.value = accountApi.me() }
            if (prayerRepository.praying.value == null) runServerCall("기도제목 목록") { prayerRepository.refresh() }
        }
    }

    /**
     * 닉네임·아이디를 저장한다.
     *
     * @param displayName 새 닉네임.
     * @param handle 새 아이디.
     */
    fun saveProfile(displayName: String, handle: String) {
        viewModelScope.launch {
            editResult.value =
                try {
                    profile.value = accountApi.updateMe(UpdateProfileRequest(handle = handle.trim(), displayName = displayName.trim()))
                    EditResult.SAVED
                } catch (e: HttpException) {
                    when (e.code()) {
                        HTTP_CONFLICT -> EditResult.HANDLE_TAKEN
                        HTTP_BAD_REQUEST -> EditResult.INVALID
                        else -> EditResult.FAILED
                    }
                } catch (_: java.io.IOException) {
                    EditResult.FAILED
                }
        }
    }

    /** 편집 결과를 보여 준 뒤 부른다. */
    fun consumeEditResult() {
        editResult.value = null
    }

    /** 계정 삭제(30일 유예). 성공하면 토큰이 지워져 로그인 화면으로 간다. */
    fun withdraw() {
        viewModelScope.launch {
            val ok = runServerCall("계정 삭제") { authRepository.withdraw(clearLocalData = { prayerRepository.clear() }) }
            withdrawFailed.value = !ok
        }
    }

    /** 삭제 실패 안내를 보여 준 뒤 부른다. */
    fun consumeWithdrawFailed() {
        withdrawFailed.value = false
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val HTTP_CONFLICT = 409
        const val HTTP_BAD_REQUEST = 400
    }
}
