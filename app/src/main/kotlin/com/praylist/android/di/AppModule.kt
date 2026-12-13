/*
 * 파일 목적: 특정 기능에 속하지 않는 앱 공용 의존성(지금은 시계)을 제공한다.
 */
package com.praylist.android.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

/** 앱 공용 의존성 모듈. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    /** @return 시스템 시계(UTC). 저장소들은 Instant.now() 대신 이것을 써서 테스트에서 시간을 고정할 수 있게 한다. */
    @Provides
    fun provideClock(): Clock = Clock.systemUTC()
}
