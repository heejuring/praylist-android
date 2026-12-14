/*
 * 파일 목적: 기도제목 작성·편집 화면(S3)의 입력 상태와 저장 동작 — 글 저장 뒤 사진·영상 업로드까지.
 *
 * 이 파일이 존재하는 이유:
 *  - 같은 화면으로 "새로 작성"과 "편집"을 모두 처리한다. 경로의 prayerId 유무로 모드를 정한다.
 *  - 입력 검증(제목 필수, 제목·내용 길이)은 여기서 한다. 서버도 같은 길이로 400 을 돌려주지만, 앱이 먼저 막아야
 *    "인터넷 연결을 확인해 주세요"라는 엉뚱한 문구 대신 정확한 이유를 보여 줄 수 있다(에뮬레이터 테스트에서 발견).
 *  - 파일 형식·크기 검증은 서버가 400 으로 거른다.
 *  - 사진·영상은 글이 저장된 뒤 하나씩 올린다. 일부가 실패해도 글은 남고, 안 올라간 것만 다시 시도할 수 있다.
 */
package com.praylist.android.ui.prayer

import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.praylist.android.data.media.MediaUploader
import com.praylist.android.data.prayer.CreatePrayerRequest
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.data.prayer.PrayerMedia
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.data.prayer.PrayerVisibility
import com.praylist.android.data.prayer.UpdatePrayerRequest
import com.praylist.android.ui.PrayerEditorDestination
import com.praylist.android.ui.common.SERVER_LOG_TAG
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
 * 작성·편집 화면 상태.
 *
 * @property isEdit 편집 모드인지(제목이 "기도제목 편집"으로 바뀐다).
 * @property title 제목 입력값.
 * @property content 내용 입력값.
 * @property category 분류.
 * @property visibility 공개 범위.
 * @property existingMedia 이미 서버에 있는 사진·영상(편집 모드). 삭제 표시한 것은 빠져 있다.
 * @property pendingUris 아직 안 올린 폰 안의 사진·영상.
 * @property titleError 제목이 비어 저장을 막았는지.
 * @property titleTooLong 제목이 [TITLE_MAX_LENGTH] 자를 넘어 저장을 막았는지.
 * @property contentTooLong 내용이 [CONTENT_MAX_LENGTH] 자를 넘어 저장을 막았는지.
 * @property saving 저장 중(버튼 비활성).
 * @property uploadProgress 업로드 진행(끝난 개수, 전체). 업로드 중이 아니면 null.
 * @property saveFailed 글 저장 실패.
 * @property mediaFailed 글은 저장됐지만 일부 사진·영상이 올라가지 않음.
 * @property saved 저장이 모두 끝나 화면을 닫아야 하는지.
 */
data class PrayerEditorUiState(
    val isEdit: Boolean = false,
    val title: String = "",
    val content: String = "",
    val category: PrayerCategory = PrayerCategory.PERSONAL,
    val visibility: PrayerVisibility = PrayerVisibility.PRIVATE,
    val existingMedia: List<PrayerMedia> = emptyList(),
    val pendingUris: List<Uri> = emptyList(),
    val titleError: Boolean = false,
    val titleTooLong: Boolean = false,
    val contentTooLong: Boolean = false,
    val saving: Boolean = false,
    val uploadProgress: Pair<Int, Int>? = null,
    val saveFailed: Boolean = false,
    val mediaFailed: Boolean = false,
    val saved: Boolean = false,
) {
    /** @return 더 붙일 수 있는 개수. */
    val remainingSlots: Int get() = (MAX_MEDIA - existingMedia.size - pendingUris.size).coerceAtLeast(0)

    /** 상한. */
    companion object {
        /** 기도제목당 최대 사진·영상 개수(서버 praylist.media.max-per-prayer 와 같다). */
        const val MAX_MEDIA = 4
    }
}

/**
 * 작성·편집 ViewModel.
 *
 * @param savedStateHandle 경로 인자(prayerId).
 * @param repository 기도제목 저장소.
 * @param uploader 사진·영상 업로더.
 */
