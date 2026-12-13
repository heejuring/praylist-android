/*
 * 파일 목적: 차단 목록 화면(마이 → 차단 목록). 차단한 사람을 보고 해제한다.
 */
package com.praylist.android.ui.my

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.praylist.android.R
import com.praylist.android.data.safety.BlockedUser
import com.praylist.android.data.safety.SafetyApi
import com.praylist.android.ui.common.runServerCall
import com.praylist.android.ui.components.EmptyState
import com.praylist.android.ui.components.ErrorRow
import com.praylist.android.ui.friends.Avatar
import com.praylist.android.ui.friends.PersonName
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 차단 목록 상태.
 *
 * @property users 차단한 사람들. 로딩 전 null.
 * @property loadFailed 읽기 실패.
 */
data class BlockedUsersUiState(val users: List<BlockedUser>? = null, val loadFailed: Boolean = false)

/**
 * 차단 목록 ViewModel.
 *
 * @param api 차단 API.
 */
@HiltViewModel
class BlockedUsersViewModel
@Inject
constructor(private val api: SafetyApi) : ViewModel() {
    private val _uiState = MutableStateFlow(BlockedUsersUiState())

    /** 화면 상태. */
    val uiState: StateFlow<BlockedUsersUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    /** 다시 읽는다. */
    fun refresh() {
        viewModelScope.launch {
            val ok = runServerCall("차단 목록") { _uiState.update { it.copy(users = api.blocks()) } }
            _uiState.update { it.copy(loadFailed = !ok) }
        }
    }

    /** @param userId 차단 해제. */
    fun unblock(userId: String) {
        viewModelScope.launch {
            if (runServerCall("차단 해제") { api.unblock(userId) }) {
                _uiState.update { it.copy(users = it.users?.filterNot { b -> b.user.id == userId }) }
            }
        }
    }
}

/**
 * 진입점.
 *
 * @param onBack 뒤로.
 * @param viewModel Hilt.
 */
@Composable
fun BlockedUsersRoute(onBack: () -> Unit, viewModel: BlockedUsersViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
            Text(stringResource(R.string.blocked_title), style = MaterialTheme.typography.titleMedium)
        }
        val users = uiState.users
        when {
            users == null && uiState.loadFailed -> Column(modifier = Modifier.padding(20.dp)) { ErrorRow(onRetry = viewModel::refresh) }
            users != null && users.isEmpty() -> EmptyState(
                stringResource(R.string.blocked_empty_title),
                stringResource(R.string.blocked_empty_body),
            )
            users != null ->
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(users, key = { it.user.id }) { blocked ->
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Avatar(blocked.user)
                                PersonName(blocked.user, modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.unblock(blocked.user.id) }) { Text(stringResource(R.string.unblock)) }
                            }
                        }
                    }
                }
        }
    }
}
