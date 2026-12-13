/*
 * 파일 목적: 화면(ViewModel)이 기도제목을 읽고 쓰는 단일 창구. 서버 API 와 메모리 캐시를 묶는다.
 *
 * 이 파일이 존재하는 이유:
 *  - 홈·상세·보관함 세 화면이 같은 기도제목을 본다. 한 화면에서 체크하면 다른 화면도 바로 바뀌어야 하므로
 *    목록을 StateFlow 로 한곳에 두고 모두 구독한다.
 *  - 체크는 "낙관적 반영": 서버 응답을 기다리지 않고 화면을 먼저 바꾸고, 실패하면 되돌린다(기획서 07 "데이터·상태").
 *  - Sprint 2 에서 Room 오프라인 캐시가 이 클래스 뒤에 들어온다. 화면은 이 창구만 알므로 그때 화면 코드는 바뀌지 않는다.
 */
package com.praylist.android.data.prayer

import com.praylist.android.data.auth.TokenStore
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 기도제목 저장소.
 *
 * @param api 서버 API.
 * @param tokenStore 로그인한 사용자 확인(다른 계정으로 바꿔 로그인하면 캐시를 버린다).
 * @param clock 오늘 날짜 계산. 테스트에서 고정할 수 있다.
 */
@Singleton
class PrayerRepository
@Inject
constructor(private val api: PrayerApi, private val tokenStore: TokenStore, private val clock: Clock) {
    private val _praying = MutableStateFlow<List<Prayer>?>(null)
    private val _answered = MutableStateFlow<List<Prayer>?>(null)
    private val refreshLock = Mutex()
    private var cachedUserId: String? = null

    /** 기도 중 목록(홈). 서버에서 한 번도 읽기 전에는 null(로딩 표시용). 고정 먼저, 최신순. */
    val praying: StateFlow<List<Prayer>?> = _praying.asStateFlow()

    /** 응답받은 목록(보관함). 읽기 전에는 null. */
    val answered: StateFlow<List<Prayer>?> = _answered.asStateFlow()

    /** @return 기기 로컬 기준 오늘 날짜. 모든 체크·집계 요청에 이 값을 보낸다(기획서 06 "KST 기준 날짜"). */
    fun today(): LocalDate = LocalDate.now(clock)

    /**
     * 서버에서 두 목록을 다시 읽는다. 계정이 바뀌었으면 이전 캐시를 먼저 비운다.
     *
     * @throws java.io.IOException 서버에 닿지 못했을 때. 기존 캐시는 그대로 둔다.
     * @throws retrofit2.HttpException 서버가 거절했을 때.
     */
    suspend fun refresh() {
        refreshLock.withLock {
            val userId = tokenStore.userId()
            if (userId != cachedUserId) {
                _praying.value = null
                _answered.value = null
                cachedUserId = userId
            }
            val date = today().toString()
            _praying.value = api.list(STATUS_PRAYING, date)
            _answered.value = api.list(STATUS_ANSWERED, date)
        }
    }

    /**
     * 기도제목 하나를 서버에서 읽어 캐시에 반영한다.
     *
     * @param id 기도제목.
     * @return 최신 기도제목.
     */
    suspend fun get(id: String): Prayer = api.get(id, today().toString()).also(::upsert)

    /**
     * 캐시에서 기도제목을 찾는다(서버 호출 없음). 상세 화면이 목록에서 넘어올 때 먼저 그린다.
     *
     * @param id 기도제목.
     * @return 캐시에 있으면 그 값, 없으면 null.
     */
    fun cached(id: String): Prayer? = (_praying.value.orEmpty() + _answered.value.orEmpty()).firstOrNull { it.id == id }

    /**
     * 새 기도제목을 만든다.
     *
     * @param request 입력값.
     * @return 만들어진 기도제목(홈 목록에도 추가된다).
     */
    suspend fun create(request: CreatePrayerRequest): Prayer = api.create(request).also(::upsert)

    /**
     * 기도제목을 고친다.
     *
     * @param id 기도제목.
     * @param request 바꿀 값.
     * @return 수정된 기도제목.
     */
    suspend fun update(id: String, request: UpdatePrayerRequest): Prayer = api.update(id, request, today().toString()).also(::upsert)

    /**
     * 기도제목을 지운다. 캐시에서도 바로 사라진다.
     *
     * @param id 기도제목.
     */
    suspend fun delete(id: String) {
        api.delete(id)
        _praying.update { list -> list?.filterNot { it.id == id } }
        _answered.update { list -> list?.filterNot { it.id == id } }
    }

    /**
     * 응답 완료 처리. 홈에서 빠지고 보관함 맨 앞에 들어간다.
     *
     * @param id 기도제목.
     * @param answerNote 응답 기록.
     * @return 응답받음 상태의 기도제목.
     */
    suspend fun answer(id: String, answerNote: String?): Prayer =
        api.answer(id, AnswerPrayerRequest(answerNote), today().toString()).also(::upsert)

    /**
     * 오늘 체크를 켜거나 끈다. 화면을 먼저 바꾸고(낙관적) 서버가 거절하면 되돌린다.
     *
     * @param id 기도제목.
     * @param checked true 면 체크, false 면 취소.
     * @throws java.io.IOException 서버에 닿지 못했을 때(화면은 되돌려진다).
     */
    suspend fun setCheckedToday(id: String, checked: Boolean) {
        val before = cached(id) ?: return
        if (before.checkedToday == checked) return
        val delta = if (checked) 1 else -1
        upsert(
            before.copy(
                checkedToday = checked,
                weekCheckCount = (before.weekCheckCount + delta).coerceAtLeast(0),
                totalCheckCount = (before.totalCheckCount + delta).coerceAtLeast(0),
            ),
        )
        var saved = false
        try {
            val date = today().toString()
            if (checked) api.check(id, date) else api.uncheck(id, date)
            saved = true
        } finally {
            if (!saved) upsert(before) // 서버 반영 실패(어떤 예외든): 화면을 원래대로 되돌리고 예외는 그대로 올린다.
        }
    }

    /** 로그아웃 때 캐시를 비운다. */
    fun clear() {
        _praying.value = null
        _answered.value = null
        cachedUserId = null
    }

    /** 기도제목을 상태에 맞는 목록에 넣거나 바꾼다. 고정 먼저, 최신순 정렬을 유지한다. */
    private fun upsert(prayer: Prayer) {
        val target = if (prayer.status == PrayerStatus.PRAYING) _praying else _answered
        val other = if (prayer.status == PrayerStatus.PRAYING) _answered else _praying
        other.update { list -> list?.filterNot { it.id == prayer.id } }
        target.update { list ->
            val rest = list.orEmpty().filterNot { it.id == prayer.id }
            (rest + prayer).sortedWith(compareByDescending<Prayer> { it.isPinned }.thenByDescending { it.createdAt })
        }
    }

    private companion object {
        const val STATUS_PRAYING = "praying"
        const val STATUS_ANSWERED = "answered"
    }
}
