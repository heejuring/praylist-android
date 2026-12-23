/*
 * 파일 목적: 친구 초대 창의 상태. 내 아이디로 초대 링크를 만들어 창을 열고 닫는다.
 */
package com.praylist.android.ui.friends

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.praylist.android.R
import com.praylist.android.data.auth.AccountApi
import com.praylist.android.data.friend.inviteLinkOf
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 초대 창 상태.
 *
 * @property link 내 초대 링크. null 이면 창을 닫은 상태.
 * @property error 링크를 만들지 못했을 때 보여 줄 문구(리소스).
 */
data class InviteUiState(val link: String? = null, @StringRes val error: Int? = null)

/**
 * 초대 창 ViewModel.
 *
 * @param accountApi 초대 링크에 넣을 내 아이디.
 */
@HiltViewModel
class InviteViewModel
@Inject
constructor(private val accountApi: AccountApi) : ViewModel() {
    private val _uiState = MutableStateFlow(InviteUiState())

    /** 화면이 구독하는 상태. */
    val uiState: StateFlow<InviteUiState> = _uiState.asStateFlow()

    /** 초대 창을 연다. 아이디는 마이 탭에서 바꿀 수 있어서 저장된 값 대신 서버의 지금 값을 쓴다. */
    fun open() {
        viewModelScope.launch {
            val ok = runServerCall("초대 링크") { _uiState.value = InviteUiState(link = inviteLinkOf(accountApi.me().handle)) }
            if (!ok) _uiState.value = InviteUiState(error = R.string.invite_failed)
        }
    }

    /** 초대 창을 닫거나, 실패 문구를 보여 준 뒤 부른다. */
    fun close() {
        _uiState.value = InviteUiState()
    }
}
