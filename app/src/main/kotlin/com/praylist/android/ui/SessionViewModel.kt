/*
 * 파일 목적: 앱 루트(PraylistApp)가 구독하는 로그인 상태와 로그아웃 동작.
 *
 * 로그인 여부는 TokenStore 한곳에서만 정해지고, 이 ViewModel은 그 값을 화면 수명에 맞게 전달한다.
 */
package com.praylist.android.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.praylist.android.data.auth.AuthRepository
import com.praylist.android.data.prayer.PrayerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 앱 루트의 로그인 상태 ViewModel.
 *
 * @param authRepository 로그인 상태와 로그아웃.
 * @param prayerRepository 로그아웃할 때 기도제목 캐시를 비운다.
 */
@HiltViewModel
class SessionViewModel
@Inject
constructor(private val authRepository: AuthRepository, private val prayerRepository: PrayerRepository) :
    ViewModel() {
    /** 로그인 상태. 저장소를 처음 읽기 전에는 null(아무것도 그리지 않아 로그인 화면이 깜빡이지 않게 한다). */
    val isLoggedIn: StateFlow<Boolean?> =
        authRepository.isLoggedIn.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** 기도제목 캐시와 토큰을 지워 로그인 화면으로 돌아간다. */
    fun logout() {
        viewModelScope.launch {
            prayerRepository.clear()
            authRepository.logout()
        }
    }

    private companion object {
        /** 화면 회전처럼 잠깐 구독이 끊길 때 저장소 구독을 유지하는 시간. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
