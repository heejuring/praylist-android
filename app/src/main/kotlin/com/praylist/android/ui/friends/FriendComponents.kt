/*
 * 파일 목적: 친구 탭·친구 기도제목 상세·홈이 함께 쓰는 부품 — 이니셜 아바타, 이름 표시, 작은 버튼, 섹션 제목, 로딩, 카드 테두리,
 * 피드 카드, "오늘 기도했어요"·"함께 기도하기" 버튼.
 */
package com.praylist.android.ui.friends

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.praylist.android.R
import com.praylist.android.data.friend.FeedItem
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.ui.components.CategoryTag
import com.praylist.android.ui.theme.GreenDeep
import com.praylist.android.ui.theme.Mint
import com.praylist.android.ui.theme.Peach
import com.praylist.android.ui.theme.PeachDeep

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

/**
 * 피드 카드: 주인 · 분류 · 제목 · 함께 기도 수 · [오늘 기도했어요] · [함께 기도하기]. 친구 탭 피드·홈(전체·친구 탭)·친구 프로필이 같이 쓴다.
 *
 * @param item 피드 항목.
 * @param onClick 카드 탭(친구 기도제목 상세로).
 * @param onCoPray 함께 기도하기 누름.
 * @param onCancelCoPray "함께 기도 중 ✓" 을 눌러 취소를 확인했을 때.
 * @param onOwnerClick 주인(아바타·이름)을 눌렀을 때(친구 프로필로).
 * @param onCheck "오늘 기도했어요" 토글(함께 기도하기 없이 체크만). 함께 기도 중인 카드에는 버튼이 없다(내 사본에서 체크).
 * @param onPersonClick "n명이 함께 기도하고 있어요" 목록에서 사람을 눌렀을 때(그 사람 프로필로).
 * @param showOwner 주인 줄(아바타·이름)을 그릴지. 친구 프로필처럼 누구 것인지 이미 보이는 화면은 false.
 */
@Composable
fun FeedCard(
    item: FeedItem,
    onClick: () -> Unit,
    onCoPray: () -> Unit,
    onCancelCoPray: () -> Unit = {},
    onOwnerClick: () -> Unit = {},
    onCheck: (Boolean) -> Unit = {},
    onPersonClick: (UserSummary) -> Unit = {},
    showOwner: Boolean = true,
) {
    val prayer = item.prayer
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showOwner) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).clickable(onClick = onOwnerClick),
                    ) {
                        Avatar(item.owner, size = 24)
                        Text(
                            stringResource(R.string.feed_owner, item.owner.displayName, item.owner.handle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                CategoryTag(prayer.category)
            }
            Text(prayer.title, style = MaterialTheme.typography.titleMedium)
            prayer.content?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            CoPrayerCount(prayer, onPersonClick)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!item.coPraying) FriendCheckButton(checked = prayer.checkedToday, onToggle = onCheck)
                Spacer(modifier = Modifier.weight(1f))
                CoPrayButton(coPraying = item.coPraying, onCoPray = onCoPray, onCancel = onCancelCoPray)
            }
        }
    }
}

/**
 * 친구 기도제목의 "오늘 기도했어요" 버튼. 함께 기도하기(내 리스트로 가져오기) 없이 오늘 기도했다는 체크만 남긴다.
 * 체크돼 있으면 "오늘 기도함 ✓" 으로 바뀌고, 다시 누르면 취소된다.
 *
 * @param checked 오늘 체크했는지.
 * @param onToggle 새 값과 함께 불린다.
 * @param modifier 호출자 여백·크기.
 */
@Composable
fun FriendCheckButton(checked: Boolean, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    if (checked) {
        TextButton(onClick = { onToggle(false) }, modifier = modifier) {
            Text(stringResource(R.string.friend_check_done), style = MaterialTheme.typography.labelLarge, color = GreenDeep)
        }
    } else {
        OutlinedButton(
            onClick = { onToggle(true) },
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = modifier,
        ) { Text("🙏 " + stringResource(R.string.friend_check_button), style = MaterialTheme.typography.labelLarge) }
    }
}

