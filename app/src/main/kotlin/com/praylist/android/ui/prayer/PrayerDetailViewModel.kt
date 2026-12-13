/*
 * 파일 목적: 기도제목 상세(S4)와 응답 기록 시트(S5)의 상태·동작 — 읽기, 체크, 고정, 삭제, 응답 처리.
 */
package com.praylist.android.ui.prayer

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.data.prayer.UpdatePrayerRequest
import com.praylist.android.ui.PrayerDetailDestination
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 상세 화면 상태.
 *
 * @property prayer 기도제목. 캐시에도 없고 서버에서도 아직 안 왔으면 null.
 * @property notFound 서버가 404 를 줬거나 삭제돼 화면을 닫아야 하는지.
 * @property answering 응답 처리 중.
 * @property error 직전 동작 실패 문구 리소스. null 이면 없음.
 * @property deleted 삭제가 끝나 화면을 닫아야 하는지.
 */
data class PrayerDetailUiState(
    val prayer: Prayer? = null,
    val notFound: Boolean = false,
    val answering: Boolean = false,
    val error: Int? = null,
    val deleted: Boolean = false,
)

/**
 * 상세 ViewModel.
 *
 * @param savedStateHandle 경로 인자(prayerId).
 * @param repository 기도제목 저장소.
 */
@HiltViewModel
class PrayerDetailViewModel
@Inject
constructor(savedStateHandle: SavedStateHandle, private val repository: PrayerRepository) :
    ViewModel() {
    private val prayerId: String = savedStateHandle.toRoute<PrayerDetailDestination>().prayerId
    private val local = MutableStateFlow(PrayerDetailUiState(prayer = repository.cached(prayerId)))

    /** 화면이 구독하는 상태. 저장소 캐시가 바뀌면(체크·응답) 즉시 반영된다. */
    val uiState: StateFlow<PrayerDetailUiState> =
        combine(repository.praying, repository.answered, local) { _, _, state ->
            state.copy(prayer = repository.cached(prayerId) ?: state.prayer)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), local.value)

    init {
        // 캐시가 있어도 서버에서 최신 집계(이번 주 횟수 등)를 한 번 더 읽는다.
        viewModelScope.launch {
            try {
                repository.get(prayerId)
            } catch (e: retrofit2.HttpException) {
                if (e.code() == HTTP_NOT_FOUND) local.value = local.value.copy(notFound = true)
            } catch (_: java.io.IOException) {
                // 캐시로 보여 주고, 서버 값은 다음 기회에.
            }
        }
    }

    /** @param checked 오늘 체크 새 값. */
    fun setChecked(checked: Boolean) {
        viewModelScope.launch {
            if (!runServerCall("기도 체크") { repository.setCheckedToday(prayerId, checked) }) {
                local.value = local.value.copy(error = com.praylist.android.R.string.check_failed)
            }
        }
    }

    /** 상단 고정을 켜고 끈다. */
    fun togglePin() {
        val current = uiState.value.prayer ?: return
        viewModelScope.launch {
            if (!runServerCall("고정") { repository.update(prayerId, UpdatePrayerRequest(isPinned = !current.isPinned)) }) {
                local.value = local.value.copy(error = com.praylist.android.R.string.save_failed)
            }
        }
    }

    /** 삭제한다. 성공하면 [PrayerDetailUiState.deleted] 가 켜져 화면이 닫힌다. */
    fun delete() {
        viewModelScope.launch {
            val ok = runServerCall("삭제") { repository.delete(prayerId) }
            local.value = if (ok) local.value.copy(deleted = true) else local.value.copy(error = com.praylist.android.R.string.save_failed)
        }
    }

    /**
     * 응답 완료 처리(기획서 04 플로우 A의 ✨ 순간).
     *
     * @param note 응답 기록. 비어 있으면 null.
     */
    fun answer(note: String) {
        if (local.value.answering) return
        local.value = local.value.copy(answering = true)
        viewModelScope.launch {
            val ok = runServerCall("응답 처리") { repository.answer(prayerId, note.trim().ifEmpty { null }) }
            local.value = local.value.copy(answering = false, error = if (ok) null else com.praylist.android.R.string.answer_failed)
        }
    }

    /** @param messageRes 스낵바에 보여 줄 문구(댓글 영역이 쓴다). */
    fun showMessage(@StringRes messageRes: Int) {
        local.value = local.value.copy(error = messageRes)
    }

    /** 오류 문구를 보여 준 뒤 부른다. */
    fun consumeError() {
        local.value = local.value.copy(error = null)
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val HTTP_NOT_FOUND = 404
    }
}
