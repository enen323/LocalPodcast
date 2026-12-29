package com.localpodcast.core.common.di;

import android.content.Context;

import com.localpodcast.core.common.concurrent.SerialTaskRunner;
import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.file.NoteImageStore;
import com.localpodcast.core.common.file.OpmlFileStore;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.common.time.LocalTimeProvider;
import com.localpodcast.core.common.time.SystemClock;
import com.localpodcast.core.common.time.SystemLocalTimeProvider;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/**
 * 提供与业务无关的基础能力（时钟、后台任务执行器、文件读写）。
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

    /**
     * 本地时间：统计按本地时区切日聚合时使用。
     */
    @Provides
    @Singleton
    public static LocalTimeProvider provideLocalTimeProvider() {
        return new SystemLocalTimeProvider();
    }

    /** 后台任务执行器：耗时工作统一放这里，避免阻塞主线程。 */
    @Provides
    @Singleton
    public static TaskRunner provideTaskRunner() {
        return new SerialTaskRunner();
    }

    /** OPML 文件读写。 */
    @Provides
    @Singleton
    public static OpmlFileStore provideOpmlFileStore(@ApplicationContext Context context) {
        return new OpmlFileStore(context);
    }

    /** 笔记图片附件存储：应用专属外部目录，无需存储权限。 */
    @Provides
    @Singleton
    public static NoteImageStore provideNoteImageStore(@ApplicationContext Context context) {
        return new NoteImageStore(context);
    }
}
