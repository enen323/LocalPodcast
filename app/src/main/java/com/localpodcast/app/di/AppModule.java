package com.localpodcast.app.di;

import com.localpodcast.app.SubscriptionUpdateNotifierImpl;
import com.localpodcast.core.model.repository.SubscriptionUpdateNotifier;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/**
 * 宿主应用提供的通知发布实现绑定。
 */
@Module
@InstallIn(SingletonComponent.class)
public abstract class AppModule {

    @Binds
    @Singleton
    abstract SubscriptionUpdateNotifier bindSubscriptionUpdateNotifier(
            SubscriptionUpdateNotifierImpl impl);
}
