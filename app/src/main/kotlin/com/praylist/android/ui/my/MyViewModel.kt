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
import com.praylist.android.notification.PushTokenRegistrar
import com.praylist.android.reminder.ReminderScheduler
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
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
 * @property editResult 직전 저장 결과(프로필 편집 또는 알림 설정. 표시 후 [MyViewModel.consumeEditResult]).
 * @property editingProfile 프로필 편집 대화상자가 열려 있음(결과를 대화상자가 보여 준다).
 * @property withdrawFailed 계정 삭제 실패.
 */
data class MyUiState(
    val profile: ProfileResponse? = null,
    val prayingCount: Int = 0,
    val answeredCount: Int = 0,
    val totalChecks: Int = 0,
    val editResult: EditResult? = null,
    val editingProfile: Boolean = false,
    val withdrawFailed: Boolean = false,
)

/**
 * 알림 설정 저장 값(NotificationSettingsDialog → [MyViewModel.saveNotificationSettings]).
 *
 * @property reminderEnabled 리마인더 on/off.
 * @property reminderTime 리마인더 시각.
 * @property prefs 종류별 on/off(prayed · answered · comment · friend).
 */
data class NotificationSettings(val reminderEnabled: Boolean, val reminderTime: LocalTime, val prefs: Map<String, Boolean>)

/**
 * 마이 ViewModel.
 *
 * @param accountApi 프로필 API.
 * @param authRepository 로그아웃·탈퇴.
 * @param prayerRepository 통계와 로그아웃 시 캐시 비우기.
 * @param reminderScheduler 리마인더 설정을 폰 알람에 반영.
 * @param pushTokenRegistrar 탈퇴 직전 이 폰의 푸시 토큰을 서버에서 지운다.
 */
@HiltViewModel
class MyViewModel
@Inject
constructor(
    private val accountApi: AccountApi,
    private val authRepository: AuthRepository,
    private val prayerRepository: PrayerRepository,
    private val reminderScheduler: ReminderScheduler,
    private val pushTokenRegistrar: PushTokenRegistrar,
) : ViewModel() {
    private val profile = MutableStateFlow<ProfileResponse?>(null)
    private val editResult = MutableStateFlow<EditResult?>(null)
    private val editingProfile = MutableStateFlow(false)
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

    /**
     * 알림 설정을 저장한다. 서버(PATCH /me)와 폰 알람 둘 다 바꾼다. 서버가 안 닿아도 폰 알람은 바꾼다 — 리마인더는 폰이 울리기 때문이다.
     *
     * @param settings 대화상자에서 고른 값.
     */
    fun saveNotificationSettings(settings: NotificationSettings) {
        reminderScheduler.apply(settings.reminderEnabled, settings.reminderTime)
        viewModelScope.launch {
            editResult.value =
                try {
                    profile.value =
                        accountApi.updateMe(
                            UpdateProfileRequest(
                                reminderEnabled = settings.reminderEnabled,
                                reminderTime = settings.reminderTime.toString(),
                                notifPrefs = settings.prefs,
                            ),
                        )
                    EditResult.SAVED
                } catch (_: HttpException) {
                    EditResult.FAILED
                } catch (_: java.io.IOException) {
                    EditResult.FAILED
                }
        }
    }

    /** 편집 결과를 보여 준 뒤 부른다. */
    fun consumeEditResult() {
        editResult.value = null
    }

    /** @param editing 프로필 편집 대화상자가 열려 있는지. */
    fun setEditingProfile(editing: Boolean) {
        editingProfile.value = editing
    }

    /** 계정 삭제(30일 유예). 성공하면 토큰이 지워져 로그인 화면으로 간다. */
    fun withdraw() {
        viewModelScope.launch {
            // 토큰을 먼저 지워야 한다. 탈퇴 뒤에는 access 토큰이 없어 DELETE /push-tokens 를 부를 수 없다(서버는 30일 뒤 계정과 함께 지운다).
            pushTokenRegistrar.unregister()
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
