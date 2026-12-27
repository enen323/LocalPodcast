package com.localpodcast.core.knowledge.di;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.knowledge.KnowledgeRepositoryImpl;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.KnowledgeRepository;
import com.localpodcast.core.network.FeedHttpClient;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/**
 * 播客知识库依赖绑定。
 */
@Module
@InstallIn(SingletonComponent.class)
public final class KnowledgeModule {

    private KnowledgeModule() {
    }

    @Provides
    @Singleton
    public static KnowledgeRepository provideKnowledgeRepository(AppDatabase database,
                                                                 EpisodeRepository episodeRepository,
                                                                 FeedRepository feedRepository,
                                                                 FeedHttpClient httpClient,
                                                                 WriteQueue writeQueue,
                                                                 Clock clock) {
        return new KnowledgeRepositoryImpl(database.knowledgeDao(), episodeRepository,
                feedRepository, httpClient, writeQueue, clock);
    }
}
