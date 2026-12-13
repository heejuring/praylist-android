/*
 * 파일 목적: ViewModel 들이 서버 호출 실패를 같은 방식으로 다루기 위한 작은 도우미.
 *
 * 이 파일이 존재하는 이유:
 *  - 네트워크 오류(IOException)와 서버 거절(HttpException)을 매번 try/catch 로 나누면 ViewModel 마다 같은 코드가 반복된다.
 *  - 실패는 로그에 남기고 화면에는 "불러오지 못했어요" 한 줄만 보여 준다(기획서 12 "오류 상태 처리").
 */
package com.praylist.android.ui.common

import android.util.Log
import java.io.IOException
import retrofit2.HttpException

/** Logcat 에서 서버 호출 관련 로그를 찾는 태그. */
const val SERVER_LOG_TAG = "PraylistServer"

/**
 * 서버 호출을 실행하고 성공 여부만 돌려준다. 401 은 TokenAuthenticator 가 이미 처리했으므로 여기 오면 로그인 화면으로 간 뒤다.
 *
 * @param what 로그에 남길 동작 이름(예: "기도제목 목록").
 * @param block 서버를 부르는 코드.
 * @return 성공하면 true, 네트워크·서버 오류면 false.
 */
suspend fun runServerCall(what: String, block: suspend () -> Unit): Boolean = try {
    block()
    true
} catch (e: IOException) {
    Log.w(SERVER_LOG_TAG, "$what 실패: 서버 연결", e)
    false
} catch (e: HttpException) {
    Log.w(SERVER_LOG_TAG, "$what 실패: HTTP ${e.code()}", e)
    false
}
