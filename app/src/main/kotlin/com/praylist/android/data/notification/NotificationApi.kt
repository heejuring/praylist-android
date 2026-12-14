/*
 * 파일 목적: 알림 목록·읽음 처리·푸시 토큰 API(서버 notification/NotificationDtos.kt 와 1:1).
 */
package com.praylist.android.data.notification

import com.praylist.android.data.friend.UserSummary
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** 알림 종류. 서버 JSON 값은 소문자. */
@Serializable
enum class NotificationKind {
    /** 내 기도제목을 함께 기도하는 친구가 오늘 체크했다. */
    @SerialName("prayed")
    PRAYED,

    /** 친구가 내 기도제목을 함께 기도하기 시작했다(사본을 가져감). */
    @SerialName("co_pray")
    CO_PRAY,

    /** 내가 함께 기도하던 원본이 응답받았다. */
    @SerialName("answered")
    ANSWERED,

    /** 내 기도제목에 댓글이 달렸다. */
    @SerialName("comment")
    COMMENT,

    /** 친구 신청을 받았다. */
    @SerialName("friend_request")
    FRIEND_REQUEST,

    /** 내 친구 신청이 수락됐다. */
    @SerialName("friend_accepted")
    FRIEND_ACCEPTED,
}

/**
 * 알림 한 줄.
 *
 * @property id 알림 ID.
 * @property kind 종류.
 * @property actor 일으킨 사람(탈퇴했으면 null).
 * @property prayerId 탭하면 열 기도제목.
 * @property body 문구.
 * @property read 읽었는지.
 * @property createdAt 시각(ISO-8601).
 */
@Serializable
data class NotificationItem(
    val id: String,
    val kind: NotificationKind,
    val actor: UserSummary? = null,
    val prayerId: String? = null,
    val body: String,
    val read: Boolean,
    val createdAt: String,
)

/**
 * 알림 목록 응답.
 *
 * @property items 최신순.
 * @property unreadCount 안 읽은 개수(배지).
 */
@Serializable
data class NotificationList(val items: List<NotificationItem>, val unreadCount: Long)

/**
 * 푸시 토큰 등록 요청.
 *
 * @property token FCM 토큰.
 */
@Serializable
data class PushTokenRequest(val token: String)

/** 알림 API. */
interface NotificationApi {
    /** @return 최신 50개와 안 읽은 개수. */
    @GET("api/v1/notifications")
    suspend fun list(): NotificationList

    /** 모두 읽음 처리. */
    @POST("api/v1/notifications/read-all")
    suspend fun readAll()

    /** @param request FCM 토큰(멱등). */
    @PUT("api/v1/push-tokens")
    suspend fun registerToken(@Body request: PushTokenRequest)

    /** @param token 로그아웃 때 지울 토큰. */
    @DELETE("api/v1/push-tokens/{token}")
    suspend fun removeToken(@Path("token") token: String)
}
