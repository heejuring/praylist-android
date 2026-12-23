/*
 * 파일 목적: 친구 탭이 보는 데이터(피드·친구 목록·대기 중 신청)를 한 곳에 들고, 신청·수락·거절·끊기·함께 기도하기·
 * 친구 기도제목에 직접 "오늘 기도했어요" 체크를 실행한다.
 *
 * 설계: PrayerRepository 와 같은 "메모리 StateFlow" 방식. 서버가 성공을 돌려주면 목록을 바로 손봐서(낙관적 갱신 없이)
 * 화면이 즉시 바뀌게 한다. 디스크 캐시는 두지 않는다 — 친구 피드는 오프라인에서 꼭 봐야 할 데이터가 아니다.
 */
package com.praylist.android.data.friend

import com.praylist.android.data.prayer.PrayerApi
import com.praylist.android.data.prayer.PrayerRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 친구 저장소.
 *
 * @param api 친구 API.
 * @param prayerApi 친구 기도제목에 직접 체크(체크 API 는 내 것·친구 것이 같다).
 * @param prayerRepository 함께 기도하기로 생긴 내 사본을 홈 목록에 넣기 위해, 그리고 오늘 날짜.
 */
@Singleton
class FriendRepository
@Inject
constructor(
    private val api: FriendApi,
    private val prayerApi: PrayerApi,
    private val prayerRepository: PrayerRepository,
) {
    private val _feed = MutableStateFlow<List<FeedItem>?>(null)
    private val _friends = MutableStateFlow<List<FriendResponse>?>(null)
    private val _requests = MutableStateFlow<List<FriendRequestResponse>?>(null)

    /** 친구 피드. 첫 로딩 전엔 null. */
    val feed: StateFlow<List<FeedItem>?> = _feed.asStateFlow()

    /** 친구 목록. 첫 로딩 전엔 null. */
    val friends: StateFlow<List<FriendResponse>?> = _friends.asStateFlow()

    /** 받은·보낸 신청. 첫 로딩 전엔 null. */
    val requests: StateFlow<List<FriendRequestResponse>?> = _requests.asStateFlow()

    /** 피드·친구·신청을 서버에서 한 번에(병렬로) 다시 읽는다. 하나라도 실패하면 예외가 올라가고 나머지 값은 바뀌지 않는다. */
    suspend fun refresh() {
        coroutineScope {
            val feed = async { api.feed(prayerRepository.today.toString()) }
            val friends = async { api.friends() }
            val requests = async { api.pendingRequests() }
            val loaded = Triple(feed.await(), friends.await(), requests.await())
            _feed.value = loaded.first
            _friends.value = loaded.second
            _requests.value = loaded.third
        }
    }

    /**
     * @param handle 찾을 @아이디.
     * @return 사람과 관계. 없으면 404 HttpException.
     */
    suspend fun search(handle: String): UserSearchResponse = api.search(handle.trim().removePrefix("@"))

    /**
     * 친구 신청. 항상 대기 상태로만 만들어지고, 상대가 수락해야 친구가 된다. 보낸 신청에 나타나도록 목록을 다시 읽는다.
     *
     * @param handle 상대 아이디.
     */
    suspend fun request(handle: String) {
        api.request(FriendRequestBody(handle.trim().removePrefix("@")))
        refresh()
    }

    /**
     * 받은 신청을 수락한다. 신청 목록에서 빼고 친구 목록 맨 앞에 넣는다. 그 사람의 공개 기도가 피드에 들어오므로 피드도 다시 읽는다.
     *
     * @param requestId 신청 행.
     */
    suspend fun accept(requestId: String) {
        val friend = api.accept(requestId)
        _requests.update { list -> list?.filterNot { it.id == requestId } }
        _friends.update { list -> listOf(friend) + list.orEmpty().filterNot { it.user.id == friend.user.id } }
        _feed.value = api.feed(prayerRepository.today.toString())
    }

    /**
     * 받은 신청 거절 또는 보낸 신청 취소.
     *
     * @param requestId 신청 행.
     */
    suspend fun decline(requestId: String) {
        api.decline(requestId)
        _requests.update { list -> list?.filterNot { it.id == requestId } }
    }

    /**
     * 친구 끊기. 그 사람 글은 피드에서 바로 사라진다.
     *
     * @param userId 친구.
     */
    suspend fun unfriend(userId: String) {
        api.unfriend(userId)
        _friends.update { list -> list?.filterNot { it.user.id == userId } }
        _feed.update { list -> list?.filterNot { it.owner.id == userId } }
    }

    /**
     * 친구 기도제목을 내 리스트로 가져온다(함께 기도하기). 홈 목록에 사본이 추가되고, 피드 항목은 coPraying 으로 바뀐다.
     *
     * @param sourcePrayerId 원본.
     */
    suspend fun coPray(sourcePrayerId: String) {
        prayerRepository.coPray(sourcePrayerId)
        _feed.update { list ->
            list?.map { if (it.prayer.id == sourcePrayerId) it.withCoPraying(true) else it }
        }
    }

    /**
     * 함께 기도 취소. 내 사본이 홈 목록에서 빠지고, 피드 항목은 다시 [함께 기도하기] 버튼으로 돌아간다.
     *
     * @param sourcePrayerId 원본.
     */
    suspend fun cancelCoPray(sourcePrayerId: String) {
        prayerRepository.cancelCoPray(sourcePrayerId)
        _feed.update { list ->
            list?.map { if (it.prayer.id == sourcePrayerId) it.withCoPraying(false) else it }
        }
    }

    /**
     * 친구 기도제목에 함께 기도하기 없이 "오늘 기도했어요"만 누르기(또는 취소). 서버가 받아 주면 피드 항목의 체크 상태·횟수를 맞춘다.
     * 친구 프로필·상세처럼 피드 밖의 목록은 호출한 쪽이 돌려받은 값으로 직접 맞춘다.
     *
     * @param prayerId 친구의 기도제목.
     * @param checked true 면 체크, false 면 취소.
     */
    suspend fun setFriendChecked(prayerId: String, checked: Boolean) {
        val date = prayerRepository.today.toString()
        if (checked) prayerApi.check(prayerId, date) else prayerApi.uncheck(prayerId, date)
        _feed.update { list -> list?.map { if (it.prayer.id == prayerId) it.withChecked(checked) else it } }
    }

    /** 피드 항목의 "함께 기도 중" 과 함께 기도 수를 같이 맞춘다(서버를 다시 읽기 전까지의 화면용). */
    private fun FeedItem.withCoPraying(value: Boolean): FeedItem {
        if (value == coPraying) return this
        val count = (prayer.coPrayerCount + if (value) 1 else -1).coerceAtLeast(0)
        return copy(coPraying = value, prayer = prayer.copy(coPrayerCount = count))
    }

    /** 로그아웃·계정 변경 시 다른 사람 데이터가 남지 않게 비운다. */
    fun clear() {
        _feed.value = null
        _friends.value = null
        _requests.value = null
    }
}
