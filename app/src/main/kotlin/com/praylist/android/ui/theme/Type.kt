/*
 * 파일 목적: 타이포그래피 스케일. 피그마 기획서 12의 "Display 28 / H1 23 / H2 17 / Body 14.5 / Caption 11.5 / Tag 10"을
 * Material 3 Typography 슬롯에 대응시킨다.
 *
 * 폰트 파일(Noto Serif KR · Noto Sans KR)은 Sprint 1에서 res/font 에 추가한다. 지금은 시스템 기본 서체로
 * 크기·굵기만 먼저 맞춰 두어, 폰트를 넣을 때 FontFamily 한 줄만 바꾸면 되게 한다.
 */
package com.praylist.android.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** 헤딩용 서체. Sprint 1에서 Noto Serif KR로 교체한다(저널 감성의 세리프). */
val HeadingFontFamily: FontFamily = FontFamily.Serif

/** 본문용 서체. Sprint 1에서 Noto Sans KR(또는 Pretendard)로 교체한다. */
val BodyFontFamily: FontFamily = FontFamily.SansSerif

/**
 * 앱 전체 타이포그래피.
 *
 * 슬롯 ↔ 기획서 대응:
 *  - displaySmall(28) = 온보딩 타이틀
 *  - headlineSmall(23) = 화면 제목 ("오늘의 기도")
 *  - titleMedium(17)   = 카드 제목
 *  - bodyMedium(14.5)  = 본문 · 기도 내용
 *  - bodySmall(11.5)   = 날짜 · 보조 정보(Caption)
 *  - labelSmall(10)    = 개인 · 중보 · 응답 태그
 */
val PraylistTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = HeadingFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = HeadingFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 30.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 24.sp, // 한국어는 행간을 넉넉히(약 1.65배) 잡아야 읽기 편하다.
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
    ),
)
