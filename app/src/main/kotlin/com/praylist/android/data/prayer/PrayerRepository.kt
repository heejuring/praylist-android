/*
 * 파일 목적: 화면(ViewModel)이 기도제목을 읽고 쓰는 단일 창구. 서버 API 와 메모리 캐시, 그 뒤의 Room 오프라인 캐시를 묶는다.
 *
 * 이 파일이 존재하는 이유:
 *  - 홈·상세·보관함 세 화면이 같은 기도제목을 본다. 한 화면에서 체크하면 다른 화면도 바로 바뀌어야 하므로
 *    목록을 StateFlow 로 한곳에 두고 모두 구독한다.
 *  - 체크는 "낙관적 반영": 서버 응답을 기다리지 않고 화면을 먼저 바꾸고, 실패하면 되돌린다(기획서 07 "데이터·상태").
 *  - 오프라인: 앱을 켜면 Room 에 남은 마지막 목록을 먼저 보여 주고(수 ms), 서버 응답이 오면 바꿔 끼운다.
 *    비행기 모드에서도 오늘의 기도를 읽을 수 있다. 쓰기(체크·작성)는 서버가 받아야 성립한다(쓰기 대기열은 두지 않는다).
 */
package com.praylist.android.data.prayer

import com.praylist.android.data.auth.TokenStore
import com.praylist.android.data.media.MediaApi
import com.praylist.android.data.prayer.local.PrayerDao
import com.praylist.android.data.prayer.local.PrayerEntity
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
import kotlinx.serialization.json.Json

/**
 * 기도제목 저장소.
 *
 * @param api 서버 API.
 * @param mediaApi 사진·영상 삭제(업로드는 MediaUploader).
 * @param dao Room 캐시.
 * @param json 캐시 직렬화.
 * @param tokenStore 로그인한 사용자 확인(다른 계정으로 바꿔 로그인하면 캐시를 버린다).
 * @param clock 오늘 날짜 계산. 테스트에서 고정할 수 있다.
 */
