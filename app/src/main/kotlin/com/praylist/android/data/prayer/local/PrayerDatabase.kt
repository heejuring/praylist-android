/*
 * 파일 목적: 기도제목 오프라인 캐시(Room). 서버에서 마지막으로 받은 목록을 폰에 저장해 두고, 앱을 켤 때 서버 응답을
 * 기다리지 않고 바로 보여 준다. (기획서 07 "데이터·상태": Room 캐시, 기술 스택 "오프라인에서도 오늘의 기도를 보여 주기")
 *
 * 설계:
 *  - 기도제목은 서버 응답(Prayer) 그대로를 JSON 문자열로 저장한다. 필드가 늘어도 테이블을 바꾸지 않는다.
 *    검색·정렬에 쓰는 몇 가지(status, isPinned, createdAt)만 열로 뽑아 둔다.
 *  - 캐시는 "진실의 원본" 이 아니다. 원본은 서버다. 체크·수정은 서버가 받아 준 뒤 캐시를 갱신한다(쓰기 대기열 없음).
 *  - 다른 계정으로 로그인하면 전부 지운다(userId 열로 구분).
 */
package com.praylist.android.data.prayer.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert

/**
 * 캐시된 기도제목 한 개.
 *
 * @property id 기도제목 UUID.
 * @property userId 이 캐시의 주인(로그인 사용자).
 * @property status `praying` | `answered`.
 * @property isPinned 정렬용.
 * @property createdAt 정렬용(ISO-8601 문자열은 사전순 = 시간순).
 * @property json 서버 응답 그대로.
 */
@Entity(tableName = "prayers")
data class PrayerEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val status: String,
    val isPinned: Boolean,
    val createdAt: String,
    val json: String,
)

/** 기도제목 캐시 접근. */
@Dao
interface PrayerDao {
    /**
     * @param userId 사용자.
     * @return 그 사용자의 캐시 전체. 고정 먼저, 최신순.
     */
    @Query("SELECT * FROM prayers WHERE userId = :userId ORDER BY isPinned DESC, createdAt DESC")
    suspend fun all(userId: String): List<PrayerEntity>

    /** @param rows 넣거나 바꿀 행. */
    @Upsert
    suspend fun upsertAll(rows: List<PrayerEntity>)

    /** @param id 지울 기도제목. */
    @Query("DELETE FROM prayers WHERE id = :id")
    suspend fun delete(id: String)

    /** 전부 지운다(로그아웃·계정 변경). */
    @Query("DELETE FROM prayers")
    suspend fun clear()

    /**
     * 서버 목록으로 통째로 바꾼다. 지우고 넣는 두 단계를 한 트랜잭션으로 묶어 중간 상태가 보이지 않게 한다.
     *
     * @param rows 서버에서 받은 전체.
     */
    @Transaction
    suspend fun replaceAll(rows: List<PrayerEntity>) {
        clear()
        upsertAll(rows)
    }
}

/** 앱의 Room DB. 현재는 기도제목 캐시 표 하나. */
@Database(entities = [PrayerEntity::class], version = 1, exportSchema = true)
abstract class PrayerDatabase : RoomDatabase() {
    /** @return 기도제목 캐시 DAO. */
    abstract fun prayerDao(): PrayerDao
}
