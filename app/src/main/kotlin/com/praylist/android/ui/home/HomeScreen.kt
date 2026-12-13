/*
 * 파일 목적: 홈 · 오늘의 기도 화면(기획서 화면 S2). 날짜, 오늘 진행률, 개인/중보 필터, 기도제목 카드 목록.
 *
 * 구성 원칙:
 *  - [HomeRoute]가 ViewModel 을 연결하고 [HomeScreen]은 상태만 받아 그린다(@Preview 가능).
 *  - 카드의 체크 동그라미는 즉시 반응한다(낙관적 반영). 실패하면 스낵바로 알린다.
 */
package com.praylist.android.ui.home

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.praylist.android.core.date.PrayerDays
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.data.prayer.PrayerStatus
import com.praylist.android.data.prayer.PrayerVisibility
import com.praylist.android.ui.components.EmptyState
import com.praylist.android.ui.components.ErrorRow
import com.praylist.android.ui.components.PrayerCard
import com.praylist.android.ui.notifications.NotificationBadgeViewModel
import com.praylist.android.ui.theme.PraylistTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * ViewModel 과 연결된 홈 화면.
 *
 * @param onPrayerClick 카드를 눌렀을 때(상세로).
 * @param onNotificationsClick 🔔 을 눌렀을 때(알림 화면으로).
 * @param viewModel Hilt 가 만든 [HomeViewModel].
 * @param badgeViewModel 안 읽은 알림 수.
 */
@Composable
fun HomeRoute(
    onPrayerClick: (String) -> Unit,
    onNotificationsClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
    badgeViewModel: NotificationBadgeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val unreadCount by badgeViewModel.unreadCount.collectAsStateWithLifecycle()
    // 홈이 다시 보일 때마다(상세에서 돌아올 때 포함) 배지를 새로 읽는다.
    LaunchedEffect(Unit) { badgeViewModel.refresh() }
    val snackbar = remember { SnackbarHostState() }
    val checkFailedText = stringResource(R.string.check_failed)
    LaunchedEffect(uiState.checkFailed) {
        if (uiState.checkFailed) {
            snackbar.showSnackbar(checkFailedText)
            viewModel.consumeCheckFailed()
        }
    }
    HomeScreen(
        uiState = uiState,
        today = LocalDate.now(),
        onFilterChange = viewModel::setFilter,
        onCheck = viewModel::setChecked,
        onPrayerClick = onPrayerClick,
        onRetry = viewModel::refresh,
        snackbar = snackbar,
        unreadCount = unreadCount,
        onNotificationsClick = onNotificationsClick,
    )
}

