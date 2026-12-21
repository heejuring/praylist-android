/*
 * 파일 목적: 기도제목 상세 화면(기획서 화면 S4)과 응답 기록 바텀시트(S5).
 *
 * 구성: 분류 태그 · 제목 · 시작일/D+n · 내용 · 이번 주 기도 횟수 · (기도 중이면) 오늘 체크 + "응답받았어요" 버튼,
 * (응답받음이면) 응답 날짜와 기록. 더보기 메뉴: 편집 · 고정 · 삭제.
 * 함께 기도 중인 친구·댓글(기획서 S4 하단)은 Sprint 3~4 에서 추가된다.
 */
package com.praylist.android.ui.prayer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.praylist.android.R
import com.praylist.android.core.date.PrayerDays
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.data.prayer.PrayerStatus
import com.praylist.android.ui.comments.CommentsSection
import com.praylist.android.ui.components.AnsweredTag
import com.praylist.android.ui.components.CategoryTag
import com.praylist.android.ui.components.CheckCircle
import com.praylist.android.ui.components.MediaItemUi
import com.praylist.android.ui.components.MediaRow
import com.praylist.android.ui.components.MediaViewerDialog
import com.praylist.android.ui.friends.CoPrayerCount
import com.praylist.android.ui.home.owner
import com.praylist.android.ui.home.samplePrayer
import com.praylist.android.ui.theme.Butter
import com.praylist.android.ui.theme.ButterDeep
import com.praylist.android.ui.theme.ButterSoft
import com.praylist.android.ui.theme.GreenDeep
import com.praylist.android.ui.theme.PeachDeep
import com.praylist.android.ui.theme.PeachSoft
import com.praylist.android.ui.theme.PraylistTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * ViewModel 과 연결된 상세 화면.
 *
 * @param onBack 뒤로.
 * @param onEdit 편집 화면으로(기도제목 id).
 * @param onProfileClick 사본의 원본 주인을 눌렀을 때(친구 프로필로).
 * @param viewModel Hilt 가 만든 [PrayerDetailViewModel].
 */
@Composable
fun PrayerDetailRoute(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onProfileClick: (UserSummary) -> Unit = {},
    viewModel: PrayerDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(uiState.deleted, uiState.notFound) { if (uiState.deleted || uiState.notFound) onBack() }
    uiState.error?.let { errorRes ->
        val text = stringResource(errorRes)
        LaunchedEffect(errorRes) {
            snackbar.showSnackbar(text)
            viewModel.consumeError()
        }
    }
    PrayerDetailScreen(
        uiState = uiState,
        today = LocalDate.now(),
        onBack = onBack,
        onCheck = viewModel::setChecked,
        onEdit = { onEdit(viewModel.prayerIdForEdit()) },
        onTogglePin = viewModel::togglePin,
        onDelete = viewModel::delete,
        onAnswer = viewModel::answer,
        snackbar = snackbar,
        onProfileClick = onProfileClick,
        comments = { CommentsSection(onMessage = { res -> viewModel.showMessage(res) }) },
    )
}

/** 편집 화면으로 넘길 id. ViewModel 이 경로에서 꺼낸 값과 같다. */
private fun PrayerDetailViewModel.prayerIdForEdit(): String = uiState.value.prayer?.id.orEmpty()

/**
 * 상세 화면 본체.
 *
 * @param uiState 상태.
 * @param today 오늘(D+n 계산).
 * @param onBack 뒤로.
 * @param onCheck 오늘 체크 토글.
 * @param onEdit 편집.
 * @param onTogglePin 고정 토글.
 * @param onDelete 삭제 확정.
 * @param onAnswer 응답 처리(기록).
 * @param snackbar 스낵바.
 * @param onProfileClick 사본의 원본 주인을 눌렀을 때(친구 프로필로).
 * @param comments 댓글 영역(Route 가 넣는다. 미리보기는 비움).
 */
