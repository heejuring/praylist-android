/*
 * 파일 목적: Sprint 0용 임시 홈 화면. 테마(색·서체·모서리)가 의도대로 적용되는지 기기에서 눈으로 확인하는 용도.
 *
 * Sprint 1에서 실제 홈 화면(기획서 S2 "오늘의 기도")으로 교체되며 이 파일은 삭제된다.
 * 그럼에도 컴포저블 작성 규칙(상태·이벤트 분리, @Preview 필수, contentDescription)을 그대로 따른다.
 */
package com.praylist.android.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.praylist.android.ui.theme.PraylistTheme

/**
 * 임시 홈 화면. 앱 이름과 태그라인을 중앙에 표시한다.
 *
 * 상태를 받지 않고 이벤트도 내보내지 않는 순수 표시용 Composable이다.
 *
 * @param modifier 호출자가 크기·여백을 조정할 수 있게 열어 두는 관례적 매개변수.
 */
@Composable
fun HomePlaceholderScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // 상태 바·내비게이션 바 뒤까지 그리되(edge-to-edge) 내용은 시스템 바와 겹치지 않게 한다.
            .safeDrawingPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "프레이리스트",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "PRAYLIST",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "기록하고, 나누고,\n응답을 발견하다",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Android Studio 디자인 탭에서 기기 없이 화면을 확인하기 위한 미리보기.
 * 모든 화면 Composable은 최소 하나의 @Preview를 가진다(기획서 08 코드 규칙).
 */
@Preview(showBackground = true, showSystemUi = true, locale = "ko")
@Composable
private fun HomePlaceholderScreenPreview() {
    PraylistTheme {
        HomePlaceholderScreen()
    }
}
