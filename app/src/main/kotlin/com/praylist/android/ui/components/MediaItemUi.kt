/*
 * 파일 목적: 사진·영상 UI 부품(MediaComponents.kt)이 받는 화면 모델. 서버 URL 과 아직 안 올린 폰 안의 Uri 를 한 모양으로 다룬다.
 */
package com.praylist.android.ui.components

/**
 * 화면에 보여 줄 미디어 한 개.
 *
 * @property key 목록 key(미디어 ID 또는 Uri 문자열).
 * @property source Coil·ExoPlayer 에 넘길 주소(http URL 또는 content:// Uri).
 * @property isVideo 영상이면 true(재생 아이콘·플레이어).
 */
data class MediaItemUi(val key: String, val source: String, val isVideo: Boolean)
