/*
 * 파일 목적: 친구 탭 화면(기획서 S6). 위에서부터 제목 → @아이디 검색 → 받은·보낸 신청 → [피드 | 친구 목록].
 * 피드 카드의 "함께 기도하기" 가 플로우 B 의 핵심 동작이다.
 */
package com.praylist.android.ui.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.praylist.android.R
import com.praylist.android.data.friend.FeedItem
import com.praylist.android.data.friend.FriendRequestResponse
import com.praylist.android.data.friend.FriendResponse
import com.praylist.android.data.friend.Relation
import com.praylist.android.data.friend.UserSearchResponse
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.ui.components.CategoryTag
import com.praylist.android.ui.components.EmptyState
import com.praylist.android.ui.components.ErrorRow
import com.praylist.android.ui.home.samplePrayer
import com.praylist.android.ui.theme.GreenDeep
import com.praylist.android.ui.theme.Mint
import com.praylist.android.ui.theme.Peach
import com.praylist.android.ui.theme.PeachDeep
import com.praylist.android.ui.theme.PraylistTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 친구 탭 진입점. ViewModel 을 붙이고 스낵바 문구를 처리한다.
 *
 * @param onPrayerClick 피드 카드 탭 → 친구 기도제목 상세.
 * @param viewModel Hilt 가 넣어 준다.
 */
@Composable
fun FriendsRoute(onPrayerClick: (FeedItem) -> Unit, viewModel: FriendsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // 탭에 들어올 때마다(다른 탭·상세에서 돌아올 때 포함) 서버에서 다시 읽는다. 상대가 그사이 신청을 수락했거나
    // 새 기도제목을 올렸을 수 있는데, ViewModel 은 탭을 오가도 살아 있어 init 만으로는 갱신되지 않는다(에뮬레이터 테스트에서 발견).
    LaunchedEffect(Unit) { viewModel.refresh() }
    val snackbar = remember { SnackbarHostState() }
    uiState.message?.let { messageRes ->
        val text = stringResource(messageRes)
        LaunchedEffect(messageRes) {
            snackbar.showSnackbar(text)
            viewModel.consumeMessage()
        }
    }
    FriendsScreen(
        uiState = uiState,
        actions =
        FriendsActions(
            onQueryChange = viewModel::setQuery,
            onSearch = viewModel::search,
            onRequest = viewModel::requestFriend,
            onAccept = viewModel::accept,
            onDecline = viewModel::decline,
            onUnfriend = viewModel::unfriend,
            onCoPray = viewModel::coPray,
            onTabChange = viewModel::selectTab,
            onPrayerClick = onPrayerClick,
            onRetry = viewModel::refresh,
        ),
        snackbar = snackbar,
    )
}

/**
 * 화면이 부를 수 있는 동작 묶음. 파라미터 10개를 한 덩어리로 넘겨 함수 서명을 짧게 유지한다.
 *
 * @property onQueryChange 검색창 입력.
 * @property onSearch 검색 실행.
 * @property onRequest 친구 신청(아이디).
 * @property onAccept 신청 수락(신청 ID).
 * @property onDecline 신청 거절·취소(신청 ID).
 * @property onUnfriend 친구 끊기(사용자 ID).
 * @property onCoPray 함께 기도하기(기도제목 ID).
 * @property onTabChange 하위 탭 변경.
 * @property onPrayerClick 피드 카드 탭.
 * @property onRetry 로딩 재시도.
 */
data class FriendsActions(
    val onQueryChange: (String) -> Unit = {},
    val onSearch: () -> Unit = {},
    val onRequest: (String) -> Unit = {},
    val onAccept: (String) -> Unit = {},
    val onDecline: (String) -> Unit = {},
    val onUnfriend: (String) -> Unit = {},
    val onCoPray: (String) -> Unit = {},
    val onTabChange: (FriendsTab) -> Unit = {},
    val onPrayerClick: (FeedItem) -> Unit = {},
    val onRetry: () -> Unit = {},
)

/**
 * 친구 탭 본문(상태만 받는 순수 화면).
 *
 * @param uiState 상태.
 * @param actions 동작.
 * @param snackbar 스낵바.
 */
