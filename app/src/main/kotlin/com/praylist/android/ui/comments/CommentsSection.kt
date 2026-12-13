/*
 * 파일 목적: 기도제목 상세 아래 댓글 영역 — 목록(작성자·시각·내용·⋮ 메뉴) + 입력줄(공개 범위 토글 + 보내기) + 신고 대화상자.
 */
package com.praylist.android.ui.comments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.praylist.android.R
import com.praylist.android.data.comment.Comment
import com.praylist.android.data.comment.CommentVisibility
import com.praylist.android.data.safety.ReportReason
import com.praylist.android.ui.friends.Avatar
import com.praylist.android.ui.theme.GreenDeep
import com.praylist.android.ui.theme.PeachDeep
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 댓글 영역 진입점. 상세 화면의 스크롤 컬럼 안에 넣는다(LazyColumn 이 아니라 전부 그린다 — 댓글 수십 개 수준).
 *
 * @param onMessage 스낵바로 보여 줄 문구(리소스)를 상위에 전달.
 * @param viewModel Hilt. 경로의 prayerId 를 읽는다.
 */
@Composable
fun CommentsSection(onMessage: (Int) -> Unit, viewModel: CommentsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    uiState.message?.let { messageRes ->
        LaunchedEffect(messageRes) {
            onMessage(messageRes)
            viewModel.consumeMessage()
        }
    }
    var reporting by remember { mutableStateOf<Comment?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.comments_title, uiState.comments?.size ?: 0),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        uiState.comments?.forEach { comment ->
            CommentRow(comment, onDelete = {
                viewModel.delete(comment.id)
            }, onReport = { reporting = comment }, onBlock = { viewModel.blockAuthor(comment) })
        }
        if (uiState.comments?.isEmpty() == true) {
            Text(
                stringResource(R.string.comments_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        CommentInput(
            visibility = uiState.visibility,
            sending = uiState.sending,
            onVisibilityChange = viewModel::setVisibility,
            onSend = viewModel::send,
        )
    }
    reporting?.let { target ->
        ReportDialog(
            onDismiss = { reporting = null },
            onConfirm = { reason, detail ->
                reporting = null
                viewModel.report(target, reason, detail)
            },
        )
    }
}

/** 댓글 한 줄: 아바타 · 이름 · 시각 · (주인에게만 표시) · 내용 · ⋮(삭제 / 신고 / 차단). */
@Composable
private fun CommentRow(comment: Comment, onDelete: () -> Unit, onReport: () -> Unit, onBlock: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Avatar(comment.author, size = 32)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(comment.author.displayName, style = MaterialTheme.typography.labelLarge)
                    Text(
                        Instant.parse(comment.createdAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M.d HH:mm")),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (comment.visibility == CommentVisibility.OWNER_ONLY) {
                        Text(
                            stringResource(R.string.comment_owner_only_tag),
                            style = MaterialTheme.typography.labelSmall,
                            color = PeachDeep,
                        )
                    }
                }
                Text(comment.body, style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = {
                menuOpen = true
            }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.prayer_menu)) }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (comment.deletable) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.menu_delete)) }, onClick = {
                        menuOpen = false
                        onDelete()
                    })
                }
                if (!comment.mine) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.menu_report)) }, onClick = {
                        menuOpen = false
                        onReport()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.menu_block)) }, onClick = {
                        menuOpen = false
                        onBlock()
                    })
                }
            }
        }
    }
}

/** 입력줄: [모두에게 | 주인에게만] 칩 + 글상자 + 보내기. */
@Composable
private fun CommentInput(
    visibility: CommentVisibility,
    sending: Boolean,
    onVisibilityChange: (CommentVisibility) -> Unit,
    onSend: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = visibility == CommentVisibility.EVERYONE,
                onClick = { onVisibilityChange(CommentVisibility.EVERYONE) },
                label = { Text(stringResource(R.string.comment_visibility_everyone)) },
            )
            FilterChip(
                selected = visibility == CommentVisibility.OWNER_ONLY,
                onClick = { onVisibilityChange(CommentVisibility.OWNER_ONLY) },
                label = { Text(stringResource(R.string.comment_visibility_owner_only)) },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= MAX_LENGTH) text = it },
                placeholder = { Text(stringResource(R.string.comment_placeholder)) },
                shape = MaterialTheme.shapes.medium,
                maxLines = 3,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    onSend(text)
                    text = ""
                },
                enabled = text.isNotBlank() && !sending,
            ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.comment_send), tint = GreenDeep) }
        }
    }
}

/**
 * 신고 사유 선택 대화상자(댓글·기도제목·사람 공용).
 *
 * @param onDismiss 닫기.
 * @param onConfirm 사유와 설명.
 */
@Composable
fun ReportDialog(onDismiss: () -> Unit, onConfirm: (ReportReason, String) -> Unit) {
    var reason by remember { mutableStateOf(ReportReason.SPAM) }
    var detail by rememberSaveable { mutableStateOf("") }
    val labels =
        listOf(
            ReportReason.SPAM to R.string.report_reason_spam,
            ReportReason.ABUSE to R.string.report_reason_abuse,
            ReportReason.INAPPROPRIATE to R.string.report_reason_inappropriate,
            ReportReason.OTHER to R.string.report_reason_other,
        )
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.report_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.report_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    labels.take(2).forEach { (value, labelRes) ->
                        FilterChip(selected = reason == value, onClick = { reason = value }, label = { Text(stringResource(labelRes)) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    labels.drop(2).forEach { (value, labelRes) ->
                        FilterChip(selected = reason == value, onClick = { reason = value }, label = { Text(stringResource(labelRes)) })
                    }
                }
                OutlinedTextField(
                    value = detail,
                    onValueChange = { if (it.length <= MAX_LENGTH) detail = it },
                    placeholder = { Text(stringResource(R.string.report_detail_placeholder)) },
                    shape = MaterialTheme.shapes.medium,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.padding(PaddingValues(0.dp)))
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onConfirm(reason, detail) }) {
                Text(stringResource(R.string.report_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** 댓글·신고 설명 최대 길이(서버 500자와 동일). */
private const val MAX_LENGTH = 500
