package com.localpodcast.core.common.di;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.common.time.SystemClock;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/**
 * 提供与业务无关的基础能力（时钟）。
 */
@Module
@InstallIn(SingletonComponent.class)
public final class CommonModule {

    private CommonModule() {
    }

    @Provides
    @Singleton
    public static Clock provideClock() {
        return new SystemClock();
    }
}
