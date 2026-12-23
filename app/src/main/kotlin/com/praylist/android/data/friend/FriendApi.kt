/*
 * 파일 목적: 친구·피드 API 의 Retrofit 인터페이스와 응답 모양(서버 friend/FriendDtos.kt 와 1:1).
 */
package com.praylist.android.data.friend

import com.praylist.android.data.prayer.Prayer
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** 나와 어떤 사람의 관계. 검색 결과에 어떤 버튼을 보일지 정한다. 서버는 enum 이름 그대로(대문자) 보낸다. */
@Serializable
enum class Relation {
    /** 나 자신. */
    SELF,

    /** 아무 관계 없음 → "친구 신청" 버튼. */
    NONE,

    /** 내가 신청해 둔 상태 → "신청됨 · 취소". */
    OUTGOING,

    /** 상대가 나에게 신청 → "수락". */
    INCOMING,

    /** 친구. */
    FRIENDS,

    /** 내가 차단한 사람 → "차단 해제" 안내. */
    BLOCKED,
}

/**
 * 사람 한 명의 공개 정보.
 *
 * @property id 사용자 UUID.
 * @property handle @아이디.
 * @property displayName 닉네임.
 * @property avatarUrl 프로필 사진(없을 수 있음).
 */
@Serializable
data class UserSummary(val id: String, val handle: String, val displayName: String, val avatarUrl: String? = null)

/**
 * 아이디 검색 결과.
 *
 * @property user 찾은 사람.
 * @property relation 나와의 관계.
 * @property requestId 관계 행 ID(수락·취소에 쓴다). NONE·SELF 면 null.
 */
@Serializable
data class UserSearchResponse(val user: UserSummary, val relation: Relation, val requestId: String? = null)

/**
 * 친구 신청 요청 본문.
 *
 * @property handle 상대 @아이디.
 */
@Serializable
data class FriendRequestBody(val handle: String)

/**
 * 친구 신청 한 건(받은 것·보낸 것 공용).
 *
 * @property id 관계 행 ID.
 * @property user 상대.
 * @property incoming 내가 받은 신청이면 true(수락 가능), 보낸 것이면 false(취소 가능).
 * @property createdAt 신청 시각(ISO-8601).
 */
@Serializable
data class FriendRequestResponse(val id: String, val user: UserSummary, val incoming: Boolean, val createdAt: String)

/**
 * 친구 한 명.
 *
 * @property user 친구.
 * @property since 친구가 된 시각(ISO-8601).
 */
@Serializable
data class FriendResponse(val user: UserSummary, val since: String)

/**
 * 친구 피드 한 줄.
 *
 * @property prayer 친구의 기도제목. 체크 집계(checkedToday 등)는 주인 것이 아니라 "내가 이 기도제목에 직접 체크한 기록"이다.
 * @property owner 주인.
 * @property coPraying 내가 이미 함께 기도 중(사본이 있음)인지.
 */
@Serializable
data class FeedItem(val prayer: Prayer, val owner: UserSummary, val coPraying: Boolean)

/**
 * 내가 이 친구 기도제목에 오늘 체크했는지를 바꾼 복사본. 횟수도 함께 ±1 해서 서버를 다시 읽기 전까지 화면이 맞게 한다.
 *
 * @param checked 새 체크 상태. 이미 같으면 그대로 돌려준다.
 * @return 바뀐 항목.
 */
fun FeedItem.withChecked(checked: Boolean): FeedItem {
    if (checked == prayer.checkedToday) return this
    val delta = if (checked) 1 else -1
    return copy(
        prayer =
        prayer.copy(
            checkedToday = checked,
            weekCheckCount = (prayer.weekCheckCount + delta).coerceAtLeast(0),
            totalCheckCount = (prayer.totalCheckCount + delta).coerceAtLeast(0),
        ),
    )
}

/** 친구 API. 모두 로그인 필요(Authorized OkHttp). */
interface FriendApi {
    /**
     * @param handle 찾을 @아이디(@ 포함 가능, 대소문자 무관).
     * @return 사람과 관계. 없으면 404.
     */
    @GET("api/v1/users/search")
    suspend fun search(@Query("handle") handle: String): UserSearchResponse

    /**
     * @param body 상대 아이디.
     * @return 신청 행. 409=이미 신청함·상대가 먼저 신청함·이미 친구(자동으로 친구가 되지는 않는다).
     */
    @POST("api/v1/friends/requests")
    suspend fun request(@Body body: FriendRequestBody): FriendRequestResponse

    /** @return 받은·보낸 신청(최신순). */
    @GET("api/v1/friends/requests")
    suspend fun pendingRequests(): List<FriendRequestResponse>

    /**
     * @param id 신청 행.
     * @return 친구가 된 상대.
     */
    @POST("api/v1/friends/requests/{id}/accept")
    suspend fun accept(@Path("id") id: String): FriendResponse

    /** @param id 신청 행. 받은 것이면 거절, 보낸 것이면 취소. */
    @DELETE("api/v1/friends/requests/{id}")
    suspend fun decline(@Path("id") id: String)

    /** @return 친구 목록(최근에 된 친구부터). */
    @GET("api/v1/friends")
    suspend fun friends(): List<FriendResponse>

    /** @param userId 끊을 친구. */
    @DELETE("api/v1/friends/{userId}")
    suspend fun unfriend(@Path("userId") userId: String)

    /**
     * @param date 기기 로컬 날짜(yyyy-MM-dd).
     * @return 친구들의 기도 중인 공개 기도제목, 최신순.
     */
    @GET("api/v1/feed")
    suspend fun feed(@Query("date") date: String): List<FeedItem>

    /**
     * 친구 한 명의 공개 기도제목(프로필 화면). 피드와 같은 모양.
     *
     * @param userId 친구.
     * @param date 기기 로컬 날짜(yyyy-MM-dd). 내 체크 집계 기준.
     * @return 그 친구의 기도 중인 '친구 공개' 기도제목, 최신순. 친구가 아니면 404.
     */
    @GET("api/v1/users/{userId}/prayers")
    suspend fun prayersOf(@Path("userId") userId: String, @Query("date") date: String): List<FeedItem>
}
