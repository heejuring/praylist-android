/*
 * 파일 목적: 테스트용 메모리 PrayerDao. Room 없이 저장소의 "디스크 캐시" 동작을 확인한다.
 */
package com.praylist.android.data.prayer

import com.praylist.android.data.prayer.local.PrayerDao
import com.praylist.android.data.prayer.local.PrayerEntity

/** 맵 하나로 흉내 낸 DAO. 정렬 규칙(고정 먼저, 최신순)은 실제 쿼리와 같게 맞춘다. */
class FakePrayerDao : PrayerDao {
    /** 현재 저장된 행. 테스트가 직접 들여다본다. */
    val rows = linkedMapOf<String, PrayerEntity>()

    override suspend fun all(userId: String): List<PrayerEntity> = rows.values.filter {
        it.userId == userId
    }.sortedWith(compareByDescending<PrayerEntity> { it.isPinned }.thenByDescending { it.createdAt })

    override suspend fun upsertAll(rows: List<PrayerEntity>) {
        rows.forEach { this.rows[it.id] = it }
    }

    override suspend fun delete(id: String) {
        rows.remove(id)
    }

    override suspend fun clear() {
        rows.clear()
    }
}
