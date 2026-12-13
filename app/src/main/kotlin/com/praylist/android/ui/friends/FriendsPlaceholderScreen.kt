/*
 * 파일 목적: 친구 탭의 임시 화면. 친구·함께 기도하기(기획서 S6·S7)는 Sprint 3 에서 들어온다.
 * 탭 구조(기획서 03)를 처음부터 완성해 두어, 기능이 추가될 때 화면만 바꾸면 되게 한다.
 */
package com.praylist.android.ui.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.praylist.android.R
import com.praylist.android.ui.components.EmptyState
import com.praylist.android.ui.theme.PraylistTheme

/** 친구 탭 임시 화면. 제목과 "다음 업데이트" 안내만 보여 준다. */
@Composable
fun FriendsPlaceholderScreen() {
    Column(
        modifier =
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(text = stringResource(R.string.friends_title), style = MaterialTheme.typography.headlineSmall)
        EmptyState(title = stringResource(R.string.friends_title), body = stringResource(R.string.friends_coming_soon))
    }
}

/** 미리보기. */
@Preview(showBackground = true, locale = "ko")
@Composable
private fun FriendsPlaceholderPreview() {
    PraylistTheme { FriendsPlaceholderScreen() }
}
