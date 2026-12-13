/*
 * 파일 목적: 친구 탭과 친구 기도제목 상세가 함께 쓰는 작은 부품 — 이니셜 아바타, 이름 표시, 작은 버튼, 섹션 제목, 로딩, 카드 테두리.
 */
package com.praylist.android.ui.friends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.ui.theme.GreenDeep
import com.praylist.android.ui.theme.Mint

/**
 * 프로필 사진 대신 쓰는 이니셜 동그라미(사진 업로드는 Sprint 5).
 *
 * @param user 사람.
 * @param size 지름(dp).
 */
@Composable
fun Avatar(user: UserSummary, size: Int = 40) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = Mint, modifier = Modifier.width(size.dp).height(size.dp)) {
        Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                user.displayName.take(1).ifBlank { "?" },
                style = if (size >= AVATAR_LARGE_DP) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelSmall,
                color = GreenDeep,
            )
        }
    }
}

/** 닉네임 + @아이디. */
@Composable
internal fun PersonName(user: UserSummary, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(user.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("@" + user.handle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 작은 채움 버튼(수락·신청). */
@Composable
internal fun SmallButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/** 섹션 제목(받은 신청 등). */
@Composable
internal fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/** 첫 로딩 표시. */
@Composable
internal fun LoadingRow() {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun cardBorder() = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)

/** 이니셜 글자 크기를 바꾸는 아바타 지름 기준. */
private const val AVATAR_LARGE_DP = 32