/**
 * 홈 화면 본체.
 *
 * @param uiState 상태.
 * @param today 오늘 날짜(D+n 계산·헤더 날짜).
 * @param onFilterChange 필터 변경.
 * @param onCheck 체크 토글(기도제목 id, 새 값).
 * @param onPrayerClick 카드 탭.
 * @param onRetry 다시 시도.
 * @param snackbar 스낵바 상태. 미리보기에서는 기본값.
 * @param unreadCount 안 읽은 알림 수(🔔 배지).
 * @param onNotificationsClick 🔔 탭.
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    today: LocalDate,
    onFilterChange: (HomeFilter) -> Unit,
    onCheck: (String, Boolean) -> Unit,
    onPrayerClick: (String) -> Unit,
    onRetry: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    unreadCount: Long = 0,
    onNotificationsClick: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { HomeHeader(uiState, today, unreadCount, onNotificationsClick) }
            item { FilterRow(uiState.filter, onFilterChange) }
            if (uiState.loadFailed && uiState.prayers == null) item { ErrorRow(onRetry = onRetry) }
            when {
                uiState.prayers == null && !uiState.loadFailed -> item { LoadingRow() }
                uiState.prayers != null && uiState.prayers.isEmpty() ->
                    item { EmptyState(stringResource(R.string.home_empty_title), stringResource(R.string.home_empty_body)) }
                else ->
                    items(uiState.prayers.orEmpty(), key = { it.id }) { prayer ->
                        PrayerCard(
                            title = prayer.title,
                            meta = stringResource(
                                R.string.prayer_meta_praying,
                                PrayerDays.label(Instant.parse(prayer.createdAt), today, ZoneId.systemDefault()),
                            ),
                            category = prayer.category,
                            pinned = prayer.isPinned,
                            highlighted = prayer.isPinned,
                            checked = prayer.checkedToday,
                            onCheck = { onCheck(prayer.id, it) },
                            onClick = { onPrayerClick(prayer.id) },
                        )
                    }
            }
        }
        SnackbarHost(hostState = snackbar)
    }
}

/** 날짜 · 제목 · 🔔(안 읽은 수 배지) · 오늘 진행률(막대). */
@Composable
private fun HomeHeader(uiState: HomeUiState, today: LocalDate, unreadCount: Long, onNotificationsClick: () -> Unit) {
    Column(modifier = Modifier.padding(bottom = 4.dp)) {
        Text(
            text = today.format(DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.home_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onNotificationsClick) {
                BadgedBox(badge = { if (unreadCount > 0) Badge { Text(unreadCount.coerceAtMost(MAX_BADGE).toString()) } }) {
                    Icon(Icons.Filled.Notifications, contentDescription = stringResource(R.string.home_notifications))
                }
            }
        }
        val progressText =
            when {
                uiState.totalCount == 0 -> stringResource(R.string.home_progress_empty)
                uiState.checkedCount == uiState.totalCount -> stringResource(R.string.home_progress_all_done)
                else -> stringResource(R.string.home_progress, uiState.totalCount, uiState.checkedCount)
            }
        Text(text = progressText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { if (uiState.totalCount == 0) 0f else uiState.checkedCount.toFloat() / uiState.totalCount },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

/** 전체 / 개인 / 중보 세그먼트. */
@Composable
private fun FilterRow(filter: HomeFilter, onFilterChange: (HomeFilter) -> Unit) {
    val options = listOf(
        HomeFilter.ALL to R.string.filter_all,
        HomeFilter.PERSONAL to R.string.filter_personal,
        HomeFilter.INTERCESSION to R.string.filter_intercession,
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, labelRes) ->
            SegmentedButton(
                selected = filter == value,
                onClick = { onFilterChange(value) },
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

/** 첫 로딩 표시. */
@Composable
private fun LoadingRow() {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

/** 기도제목 5개가 있는 홈 미리보기. */
@Preview(showBackground = true, showSystemUi = true, locale = "ko")
@Composable
private fun HomeScreenPreview() {
    val sample =
        listOf(
            samplePrayer("1", "정처기 최종 합격", PrayerCategory.PERSONAL, pinned = true, checked = true, daysAgo = 41),
            samplePrayer("2", "첫 앱 출시까지 꾸준함 주시길", PrayerCategory.PERSONAL, checked = true, daysAgo = 3),
            samplePrayer("3", "엄마 무릎 수술 회복", PrayerCategory.INTERCESSION, daysAgo = 12),
            samplePrayer("4", "매일 아침 큐티 습관", PrayerCategory.PERSONAL, daysAgo = 21),
        )
    PraylistTheme {
        HomeScreen(
            uiState = HomeUiState(prayers = sample, totalCount = 4, checkedCount = 2),
            today = LocalDate.of(2026, 12, 14),
            onFilterChange = {},
            onCheck = { _, _ -> },
            onPrayerClick = {},
            onRetry = {},
        )
    }
}

/** 미리보기·샘플 데이터의 기준 "오늘". */
internal val PREVIEW_TODAY: LocalDate = LocalDate.of(2026, 12, 14)

/** 미리보기용 샘플 데이터. */
internal fun samplePrayer(
    id: String,
    title: String,
    category: PrayerCategory,
    pinned: Boolean = false,
    checked: Boolean = false,
    daysAgo: Long = 0,
    status: PrayerStatus = PrayerStatus.PRAYING,
    answerNote: String? = null,
): Prayer {
    val created = PREVIEW_TODAY.minusDays(daysAgo).atStartOfDay(ZoneId.of("Asia/Seoul")).toInstant().toString()
    return Prayer(
        id = id,
        title = title,
        content = null,
        category = category,
        visibility = PrayerVisibility.PRIVATE,
        isPinned = pinned,
        status = status,
        answeredAt = if (status == PrayerStatus.ANSWERED) "2026-12-14T00:00:00Z" else null,
        answerNote = answerNote,
        createdAt = created,
        updatedAt = created,
        checkedToday = checked,
        weekCheckCount = if (checked) 4 else 1,
        totalCheckCount = daysAgo.toInt(),
    )
}

/** 배지에 보여 줄 최대 숫자. 50개까지만 받으므로 그 이상은 의미가 없다. */
private const val MAX_BADGE = 50L
