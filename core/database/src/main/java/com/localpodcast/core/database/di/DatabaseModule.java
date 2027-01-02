package com.localpodcast.core.database.di;

import android.content.Context;

import androidx.datastore.core.DataStore;
import androidx.datastore.core.DataStoreFactory;
import androidx.datastore.preferences.core.Preferences;
import androidx.datastore.preferences.core.PreferencesFileSerializer;
import androidx.room.Room;

import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.Migrations;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

import java.io.File;


import javax.inject.Singleton;

/**
 * 提供全局唯一的数据库实例与设置存储。
 */
@Module
@InstallIn(SingletonComponent.class)
public final class DatabaseModule {

    private DatabaseModule() {
    }

    @Provides
    @Singleton
    public static AppDatabase provideDatabase(@ApplicationContext Context context) {
        return Room.databaseBuilder(context, AppDatabase.class, "local-podcast.db")
                .addMigrations(Migrations.MIGRATION_1_2, Migrations.MIGRATION_2_3,
                        Migrations.MIGRATION_3_4, Migrations.MIGRATION_4_5,
                        Migrations.MIGRATION_5_6, Migrations.MIGRATION_6_7,
                        Migrations.MIGRATION_7_8, Migrations.MIGRATION_8_9)
                .build();
    }

    /**
     * 应用设置（DataStore Preferences）。
     *
     * <p>直接使用带 Preferences 序列化器的核心 DataStore，便于 Java 侧通过
     * ListenableFuture 适配器读写设置项。
     */
    @Provides
    @Singleton
    public static DataStore<Preferences> provideSettingsDataStore(@ApplicationContext Context context) {
        return DataStoreFactory.INSTANCE.<Preferences>create(
                PreferencesFileSerializer.INSTANCE,
                () -> new File(context.getFilesDir(), "settings.preferences_pb"));
    }
}
