/*
 * 파일 목적: 여러 화면이 함께 쓰는 기도제목 UI 부품 — 분류 태그, 체크 동그라미, 기도제목 카드, 빈 상태, 오류 줄.
 *
 * 이 파일이 존재하는 이유:
 *  - 홈(S2)·친구 피드(S6)·보관함(S8)이 같은 카드를 쓴다. 한곳에서 고치면 모든 화면이 맞춰진다.
 *  - 색 규칙(기획서 03·12): 개인=그린, 중보=피치, 응답=버터. 색만 봐도 구분되게.
 */
package com.praylist.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.praylist.android.R
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.ui.theme.ButterDeep
import com.praylist.android.ui.theme.ButterSoft
import com.praylist.android.ui.theme.Faint
import com.praylist.android.ui.theme.FreshGreen
import com.praylist.android.ui.theme.GreenDeep
import com.praylist.android.ui.theme.Mint
import com.praylist.android.ui.theme.PeachDeep
import com.praylist.android.ui.theme.PeachSoft

/**
 * 작은 알약 태그. 분류·응답 표시에 쓴다.
 *
 * @param text 태그 글자.
 * @param background 배경색.
 * @param foreground 글자색.
 */
@Composable
fun Tag(text: String, background: Color, foreground: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = foreground,
        modifier =
        Modifier
            .background(background, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/**
 * 분류 태그. 개인=그린, 중보=피치.
 *
 * @param category 분류.
 */
@Composable
fun CategoryTag(category: PrayerCategory) {
    when (category) {
        PrayerCategory.PERSONAL -> Tag(stringResource(R.string.category_personal), Mint, GreenDeep)
        PrayerCategory.INTERCESSION -> Tag(stringResource(R.string.category_intercession), PeachSoft, PeachDeep)
    }
}

/** 응답받음 태그(버터). */
@Composable
fun AnsweredTag() {
    Tag(stringResource(R.string.tag_answered), ButterSoft, ButterDeep)
}

/**
 * "오늘 기도했어요" 체크 동그라미. 체크되면 그린으로 채워진다.
 *
 * @param checked 체크 여부.
 * @param onToggle 눌렀을 때(반대 값으로).
 */
@Composable
fun CheckCircle(checked: Boolean, onToggle: (Boolean) -> Unit) {
    val description = stringResource(if (checked) R.string.check_today_done else R.string.check_today)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
        Modifier
            .size(44.dp) // 터치 영역 44dp(기획서 12). 보이는 원은 그 안의 28dp.
            .semantics { contentDescription = description }
            .clickable { onToggle(!checked) },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
            Modifier
                .size(28.dp)
                .background(if (checked) FreshGreen else Color.Transparent, CircleShape)
                .border(1.6.dp, if (checked) FreshGreen else Faint, CircleShape),
        ) {
            if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * 기도제목 카드 한 장(홈·피드·보관함 공용).
 *
 * @param title 제목.
 * @param meta 제목 아래 작은 글(예: "D+41 · 기도 중").
 * @param category 분류 태그. null 이면 태그 없음.
 * @param answered 응답 태그를 보일지.
 * @param pinned 고정 표시를 보일지.
 * @param highlighted 카드 테두리를 그린으로 강조할지(고정 카드).
 * @param checked 체크 상태. null 이면 체크 동그라미를 그리지 않는다(보관함).
 * @param onCheck 체크 토글.
 * @param onClick 카드 탭(상세로).
 * @param modifier 호출자 여백.
 * @param owner "함께 기도하기" 사본이면 원본 주인. 분류 태그 옆에 "이름 · @아이디" 로 보여 준다. null 이면 없음.
 * @param onOwnerClick 주인 이름을 눌렀을 때(친구 프로필로).
 */
@Composable
fun PrayerCard(
    title: String,
    meta: String,
    category: PrayerCategory?,
    answered: Boolean = false,
    pinned: Boolean = false,
    highlighted: Boolean = false,
    checked: Boolean? = null,
    onCheck: (Boolean) -> Unit = {},
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    owner: UserSummary? = null,
    onOwnerClick: () -> Unit = {},
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (answered) ButterSoft else MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (highlighted) FreshGreen else MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (answered) AnsweredTag() else category?.let { CategoryTag(it) }
                    owner?.let {
                        Text(
                            text = stringResource(R.string.feed_owner, it.displayName, it.handle),
                            style = MaterialTheme.typography.labelSmall,
                            color = PeachDeep,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false).clickable(onClick = onOwnerClick),
                        )
                    }
                    if (pinned) {
                        Text(
                            text = stringResource(R.string.tag_pinned),
                            style = MaterialTheme.typography.labelSmall,
                            color = GreenDeep,
                        )
                    }
                }
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(text = meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            checked?.let { CheckCircle(checked = it, onToggle = onCheck) }
        }
    }
}

/**
 * 목록이 비었을 때의 안내.
 *
 * @param title 큰 글.
 * @param body 작은 글.
 * @param modifier 호출자 여백.
 */
@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * 서버 호출 실패 안내 + 다시 시도 버튼.
 *
 * @param onRetry 다시 시도.
 * @param modifier 호출자 여백.
 */
@Composable
fun ErrorRow(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.load_failed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}
