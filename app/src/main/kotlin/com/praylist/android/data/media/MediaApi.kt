/*
 * 파일 목적: 사진·영상 첨부 서버 API(두 단계 업로드). 서버 MediaController 와 1:1.
 */
package com.praylist.android.data.media

import com.praylist.android.data.prayer.MediaKind
import com.praylist.android.data.prayer.PrayerMedia
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * "올릴게요" 요청.
 *
 * @property kind image | video.
 * @property contentType 파일 MIME.
 * @property sizeBytes 파일 크기.
 */
@Serializable
data class CreateUploadRequest(val kind: MediaKind, val contentType: String, val sizeBytes: Long)

/**
 * 업로드 티켓.
 *
 * @property mediaId 서버가 만든 행 ID.
 * @property uploadUrl 파일을 PUT 할 주소(30분 유효).
 */
@Serializable
data class UploadTicket(val mediaId: String, val uploadUrl: String)

/** 미디어 API. */
interface MediaApi {
    /**
     * @param prayerId 기도제목.
     * @param request 종류·MIME·크기.
     * @return 티켓.
     */
    @POST("api/v1/prayers/{prayerId}/media")
    suspend fun createUpload(@Path("prayerId") prayerId: String, @Body request: CreateUploadRequest): UploadTicket

    /**
     * @param prayerId 기도제목.
     * @param mediaId 티켓의 mediaId.
     * @return ready 가 된 미디어.
     */
    @POST("api/v1/prayers/{prayerId}/media/{mediaId}/complete")
    suspend fun complete(@Path("prayerId") prayerId: String, @Path("mediaId") mediaId: String): PrayerMedia

    /**
     * @param prayerId 기도제목.
     * @param mediaId 미디어.
     */
    @DELETE("api/v1/prayers/{prayerId}/media/{mediaId}")
    suspend fun delete(@Path("prayerId") prayerId: String, @Path("mediaId") mediaId: String)
}
