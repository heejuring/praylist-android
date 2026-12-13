/*
 * 파일 목적: 서버의 기도제목 API(praylist-server PrayerController)를 Retrofit 인터페이스와 모델로 옮긴 것.
 *
 * 이 파일이 존재하는 이유:
 *  - JSON 필드 이름과 enum 값(personal·intercession, private·friends, praying·answered)이 서버와 같아야 한다.
 *    서버 PrayerDtos.kt 와 나란히 두고 맞춘다.
 *  - 기획서 02 기능 정의 "기도제목"·"응답", 화면 S2·S3·S4·S5·S8.
 */
package com.praylist.android.data.prayer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** 기도제목 분류. 홈에서 개인=그린, 중보=피치(기획서 03). */
@Serializable
enum class PrayerCategory {
    /** 나의 기도. */
    @SerialName("personal")
    PERSONAL,

    /** 누군가를 위한 기도. */
    @SerialName("intercession")
    INTERCESSION,
}

/** 공개 범위. v1 앱은 PRIVATE·FRIENDS 만 고를 수 있다. */
@Serializable
enum class PrayerVisibility {
    /** 나만(기본). */
    @SerialName("private")
    PRIVATE,

    /** 서로 수락한 친구. */
    @SerialName("friends")
    FRIENDS,

    /** 전체 공개(v2 예약, 앱에서는 고를 수 없다). */
    @SerialName("public")
    PUBLIC,
}

/** 기도 상태. */
@Serializable
enum class PrayerStatus {
    /** 기도 중(홈). */
    @SerialName("praying")
    PRAYING,

    /** 응답받음(보관함). */
    @SerialName("answered")
    ANSWERED,
}

/**
 * 서버가 돌려주는 기도제목. 화면 모델로도 그대로 쓴다(필드가 단순해 별도 변환이 필요 없다).
 *
 * @property id 기도제목 UUID.
 * @property title 제목.
 * @property content 내용.
 * @property category 개인/중보.
 * @property visibility 공개 범위.
 * @property isPinned 상단 고정.
 * @property status 기도 중 / 응답받음.
 * @property answeredAt 응답 처리 시각(ISO-8601).
 * @property answerNote 응답 기록.
 * @property sourcePrayerId 함께 기도하기 원본 id. 원본이면 null.
 * @property createdAt 작성 시각(ISO-8601). D+n 의 기준.
 * @property updatedAt 수정 시각.
 * @property checkedToday 오늘 체크했는지(요청에 보낸 date 기준).
 * @property weekCheckCount 이번 주 체크 횟수.
 * @property totalCheckCount 전체 체크 횟수.
 * @property media 업로드가 끝난 사진·영상(표시 순서). 없으면 빈 목록.
 */
@Serializable
data class Prayer(
    val id: String,
    val title: String,
    val content: String? = null,
    val category: PrayerCategory,
    val visibility: PrayerVisibility,
    val isPinned: Boolean,
    val status: PrayerStatus,
    val answeredAt: String? = null,
    val answerNote: String? = null,
    val sourcePrayerId: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val checkedToday: Boolean,
    val weekCheckCount: Int,
    val totalCheckCount: Int,
    val media: List<PrayerMedia> = emptyList(),
)

/** 미디어 종류. 서버 JSON 값은 소문자. */
@Serializable
enum class MediaKind {
    /** 사진. */
    @SerialName("image")
    IMAGE,

    /** 영상. */
    @SerialName("video")
    VIDEO,
}

/**
 * 기도제목에 붙은 사진·영상 한 개.
 *
 * @property id 미디어 ID(삭제할 때).
 * @property kind 종류.
 * @property url 보여 줄 주소.
 * @property contentType MIME.
 * @property sizeBytes 크기.
 */
@Serializable
data class PrayerMedia(val id: String, val kind: MediaKind, val url: String, val contentType: String, val sizeBytes: Long)

/**
 * 작성 요청.
 *
 * @property title 제목.
 * @property content 내용(선택).
 * @property category 분류.
 * @property visibility 공개 범위.
 */
@Serializable
data class CreatePrayerRequest(
    val title: String,
    val content: String? = null,
    val category: PrayerCategory,
    val visibility: PrayerVisibility,
)

/**
 * 수정 요청. null 필드는 보내지 않아 바뀌지 않는다.
 *
 * @property title 새 제목.
 * @property content 새 내용. 빈 문자열이면 내용 삭제.
 * @property category 새 분류.
 * @property visibility 새 공개 범위.
 * @property isPinned 고정 여부.
 */
@Serializable
data class UpdatePrayerRequest(
    val title: String? = null,
    val content: String? = null,
    val category: PrayerCategory? = null,
    val visibility: PrayerVisibility? = null,
    val isPinned: Boolean? = null,
)

/**
 * 응답 완료 요청.
 *
 * @property answerNote 응답 기록(선택).
 */
@Serializable
data class AnswerPrayerRequest(val answerNote: String? = null)

/** 기도제목 API. access 토큰은 AuthInterceptor 가 붙이고, 401 이면 TokenAuthenticator 가 재발급한다. */
interface PrayerApi {
    /**
     * 내 기도제목 목록.
     *
     * @param status `praying`(홈) 또는 `answered`(보관함).
     * @param date 기기 로컬 날짜("2026-12-14"). 체크 집계 기준.
     * @return 고정 먼저, 최신순.
     */
    @GET("api/v1/prayers")
    suspend fun list(@Query("status") status: String, @Query("date") date: String): List<Prayer>

    /**
     * 상세.
     *
     * @param id 기도제목.
     * @param date 기기 로컬 날짜.
     * @return 기도제목. 없거나 권한이 없으면 404.
     */
    @GET("api/v1/prayers/{id}")
    suspend fun get(@Path("id") id: String, @Query("date") date: String): Prayer

    /**
     * 작성.
     *
     * @param request 입력값.
     * @return 만들어진 기도제목(201).
     */
    @POST("api/v1/prayers")
    suspend fun create(@Body request: CreatePrayerRequest): Prayer

    /**
     * 수정.
     *
     * @param id 기도제목.
     * @param request 바꿀 값.
     * @param date 기기 로컬 날짜.
     * @return 수정된 기도제목.
     */
    @PATCH("api/v1/prayers/{id}")
    suspend fun update(@Path("id") id: String, @Body request: UpdatePrayerRequest, @Query("date") date: String): Prayer

    /**
     * 삭제(소프트).
     *
     * @param id 기도제목.
     */
    @DELETE("api/v1/prayers/{id}")
    suspend fun delete(@Path("id") id: String)

    /**
     * 응답 완료.
     *
     * @param id 기도제목.
     * @param request 응답 기록.
     * @param date 기기 로컬 날짜.
     * @return 응답받음 상태의 기도제목.
     */
    @POST("api/v1/prayers/{id}/answer")
    suspend fun answer(@Path("id") id: String, @Body request: AnswerPrayerRequest, @Query("date") date: String): Prayer

    /**
     * "오늘 기도했어요" 체크(멱등).
     *
     * @param id 기도제목.
     * @param date 체크 날짜.
     */
    @PUT("api/v1/prayers/{id}/checks/{date}")
    suspend fun check(@Path("id") id: String, @Path("date") date: String)

    /**
     * 체크 취소(멱등).
     *
     * @param id 기도제목.
     * @param date 날짜.
     */
    @DELETE("api/v1/prayers/{id}/checks/{date}")
    suspend fun uncheck(@Path("id") id: String, @Path("date") date: String)
}
