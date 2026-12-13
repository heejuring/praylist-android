/*
 * 파일 목적: 댓글 API 의 Retrofit 인터페이스와 모양(서버 comment/CommentDtos.kt 와 1:1).
 */
package com.praylist.android.data.comment

import com.praylist.android.data.friend.UserSummary
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** 댓글 공개 범위. 서버 JSON 값은 소문자. */
@Serializable
enum class CommentVisibility {
    /** 그 기도제목을 볼 수 있는 사람 모두. */
    @SerialName("everyone")
    EVERYONE,

    /** 기도제목 주인과 나만("주인에게만"). */
    @SerialName("owner_only")
    OWNER_ONLY,
}

/**
 * 댓글 작성 요청.
 *
 * @property body 내용(1~500자).
 * @property visibility 공개 범위.
 */
@Serializable
data class CreateCommentRequest(val body: String, val visibility: CommentVisibility = CommentVisibility.EVERYONE)

/**
 * 댓글 한 개.
 *
 * @property id 댓글 ID.
 * @property prayerId 기도제목.
 * @property author 작성자.
 * @property body 내용.
 * @property visibility 공개 범위.
 * @property createdAt 작성 시각(ISO-8601).
 * @property mine 내가 쓴 댓글.
 * @property deletable 내가 지울 수 있는지(내 댓글 또는 내 기도제목의 댓글).
 */
@Serializable
data class Comment(
    val id: String,
    val prayerId: String,
    val author: UserSummary,
    val body: String,
    val visibility: CommentVisibility,
    val createdAt: String,
    val mine: Boolean,
    val deletable: Boolean,
)

/** 댓글 API. */
interface CommentApi {
    /**
     * @param prayerId 기도제목.
     * @return 내가 볼 수 있는 댓글(오래된 순). 기도제목을 못 보면 404.
     */
    @GET("api/v1/prayers/{prayerId}/comments")
    suspend fun list(@Path("prayerId") prayerId: String): List<Comment>

    /**
     * @param prayerId 기도제목.
     * @param request 내용·공개 범위.
     * @return 만들어진 댓글.
     */
    @POST("api/v1/prayers/{prayerId}/comments")
    suspend fun create(@Path("prayerId") prayerId: String, @Body request: CreateCommentRequest): Comment

    /** @param id 댓글. 작성자 또는 기도제목 주인만(아니면 403). */
    @DELETE("api/v1/comments/{id}")
    suspend fun delete(@Path("id") id: String)
}