@Suppress("TooManyFunctions") // 기도제목의 모든 쓰기(작성·수정·삭제·응답·체크·함께 기도·미디어)가 한 캐시를 거쳐야 한다.
@Singleton
class PrayerRepository
@Inject
constructor(
    private val api: PrayerApi,
    private val mediaApi: MediaApi,
    private val dao: PrayerDao,
    private val json: Json,
    private val tokenStore: TokenStore,
    private val clock: Clock,
) {
    private val _praying = MutableStateFlow<List<Prayer>?>(null)
    private val _answered = MutableStateFlow<List<Prayer>?>(null)
    private val refreshLock = Mutex()
    private var cachedUserId: String? = null

    /** 기도 중 목록(홈). 캐시도 서버도 아직 못 읽었으면 null(로딩 표시용). 고정 먼저, 최신순. */
    val praying: StateFlow<List<Prayer>?> = _praying.asStateFlow()

    /** 응답받은 목록(보관함). 읽기 전에는 null. */
    val answered: StateFlow<List<Prayer>?> = _answered.asStateFlow()

    /** 기기 로컬 기준 오늘 날짜. 모든 체크·집계 요청에 이 값을 보낸다(기획서 06 "KST 기준 날짜"). */
    val today: LocalDate get() = LocalDate.now(clock)

    /**
     * 목록을 새로 읽는다. 순서: (1) 계정이 바뀌었으면 캐시 비움 (2) 메모리가 비어 있으면 Room 에서 먼저 채움
     * (3) 서버에서 읽어 메모리·Room 갱신. (3) 이 실패해도 (2) 까지는 화면에 남아 오프라인에서도 보인다.
     *
     * @throws java.io.IOException 서버에 닿지 못했을 때. 캐시는 그대로 둔다.
     * @throws retrofit2.HttpException 서버가 거절했을 때.
     */
    suspend fun refresh() {
        refreshLock.withLock {
            val userId = loadCacheLocked() ?: return
            val date = today.toString()
            val praying = api.list(STATUS_PRAYING, date)
            val answered = api.list(STATUS_ANSWERED, date)
            // 서버를 기다리는 사이 로그아웃됐으면(위젯의 백그라운드 새로고침 등) 그 사람의 목록을 캐시에 남기지 않는다.
            if (tokenStore.userId() != userId) return
            _praying.value = praying
            _answered.value = answered
            dao.replaceAll((praying + answered).map { it.toEntity(userId, json) })
        }
    }

    /**
     * 서버 호출 없이 메모리 캐시를 준비한다: 계정이 바뀌었으면 비우고, 메모리가 비어 있으면 Room 에서 채운다.
     * 홈 위젯처럼 "지금 있는 것만 빨리 보여 주고" 네트워크는 따로 돌리는 곳에서 쓴다.
     *
     * @return 로그인한 사용자 id. 로그인 상태가 아니면 null(캐시는 건드리지 않는다).
     */
    suspend fun loadCache(): String? = refreshLock.withLock { loadCacheLocked() }

    /** [loadCache] 의 본체. [refreshLock] 을 잡은 채로만 부른다. */
    private suspend fun loadCacheLocked(): String? {
        val userId = tokenStore.userId() ?: return null
        if (userId != cachedUserId) {
            _praying.value = null
            _answered.value = null
            if (cachedUserId != null) dao.clear() // 같은 폰에서 다른 사람이 로그인: 이전 사람의 캐시를 지운다.
            cachedUserId = userId
        }
        if (_praying.value == null) {
            // Room 에 남은 마지막 목록을 먼저 올린다. 비어 있으면(첫 실행) 그대로 null 로 두어 로딩 표시가 나온다.
            val rows = dao.all(userId)
            if (rows.isNotEmpty()) {
                val prayers = rows.map { json.decodeFromString(Prayer.serializer(), it.json) }
                _praying.value = prayers.filter { it.status == PrayerStatus.PRAYING }
                _answered.value = prayers.filter { it.status == PrayerStatus.ANSWERED }
            }
        }
        return userId
    }

    /**
     * 기도제목 하나를 서버에서 읽어 캐시에 반영한다.
     *
     * @param id 기도제목.
     * @return 최신 기도제목.
     */
    suspend fun get(id: String): Prayer = api.get(id, today.toString()).also { upsert(it) }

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
    suspend fun create(request: CreatePrayerRequest): Prayer = api.create(request).also { upsert(it) }

    /**
     * 기도제목을 고친다.
     *
     * @param id 기도제목.
     * @param request 바꿀 값.
     * @return 수정된 기도제목.
     */
    suspend fun update(id: String, request: UpdatePrayerRequest): Prayer = api.update(id, request, today.toString()).also { upsert(it) }

    /**
     * 친구의 기도제목을 내 리스트로 가져온다(함께 기도하기). 사본이 홈 목록에 들어간다.
     *
     * @param sourcePrayerId 원본.
     * @return 만들어진 내 사본.
     */
    suspend fun coPray(sourcePrayerId: String): Prayer = api.coPray(sourcePrayerId, today.toString()).also { upsert(it) }

    /**
     * 함께 기도 취소. 서버가 내 사본을 지우면 캐시에서도 그 원본에 연결된 사본을 뺀다.
     *
     * @param sourcePrayerId 원본.
     */
    suspend fun cancelCoPray(sourcePrayerId: String) {
        api.cancelCoPray(sourcePrayerId)
        val copies = _praying.value.orEmpty().filter { it.sourcePrayerId == sourcePrayerId }
        _praying.update { list -> list?.filterNot { it.sourcePrayerId == sourcePrayerId } }
        copies.forEach { dao.delete(it.id) }
    }

    /**
     * 기도제목을 지운다. 캐시에서도 바로 사라진다.
     *
     * @param id 기도제목.
     */
    suspend fun delete(id: String) {
        api.delete(id)
        _praying.update { list -> list?.filterNot { it.id == id } }
        _answered.update { list -> list?.filterNot { it.id == id } }
        dao.delete(id)
    }

    /**
     * 응답 완료 처리. 홈에서 빠지고 보관함 맨 앞에 들어간다.
     *
     * @param id 기도제목.
     * @param answerNote 응답 기록.
     * @return 응답받음 상태의 기도제목.
     */
    suspend fun answer(id: String, answerNote: String?): Prayer =
        api.answer(id, AnswerPrayerRequest(answerNote), today.toString()).also { upsert(it) }

    /**
     * 사진·영상 하나를 뗀다. 캐시의 기도제목에서도 바로 빠진다.
     *
     * @param prayerId 기도제목.
     * @param mediaId 미디어.
     */
    suspend fun deleteMedia(prayerId: String, mediaId: String) {
        mediaApi.delete(prayerId, mediaId)
        cached(prayerId)?.let { p -> upsert(p.copy(media = p.media.filterNot { it.id == mediaId })) }
    }

    /**
     * 업로드가 끝난 미디어를 캐시의 기도제목에 붙인다(MediaUploader 가 올린 뒤 부른다).
     *
     * @param prayerId 기도제목.
     * @param media ready 미디어.
     */
    suspend fun attachMedia(prayerId: String, media: PrayerMedia) {
        cached(prayerId)?.let { p -> upsert(p.copy(media = p.media.filterNot { it.id == media.id } + media)) }
    }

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
        upsertMemory(
            before.copy(
                checkedToday = checked,
                weekCheckCount = (before.weekCheckCount + delta).coerceAtLeast(0),
                totalCheckCount = (before.totalCheckCount + delta).coerceAtLeast(0),
            ),
        )
        var saved = false
        try {
            val date = today.toString()
            if (checked) api.check(id, date) else api.uncheck(id, date)
            saved = true
        } finally {
            // 서버 반영 실패(어떤 예외든): 화면을 원래대로 되돌리고 예외는 그대로 올린다. 성공이면 디스크에도 남긴다.
            if (!saved) upsertMemory(before) else cached(id)?.let { upsert(it) }
        }
    }

    /**
     * 로그아웃 때 메모리·디스크 캐시를 모두 비운다. 화면에서 바로 사라지도록 메모리는 즉시 비우고,
     * 진행 중인 새로고침이 있으면 그것이 끝난 뒤 한 번 더 비워 되살아나지 않게 한다.
     */
    suspend fun clear() {
        _praying.value = null
        _answered.value = null
        refreshLock.withLock {
            _praying.value = null
            _answered.value = null
            cachedUserId = null
            dao.clear()
        }
    }

    /** 메모리와 디스크 둘 다 갱신. */
    private suspend fun upsert(prayer: Prayer) {
        upsertMemory(prayer)
        cachedUserId?.let { dao.upsertAll(listOf(prayer.toEntity(it, json))) }
    }

    /** 기도제목을 상태에 맞는 목록에 넣거나 바꾼다. 고정 먼저, 최신순 정렬을 유지한다. */
    private fun upsertMemory(prayer: Prayer) {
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

/** 서버 응답 → Room 행. 정렬에 쓰는 열만 뽑고 나머지는 JSON 그대로. */
private fun Prayer.toEntity(userId: String, json: Json) = PrayerEntity(
    id = id,
    userId = userId,
    status = if (status == PrayerStatus.PRAYING) "praying" else "answered",
    isPinned = isPinned,
    createdAt = createdAt,
    json = json.encodeToString(Prayer.serializer(), this),
)
