/*
 * 파일 목적: 인터페이스 [SocialLoginClient]를 실제 SDK 구현으로 연결하고.
 *
 * 이 파일이 존재하는 이유:
 *  - ViewModel은 인터페이스만 알고, 앱 실행 시에는 Hilt가 이 바인딩으로 실제 구현을 넣는다.
 *    테스트에서는 ViewModel 생성자에 가짜를 직접 넣는다.
 */
package com.praylist.android.di

import com.praylist.android.data.auth.SdkSocialLoginClient
import com.praylist.android.data.auth.SocialLoginClient
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 로그인 관련 바인딩 모듈. */
@Module
@InstallIn(SingletonComponent::class)
interface AuthModule {
    /**
     * @param impl 카카오 SDK·Credential Manager 구현.
     * @return 앱 전체가 쓰는 [SocialLoginClient].
     */
    @Binds
    fun bindSocialLoginClient(impl: SdkSocialLoginClient): SocialLoginClient
}
