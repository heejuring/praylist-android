/*
 * 파일 목적: 응답 보관함(기획서 화면 S8). 응답받은 기도가 버터 톤 카드로 쌓인다 — "하나님의 일하심을 한눈에".
 * 각 카드: "N일 만에 응답 ✨"(같은 날이면 "당일 응답 ✨"), 제목, 응답 기록 인용, 기도 시작일 → 응답일.
 */
package com.praylist.android.ui.answered

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.praylist.android.R
import com.praylist.android.core.date.PrayerDays
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.data.prayer.PrayerStatus
import com.praylist.android.ui.common.runServerCall
import com.praylist.android.ui.components.AnsweredTag
import com.praylist.android.ui.components.EmptyState
import com.praylist.android.ui.components.ErrorRow
import com.praylist.android.ui.components.Tag
import com.praylist.android.ui.home.samplePrayer
import com.praylist.android.ui.theme.ButterDeep
import com.praylist.android.ui.theme.ButterSoft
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
 * 보관함 상태.
 *
 * @property prayers 응답받은 목록(최신 응답 순). 읽기 전이면 null.
 * @property loadFailed 읽기 실패.
 */
data class AnsweredUiState(val prayers: List<Prayer>? = null, val loadFailed: Boolean = false)

/**
 * 보관함 ViewModel. 목록은 저장소 캐시를 구독하고, 들어올 때 서버에서 한 번 새로 읽는다.
 *
 * @param repository 기도제목 저장소.
 */
@HiltViewModel
class AnsweredViewModel
@Inject
constructor(private val repository: PrayerRepository) : ViewModel() {
    private val loadFailed = MutableStateFlow(false)

    /** 화면이 구독하는 상태. 응답 처리 시각이 최근인 것부터. */
    val uiState: StateFlow<AnsweredUiState> =
        combine(repository.answered, loadFailed) { list, failed ->
            AnsweredUiState(prayers = list?.sortedByDescending { it.answeredAt.orEmpty() }, loadFailed = failed)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AnsweredUiState())

    init {
        refresh()
    }

    /** 서버에서 다시 읽는다. */
    fun refresh() {
        viewModelScope.launch { loadFailed.value = !runServerCall("응답 보관함") { repository.refresh() } }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/**
 * ViewModel 과 연결된 보관함.
 *
 * @param onPrayerClick 카드 탭(상세로).
 * @param viewModel Hilt 가 만든 [AnsweredViewModel].
 */
@Composable
fun AnsweredRoute(onPrayerClick: (String) -> Unit, viewModel: AnsweredViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AnsweredScreen(uiState = uiState, onPrayerClick = onPrayerClick, onRetry = viewModel::refresh)
}

/**
 * 보관함 본체.
 *
 * @param uiState 상태.
 * @param onPrayerClick 카드 탭.
 * @param onRetry 다시 시도.
 */
@Composable
fun AnsweredScreen(uiState: AnsweredUiState, onPrayerClick: (String) -> Unit, onRetry: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val dateFormat = DateTimeFormatter.ofPattern("yyyy. MM. dd")
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                Text(stringResource(R.string.answered_title), style = MaterialTheme.typography.headlineSmall)
                val count = uiState.prayers?.size ?: 0
                Text(
                    if (count == 0) stringResource(R.string.answered_subtitle_empty) else stringResource(R.string.answered_subtitle, count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (uiState.loadFailed && uiState.prayers == null) item { ErrorRow(onRetry = onRetry) }
        if (uiState.prayers?.isEmpty() == true) {
            item { EmptyState(stringResource(R.string.answered_empty_title), stringResource(R.string.answered_empty_body)) }
        }
        items(uiState.prayers.orEmpty(), key = { it.id }) { prayer ->
            val created = Instant.parse(prayer.createdAt)
            val answeredAt = prayer.answeredAt?.let(Instant::parse) ?: created
            Surface(
                onClick = { onPrayerClick(prayer.id) },
                shape = MaterialTheme.shapes.large,
                color = ButterSoft,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    val days = PrayerDays.daysUntilAnswered(created, answeredAt, zone)
                    Tag(
                        if (days == 0L) stringResource(R.string.answered_same_day) else stringResource(R.string.answered_in_days, days),
                        ButterSoft,
                        ButterDeep,
                    )
                    Text(prayer.title, style = MaterialTheme.typography.titleMedium)
                    prayer.answerNote?.takeIf { it.isNotBlank() }?.let {
                        Text("“$it”", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        stringResource(
                            R.string.answered_period,
                            created.atZone(zone).toLocalDate().format(dateFormat),
                            answeredAt.atZone(zone).toLocalDate().format(dateFormat),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (prayer.status != PrayerStatus.ANSWERED) AnsweredTag() // 방어: 상태가 어긋난 데이터도 보이게
                }
            }
        }
    }
}

/** 응답 3개가 있는 보관함 미리보기. */
@Preview(showBackground = true, showSystemUi = true, locale = "ko")
@Composable
private fun AnsweredPreview() {
    PraylistTheme {
        AnsweredScreen(
            uiState =
            AnsweredUiState(
                prayers =
                listOf(
                    samplePrayer(
                        "1",
                        "정처기 필기 합격",
                        PrayerCategory.PERSONAL,
                        daysAgo = 28,
                        status = PrayerStatus.ANSWERED,
                        answerNote = "한 번에 합격했다!",
                    ),
                    samplePrayer("2", "동생 군생활 적응", PrayerCategory.INTERCESSION, daysAgo = 60, status = PrayerStatus.ANSWERED),
                ),
            ),
            onPrayerClick = {},
            onRetry = {},
        )
    }
}
