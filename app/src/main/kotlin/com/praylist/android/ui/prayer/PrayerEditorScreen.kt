/*
 * 파일 목적: 기도제목 작성·편집 화면(기획서 화면 S3). 제목 · 내용 · 분류(개인/중보) · 공개 범위(비공개/친구 공개).
 *
 * 사진·영상 첨부(기획서 P1)는 Sprint 2 에서 이 화면에 추가된다.
 */
package com.praylist.android.ui.prayer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.praylist.android.R
import com.praylist.android.data.prayer.MediaKind
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.data.prayer.PrayerMedia
import com.praylist.android.data.prayer.PrayerVisibility
import com.praylist.android.ui.components.MediaItemUi
import com.praylist.android.ui.components.MediaRow
import com.praylist.android.ui.components.MediaViewerDialog
import com.praylist.android.ui.theme.FreshGreen
import com.praylist.android.ui.theme.GreenDeep
import com.praylist.android.ui.theme.Mint
import com.praylist.android.ui.theme.Peach
import com.praylist.android.ui.theme.PeachDeep
import com.praylist.android.ui.theme.PeachSoft
import com.praylist.android.ui.theme.PraylistTheme

/**
 * ViewModel 과 연결된 작성·편집 화면.
 *
 * @param onClose 닫기 또는 저장 완료 후.
 * @param viewModel Hilt 가 만든 [PrayerEditorViewModel].
 */
@Composable
fun PrayerEditorRoute(onClose: () -> Unit, viewModel: PrayerEditorViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.saved) { if (uiState.saved) onClose() }
    PrayerEditorScreen(
        uiState = uiState,
        onTitleChange = viewModel::setTitle,
        onContentChange = viewModel::setContent,
        onCategoryChange = viewModel::setCategory,
        onVisibilityChange = viewModel::setVisibility,
        onAddMedia = viewModel::addMedia,
        onRemovePending = viewModel::removePending,
        onRemoveExisting = viewModel::removeExisting,
        onSave = viewModel::save,
        onClose = onClose,
    )
}

/**
 * 작성·편집 화면 본체.
 *
 * @param uiState 입력 상태.
 * @param onTitleChange 제목 변경.
 * @param onContentChange 내용 변경.
 * @param onCategoryChange 분류 변경.
 * @param onVisibilityChange 공개 범위 변경.
 * @param onAddMedia 사진 선택기에서 고른 파일들.
 * @param onRemovePending 아직 안 올린 첨부 삭제.
 * @param onRemoveExisting 서버에 있는 첨부 삭제(저장 때 반영).
 * @param onSave 저장.
 * @param onClose 닫기.
 */