@Composable
fun FriendsScreen(uiState: FriendsUiState, actions: FriendsActions, snackbar: SnackbarHostState = remember { SnackbarHostState() }) {
    val requests = uiState.requests.orEmpty()
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(text = stringResource(R.string.friends_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = stringResource(R.string.friends_subtitle, uiState.friends?.size ?: 0),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { SearchSection(uiState.search, actions) }
            if (requests.any { it.incoming }) {
                item { SectionLabel(stringResource(R.string.requests_incoming_title)) }
                items(requests.filter { it.incoming }, key = { "in-" + it.id }) { RequestRow(it, actions) }
            }
            if (requests.any { !it.incoming }) {
                item { SectionLabel(stringResource(R.string.requests_outgoing_title)) }
                items(requests.filter { !it.incoming }, key = { "out-" + it.id }) { RequestRow(it, actions) }
            }
            item { TabRow(uiState.tab, actions.onTabChange) }
            if (uiState.loadFailed && uiState.feed == null) item { ErrorRow(onRetry = actions.onRetry) }
            when (uiState.tab) {
                FriendsTab.FEED -> feedItems(uiState, actions)
                FriendsTab.LIST -> friendItems(uiState, actions)
            }
        }
        SnackbarHost(hostState = snackbar)
    }
}

/** 피드 탭 내용(로딩 / 비어 있음 / 카드들). LazyListScope 확장이라 item 들을 직접 추가한다. */
private fun androidx.compose.foundation.lazy.LazyListScope.feedItems(uiState: FriendsUiState, actions: FriendsActions) {
    val feed = uiState.feed
    when {
        feed == null && !uiState.loadFailed -> item { LoadingRow() }
        feed != null && feed.isEmpty() ->
            item { EmptyState(stringResource(R.string.feed_empty_title), stringResource(R.string.feed_empty_body)) }
        else ->
            items(feed.orEmpty(), key = { it.prayer.id }) { item ->
                FeedCard(item = item, onClick = { actions.onPrayerClick(item) }, onCoPray = { actions.onCoPray(item.prayer.id) })
            }
    }
}

/** 친구 목록 탭 내용. */
private fun androidx.compose.foundation.lazy.LazyListScope.friendItems(uiState: FriendsUiState, actions: FriendsActions) {
    val friends = uiState.friends
    when {
        friends == null && !uiState.loadFailed -> item { LoadingRow() }
        friends != null && friends.isEmpty() ->
            item { EmptyState(stringResource(R.string.friends_empty_title), stringResource(R.string.friends_empty_body)) }
        else -> items(friends.orEmpty(), key = { it.user.id }) { FriendRow(it, onUnfriend = { actions.onUnfriend(it.user.id) }) }
    }
}

/** @아이디 입력 + 찾기 버튼 + 결과 카드. */
@Composable
private fun SearchSection(state: SearchState, actions: FriendsActions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = actions.onQueryChange,
                placeholder = { Text(stringResource(R.string.friends_search_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { actions.onSearch() }),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = actions.onSearch,
                enabled = state.query.isNotBlank() && !state.searching,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.height(56.dp),
            ) { Text(stringResource(R.string.friends_search_button)) }
        }
        if (state.notFound) {
            Text(
                stringResource(R.string.friends_search_not_found),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        state.result?.let { SearchResultCard(it, actions) }
    }
}

/** 찾은 사람 한 명 + 관계에 맞는 버튼. */
@Composable
private fun SearchResultCard(result: UserSearchResponse, actions: FriendsActions) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Avatar(result.user)
            PersonName(result.user, modifier = Modifier.weight(1f))
            when (result.relation) {
                Relation.NONE -> SmallButton(stringResource(R.string.relation_request)) { actions.onRequest(result.user.handle) }
                Relation.INCOMING -> SmallButton(stringResource(R.string.relation_accept)) { actions.onAccept(result.requestId.orEmpty()) }
                Relation.OUTGOING -> {
                    Text(stringResource(R.string.relation_requested), style = MaterialTheme.typography.labelSmall, color = PeachDeep)
                    TextButton(onClick = {
                        actions.onDecline(result.requestId.orEmpty())
                    }) { Text(stringResource(R.string.request_cancel)) }
                }
                Relation.FRIENDS -> Text(
                    stringResource(R.string.relation_friends),
                    style = MaterialTheme.typography.labelLarge,
                    color = GreenDeep,
                )
                Relation.SELF -> Text(
                    stringResource(R.string.relation_self),
                    style = MaterialTheme.typography.labelLarge,
                    color = GreenDeep,
                )
                Relation.BLOCKED -> Text(
                    stringResource(R.string.relation_blocked),
                    style = MaterialTheme.typography.labelLarge,
                    color = PeachDeep,
                )
            }
        }
    }
}

