/*
 * 파일 목적: 친구 기도제목 상세 화면. 읽기 전용(제목·내용·사진·함께 기도 수) + 아래에 "함께 기도하기" 버튼.
 */
package com.praylist.android.ui.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.praylist.android.R
import com.praylist.android.core.date.PrayerDays
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.ui.components.CategoryTag
import com.praylist.android.ui.components.EmptyState
import com.praylist.android.ui.components.ErrorRow
import com.praylist.android.ui.components.MediaItemUi
import com.praylist.android.ui.components.MediaRow
import com.praylist.android.ui.components.MediaViewerDialog
import com.praylist.android.ui.home.PREVIEW_TODAY
import com.praylist.android.ui.home.samplePrayer
import com.praylist.android.ui.prayer.toUi
import com.praylist.android.ui.theme.GreenDeep
import com.praylist.android.ui.theme.Peach
import com.praylist.android.ui.theme.PeachDeep
import com.praylist.android.ui.theme.PraylistTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 진입점.
 *
 * @param onBack 뒤로.
 * @param viewModel Hilt.
 */
@Composable
fun FriendPrayerRoute(onBack: () -> Unit, viewModel: FriendPrayerViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    uiState.message?.let { messageRes ->
        val text = stringResource(messageRes)
        LaunchedEffect(messageRes) {
            snackbar.showSnackbar(text)
            viewModel.consumeMessage()
        }
    }
    FriendPrayerScreen(
        uiState = uiState,
        today = LocalDate.now(),
        onBack = onBack,
        onCoPray = viewModel::coPray,
        onRetry = viewModel::load,
        snackbar = snackbar,
    )
}

/**
 * 순수 화면.
 *
 * @param uiState 상태.
 * @param today 오늘(D+n 계산).
 * @param onBack 뒤로.
 * @param onCoPray 함께 기도하기.
 * @param onRetry 다시 읽기.
 * @param snackbar 스낵바.
 */
@Composable
fun FriendPrayerScreen(
    uiState: FriendPrayerUiState,
    today: LocalDate,
    onBack: () -> Unit,
    onCoPray: () -> Unit,
    onRetry: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
            Text(stringResource(R.string.friend_prayer_title), style = MaterialTheme.typography.titleMedium)
        }
        val prayer = uiState.prayer
        when {
            prayer != null -> FriendPrayerBody(prayer, uiState, today, onCoPray, modifier = Modifier.weight(1f))
            uiState.notFound ->
                EmptyState(
                    stringResource(R.string.friend_prayer_title),
                    stringResource(R.string.friend_prayer_not_found),
                    modifier = Modifier.weight(1f),
                )
            uiState.loadFailed -> Column(modifier = Modifier.weight(1f).padding(20.dp)) { ErrorRow(onRetry = onRetry) }
            else -> Spacer(modifier = Modifier.weight(1f))
        }
        SnackbarHost(hostState = snackbar)
    }
}

/** 주인 · 분류 · 제목 · 기간 · 사진 · 내용 · 함께 기도 수 · 버튼. */
@Composable
private fun FriendPrayerBody(
    prayer: Prayer,
    uiState: FriendPrayerUiState,
    today: LocalDate,
    onCoPray: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = ZoneId.systemDefault()
    val owner = UserSummary("", uiState.ownerHandle, uiState.ownerDisplayName)
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Avatar(owner, size = 28)
            Text(
                stringResource(R.string.feed_owner, owner.displayName, owner.handle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            CategoryTag(prayer.category)
        }
        Text(prayer.title, style = MaterialTheme.typography.headlineSmall)
        Text(
            PrayerDays.label(Instant.parse(prayer.createdAt), today, zone),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (prayer.media.isNotEmpty()) {
            var viewing by remember { mutableStateOf<MediaItemUi?>(null) }
            MediaRow(items = prayer.media.map { it.toUi() }, onClick = { viewing = it })
            viewing?.let { MediaViewerDialog(item = it, onDismiss = { viewing = null }) }
        }
        prayer.content?.takeIf { it.isNotBlank() }?.let { content ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) { Text(content, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp)) }
        }
        if (prayer.coPrayerCount > 0) {
            Text(
                "🙏 " + stringResource(R.string.co_prayer_count, prayer.coPrayerCount),
                style = MaterialTheme.typography.bodySmall,
                color = PeachDeep,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (uiState.coPraying) {
            Text(
                stringResource(R.string.co_praying_label),
                style = MaterialTheme.typography.labelLarge,
                color = GreenDeep,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Button(
                onClick = onCoPray,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = Peach, contentColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("🙏 " + stringResource(R.string.co_pray_button), style = MaterialTheme.typography.labelLarge) }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Preview(showBackground = true, locale = "ko")
@Composable
private fun FriendPrayerPreview() {
    PraylistTheme {
        FriendPrayerScreen(
            uiState =
            FriendPrayerUiState(
                prayer = samplePrayer("p1", "아버지 수술 회복", PrayerCategory.INTERCESSION).copy(content = "다음 주 수술이에요", coPrayerCount = 3),
                ownerHandle = "jihye",
                ownerDisplayName = "지혜",
            ),
            today = PREVIEW_TODAY,
            onBack = {},
            onCoPray = {},
            onRetry = {},
        )
    }
}
