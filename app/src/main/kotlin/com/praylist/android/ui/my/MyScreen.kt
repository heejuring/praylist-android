/*
 * 파일 목적: 마이 / 설정 화면(기획서 화면 S11). 프로필 카드, 기도 통계, 메뉴(알림 · 개인정보 · 문의 · 로그아웃), 계정 삭제.
 * 리마인더 설정(S10)은 Sprint 4 에서 메뉴에 연결된다.
 */
package com.praylist.android.ui.my

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.praylist.android.BuildConfig
import com.praylist.android.R
import com.praylist.android.data.auth.ProfileResponse
import com.praylist.android.ui.theme.ButterDeep
import com.praylist.android.ui.theme.GreenDeep
import com.praylist.android.ui.theme.Mint
import com.praylist.android.ui.theme.PeachDeep
import com.praylist.android.ui.theme.PraylistTheme

/**
 * ViewModel 과 연결된 마이 화면.
 *
 * @param onLogout 로그아웃(앱 루트가 처리).
 * @param onBlockedUsers 차단 목록 화면으로.
 * @param viewModel Hilt 가 만든 [MyViewModel].
 */
@Composable
fun MyRoute(onLogout: () -> Unit, onBlockedUsers: () -> Unit, viewModel: MyViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val withdrawFailedText = stringResource(R.string.withdraw_failed)
    LaunchedEffect(uiState.withdrawFailed) {
        if (uiState.withdrawFailed) {
            snackbar.showSnackbar(withdrawFailedText)
            viewModel.consumeWithdrawFailed()
        }
    }
    // 알림 설정 저장 결과(대화상자는 저장 즉시 닫히므로 여기서 알린다). 프로필 편집 대화상자가 열려 있으면 그쪽이 소비한다.
    val savedText = stringResource(R.string.notif_saved)
    val failedText = stringResource(R.string.friend_action_failed)
    LaunchedEffect(uiState.editResult, uiState.editingProfile) {
        val result = uiState.editResult
        if (result != null && !uiState.editingProfile) {
            snackbar.showSnackbar(if (result == EditResult.SAVED) savedText else failedText)
            viewModel.consumeEditResult()
        }
    }
    MyScreen(
        uiState = uiState,
        onSaveProfile = viewModel::saveProfile,
        onConsumeEditResult = viewModel::consumeEditResult,
        onEditingChange = viewModel::setEditingProfile,
        onLogout = onLogout,
        onWithdraw = viewModel::withdraw,
        snackbar = snackbar,
        onSaveNotifications = viewModel::saveNotificationSettings,
        onBlockedUsers = onBlockedUsers,
    )
}

/**
 * 마이 화면 본체.
 *
 * @param uiState 상태.
 * @param onSaveProfile 프로필 저장(닉네임, 아이디).
 * @param onConsumeEditResult 편집 결과 표시 후.
 * @param onLogout 로그아웃.
 * @param onWithdraw 계정 삭제 확정.
 * @param snackbar 스낵바.
 * @param onEditingChange 프로필 편집 대화상자가 열리고 닫힐 때(결과 스낵바를 누가 보여 줄지 정한다).
 * @param onSaveNotifications 알림·리마인더 설정 저장.
 * @param onBlockedUsers 차단 목록 화면으로.
 */