@Composable
fun PrayerDetailScreen(
    uiState: PrayerDetailUiState,
    today: LocalDate,
    onBack: () -> Unit,
    onCheck: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onAnswer: (String) -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    onProfileClick: (UserSummary) -> Unit = {},
    comments: @Composable () -> Unit = {},
) {
    var menuOpen by remember { mutableStateOf(false) }
    var deleteDialog by remember { mutableStateOf(false) }
    var answerSheet by rememberSaveable { mutableStateOf(false) }
    val prayer = uiState.prayer

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.prayer_menu))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.menu_edit)) }, onClick = {
                    menuOpen = false
                    onEdit()
                })
                if (prayer?.status == PrayerStatus.PRAYING) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (prayer.isPinned) R.string.menu_unpin else R.string.menu_pin)) },
                        onClick = {
                            menuOpen = false
                            onTogglePin()
                        },
                    )
                }
                DropdownMenuItem(text = { Text(stringResource(R.string.menu_delete)) }, onClick = {
                    menuOpen = false
                    deleteDialog = true
                })
            }
        }
        if (prayer != null) {
            PrayerBody(
                comments = comments,
                prayer = prayer,
                today = today,
                onCheck = onCheck,
                onAnswerClick = { answerSheet = true },
                onProfileClick = onProfileClick,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
        SnackbarHost(hostState = snackbar)
    }

    if (deleteDialog) {
        AlertDialog(
            onDismissRequest = { deleteDialog = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteDialog = false
                    onDelete()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleteDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (answerSheet && prayer != null) {
        AnswerSheet(
            days = PrayerDays.daysSince(Instant.parse(prayer.createdAt), today, ZoneId.systemDefault()),
            answering = uiState.answering,
            onDismiss = { answerSheet = false },
            onConfirm = { note ->
                answerSheet = false
                onAnswer(note)
            },
        )
    }
}

/** 제목·날짜·내용·통계·버튼 영역. */
@Composable
private fun PrayerBody(
    prayer: Prayer,
    today: LocalDate,
    onCheck: (Boolean) -> Unit,
    onAnswerClick: () -> Unit,
    onProfileClick: (UserSummary) -> Unit,
    modifier: Modifier = Modifier,
    comments: @Composable () -> Unit = {},
) {
    val zone = ZoneId.systemDefault()
    val created = Instant.parse(prayer.createdAt)
    val answered = prayer.status == PrayerStatus.ANSWERED
    val dateFormat = DateTimeFormatter.ofPattern("yyyy. MM. dd")
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (answered) AnsweredTag() else CategoryTag(prayer.category)
            if (prayer.isPinned) Text(stringResource(R.string.tag_pinned), style = MaterialTheme.typography.labelSmall, color = GreenDeep)
        }
        Text(text = prayer.title, style = MaterialTheme.typography.headlineSmall)
        Text(
            text =
            stringResource(
                R.string.detail_since,
                created.atZone(zone).toLocalDate().format(dateFormat),
                PrayerDays.label(created, today, zone),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (prayer.media.isNotEmpty()) {
            var viewing by remember { mutableStateOf<MediaItemUi?>(null) }
            Text(
                stringResource(R.string.detail_media_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MediaRow(items = prayer.media.map { it.toUi() }, onClick = { viewing = it })
            viewing?.let { MediaViewerDialog(item = it, onDismiss = { viewing = null }) }
        }
        prayer.content?.takeIf { it.isNotBlank() }?.let { content ->
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
                Text(text = content, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
            }
        }
        CoPrayInfo(prayer, onProfileClick)
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.detail_week_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.detail_week_count, prayer.weekCheckCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = GreenDeep,
                    )
                    Text(
                        stringResource(R.string.detail_total_count, prayer.totalCheckCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!answered) CheckCircle(checked = prayer.checkedToday, onToggle = onCheck)
            }
        }
        if (answered) {
            AnsweredBlock(prayer, zone, dateFormat)
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onAnswerClick,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = Butter, contentColor = ButterDeep),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(stringResource(R.string.detail_answer_button), style = MaterialTheme.typography.labelLarge) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        comments()
        Spacer(modifier = Modifier.height(24.dp))
    }
}

/**
 * "함께 기도하기" 연결 정보. 사본이면 원본 주인(과 원본이 응답받았는지), 내 원본이면 함께 기도하는 사람 수.
 * 둘 다 아니면 아무것도 그리지 않는다.
 */
@Composable
private fun CoPrayInfo(prayer: Prayer, onProfileClick: (UserSummary) -> Unit) {
    val source = prayer.source
    if (source == null && prayer.coPrayerCount == 0) return
    Surface(shape = MaterialTheme.shapes.medium, color = PeachSoft) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (source != null) {
                Text(
                    "🔗 " + stringResource(R.string.detail_source, source.ownerDisplayName, source.ownerHandle),
                    style = MaterialTheme.typography.bodySmall,
                    color = PeachDeep,
                    modifier = Modifier.clickable { onProfileClick(source.owner()) },
                )
                if (source.status == PrayerStatus.ANSWERED) {
                    Text(stringResource(R.string.detail_source_answered), style = MaterialTheme.typography.labelLarge, color = ButterDeep)
                }
            }
            CoPrayerCount(prayer, onProfileClick)
        }
    }
}

/** 응답받은 기도의 응답 날짜·기록(버터 톤). */
@Composable
private fun AnsweredBlock(prayer: Prayer, zone: ZoneId, dateFormat: DateTimeFormatter) {
    Surface(shape = MaterialTheme.shapes.large, color = ButterSoft) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.detail_answered_title), style = MaterialTheme.typography.labelLarge, color = ButterDeep)
            prayer.answeredAt?.let {
                Text(
                    stringResource(R.string.detail_answered_at, Instant.parse(it).atZone(zone).toLocalDate().format(dateFormat)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = prayer.answerNote?.takeIf { it.isNotBlank() }?.let { "“$it”" } ?: stringResource(R.string.detail_no_note),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun cardBorder() = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)

/** 응답 기록 바텀시트(S5). 기록을 적고 "응답 기록하고 보관하기". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnswerSheet(days: Long, answering: Boolean, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var note by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.answer_sheet_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.answer_sheet_subtitle, days),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text(stringResource(R.string.answer_note_placeholder)) },
                minLines = 3,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )
            Surface(shape = MaterialTheme.shapes.medium, color = ButterSoft) {
                Text(
                    "✨ " + stringResource(R.string.answer_sheet_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = ButterDeep,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Button(
                onClick = { onConfirm(note) },
                enabled = !answering,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = Butter, contentColor = ButterDeep),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(stringResource(R.string.answer_sheet_confirm), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/** 기도 중 상세 미리보기. */
@Preview(showBackground = true, showSystemUi = true, locale = "ko")
@Composable
private fun PrayerDetailPreview() {
    PraylistTheme {
        PrayerDetailScreen(
            uiState = PrayerDetailUiState(
                prayer = samplePrayer("1", "정처기 최종 합격", PrayerCategory.PERSONAL, pinned = true, checked = true, daysAgo = 41),
            ),
            today = LocalDate.of(2026, 12, 14),
            onBack = {},
            onCheck = {},
            onEdit = {},
            onTogglePin = {},
            onDelete = {},
            onAnswer = {},
        )
    }
}

/** 응답받은 상세 미리보기. */
@Preview(showBackground = true, locale = "ko")
@Composable
private fun PrayerDetailAnsweredPreview() {
    PraylistTheme {
        PrayerDetailScreen(
            uiState =
            PrayerDetailUiState(
                prayer = samplePrayer(
                    "2",
                    "정처기 필기 합격",
                    PrayerCategory.PERSONAL,
                    daysAgo = 28,
                    status = PrayerStatus.ANSWERED,
                    answerNote = "한 번에 합격했다!",
                ),
            ),
            today = LocalDate.of(2026, 12, 14),
            onBack = {},
            onCheck = {},
            onEdit = {},
            onTogglePin = {},
            onDelete = {},
            onAnswer = {},
        )
    }
}
