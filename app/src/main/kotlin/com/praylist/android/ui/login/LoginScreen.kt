/*
 * 파일 목적: 로그인 화면(기획서 화면 S1). 로고·앱 이름·태그라인과 Google 로그인 버튼.
 *
 * 구성 원칙:
 *  - [LoginRoute]는 ViewModel과 액티비티를 연결하고, [LoginScreen]은 상태만 받아 그린다.
 *    그래서 [LoginScreen]은 기기 없이 @Preview로 확인할 수 있다.
 *  - 구글 버튼은 구글 브랜드 가이드(흰 바탕 + G 로고 + 테두리)를 따른다.
 *  - 로고는 런처 아이콘과 같은 체크리스트 마크(ic_launcher_foreground)를 흰 원 안에 띄운다.
 */
package com.praylist.android.ui.login

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.praylist.android.R
import com.praylist.android.data.auth.SocialProvider
import com.praylist.android.ui.theme.GoogleBorder
import com.praylist.android.ui.theme.GoogleLabel
import com.praylist.android.ui.theme.PraylistTheme

/**
 * ViewModel과 연결된 로그인 화면. 앱 루트에서 로그아웃 상태일 때 띄운다.
 *
 * @param viewModel Hilt가 만든 [LoginViewModel]. 테스트·미리보기에서는 [LoginScreen]을 직접 쓴다.
 */
@Composable
fun LoginRoute(viewModel: LoginViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // 로그인 SDK는 액티비티가 있어야 창을 띄운다. MainActivity 안에서만 그려지므로 항상 있다.
    val activity: Activity? = LocalActivity.current
    LoginScreen(
        uiState = uiState,
        onLoginClick = { provider -> activity?.let { viewModel.login(it, provider) } },
    )
}

/**
 * 로그인 화면 본체.
 *
 * @param uiState 진행 중 여부와 오류 문구.
 * @param onLoginClick 버튼을 눌렀을 때. 어느 회사인지 알려 준다.
 * @param modifier 호출자가 크기·여백을 조정할 때.
 */
@Composable
fun LoginScreen(uiState: LoginUiState, onLoginClick: (SocialProvider) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier =
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                // 런처 아이콘 전경(체크리스트 마크)을 로고로 재사용한다. 읽어 줄 때는 앱 이름.
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.size(112.dp),
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(text = stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.app_name_en),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        uiState.error?.let { error ->
            Text(
                text = stringResource(error.messageRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }

        GoogleLoginButton(
            loading = uiState.loadingProvider == SocialProvider.GOOGLE,
            enabled = uiState.loadingProvider == null,
            onClick = { onLoginClick(SocialProvider.GOOGLE) },
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.login_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outlineVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** 구글 로고 + 문구로 된 로그인 버튼. 진행 중에는 로고 자리에 원형 진행 표시를 띄운다. */
@Composable
private fun GoogleLoginButton(loading: Boolean, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GoogleBorder),
        colors =
        ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = GoogleLabel,
            disabledContainerColor = MaterialTheme.colorScheme.surface,
            disabledContentColor = GoogleLabel,
        ),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            if (loading) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = GoogleLabel, modifier = Modifier.size(18.dp))
            } else {
                // G 로고는 4색 그대로 그린다(tint 없음). 장식이라 설명은 버튼 문구가 대신한다.
                Icon(painter = painterResource(R.drawable.ic_google_logo), contentDescription = null, tint = Color.Unspecified)
            }
        }
        Spacer(modifier = Modifier.size(10.dp))
        Text(text = stringResource(R.string.login_google), style = MaterialTheme.typography.labelLarge)
    }
}

/** 기본 상태 미리보기. */
@Preview(showBackground = true, showSystemUi = true, locale = "ko")
@Composable
private fun LoginScreenPreview() {
    PraylistTheme {
        LoginScreen(uiState = LoginUiState(), onLoginClick = {})
    }
}

/** 진행 중 + 직전 실패 문구 미리보기. */
@Preview(showBackground = true, locale = "ko")
@Composable
private fun LoginScreenLoadingPreview() {
    PraylistTheme {
        LoginScreen(uiState = LoginUiState(loadingProvider = SocialProvider.GOOGLE, error = LoginError.NETWORK), onLoginClick = {})
    }
}
