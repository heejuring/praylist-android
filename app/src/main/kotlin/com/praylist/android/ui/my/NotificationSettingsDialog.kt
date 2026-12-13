/*
 * 파일 목적: 마이 → "알림 · 리마인더" 대화상자. 데일리 리마인더 on/off 와 시각, 알림 종류별 on/off 를 한 번에 저장한다.
 */
package com.praylist.android.ui.my

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.praylist.android.R
import com.praylist.android.data.auth.ProfileResponse
import com.praylist.android.notification.AppNotifications
import java.time.LocalTime

/**
 * 알림 설정 대화상자.
 *
 * @param profile 현재 프로필(초기값).
 * @param onSave 저장.
 * @param onDismiss 닫기.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsDialog(profile: ProfileResponse, onSave: (NotificationSettings) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val initialTime = remember { runCatching { LocalTime.parse(profile.reminderTime) }.getOrDefault(LocalTime.of(DEFAULT_HOUR, 0)) }
    var reminderEnabled by remember { mutableStateOf(profile.reminderEnabled) }
    val timeState = rememberTimePickerState(initialHour = initialTime.hour, initialMinute = initialTime.minute, is24Hour = true)
    val prefs = remember {
        mutableStateMapOf<String, Boolean>().apply {
            PREF_KEYS.forEach { (key, _) ->
                put(
                    key,
                    profile.notifPrefs[key] ?: true,
                )
            }
        }
    }
    // Android 13+ 는 알림 권한을 사용자가 허락해야 한다. 리마인더를 켜는 순간 묻는다.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notif_settings_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SwitchRow(stringResource(R.string.notif_reminder), reminderEnabled) { on ->
                    reminderEnabled = on
                    if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AppNotifications.canPost(context)) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                if (reminderEnabled) TimeInput(state = timeState)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(
                    stringResource(R.string.notif_kinds_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PREF_KEYS.forEach { (key, labelRes) ->
                    SwitchRow(stringResource(labelRes), prefs[key] ?: true) { prefs[key] = it }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(NotificationSettings(reminderEnabled, LocalTime.of(timeState.hour, timeState.minute), prefs.toMap()))
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** 서버 notif_prefs 키 ↔ 라벨. 순서대로 보여 준다. */
private val PREF_KEYS =
    listOf(
        "prayed" to R.string.notif_kind_prayed,
        "answered" to R.string.notif_kind_answered,
        "comment" to R.string.notif_kind_comment,
        "friend" to R.string.notif_kind_friend,
    )

private const val DEFAULT_HOUR = 21
