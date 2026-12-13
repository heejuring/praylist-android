/*
 * 파일 목적: 기도제목 작성·편집 화면(S3)의 입력 상태와 저장 동작.
 *
 * 이 파일이 존재하는 이유:
 *  - 같은 화면으로 "새로 작성"과 "편집"을 모두 처리한다. 경로의 prayerId 유무로 모드를 정한다.
 *  - 입력 검증(제목 필수)은 여기서 하고, 서버 검증(길이)은 서버가 400 으로 거른다.
 */
package com.praylist.android.ui.prayer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.praylist.android.data.prayer.CreatePrayerRequest
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.data.prayer.PrayerVisibility
import com.praylist.android.data.prayer.UpdatePrayerRequest
import com.praylist.android.ui.PrayerEditorDestination
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 작성·편집 화면 상태.
 *
 * @property isEdit 편집 모드인지(제목이 "기도제목 편집"으로 바뀐다).
 * @property title 제목 입력값.
 * @property content 내용 입력값.
 * @property category 분류.
 * @property visibility 공개 범위.
 * @property titleError 제목이 비어 저장을 막았는지.
 * @property saving 저장 중(버튼 비활성).
 * @property saveFailed 서버 저장 실패.
 * @property saved 저장이 끝나 화면을 닫아야 하는지.
 */
data class PrayerEditorUiState(
    val isEdit: Boolean = false,
    val title: String = "",
    val content: String = "",
    val category: PrayerCategory = PrayerCategory.PERSONAL,
    val visibility: PrayerVisibility = PrayerVisibility.PRIVATE,
    val titleError: Boolean = false,
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
    val saved: Boolean = false,
)

/**
 * 작성·편집 ViewModel.
 *
 * @param savedStateHandle 경로 인자(prayerId).
 * @param repository 기도제목 저장소.
 */
@HiltViewModel
class PrayerEditorViewModel
@Inject
constructor(savedStateHandle: SavedStateHandle, private val repository: PrayerRepository) :
    ViewModel() {
    private val prayerId: String? = savedStateHandle.toRoute<PrayerEditorDestination>().prayerId
    private val _uiState = MutableStateFlow(PrayerEditorUiState(isEdit = prayerId != null))

    /** 화면이 구독하는 상태. */
    val uiState: StateFlow<PrayerEditorUiState> = _uiState.asStateFlow()

    init {
        // 편집이면 캐시(목록에서 넘어온 값)를 바로 채운다. 캐시에 없으면 서버에서 읽는다.
        prayerId?.let { id ->
            val cached = repository.cached(id)
            if (cached != null) {
                fill(cached.title, cached.content, cached.category, cached.visibility)
            } else {
                viewModelScope.launch {
                    runServerCall("기도제목 읽기") {
                        val p = repository.get(id)
                        fill(p.title, p.content, p.category, p.visibility)
                    }
                }
            }
        }
    }

    /** @param value 새 제목. */
    fun setTitle(value: String) = _uiState.update { it.copy(title = value, titleError = false) }

    /** @param value 새 내용. */
    fun setContent(value: String) = _uiState.update { it.copy(content = value) }

    /** @param value 새 분류. */
    fun setCategory(value: PrayerCategory) = _uiState.update { it.copy(category = value) }

    /** @param value 새 공개 범위. */
    fun setVisibility(value: PrayerVisibility) = _uiState.update { it.copy(visibility = value) }

    /** 저장한다. 제목이 비어 있으면 저장하지 않고 [PrayerEditorUiState.titleError] 를 켠다. */
    fun save() {
        val state = _uiState.value
        if (state.saving) return
        if (state.title.isBlank()) {
            _uiState.update { it.copy(titleError = true) }
            return
        }
        _uiState.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            val ok =
                runServerCall("기도제목 저장") {
                    val id = prayerId
                    if (id == null) {
                        repository.create(
                            CreatePrayerRequest(
                                state.title.trim(),
                                state.content.trim().ifEmpty {
                                    null
                                },
                                state.category,
                                state.visibility,
                            ),
                        )
                    } else {
                        repository.update(
                            id,
                            UpdatePrayerRequest(state.title.trim(), state.content.trim(), state.category, state.visibility),
                        )
                    }
                }
            _uiState.update { it.copy(saving = false, saveFailed = !ok, saved = ok) }
        }
    }

    private fun fill(title: String, content: String?, category: PrayerCategory, visibility: PrayerVisibility) {
        _uiState.update { it.copy(title = title, content = content.orEmpty(), category = category, visibility = visibility) }
    }
}
