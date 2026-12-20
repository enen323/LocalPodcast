package com.localpodcast.core.database.repository;

import androidx.datastore.core.DataStore;
import androidx.datastore.guava.GuavaDataStore;
import androidx.datastore.preferences.core.MutablePreferences;
import androidx.datastore.preferences.core.Preferences;
import androidx.datastore.preferences.core.PreferencesKeys;

import com.localpodcast.core.model.RefreshInterval;
import com.localpodcast.core.model.repository.SettingsRepository;

/**
 * 基于 DataStore Preferences 的设置仓库。
 *
 * <p>使用 Java 友好的 ListenableFuture 适配（{@code datastore-guava}）读写设置项。
 */
public final class DataStoreSettingsRepository implements SettingsRepository {

    /** 后台自动刷新间隔（小时）。 */
    public static final Preferences.Key<Integer> KEY_REFRESH_INTERVAL_HOURS =
            PreferencesKeys.intKey("refresh_interval_hours");

    private final GuavaDataStore<Preferences> store;

    public DataStoreSettingsRepository(DataStore<Preferences> dataStore) {
        this.store = GuavaDataStore.from(dataStore);
    }

    @Override
    public RefreshInterval getRefreshInterval() {
        try {
            Preferences preferences = store.getDataAsync().get();
            Integer hours = preferences.get(KEY_REFRESH_INTERVAL_HOURS);
            if (hours == null) {
                return RefreshInterval.DEFAULT;
            }
            return RefreshInterval.fromHours(hours);
        } catch (Exception e) {
            return RefreshInterval.DEFAULT;
        }
    }

    @Override
    public void setRefreshInterval(RefreshInterval interval) {
        RefreshInterval target = interval == null ? RefreshInterval.DEFAULT : interval;
        try {
            store.updateDataAsync(preferences -> {
                MutablePreferences mutable = preferences.toMutablePreferences();
                mutable.set(KEY_REFRESH_INTERVAL_HOURS, target.getHours());
                return mutable;
            }).get();
        } catch (Exception ignored) {
            // 设置写入失败时保持旧值
        }
    }
}
