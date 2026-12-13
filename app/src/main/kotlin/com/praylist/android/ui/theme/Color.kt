/*
 * 파일 목적: 피그마 기획서 12 "디자인 가이드"의 컬러 팔레트를 코드 상수로 1:1 옮긴 것.
 *
 * 규칙:
 *  - 화면 코드에서 Color(0xFF...)를 직접 쓰지 않는다. 반드시 이 파일의 이름 있는 색을 쓴다.
 *    피그마와 코드의 색이 어긋나는 것을 막고, 나중에 다크 모드(v1.1)를 넣을 때 한곳만 고치면 된다.
 *  - 의미 규칙(기획서 03): 개인 = 그린, 중보 = 피치, 응답 = 버터. 색만 봐도 구분되게.
 */
package com.praylist.android.ui.theme

import androidx.compose.ui.graphics.Color

// ---- 바탕 · 표면 ----
/** 앱 배경. 순백이 아닌 따뜻한 아이보리로 "저널" 느낌을 낸다. */
val Ivory = Color(0xFFFFFDF8)

/** 카드·시트 표면. */
val Surface = Color(0xFFFFFFFF)

/** 테두리·구분선. */
val Line = Color(0xFFF0EBE2)

/** 세그먼트 컨트롤 배경 등 살짝 가라앉은 면. */
val Mute = Color(0xFFF3EEE5)

// ---- 텍스트 ----
/** 본문 텍스트. 검정 대신 잉크 브라운을 써서 아이보리 배경과 부드럽게 어울린다. */
val InkBrown = Color(0xFF44403A)

/** 보조 텍스트(날짜·메타 정보). */
val Sub = Color(0xFF98928A)

/** 플레이스홀더·비활성 텍스트. */
val Faint = Color(0xFFC2BCB1)

// ---- 브랜드 · 의미 색 ----
/** 브랜드 색이자 "개인 기도" 태그 색. 주요 버튼의 그라데이션 기준색. */
val FreshGreen = Color(0xFF7CC98F)

/** 그린 강조 텍스트용(대비 확보를 위해 한 단계 진하게). */
val GreenDeep = Color(0xFF4E9D63)

/** 그린 배경톤(태그 배경·선택 상태). */
val Mint = Color(0xFFE8F8EC)

/** "중보 기도" 태그 색. */
val Peach = Color(0xFFFFAD7E)

/** 피치 강조 텍스트용. */
val PeachDeep = Color(0xFFE0854B)

/** 피치 배경톤. */
val PeachSoft = Color(0xFFFFF0E4)

/** "응답받은 기도"·축하 모먼트 색. */
val Butter = Color(0xFFFFDF80)

/** 버터 강조 텍스트용. */
val ButterDeep = Color(0xFFC79325)

/** 버터 배경톤(응답 보관함 카드 배경). */
val ButterSoft = Color(0xFFFFF9E6)

/** 오류·삭제 등 파괴적 동작. 팔레트 밖 색이지만 경고에는 빨강이 관례라 유지한다. */
val Danger = Color(0xFFD9534F)

// ---- 소셜 로그인 버튼 (각 회사 브랜드 가이드) ----
/** 구글 "Sign in with Google" 흰 버튼의 테두리 색(구글 가이드). */
val GoogleBorder = Color(0xFF747775)

/** 구글 버튼 글자 색(구글 가이드). */
val GoogleLabel = Color(0xFF1F1F1F)
