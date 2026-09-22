/*
 * 파일 목적: 앱 전체를 감싸는 Material 3 테마. 색·타이포·모서리 반경을 한곳에서 정한다.
 *
 * 왜 다이내믹 컬러(기기 배경화면 기반 색)를 끄는가:
 *  - 프레이리스트의 정체성은 아이보리 + 그린·피치·버터 팔레트다(기획서 12). 기기마다 색이 바뀌면
 *    "개인 = 그린, 중보 = 피치" 같은 의미 규칙이 깨진다.
 * 왜 다크 테마가 없는가:
 *  - 기획서 12 UI 원칙: 다크 모드는 v1.1. 지금은 밝은 테마만 제공하고, 시스템이 다크여도 밝게 그린다.
 */
package com.praylist.android.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/**
 * 밝은 테마 색 구성. Material 3 슬롯에 팔레트를 대응시킨다.
 *
 * 대응 원칙:
 *  - primary = 브랜드 그린. 주요 버튼·선택 상태.
 *  - secondary = 피치(중보), tertiary = 버터(응답). 태그·강조에 사용.
 *  - background = 아이보리, surface = 흰색 카드. onSurface = 잉크 브라운 텍스트.
 */
private val LightColors = lightColorScheme(
    primary = FreshGreen,
    onPrimary = Surface,
    primaryContainer = Mint,
    onPrimaryContainer = GreenDeep,
    secondary = Peach,
    onSecondary = Surface,
    secondaryContainer = PeachSoft,
    onSecondaryContainer = PeachDeep,
    tertiary = Butter,
    onTertiary = InkBrown,
    tertiaryContainer = ButterSoft,
    onTertiaryContainer = ButterDeep,
    background = Ivory,
    onBackground = InkBrown,
    surface = Surface,
    onSurface = InkBrown,
    surfaceVariant = Mute,
    onSurfaceVariant = Sub,
    outline = Line,
    outlineVariant = Faint,
    error = Danger,
    onError = Surface,
)

/**
 * 모서리 반경. 기획서 12: 카드 16~20dp, 버튼 14dp.
 *  - small = 태그·칩, medium = 버튼·입력창, large = 카드, extraLarge = 바텀시트.
 */
private val PraylistShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * 앱 최상위 테마. 모든 화면은 이 Composable 안에서 그려져야 팔레트·서체가 적용된다.
 *
 * @param content 테마가 적용될 화면 내용.
 */
@Composable
fun PraylistTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = PraylistTypography,
        shapes = PraylistShapes,
        content = content,
    )
}
