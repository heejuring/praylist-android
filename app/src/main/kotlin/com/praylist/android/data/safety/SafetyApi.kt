/*
 * 파일 목적: 차단·신고 API(서버 safety/SafetyDtos.kt 와 1:1). 스토어 정책이 요구하는 사용자 보호 수단.
 */
package com.praylist.android.data.safety

import com.praylist.android.data.friend.UserSummary
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** 신고 사유. 서버 JSON 값은 소문자. */
@Serializable
enum class ReportReason {
    /** 광고·스팸. */
    @SerialName("spam")
    SPAM,

    /** 욕설·괴롭힘. */
    @SerialName("abuse")
    ABUSE,

    /** 부적절한 내용. */
    @SerialName("inappropriate")
    INAPPROPRIATE,

    /** 기타. */
    @SerialName("other")
    OTHER,
}

/**
 * 차단 요청.
 *
 * @property userId 차단할 사람.
 */
@Serializable
data class BlockRequest(val userId: String)

/**
 * 내가 차단한 사람 한 명.
 *
 * @property user 사람.
 * @property since 차단 시각.
 */
@Serializable
data class BlockedUser(val user: UserSummary, val since: String)

/**
 * 신고 요청.
 *
 * @property targetUserId 신고 대상 사람(기도제목·댓글 신고면 그 작성자).
 * @property prayerId 기도제목 신고면 그 ID.
 * @property commentId 댓글 신고면 그 ID.
 * @property reason 사유.
 * @property detail 설명(선택).
 */
@Serializable
data class ReportRequest(
    val targetUserId: String,
    val prayerId: String? = null,
    val commentId: String? = null,
    val reason: ReportReason,
    val detail: String? = null,
)

/** 차단·신고 API. */
interface SafetyApi {
    /** @param request 차단할 사람. 친구 관계·함께 기도 연결이 함께 끊긴다. */
    @POST("api/v1/blocks")
    suspend fun block(@Body request: BlockRequest)

    /** @param userId 차단 풀 사람. */
    @DELETE("api/v1/blocks/{userId}")
    suspend fun unblock(@Path("userId") userId: String)

    /** @return 내가 차단한 사람들. */
    @GET("api/v1/blocks")
    suspend fun blocks(): List<BlockedUser>

    /** @param request 신고 내용. 201 로 접수된다. */
    @POST("api/v1/reports")
    suspend fun report(@Body request: ReportRequest)
}
