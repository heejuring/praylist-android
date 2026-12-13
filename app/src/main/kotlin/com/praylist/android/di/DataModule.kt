/*
 * 파일 목적: 기기 DB(Room)와 DAO 를 Hilt 에 등록한다.
 */
package com.praylist.android.di

import android.content.Context
import androidx.room.Room
import com.praylist.android.data.prayer.local.PrayerDao
import com.praylist.android.data.prayer.local.PrayerDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** 로컬 데이터 모듈. */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    /**
     * @param context 앱 Context.
     * @return 앱 전체에서 하나인 DB. 파일 이름 praylist.db.
     */
    @Provides
    @Singleton
    fun providePrayerDatabase(@ApplicationContext context: Context): PrayerDatabase = Room
        .databaseBuilder(context, PrayerDatabase::class.java, "praylist.db")
        // 캐시일 뿐이라 스키마가 바뀌면 지우고 새로 받는 편이 안전하다(원본은 서버).
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    /**
     * @param db DB.
     * @return 기도제목 캐시 DAO.
     */
    @Provides
    fun providePrayerDao(db: PrayerDatabase): PrayerDao = db.prayerDao()
}