@Composable
fun PrayerEditorScreen(
    uiState: PrayerEditorUiState,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onCategoryChange: (PrayerCategory) -> Unit,
    onVisibilityChange: (PrayerVisibility) -> Unit,
    onAddMedia: (List<Uri>) -> Unit,
    onRemovePending: (Uri) -> Unit,
    onRemoveExisting: (String) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier =
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(if (uiState.isEdit) R.string.editor_edit_title else R.string.editor_new_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.editor_close))
            }
        }
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TextFields(uiState, onTitleChange, onContentChange)
            CategoryRow(uiState.category, onCategoryChange)
            VisibilityRow(uiState.visibility, onVisibilityChange)
            MediaSection(uiState, onAddMedia, onRemovePending, onRemoveExisting)
            if (uiState.saveFailed) {
                Text(
                    text = stringResource(R.string.save_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (uiState.mediaFailed) {
                Text(
                    text = stringResource(R.string.editor_media_upload_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
        Button(
            onClick = onSave,
            enabled = !uiState.saving,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = FreshGreen, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).height(52.dp),
        ) {
            val label =
                uiState.uploadProgress?.let { (done, total) -> stringResource(R.string.editor_media_uploading, done + 1, total) }
                    ?: stringResource(R.string.editor_save)
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * 제목·내용 입력칸. 비었거나 서버 한도(제목 100자·내용 2000자)를 넘으면 칸 아래에 이유를 보여 준다.
 *
 * @param uiState 입력 상태.
 * @param onTitleChange 제목 변경.
 * @param onContentChange 내용 변경.
 */
@Composable
private fun TextFields(uiState: PrayerEditorUiState, onTitleChange: (String) -> Unit, onContentChange: (String) -> Unit) {
    FieldLabel(stringResource(R.string.editor_title_label))
    OutlinedTextField(
        value = uiState.title,
        onValueChange = onTitleChange,
        placeholder = { Text(stringResource(R.string.editor_title_placeholder)) },
        isError = uiState.titleError || uiState.titleTooLong,
        // 비었을 때와 너무 길 때 문구가 다르다. 길이 한도는 서버와 같은 값(ViewModel 상수).
        supportingText =
        when {
            uiState.titleError -> ({ Text(stringResource(R.string.editor_title_required)) })
            uiState.titleTooLong -> {
                { Text(stringResource(R.string.editor_title_too_long, PrayerEditorViewModel.TITLE_MAX_LENGTH)) }
            }
            else -> null
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
    FieldLabel(stringResource(R.string.editor_content_label))
    OutlinedTextField(
        value = uiState.content,
        onValueChange = onContentChange,
        placeholder = { Text(stringResource(R.string.editor_content_placeholder)) },
        isError = uiState.contentTooLong,
        supportingText =
        if (uiState.contentTooLong) {
            ({ Text(stringResource(R.string.editor_content_too_long, PrayerEditorViewModel.CONTENT_MAX_LENGTH)) })
        } else {
            null
        },
        minLines = 3,
        shape = MaterialTheme.shapes.medium,
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
    )
}

/** 첨부 섹션: 서버에 있는 것 + 아직 안 올린 것 썸네일, 끝에 ＋ 버튼. 탭하면 전체 화면 보기. */
@Composable
private fun MediaSection(
    uiState: PrayerEditorUiState,
    onAddMedia: (List<Uri>) -> Unit,
    onRemovePending: (Uri) -> Unit,
    onRemoveExisting: (String) -> Unit,
) {
    var viewing by remember { mutableStateOf<MediaItemUi?>(null) }
    // 사진 선택기(Photo Picker): 권한 없이 사용자가 고른 파일만 받는다(기획서 07). 여러 장 선택은 최대 개수를 넘긴다.
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(PrayerEditorUiState.MAX_MEDIA)) { uris ->
            if (uris.isNotEmpty()) onAddMedia(uris)
        }
    val existing = uiState.existingMedia.map { it.toUi() }
    val pending = uiState.pendingUris.map { MediaItemUi(key = it.toString(), source = it.toString(), isVideo = false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(stringResource(R.string.editor_media_label, PrayerEditorUiState.MAX_MEDIA))
        MediaRow(
            items = existing + pending,
            onClick = { viewing = it },
            onRemove = { item ->
                if (existing.any { it.key == item.key }) onRemoveExisting(item.key) else onRemovePending(Uri.parse(item.source))
            },
            trailing =
            if (uiState.remainingSlots > 0) {
                {
                    AddMediaButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    )
                }
            } else {
                null
            },
        )
    }
    viewing?.let { MediaViewerDialog(item = it, onDismiss = { viewing = null }) }
}

/** ＋ 사각 버튼(썸네일과 같은 크기). */
@Composable
private fun AddMediaButton(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier =
        Modifier
            .size(84.dp)
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
            .border(1.5.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
    ) {
        Icon(
            Icons.Filled.Add,
            contentDescription = stringResource(R.string.editor_media_add),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 서버 미디어 → 화면 모델. */
internal fun PrayerMedia.toUi() = MediaItemUi(key = id, source = url, isVideo = kind == MediaKind.VIDEO)

/** 분류 선택: 개인(그린) / 중보(피치). */
@Composable
private fun CategoryRow(category: PrayerCategory, onCategoryChange: (PrayerCategory) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FieldLabel(stringResource(R.string.editor_category_label))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionCard(
                emoji = "🌱",
                title = stringResource(R.string.category_personal),
                desc = stringResource(R.string.editor_personal_desc),
                selected = category == PrayerCategory.PERSONAL,
                tone = OptionTone.GREEN,
                onClick = { onCategoryChange(PrayerCategory.PERSONAL) },
                modifier = Modifier.weight(1f),
            )
            OptionCard(
                emoji = "🤝",
                title = stringResource(R.string.category_intercession),
                desc = stringResource(R.string.editor_intercession_desc),
                selected = category == PrayerCategory.INTERCESSION,
                tone = OptionTone.PEACH,
                onClick = { onCategoryChange(PrayerCategory.INTERCESSION) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** 공개 범위 선택: 비공개 / 친구 공개. (전체 공개는 Sprint 3 친구 기능과 함께 연다) */
@Composable
private fun VisibilityRow(visibility: PrayerVisibility, onVisibilityChange: (PrayerVisibility) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FieldLabel(stringResource(R.string.editor_visibility_label))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionCard(
                emoji = "🔒",
                title = stringResource(R.string.visibility_private),
                desc = stringResource(R.string.visibility_private_desc),
                selected = visibility == PrayerVisibility.PRIVATE,
                tone = OptionTone.GREEN,
                onClick = { onVisibilityChange(PrayerVisibility.PRIVATE) },
                modifier = Modifier.weight(1f),
            )
            OptionCard(
                emoji = "👥",
                title = stringResource(R.string.visibility_friends),
                desc = stringResource(R.string.visibility_friends_desc),
                selected = visibility == PrayerVisibility.FRIENDS,
                tone = OptionTone.GREEN,
                onClick = { onVisibilityChange(PrayerVisibility.FRIENDS) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** 입력란 위의 작은 라벨. */
@Composable
private fun FieldLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    focusedBorderColor = FreshGreen,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
)

/** 선택 카드의 색조. 개인·공개범위=그린, 중보=피치. */
private enum class OptionTone { GREEN, PEACH }

/** 이모지 · 제목 · 설명이 있는 선택 카드. 선택되면 색조의 연한 배경과 진한 테두리. */
@Composable
private fun OptionCard(
    emoji: String,
    title: String,
    desc: String,
    selected: Boolean,
    tone: OptionTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (soft, strong, deep) =
        when (tone) {
            OptionTone.GREEN -> Triple(Mint, FreshGreen, GreenDeep)
            OptionTone.PEACH -> Triple(PeachSoft, Peach, PeachDeep)
        }
    Column(
        modifier =
        modifier
            .background(if (selected) soft else MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
            .border(1.5.dp, if (selected) strong else MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(text = emoji, style = MaterialTheme.typography.titleMedium)
        Text(text = title, style = MaterialTheme.typography.labelLarge, color = if (selected) deep else MaterialTheme.colorScheme.onSurface)
        Text(text = desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 새 기도제목 작성 미리보기. */
@Preview(showBackground = true, showSystemUi = true, locale = "ko")
@Composable
private fun PrayerEditorPreview() {
    PraylistTheme {
        PrayerEditorScreen(
            uiState = PrayerEditorUiState(title = "면접 볼 회사를 위한 기도"),
            onTitleChange = {},
            onContentChange = {},
            onCategoryChange = {},
            onVisibilityChange = {},
            onAddMedia = {},
            onRemovePending = {},
            onRemoveExisting = {},
            onSave = {},
            onClose = {},
        )
    }
}