/**
 * "함께 기도하기" 버튼. 이미 함께 기도 중이면 "함께 기도 중 ✓" 으로 바뀌고, 그걸 누르면 취소 확인 창이 뜬다.
 *
 * @param coPraying 이미 내 리스트에 있는지.
 * @param onCoPray 함께 기도하기 누름.
 * @param onCancel 취소를 확인했을 때.
 * @param modifier 호출자 여백·크기.
 */
@Composable
fun CoPrayButton(coPraying: Boolean, onCoPray: () -> Unit, onCancel: () -> Unit = {}, modifier: Modifier = Modifier) {
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.co_pray_cancel_title)) },
            text = { Text(stringResource(R.string.co_pray_cancel_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    onCancel()
                }) { Text(stringResource(R.string.co_pray_cancel_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (coPraying) {
        TextButton(onClick = { confirm = true }, modifier = modifier) {
            Text(stringResource(R.string.co_praying_label), style = MaterialTheme.typography.labelLarge, color = GreenDeep)
        }
    } else {
        Button(
            onClick = onCoPray,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = Peach, contentColor = MaterialTheme.colorScheme.surface),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = modifier,
        ) { Text("🙏 " + stringResource(R.string.co_pray_button), style = MaterialTheme.typography.labelLarge) }
    }
}

/**
 * "🙏 n명이 함께 기도하고 있어요". 누르면 누가 함께 기도하는지 목록 창이 뜬다. 0명이면 아무것도 그리지 않는다.
 *
 * @param prayer 원본 기도제목(내 것 또는 친구 것).
 * @param onPersonClick 목록에서 사람(한 줄 전체)을 눌렀을 때. 창을 닫고 그 사람 프로필로 간다. 친구가 아니면 프로필 화면이 "볼 수 없음"을 보여 준다.
 * @param modifier 호출자 여백.
 */
@Composable
fun CoPrayerCount(prayer: Prayer, onPersonClick: (UserSummary) -> Unit = {}, modifier: Modifier = Modifier) {
    if (prayer.coPrayerCount <= 0) return
    var open by remember { mutableStateOf(false) }
    Text(
        "🙏 " + stringResource(R.string.co_prayer_count, prayer.coPrayerCount),
        style = MaterialTheme.typography.labelSmall,
        color = PeachDeep,
        modifier = modifier.clickable { open = true },
    )
    if (open) {
        CoPrayersDialog(
            prayerId = prayer.id,
            onPersonClick = { person ->
                open = false
                onPersonClick(person)
            },
            onDismiss = { open = false },
        )
    }
}

/**
 * 함께 기도하는 사람 목록 창. 열릴 때 서버에서 읽는다.
 *
 * @param prayerId 원본.
 * @param onPersonClick 사람 줄을 눌렀을 때(내 줄은 누를 수 없다).
 * @param onDismiss 닫기.
 * @param viewModel 목록 읽기(화면당 하나를 같이 쓴다. 창은 한 번에 하나만 열린다).
 */
@Composable
private fun CoPrayersDialog(
    prayerId: String,
    onPersonClick: (UserSummary) -> Unit,
    onDismiss: () -> Unit,
    viewModel: CoPrayersViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(prayerId) { viewModel.load(prayerId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.co_prayers_title)) },
        text = {
            val people = state.people
            when {
                state.failed -> Text(stringResource(R.string.co_prayers_failed), color = MaterialTheme.colorScheme.onSurfaceVariant)
                people == null -> LoadingRow()
                people.isEmpty() -> Text(stringResource(R.string.co_prayers_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else ->
                    LazyColumn {
                        items(people, key = { it.id }) { person ->
                            val mine = person.id == state.myId
                            // 줄 전체(아바타·이름·빈 공간)가 눌리도록 Row 에 clickable 을 건다. 내 줄은 갈 곳이 없으니 누를 수 없다.
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .then(if (mine) Modifier else Modifier.clickable { onPersonClick(person) })
                                    .padding(vertical = 6.dp),
                            ) {
                                Avatar(person, size = 32)
                                PersonName(person, modifier = Modifier.weight(1f))
                            }
                        }
                    }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
