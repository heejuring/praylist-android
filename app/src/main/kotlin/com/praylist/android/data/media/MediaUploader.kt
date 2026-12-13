/*
 * 파일 목적: 폰의 사진·영상(content:// Uri)을 서버 저장소에 올리는 세 단계 — 티켓 발급 → 업로드 주소에 PUT → 완료 신고.
 *
 * 이 파일이 존재하는 이유:
 *  - 업로드 주소는 우리 서버(local 모드)일 수도, Cloudflare R2(운영)일 수도 있다. 어느 쪽이든 "주소에 PUT" 이라
 *    로그인 토큰을 붙이지 않는 기본 OkHttp 로 보낸다(토큰을 R2 에 흘리지 않기 위해).
 *  - 파일을 메모리에 다 읽지 않고 스트리밍으로 보낸다(영상 100MB 도 OOM 없이).
 */
package com.praylist.android.data.media

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.praylist.android.data.prayer.MediaKind
import com.praylist.android.data.prayer.PrayerMedia
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source

/** 업로드할 수 없는 파일(종류를 알 수 없음·크기 0 등). 사용자에게 보여 줄 수 있는 메시지를 담는다. */
class UnsupportedMediaException(message: String) : IOException(message)

/**
 * 미디어 업로더.
 *
 * @param context 파일을 읽을 ContentResolver.
 * @param api 티켓·완료 API(로그인 토큰 포함).
 * @param plainClient 토큰 없는 OkHttp. 업로드 주소에 PUT 할 때 쓴다.
 */
@Singleton
class MediaUploader
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val api: MediaApi,
    private val plainClient: OkHttpClient,
) {
    /**
     * 파일 하나를 올린다. 실패하면 예외를 던지고, 서버에는 pending 행이 남을 수 있다(응답에는 실리지 않는다).
     *
     * @param prayerId 붙일 기도제목.
     * @param uri 사진 선택기가 준 content:// 주소.
     * @return ready 가 된 미디어.
     * @throws UnsupportedMediaException 종류를 알 수 없거나 크기가 0 일 때.
     * @throws IOException 네트워크·파일 읽기 실패.
     * @throws retrofit2.HttpException 서버가 거절(크기·개수 초과 400 등).
     */
    suspend fun upload(prayerId: String, uri: Uri): PrayerMedia {
        val info = describe(uri)
        val ticket = api.createUpload(prayerId, CreateUploadRequest(info.kind, info.contentType, info.sizeBytes))
        put(ticket.uploadUrl, uri, info)
        return api.complete(prayerId, ticket.mediaId)
    }

    /** 파일의 MIME·크기·종류. */
    private data class FileInfo(val contentType: String, val sizeBytes: Long, val kind: MediaKind)

    private fun describe(uri: Uri): FileInfo {
        val resolver = context.contentResolver
        val type = resolver.getType(uri)?.lowercase()
        val kind =
            when {
                type == null -> null
                type.startsWith("image/") -> MediaKind.IMAGE
                type.startsWith("video/") -> MediaKind.VIDEO
                else -> null
            }
        val size = sizeOf(resolver, uri)
        val problem =
            when {
                type == null -> "파일 종류를 알 수 없음: $uri"
                kind == null -> "사진·영상만 올릴 수 있음: $type"
                size <= 0 -> "빈 파일: $uri"
                else -> null
            }
        if (problem != null) throw UnsupportedMediaException(problem)
        return FileInfo(requireNotNull(type), size, requireNotNull(kind))
    }

    /** 크기는 OpenableColumns 로 묻고, 안 주면 파일 디스크립터로 잰다(일부 제공자는 SIZE 를 비운다). */
    private fun sizeOf(resolver: ContentResolver, uri: Uri): Long {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst() && index >= 0 && !cursor.isNull(index)) return cursor.getLong(index)
        }
        return resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    }

    private suspend fun put(url: String, uri: Uri, info: FileInfo) = withContext(Dispatchers.IO) {
        val body =
            object : RequestBody() {
                override fun contentType() = info.contentType.toMediaType()

                override fun contentLength() = info.sizeBytes

                // 재시도(리다이렉트 등) 때 다시 열 수 있도록 writeTo 안에서 스트림을 연다.
                override fun writeTo(sink: BufferedSink) {
                    val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("파일을 열 수 없음: $uri")
                    stream.source().use { sink.writeAll(it) }
                }
            }
        plainClient.newCall(Request.Builder().url(url).put(body).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("업로드 실패 HTTP ${response.code}")
        }
    }
}