@Composable
fun MyScreen(
    uiState: MyUiState,
    onSaveProfile: (String, String) -> Unit,
    onConsumeEditResult: () -> Unit,
    onLogout: () -> Unit,
    onWithdraw: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    onEditingChange: (Boolean) -> Unit = {},
    onSaveNotifications: (NotificationSettings) -> Unit = {},
    onBlockedUsers: () -> Unit = {},
) {
    var editOpen by remember { mutableStateOf(false) }
    var withdrawOpen by remember { mutableStateOf(false) }
    var notifOpen by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.my_title), style = MaterialTheme.typography.headlineSmall)
            ProfileCard(uiState.profile, onEdit = {
                editOpen = true
                onEditingChange(true)
            })
            StatsCard(uiState)
            MenuCard(items = menuItems(onNotifications = { notifOpen = true }, onBlockedUsers = onBlockedUsers, onLogout = onLogout))
            TextButton(onClick = { withdrawOpen = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.my_withdraw), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                stringResource(R.string.my_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        SnackbarHost(hostState = snackbar)
    }

    if (editOpen && uiState.profile != null) {
        EditProfileDialog(
            profile = uiState.profile,
            result = uiState.editResult,
            onConsumeResult = onConsumeEditResult,
            onSave = onSaveProfile,
            onDismiss = {
                editOpen = false
                onEditingChange(false)
            },
        )
    }
    if (notifOpen && uiState.profile != null) {
        NotificationSettingsDialog(
            profile = uiState.profile,
            onSave = { settings ->
                notifOpen = false
                onSaveNotifications(settings)
            },
            onDismiss = { notifOpen = false },
        )
    }
    if (withdrawOpen) {
        AlertDialog(
            onDismissRequest = { withdrawOpen = false },
            title = { Text(stringResource(R.string.withdraw_confirm_title)) },
            text = { Text(stringResource(R.string.withdraw_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    withdrawOpen = false
                    onWithdraw()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { withdrawOpen = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** 메뉴 카드의 줄들: 알림 설정 · 차단 목록 · (개인정보처리방침) · (문의) · 로그아웃. 링크는 local.properties 에 값이 있을 때만. */
@Composable
private fun menuItems(onNotifications: () -> Unit, onBlockedUsers: () -> Unit, onLogout: () -> Unit): List<Pair<String, (() -> Unit)?>> {
    val context = LocalContext.current
    return buildList {
        add(stringResource(R.string.my_reminder) to onNotifications)
        add(stringResource(R.string.my_blocked) to onBlockedUsers)
        if (BuildConfig.PRIVACY_POLICY_URL.isNotBlank()) {
            add(
                stringResource(R.string.my_privacy) to
                    { context.startActivity(Intent(Intent.ACTION_VIEW, BuildConfig.PRIVACY_POLICY_URL.toUri())) },
            )
        }
        if (BuildConfig.SUPPORT_EMAIL.isNotBlank()) {
            add(
                stringResource(R.string.my_contact) to
                    { context.startActivity(Intent(Intent.ACTION_SENDTO, "mailto:${BuildConfig.SUPPORT_EMAIL}".toUri())) },
            )
        }
        add(stringResource(R.string.my_logout) to onLogout)
    }
}

/** 아바타(첫 글자) · 닉네임 · @아이디 · 편집 버튼. */
@Composable
private fun ProfileCard(profile: ProfileResponse?, onEdit: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp).background(Mint, CircleShape)) {
                Text(profile?.displayName?.take(1).orEmpty(), style = MaterialTheme.typography.titleMedium, color = GreenDeep)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(profile?.displayName ?: "…", style = MaterialTheme.typography.titleMedium)
                Text(
                    profile?.let { stringResource(R.string.my_handle, it.handle) }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onEdit, enabled = profile != null) { Text(stringResource(R.string.my_edit_profile)) }
        }
    }
}

/** 기도 중 · 응답 · 기도 횟수 세 칸. */
@Composable
private fun StatsCard(uiState: MyUiState) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
        Row(modifier = Modifier.padding(14.dp)) {
            Stat(uiState.prayingCount.toString(), stringResource(R.string.my_stat_praying), GreenDeep, Modifier.weight(1f))
            Stat(uiState.answeredCount.toString(), stringResource(R.string.my_stat_answered), ButterDeep, Modifier.weight(1f))
            Stat(uiState.totalChecks.toString(), stringResource(R.string.my_stat_checks), PeachDeep, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(value: String, label: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = color)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 메뉴 줄 목록. 동작이 null 이면 "다음 업데이트" 표시만. */
@Composable
private fun MenuCard(items: List<Pair<String, (() -> Unit)?>>) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            items.forEachIndexed { index, (label, action) ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = action != null) { action?.invoke() }.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        if (action == null) stringResource(R.string.my_reminder_soon) else "›",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
    }
}

/** 닉네임·아이디 편집 대화상자. 저장 결과에 따라 오류를 보여 주고, 성공하면 닫는다. */
@Composable
private fun EditProfileDialog(
    profile: ProfileResponse,
    result: EditResult?,
    onConsumeResult: () -> Unit,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(profile.displayName) }
    var handle by remember { mutableStateOf(profile.handle) }
    LaunchedEffect(result) {
        if (result == EditResult.SAVED) {
            onConsumeResult()
            onDismiss()
        }
    }
    val errorText =
        when (result) {
            EditResult.HANDLE_TAKEN -> stringResource(R.string.my_edit_handle_taken)
            EditResult.INVALID -> stringResource(R.string.my_edit_invalid)
            EditResult.FAILED -> stringResource(R.string.save_failed)
            else -> null
        }
    AlertDialog(
        onDismissRequest = {
            onConsumeResult()
            onDismiss()
        },
        title = { Text(stringResource(R.string.my_edit_profile)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = {
                    name = it
                    onConsumeResult()
                }, label = { Text(stringResource(R.string.my_edit_name_label)) }, singleLine = true)
                OutlinedTextField(value = handle, onValueChange = {
                    handle = it
                    onConsumeResult()
                }, label = { Text(stringResource(R.string.my_edit_handle_label)) }, singleLine = true)
                errorText?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, handle) }) { Text(stringResource(R.string.save)) } },
        dismissButton = {
            TextButton(onClick = {
                onConsumeResult()
                onDismiss()
            }) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun cardBorder() = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)

/** 마이 화면 미리보기. */
@Preview(showBackground = true, showSystemUi = true, locale = "ko")
@Composable
private fun MyScreenPreview() {
    PraylistTheme {
        MyScreen(
            uiState =
            MyUiState(
                profile = ProfileResponse("1", "jinsung", "진성", null, "jinsung@gmail.com", true, "21:00:00", "2026-09-01T00:00:00Z"),
                prayingCount = 5,
                answeredCount = 8,
                totalChecks = 123,
            ),
            onSaveProfile = { _, _ -> },
            onConsumeEditResult = {},
            onLogout = {},
            onWithdraw = {},
        )
    }
}