@HiltViewModel
class PrayerEditorViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PrayerRepository,
    private val uploader: MediaUploader,
) : ViewModel() {
    private var prayerId: String? = savedStateHandle.toRoute<PrayerEditorDestination>().prayerId
    private val removedMediaIds = mutableSetOf<String>()
    private val _uiState = MutableStateFlow(PrayerEditorUiState(isEdit = prayerId != null))

    /** 화면이 구독하는 상태. */
    val uiState: StateFlow<PrayerEditorUiState> = _uiState.asStateFlow()

    init {
        // 편집이면 캐시(목록에서 넘어온 값)를 바로 채운다. 캐시에 없으면 서버에서 읽는다.
        prayerId?.let { id ->
            val cached = repository.cached(id)
            if (cached != null) {
                fill(cached)
            } else {
                viewModelScope.launch { runServerCall("기도제목 읽기") { fill(repository.get(id)) } }
            }
        }
    }

    /** @param value 새 제목. */
    fun setTitle(value: String) = _uiState.update { it.copy(title = value, titleError = false, titleTooLong = false) }

    /** @param value 새 내용. */
    fun setContent(value: String) = _uiState.update { it.copy(content = value, contentTooLong = false) }

    /** @param value 새 분류. */
    fun setCategory(value: PrayerCategory) = _uiState.update { it.copy(category = value) }

    /** @param value 새 공개 범위. */
    fun setVisibility(value: PrayerVisibility) = _uiState.update { it.copy(visibility = value) }

    /**
     * 사진 선택기에서 고른 것들을 붙인다. 상한을 넘는 만큼은 버린다.
     *
     * @param uris 고른 파일들.
     */
    fun addMedia(uris: List<Uri>) = _uiState.update { s ->
        s.copy(
            pendingUris = (s.pendingUris + uris).distinct().take(
                PrayerEditorUiState.MAX_MEDIA - s.existingMedia.size,
            ),
        )
    }

    /** @param uri 아직 안 올린 것 중 뗄 것. */
    fun removePending(uri: Uri) = _uiState.update { s -> s.copy(pendingUris = s.pendingUris - uri) }

    /** @param mediaId 서버에 있는 것 중 뗄 것. 저장을 누를 때 실제로 지운다. */
    fun removeExisting(mediaId: String) {
        removedMediaIds += mediaId
        _uiState.update { s -> s.copy(existingMedia = s.existingMedia.filterNot { it.id == mediaId }) }
    }

    /**
     * 저장한다. 제목이 비어 있으면 [PrayerEditorUiState.titleError], 제목·내용이 서버 한도(100자·2000자)를 넘으면
     * [PrayerEditorUiState.titleTooLong]·[PrayerEditorUiState.contentTooLong] 을 켜고 저장하지 않는다.
     */
    fun save() {
        val state = _uiState.value
        if (state.saving) return
        if (state.title.isBlank()) {
            _uiState.update { it.copy(titleError = true) }
            return
        }
        val titleTooLong = state.title.trim().length > TITLE_MAX_LENGTH
        val contentTooLong = state.content.trim().length > CONTENT_MAX_LENGTH
        if (titleTooLong || contentTooLong) {
            _uiState.update { it.copy(titleTooLong = titleTooLong, contentTooLong = contentTooLong) }
            return
        }
        _uiState.update { it.copy(saving = true, saveFailed = false, mediaFailed = false) }
        viewModelScope.launch {
            val id = saveText(state)
            if (id == null) {
                _uiState.update { it.copy(saving = false, saveFailed = true) }
                return@launch
            }
            // 글이 저장된 뒤에만 미디어를 건드린다. 두 번째 저장(재시도)에서는 이미 지운 것·올린 것은 건너뛴다.
            val removedOk = removedMediaIds.toList().all { mediaId ->
                runServerCall("첨부 삭제") { repository.deleteMedia(id, mediaId) }.also {
                    if (it) {
                        removedMediaIds -=
                            mediaId
                    }
                }
            }
            val uploadedAll = uploadPending(id)
            _uiState.update {
                it.copy(
                    saving = false,
                    uploadProgress = null,
                    mediaFailed = !(removedOk && uploadedAll),
                    saved =
                    removedOk && uploadedAll,
                )
            }
        }
    }

    /** 글 부분을 저장하고 기도제목 ID 를 돌려준다. 실패하면 null. 새 작성이 성공하면 이후부터 편집 모드가 된다. */
    private suspend fun saveText(state: PrayerEditorUiState): String? {
        val existing = prayerId
        var result: String? = null
        runServerCall("기도제목 저장") {
            result =
                if (existing == null) {
                    repository
                        .create(
                            CreatePrayerRequest(
                                state.title.trim(),
                                state.content.trim().ifEmpty {
                                    null
                                },
                                state.category,
                                state.visibility,
                            ),
                        )
                        .id
                        .also { prayerId = it }
                } else {
                    repository.update(
                        existing,
                        UpdatePrayerRequest(state.title.trim(), state.content.trim(), state.category, state.visibility),
                    ).id
                }
        }
        return result
    }

    /** 아직 안 올린 파일을 순서대로 올린다. 올라간 것은 목록에서 빼고, 실패하면 거기서 멈춘다(남은 것은 재시도 대상). */
    private suspend fun uploadPending(id: String): Boolean {
        val total = _uiState.value.pendingUris.size
        for ((index, uri) in _uiState.value.pendingUris.toList().withIndex()) {
            _uiState.update { it.copy(uploadProgress = index to total) }
            val media =
                try {
                    uploader.upload(id, uri)
                } catch (e: IOException) {
                    Log.w(SERVER_LOG_TAG, "첨부 업로드 실패: $uri", e)
                    return false
                } catch (e: HttpException) {
                    Log.w(SERVER_LOG_TAG, "첨부 업로드 거절 HTTP ${e.code()}: $uri", e)
                    return false
                }
            repository.attachMedia(id, media)
            _uiState.update { s -> s.copy(pendingUris = s.pendingUris - uri, existingMedia = s.existingMedia + media) }
        }
        return true
    }

    private fun fill(p: Prayer) {
        _uiState.update {
            it.copy(
                title = p.title,
                content = p.content.orEmpty(),
                category = p.category,
                visibility = p.visibility,
                existingMedia = p.media,
            )
        }
    }

    /** 화면도 같이 쓰는 입력 한도. */
    companion object {
        /** 제목 최대 글자 수. 서버 `CreatePrayerRequest` 의 `@Size(max = 100)` 과 같아야 한다. */
        const val TITLE_MAX_LENGTH = 100

        /** 내용 최대 글자 수. 서버의 `@Size(max = 2000)` 과 같아야 한다. */
        const val CONTENT_MAX_LENGTH = 2000
    }
}
