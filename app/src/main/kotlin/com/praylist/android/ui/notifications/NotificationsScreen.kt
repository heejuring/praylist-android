/*
 * 파일 목적: 알림 화면(기획서 S10). 홈의 🔔 에서 들어온다. 열면 모두 읽음 처리되고, 항목을 탭하면 관련 화면으로 간다.
 */
package com.praylist.android.ui.notifications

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.praylist.android.R
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.notification.NotificationItem
import com.praylist.android.data.notification.NotificationKind
import com.praylist.android.data.notification.NotificationRepository
import com.praylist.android.ui.common.runServerCall
import com.praylist.android.ui.components.EmptyState
import com.praylist.android.ui.components.ErrorRow
import com.praylist.android.ui.theme.Mint
import com.praylist.android.ui.theme.PraylistTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 알림 화면 상태.
 *
 * @property items 알림들. 로딩 전 null.
 * @property loadFailed 읽기 실패.
 */
data class NotificationsUiState(val items: List<NotificationItem>? = null, val loadFailed: Boolean = false)

/**
 * 알림 화면 ViewModel. 열리면 서버에서 읽고 바로 모두 읽음 처리한다.
 *
 * @param repository 알림 저장소.
 */
@HiltViewModel
class NotificationsViewModel
@Inject
constructor(private val repository: NotificationRepository) : ViewModel() {
    private val loadFailed = MutableStateFlow(false)

    /** 화면 상태. */
    val uiState: StateFlow<NotificationsUiState> =
        combine(repository.list, loadFailed) { list, failed -> NotificationsUiState(list?.items, failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), NotificationsUiState())

    init {
        refresh()
    }

    /** 다시 읽고 읽음 처리. */
    fun refresh() {
        viewModelScope.launch {
            val ok = runServerCall("알림 목록") { repository.refresh() }
            loadFailed.value = !ok
            if (ok && (repository.list.value?.unreadCount ?: 0) > 0) runServerCall("알림 읽음") { repository.markAllRead() }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/**
 * 알림 항목을 탭했을 때 갈 곳. 화면이 아니라 NavHost(PraylistApp)가 해석한다.
 *
 * @param item 탭한 알림.
 */
typealias OnNotificationClick = (item: NotificationItem) -> Unit

/**
 * 진입점.
 *
 * @param onBack 뒤로.
 * @param onItemClick 항목 탭.
 * @param viewModel Hilt.
 */
@Composable
fun NotificationsRoute(onBack: () -> Unit, onItemClick: OnNotificationClick, viewModel: NotificationsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    NotificationsScreen(uiState = uiState, onBack = onBack, onItemClick = onItemClick, onRetry = viewModel::refresh)
}

/**
 * 순수 화면.
 *
 * @param uiState 상태.
 * @param onBack 뒤로.
 * @param onItemClick 항목 탭.
 * @param onRetry 재시도.
 */
@Composable
fun NotificationsScreen(uiState: NotificationsUiState, onBack: () -> Unit, onItemClick: OnNotificationClick, onRetry: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
            Text(stringResource(R.string.notifications_title), style = MaterialTheme.typography.titleMedium)
        }
        val items = uiState.items
        when {
            items == null && uiState.loadFailed -> Column(modifier = Modifier.padding(20.dp)) { ErrorRow(onRetry = onRetry) }
            items != null && items.isEmpty() ->
                EmptyState(stringResource(R.string.notifications_empty_title), stringResource(R.string.notifications_empty_body))
            items != null ->
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items, key = { it.id }) { item -> NotificationRow(item, onClick = { onItemClick(item) }) }
                }
        }
    }
}

/** 알림 한 줄. 안 읽은 것은 민트 배경. */
@Composable
private fun NotificationRow(item: NotificationItem, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (item.read) MaterialTheme.colorScheme.surface else Mint,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(iconFor(item.kind), style = MaterialTheme.typography.titleLarge)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.body, style = MaterialTheme.typography.bodyMedium)
                Text(
                    Instant.parse(item.createdAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M월 d일 HH:mm")),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun iconFor(kind: NotificationKind): String = when (kind) {
    NotificationKind.PRAYED -> "🙏"
    NotificationKind.CO_PRAY -> "🤝"
    NotificationKind.ANSWERED -> "✨"
    NotificationKind.COMMENT -> "💬"
    NotificationKind.FRIEND_REQUEST, NotificationKind.FRIEND_ACCEPTED -> "🤝"
}

@Preview(showBackground = true, locale = "ko")
@Composable
private fun NotificationsPreview() {
    val jihye = UserSummary("u2", "jihye", "지혜")
    PraylistTheme {
        NotificationsScreen(
            uiState =
            NotificationsUiState(
                listOf(
                    NotificationItem(
                        "n1",
                        NotificationKind.PRAYED,
                        jihye,
                        "p1",
                        "지혜님이 「아버지 수술 회복」을 함께 기도했어요 🙏",
                        false,
                        "2026-12-14T03:00:00Z",
                    ),
                    NotificationItem(
                        "n2",
                        NotificationKind.FRIEND_ACCEPTED,
                        jihye,
                        null,
                        "지혜님이 친구 신청을 수락했어요 🎉",
                        true,
                        "2026-12-13T10:00:00Z",
                    ),
                ),
            ),
            onBack = {},
            onItemClick = {},
            onRetry = {},
        )
    }
}