/** 받은 신청(수락·거절) 또는 보낸 신청(취소) 한 줄. */
@Composable
private fun RequestRow(request: FriendRequestResponse, actions: FriendsActions) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (request.incoming) Mint else MaterialTheme.colorScheme.surface,
        border = cardBorder(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Avatar(request.user)
            Column(modifier = Modifier.weight(1f)) {
                Text(request.user.displayName, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(
                        if (request.incoming) R.string.request_incoming_meta else R.string.request_outgoing_meta,
                        request.user.handle,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (request.incoming) {
                TextButton(onClick = { actions.onDecline(request.id) }) { Text(stringResource(R.string.request_decline)) }
                SmallButton(stringResource(R.string.relation_accept)) { actions.onAccept(request.id) }
            } else {
                TextButton(onClick = { actions.onDecline(request.id) }) { Text(stringResource(R.string.request_cancel)) }
            }
        }
    }
}

/** 피드 카드: 주인 · 분류 · 제목 · 함께 기도 수 · [함께 기도하기]. */
@Composable
private fun FeedCard(item: FeedItem, onClick: () -> Unit, onCoPray: () -> Unit) {
    val prayer = item.prayer
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Avatar(item.owner, size = 24)
                Text(
                    stringResource(R.string.feed_owner, item.owner.displayName, item.owner.handle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                CategoryTag(prayer.category)
            }
            Text(prayer.title, style = MaterialTheme.typography.titleMedium)
            prayer.content?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (prayer.coPrayerCount > 0) {
                    Text(
                        "🙏 " + stringResource(R.string.co_prayer_count, prayer.coPrayerCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachDeep,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                CoPrayButton(coPraying = item.coPraying, onCoPray = onCoPray)
            }
        }
    }
}

/**
 * "함께 기도하기" 버튼. 이미 함께 기도 중이면 눌리지 않는 표시로 바뀐다.
 *
 * @param coPraying 이미 내 리스트에 있는지.
 * @param onCoPray 누름.
 */
@Composable
fun CoPrayButton(coPraying: Boolean, onCoPray: () -> Unit) {
    if (coPraying) {
        Text(stringResource(R.string.co_praying_label), style = MaterialTheme.typography.labelLarge, color = GreenDeep)
    } else {
        Button(
            onClick = onCoPray,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = Peach, contentColor = MaterialTheme.colorScheme.surface),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        ) { Text("🙏 " + stringResource(R.string.co_pray_button), style = MaterialTheme.typography.labelLarge) }
    }
}

/** 친구 한 명 + 친구 끊기(확인 창). */
@Composable
private fun FriendRow(friend: FriendResponse, onUnfriend: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Avatar(friend.user)
            Column(modifier = Modifier.weight(1f)) {
                PersonName(friend.user)
                Text(
                    stringResource(
                        R.string.friend_since,
                        Instant.parse(
                            friend.since,
                        ).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("yyyy. M. d")),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { confirm = true }) {
                Text(stringResource(R.string.unfriend_menu), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.unfriend_confirm_title)) },
            text = { Text(stringResource(R.string.unfriend_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    onUnfriend()
                }) { Text(stringResource(R.string.unfriend_menu), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** 피드 / 친구 목록 세그먼트. */
@Composable
private fun TabRow(tab: FriendsTab, onTabChange: (FriendsTab) -> Unit) {
    val options = listOf(FriendsTab.FEED to R.string.friends_tab_feed, FriendsTab.LIST to R.string.friends_tab_list)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, labelRes) ->
            SegmentedButton(
                selected = tab == value,
                onClick = { onTabChange(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                colors =
                SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.surface,
                    activeContentColor = MaterialTheme.colorScheme.onSurface,
                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) { Text(stringResource(labelRes)) }
        }
    }
}

@Preview(showBackground = true, locale = "ko")
@Composable
private fun FriendsScreenPreview() {
    val jihye = UserSummary("u2", "jihye", "지혜")
    val minsu = UserSummary("u3", "minsu", "민수")
    PraylistTheme {
        FriendsScreen(
            uiState =
            FriendsUiState(
                feed =
                listOf(
                    FeedItem(
                        samplePrayer("p1", "아버지 수술 회복", PrayerCategory.INTERCESSION).copy(coPrayerCount = 2),
                        jihye,
                        coPraying = false,
                    ),
                    FeedItem(samplePrayer("p2", "새 직장 적응", PrayerCategory.PERSONAL), minsu, coPraying = true),
                ),
                friends = listOf(FriendResponse(jihye, "2026-12-01T00:00:00Z"), FriendResponse(minsu, "2026-11-20T00:00:00Z")),
                requests = listOf(
                    FriendRequestResponse("r1", UserSummary("u4", "hana", "하나"), incoming = true, createdAt = "2026-12-13T00:00:00Z"),
                ),
                search = SearchState(query = "jihye", result = UserSearchResponse(jihye, Relation.FRIENDS)),
            ),
            actions = FriendsActions(),
        )
    }
}
