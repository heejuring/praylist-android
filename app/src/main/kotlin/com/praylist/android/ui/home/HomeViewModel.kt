/*
 * 파일 목적: 홈(오늘의 기도, S2) 화면의 상태와 동작 — 목록 읽기, 개인/중보 필터, 오늘 체크 토글.
 *
 * 이 파일이 존재하는 이유:
 *  - 화면은 상태(UiState)만 그리고 이벤트만 올린다. 서버 호출·필터링·오류 처리는 여기서 한다(기획서 07 "앱 아키텍처").
 */
package com.praylist.android.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.data.prayer.PrayerRepository
import com.praylist.android.ui.common.runServerCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 홈의 분류 필터. */
enum class HomeFilter {
    /** 전체. */
    ALL,

    /** 개인만. */
    PERSONAL,

    /** 중보만. */
    INTERCESSION,
}

/**
 * 홈 화면 상태.
 *
 * @property prayers 필터가 적용된 기도 중 목록. 아직 읽기 전이면 null(로딩).
 * @property totalCount 필터와 상관없는 오늘의 기도 개수.
 * @property checkedCount 그중 오늘 체크한 개수.
 * @property filter 현재 필터.
 * @property loadFailed 목록 읽기에 실패했는지.
 * @property checkFailed 체크 저장에 실패했는지(스낵바용, 표시 후 [HomeViewModel.consumeCheckFailed]).
 */
data class HomeUiState(
    val prayers: List<Prayer>? = null,
    val totalCount: Int = 0,
    val checkedCount: Int = 0,
    val filter: HomeFilter = HomeFilter.ALL,
    val loadFailed: Boolean = false,
    val checkFailed: Boolean = false,
)

/**
 * 홈 ViewModel.
 *
 * @param repository 기도제목 저장소.
 */
@HiltViewModel
class HomeViewModel
@Inject
constructor(private val repository: PrayerRepository) : ViewModel() {
    private val filter = MutableStateFlow(HomeFilter.ALL)
    private val loadFailed = MutableStateFlow(false)
    private val checkFailed = MutableStateFlow(false)

    /** 화면이 구독하는 상태. 저장소 목록·필터·오류를 합친다. */
    val uiState: StateFlow<HomeUiState> =
        combine(repository.praying, filter, loadFailed, checkFailed) { all, filter, loadFailed, checkFailed ->
            HomeUiState(
                prayers =
                all?.filter {
                    when (filter) {
                        HomeFilter.ALL -> true
                        HomeFilter.PERSONAL -> it.category == PrayerCategory.PERSONAL
                        HomeFilter.INTERCESSION -> it.category == PrayerCategory.INTERCESSION
                    }
                },
                totalCount = all?.size ?: 0,
                checkedCount = all?.count { it.checkedToday } ?: 0,
                filter = filter,
                loadFailed = loadFailed,
                checkFailed = checkFailed,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HomeUiState())

    init {
        refresh()
    }

    /** 서버에서 목록을 다시 읽는다. 화면이 보일 때마다(재진입 포함) 부른다. */
    fun refresh() {
        viewModelScope.launch {
            loadFailed.value = !runServerCall("기도제목 목록") { repository.refresh() }
        }
    }

    /**
     * 필터를 바꾼다.
     *
     * @param value 새 필터.
     */
    fun setFilter(value: HomeFilter) {
        filter.value = value
    }

    /**
     * 오늘 체크를 켜거나 끈다. 화면은 즉시 바뀌고(낙관적), 실패하면 되돌아오며 [HomeUiState.checkFailed] 가 켜진다.
     *
     * @param prayerId 기도제목.
     * @param checked 새 값.
     */
    fun setChecked(prayerId: String, checked: Boolean) {
        viewModelScope.launch {
            if (!runServerCall("기도 체크") { repository.setCheckedToday(prayerId, checked) }) checkFailed.value = true
        }
    }

    /** 체크 실패 안내를 보여 준 뒤 부른다. */
    fun consumeCheckFailed() {
        checkFailed.value = false
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
