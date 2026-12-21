/*
 * 파일 목적: 친구 프로필 화면 — 아바타·이름·@아이디 아래에 그 친구의 공개 기도제목만 모아 보여 준다.
 *
 * 카드는 피드와 같은 [FeedCard] 라서 탭하면 친구 기도제목 상세로 가고, 함께 기도하기·취소·"오늘 기도했어요"도 여기서 바로 된다.
 * 누구의 기도제목인지는 머리글이 이미 말해 주므로 카드마다 붙는 주인 줄은 숨긴다.
 */
package com.praylist.android.ui.friends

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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.praylist.android.R
import com.praylist.android.data.friend.FeedItem
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.ui.components.EmptyState
import com.praylist.android.ui.components.ErrorRow
import com.praylist.android.ui.home.samplePrayer
import com.praylist.android.ui.theme.PraylistTheme

/**
 * 진입점.
 *
 * @param onBack 뒤로.
 * @param onPrayerClick 카드 탭 → 친구 기도제목 상세.
 * @param onProfileClick 함께 기도하는 사람 목록에서 다른 사람을 눌렀을 때(그 사람 프로필로).
 * @param viewModel Hilt.
 */
@Composable
fun FriendProfileRoute(
    onBack: () -> Unit,
    onPrayerClick: (FeedItem) -> Unit,
    onProfileClick: (UserSummary) -> Unit = {},
    viewModel: FriendProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val messageText = uiState.message?.let { stringResource(it) }
    LaunchedEffect(messageText) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }
    FriendProfileScreen(
        uiState = uiState,
        onBack = onBack,
        onPrayerClick = onPrayerClick,
        onCoPray = viewModel::coPray,
        onCancelCoPray = viewModel::cancelCoPray,
        onCheck = viewModel::setChecked,
        onRetry = viewModel::load,
        onProfileClick = onProfileClick,
        snackbar = snackbar,
    )
}

/**
 * 화면 본체.
 *
 * @param uiState 상태.
 * @param onBack 뒤로.
 * @param onPrayerClick 카드 탭.
 * @param onCoPray 함께 기도하기(원본 id).
 * @param onCancelCoPray 함께 기도 취소(원본 id).
 * @param onRetry 다시 읽기.
 * @param onCheck "오늘 기도했어요" 토글(기도제목 id, 새 값).
 * @param onProfileClick 함께 기도하는 사람 목록에서 다른 사람을 눌렀을 때(그 사람 프로필로).
 * @param snackbar 스낵바.
 */
@Composable
fun FriendProfileScreen(
    uiState: FriendProfileUiState,
    onBack: () -> Unit,
    onPrayerClick: (FeedItem) -> Unit,
    onCoPray: (String) -> Unit,
    onCancelCoPray: (String) -> Unit,
    onRetry: () -> Unit,
    onCheck: (String, Boolean) -> Unit = { _, _ -> },
    onProfileClick: (UserSummary) -> Unit = {},
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { ProfileHeader(uiState.user) }
            val prayers = uiState.prayers
            when {
                uiState.notFriend -> item { EmptyState(uiState.user.displayName, stringResource(R.string.profile_not_friend)) }
                uiState.loadFailed && prayers == null -> item { ErrorRow(onRetry = onRetry) }
                prayers == null -> item { LoadingRow() }
                prayers.isEmpty() ->
                    item { EmptyState(stringResource(R.string.profile_empty_title), stringResource(R.string.profile_empty_body)) }
                else ->
                    items(prayers, key = { it.prayer.id }) { item ->
                        FeedCard(
                            item = item,
                            onClick = { onPrayerClick(item) },
                            onCoPray = { onCoPray(item.prayer.id) },
                            onCancelCoPray = { onCancelCoPray(item.prayer.id) },
                            onCheck = { onCheck(item.prayer.id, it) },
                            onPersonClick = onProfileClick,
                            showOwner = false,
                        )
                    }
            }
        }
        SnackbarHost(hostState = snackbar)
    }
}

/** 큰 아바타 · 이름 · @아이디 · "공개 기도제목" 소제목. */
@Composable
private fun ProfileHeader(user: UserSummary) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(user, size = PROFILE_AVATAR_DP)
        Text(user.displayName, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 10.dp))
        Text("@" + user.handle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(R.string.profile_prayers_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
        )
    }
}

/** 프로필 상단 아바타 지름(dp). */
private const val PROFILE_AVATAR_DP = 72

@Preview(showBackground = true, showSystemUi = true, locale = "ko")
@Composable
private fun FriendProfilePreview() {
    val minsu = UserSummary("u2", "minsu", "민수")
    PraylistTheme {
        FriendProfileScreen(
            uiState =
            FriendProfileUiState(
                user = minsu,
                prayers =
                listOf(
                    FeedItem(samplePrayer("p1", "어머니 건강 회복", PrayerCategory.INTERCESSION, daysAgo = 5), minsu, coPraying = true),
                    FeedItem(samplePrayer("p2", "새 직장 적응", PrayerCategory.PERSONAL), minsu, coPraying = false),
                ),
            ),
            onBack = {},
            onPrayerClick = {},
            onCoPray = {},
            onCancelCoPray = {},
            onRetry = {},
        )
    }
}
