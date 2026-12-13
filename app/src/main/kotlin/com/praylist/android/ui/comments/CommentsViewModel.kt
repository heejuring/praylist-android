/*
 * 파일 목적: 기도제목 상세(내 것·친구 것) 아래에 붙는 댓글 영역의 상태. 경로 인자 prayerId 를 SavedStateHandle 에서 읽으므로
 * PrayerDetailDestination · FriendPrayerDestination 어느 쪽에서든 같은 ViewModel 을 쓸 수 있다.
 */
package com.praylist.android.ui.comments

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.praylist.android.R
import com.praylist.android.data.comment.Comment
import com.praylist.android.data.comment.CommentApi
import com.praylist.android.data.comment.CommentVisibility
import com.praylist.android.data.comment.CreateCommentRequest
import com.praylist.android.data.safety.BlockRequest
import com.praylist.android.data.safety.ReportReason
import com.praylist.android.data.safety.ReportRequest
import com.praylist.android.data.safety.SafetyApi
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 댓글 영역 상태.
 *
 * @property comments 댓글들. 로딩 전 null.
 * @property visibility 지금 쓰는 댓글의 공개 범위.
 * @property sending 보내는 중.
 * @property message 스낵바 문구.
 */
data class CommentsUiState(
    val comments: List<Comment>? = null,
    val visibility: CommentVisibility = CommentVisibility.EVERYONE,
    val sending: Boolean = false,
    @StringRes val message: Int? = null,
)

/**
 * 댓글 ViewModel.
 *
 * @param savedStateHandle 경로 인자(prayerId).
 * @param api 댓글 API.
 * @param safetyApi 신고·차단.
 */
@HiltViewModel
class CommentsViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val api: CommentApi,
    private val safetyApi: SafetyApi,
) : ViewModel() {
    private val prayerId: String = requireNotNull(savedStateHandle.get<String>("prayerId")) { "댓글 영역은 prayerId 가 있는 경로에서만 쓴다" }
    private val _uiState = MutableStateFlow(CommentsUiState())

    /** 화면 상태. */
    val uiState: StateFlow<CommentsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** 댓글을 다시 읽는다. 실패하면 기존 목록을 유지한다. */
    fun load() {
        viewModelScope.launch {
            runServerCall("댓글 목록") { _uiState.update { it.copy(comments = api.list(prayerId)) } }
        }
    }

    /** @param value 다음 댓글의 공개 범위. */
    fun setVisibility(value: CommentVisibility) {
        _uiState.update { it.copy(visibility = value) }
    }

    /**
     * 댓글을 보낸다.
     *
     * @param body 내용.
     */
    fun send(body: String) {
        val text = body.trim()
        if (text.isEmpty() || _uiState.value.sending) return
        _uiState.update { it.copy(sending = true) }
        viewModelScope.launch {
            val ok =
                runServerCall("댓글 작성") {
                    val created = api.create(prayerId, CreateCommentRequest(text, _uiState.value.visibility))
                    _uiState.update { it.copy(comments = it.comments.orEmpty() + created) }
                }
            _uiState.update { it.copy(sending = false, message = if (ok) null else R.string.comment_send_failed) }
        }
    }

    /** @param commentId 지울 댓글(내 댓글 또는 내 기도제목의 댓글). */
    fun delete(commentId: String) {
        viewModelScope.launch {
            val ok = runServerCall("댓글 삭제") { api.delete(commentId) }
            _uiState.update {
                if (ok) {
                    it.copy(
                        comments = it.comments?.filterNot { c ->
                            c.id == commentId
                        },
                    )
                } else {
                    it.copy(message = R.string.friend_action_failed)
                }
            }
        }
    }

    /**
     * 댓글을 신고한다.
     *
     * @param comment 대상.
     * @param reason 사유.
     * @param detail 설명.
     */
    fun report(comment: Comment, reason: ReportReason, detail: String) {
        viewModelScope.launch {
            val ok =
                runServerCall("댓글 신고") {
                    safetyApi.report(
                        ReportRequest(
                            comment.author.id,
                            commentId = comment.id,
                            prayerId = prayerId,
                            reason = reason,
                            detail = detail.ifBlank {
                                null
                            },
                        ),
                    )
                }
            _uiState.update { it.copy(message = if (ok) R.string.report_done else R.string.friend_action_failed) }
        }
    }

    /** @param comment 작성자를 차단한다. 그 사람 댓글은 목록에서 바로 사라진다. */
    fun blockAuthor(comment: Comment) {
        viewModelScope.launch {
            val ok = runServerCall("차단") { safetyApi.block(BlockRequest(comment.author.id)) }
            _uiState.update {
                if (ok) {
                    it.copy(comments = it.comments?.filterNot { c -> c.author.id == comment.author.id }, message = R.string.block_done)
                } else {
                    it.copy(message = R.string.friend_action_failed)
                }
            }
        }
    }

    /** 스낵바를 보여 준 뒤 부른다. */
    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
