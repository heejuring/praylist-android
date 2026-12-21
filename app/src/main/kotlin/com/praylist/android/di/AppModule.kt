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
    /**
     * @return 기기 시간대의 시스템 시계. 저장소들은 Instant.now() 대신 이것을 써서 테스트에서 시간을 고정할 수 있게 한다.
     *   시간대가 UTC 면 "오늘" 날짜(PrayerRepository.today)가 한국 새벽 0~9시에 어제로 나와 체크가 어제 날짜로 기록되므로,
     *   반드시 기기 시간대를 쓴다.
     */
    @Provides
    fun provideClock(): Clock = Clock.systemDefaultZone()
}
