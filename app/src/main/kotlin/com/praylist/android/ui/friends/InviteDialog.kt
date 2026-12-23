/*
 * 파일 목적: 친구 초대 창. 초대 링크를 복사하거나, 카카오톡 또는 다른 앱으로 보낸다.
 *
 * 카카오톡 SDK 를 쓰지 않는 이유: 안드로이드의 공유 기능으로 카카오톡의 대화 상대 고르기 화면이 바로 열리고,
 * 링크 미리보기 카드는 서버 초대 페이지의 og 태그로 그려진다. 앱 키 등록이나 추가 라이브러리가 필요 없다.
 */
package com.praylist.android.ui.friends

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.praylist.android.R
import com.praylist.android.ui.theme.PraylistTheme

/** 카카오톡 앱의 패키지 이름. */
private const val KAKAO_TALK_PACKAGE = "com.kakao.talk"

/**
 * 초대 창.
 *
 * @param link 내 초대 링크.
 * @param onDismiss 닫기.
 */
@Composable
fun InviteDialog(link: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val message = stringResource(R.string.invite_message, link)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.invite_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.invite_body))
                Text(link, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { sendToKakaoTalk(context, message) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.invite_kakao))
                }
                OutlinedButton(onClick = { copyLink(context, link) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.invite_copy))
                }
                OutlinedButton(
                    onClick = { context.startActivity(Intent.createChooser(shareIntent(message), null)) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.invite_other)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** 글을 다른 앱으로 보내는 공유 요청. */
private fun shareIntent(message: String): Intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)

/** 카카오톡의 대화 상대 고르기 화면을 연다. 카카오톡이 없으면 안내만 한다. */
private fun sendToKakaoTalk(context: Context, message: String) {
    try {
        context.startActivity(shareIntent(message).setPackage(KAKAO_TALK_PACKAGE))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.invite_kakao_missing, Toast.LENGTH_SHORT).show()
    }
}

/** 링크만 복사한다. Android 13 부터는 시스템이 복사 확인을 보여 주므로 그 아래 버전에서만 직접 알린다. */
private fun copyLink(context: Context, link: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("invite", link))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, R.string.invite_copied, Toast.LENGTH_SHORT).show()
    }
}

@Preview(showBackground = true, locale = "ko")
@Composable
private fun InviteDialogPreview() {
    PraylistTheme { InviteDialog(link = "https://praylist.jindocard.com/invite/jihye", onDismiss = {}) }
}
