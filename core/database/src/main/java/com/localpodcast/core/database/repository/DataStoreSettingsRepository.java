package com.localpodcast.core.database.repository;

import androidx.datastore.core.DataStore;
import androidx.datastore.guava.GuavaDataStore;
import androidx.datastore.preferences.core.MutablePreferences;
import androidx.datastore.preferences.core.Preferences;
import androidx.datastore.preferences.core.PreferencesKeys;

import com.localpodcast.core.model.DownloadSettings;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.PlaybackSpeed;
import com.localpodcast.core.model.RefreshInterval;
import com.localpodcast.core.model.SleepTimerOption;
import com.localpodcast.core.model.repository.DiscoverSettingsRepository;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;
import com.localpodcast.core.model.repository.PlaybackSettingsRepository;
import com.localpodcast.core.model.repository.SettingsRepository;
import com.localpodcast.core.model.repository.SubscriptionNotificationSettingsRepository;

/**
 * 基于 DataStore Preferences 的设置仓库。
 *
 * <p>使用 Java 友好的 ListenableFuture 适配（{@code datastore-guava}）读写设置项。
 */
public final class DataStoreSettingsRepository implements SettingsRepository, PlaybackSettingsRepository,
        DownloadSettingsRepository, SubscriptionNotificationSettingsRepository, DiscoverSettingsRepository {

    /** 后台自动刷新间隔（小时）。 */
    public static final Preferences.Key<Integer> KEY_REFRESH_INTERVAL_HOURS =
            PreferencesKeys.intKey("refresh_interval_hours");

    /** 默认播放倍速。 */
    public static final Preferences.Key<Float> KEY_DEFAULT_SPEED =
            PreferencesKeys.floatKey("playback_default_speed");

    /** 跳过片头时长（毫秒）。 */
    public static final Preferences.Key<Integer> KEY_SKIP_INTRO_MS =
            PreferencesKeys.intKey("playback_skip_intro_ms");

    /** 跳过片尾时长（毫秒）。 */
    public static final Preferences.Key<Integer> KEY_SKIP_OUTRO_MS =
            PreferencesKeys.intKey("playback_skip_outro_ms");

    /** 是否跳过静音。 */
    public static final Preferences.Key<Boolean> KEY_SKIP_SILENCE =
            PreferencesKeys.booleanKey("playback_skip_silence");

    /** 音量增强增益（dB）。 */
    public static final Preferences.Key<Integer> KEY_VOLUME_BOOST_DB =
            PreferencesKeys.intKey("playback_volume_boost_db");

    /** 暂停后自动回退时长（毫秒）。 */
    public static final Preferences.Key<Integer> KEY_RESUME_AFTER_PAUSE_MS =
            PreferencesKeys.intKey("playback_resume_after_pause_ms");

    /** 上次选择的睡眠定时选项。 */
    public static final Preferences.Key<String> KEY_SLEEP_TIMER_OPTION =
            PreferencesKeys.stringKey("playback_sleep_timer_option");

    /** 当前播放场景。 */
    public static final Preferences.Key<String> KEY_PLAYBACK_SCENE =
            PreferencesKeys.stringKey("playback_scene");

    /** 订阅更新通知的全局开关。 */
    public static final Preferences.Key<Boolean> KEY_SUBSCRIPTION_NOTIFICATIONS_ENABLED =
            PreferencesKeys.booleanKey("subscription_notifications_enabled");

    /** 播客发现入口开关。 */
    public static final Preferences.Key<Boolean> KEY_DISCOVER_ENABLED =
            PreferencesKeys.booleanKey("discover_enabled");

    /** 可配置的播客目录源基地址。 */
    public static final Preferences.Key<String> KEY_DISCOVER_DIRECTORY_BASE_URL =
            PreferencesKeys.stringKey("discover_directory_base_url");

    /** 播客目录国家/地区代码。 */
    public static final Preferences.Key<String> KEY_DISCOVER_DIRECTORY_COUNTRY =
            PreferencesKeys.stringKey("discover_directory_country");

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

    // ---------------------------------------------------------- 下载设置

    /** 下载配额（字节）。 */
    public static final Preferences.Key<Long> KEY_DOWNLOAD_QUOTA_BYTES =
            PreferencesKeys.longKey("download_quota_bytes");

    /** 是否开启自动清理。 */
    public static final Preferences.Key<Boolean> KEY_AUTO_CLEANUP_ENABLED =
            PreferencesKeys.booleanKey("download_auto_cleanup_enabled");

    /** 自动清理保留的最近未听条数。 */
    public static final Preferences.Key<Integer> KEY_AUTO_CLEANUP_KEEP_UNPLAYED =
            PreferencesKeys.intKey("download_auto_cleanup_keep_unplayed");

    /** 自动清理的已播完超期天数。 */
    public static final Preferences.Key<Integer> KEY_AUTO_CLEANUP_DELETE_AFTER_DAYS =
            PreferencesKeys.intKey("download_auto_cleanup_delete_after_days");

    /** 自动下载是否仅在 Wi-Fi 下执行。 */
    public static final Preferences.Key<Boolean> KEY_AUTO_DOWNLOAD_WIFI_ONLY =
            PreferencesKeys.booleanKey("download_auto_download_wifi_only");

    @Override
    public long getDownloadQuotaBytes() {
        Long value = read(KEY_DOWNLOAD_QUOTA_BYTES);
        if (value == null || value < DownloadSettings.MIN_QUOTA_BYTES) {
            return DownloadSettings.DEFAULT_QUOTA_BYTES;
        }
        return value;
    }

    @Override
    public void setDownloadQuotaBytes(long bytes) {
        long target = Math.max(DownloadSettings.MIN_QUOTA_BYTES, bytes);
        write(KEY_DOWNLOAD_QUOTA_BYTES, target);
    }

    @Override
    public boolean isAutoCleanupEnabled() {
        Boolean value = read(KEY_AUTO_CLEANUP_ENABLED);
        return value != null && value;
    }

    @Override
    public void setAutoCleanupEnabled(boolean enabled) {
        write(KEY_AUTO_CLEANUP_ENABLED, enabled);
    }

    @Override
    public int getAutoCleanupKeepUnplayed() {
        Integer value = read(KEY_AUTO_CLEANUP_KEEP_UNPLAYED);
        if (value == null || value < 0) {
            return DownloadSettings.DEFAULT_KEEP_UNPLAYED;
        }
        return value;
    }

    @Override
    public void setAutoCleanupKeepUnplayed(int count) {
        write(KEY_AUTO_CLEANUP_KEEP_UNPLAYED, Math.max(0, count));
    }

    @Override
    public int getAutoCleanupDeleteAfterDays() {
        Integer value = read(KEY_AUTO_CLEANUP_DELETE_AFTER_DAYS);
        if (value == null || value < 0) {
            return DownloadSettings.DEFAULT_DELETE_AFTER_DAYS;
        }
        return value;
    }

    @Override
    public void setAutoCleanupDeleteAfterDays(int days) {
        write(KEY_AUTO_CLEANUP_DELETE_AFTER_DAYS, Math.max(0, days));
    }

    @Override
    public boolean isAutoDownloadWifiOnly() {
        Boolean value = read(KEY_AUTO_DOWNLOAD_WIFI_ONLY);
        return value == null || value;
    }

    @Override
    public void setAutoDownloadWifiOnly(boolean wifiOnly) {
        write(KEY_AUTO_DOWNLOAD_WIFI_ONLY, wifiOnly);
    }

    /** 读取单个设置项；失败时返回 null。 */
    private <T> T read(Preferences.Key<T> key) {
        try {
            return store.getDataAsync().get().get(key);
        } catch (Exception e) {
            return null;
        }
    }

    /** 写入单个设置项；失败时保持旧值。 */
    private <T> void write(Preferences.Key<T> key, T value) {
        try {
            store.updateDataAsync(preferences -> {
                MutablePreferences mutable = preferences.toMutablePreferences();
                mutable.set(key, value);
                return mutable;
            }).get();
        } catch (Exception ignored) {
            // 设置写入失败时保持旧值
        }
    }

    // ---------------------------------------------------------- 订阅更新通知设置

    @Override
    public boolean isSubscriptionNotificationsEnabled() {
        Boolean value = read(KEY_SUBSCRIPTION_NOTIFICATIONS_ENABLED);
        return value == null || value;
    }

    @Override
    public void setSubscriptionNotificationsEnabled(boolean enabled) {
        write(KEY_SUBSCRIPTION_NOTIFICATIONS_ENABLED, enabled);
    }

    // ---------------------------------------------------------- 播客发现设置

    @Override
    public boolean isDiscoverEnabled() {
        Boolean value = read(KEY_DISCOVER_ENABLED);
        return value == null || value;
    }

    @Override
    public void setDiscoverEnabled(boolean enabled) {
        write(KEY_DISCOVER_ENABLED, enabled);
    }

    @Override
    public String getDirectoryBaseUrl() {
        String value = read(KEY_DISCOVER_DIRECTORY_BASE_URL);
        return normalizeBaseUrl(value);
    }

    @Override
    public void setDirectoryBaseUrl(String baseUrl) {
        write(KEY_DISCOVER_DIRECTORY_BASE_URL, normalizeBaseUrl(baseUrl));
    }

    @Override
    public String getDirectoryCountry() {
        String value = read(KEY_DISCOVER_DIRECTORY_COUNTRY);
        return normalizeCountry(value);
    }

    @Override
    public void setDirectoryCountry(String country) {
        write(KEY_DISCOVER_DIRECTORY_COUNTRY, normalizeCountry(country));
    }

    /** 目录源地址必须为 http/https，否则回退到默认目录。 */
    private static String normalizeBaseUrl(String value) {
        if (value == null) {
            return DEFAULT_DIRECTORY_BASE_URL;
        }
        String trimmed = value.trim();
        String lower = trimmed.toLowerCase(java.util.Locale.ROOT);
        if (!(lower.startsWith("http://") || lower.startsWith("https://")) || trimmed.length() <= 8) {
            return DEFAULT_DIRECTORY_BASE_URL;
        }
        return trimmed;
    }

    /** 国家/地区代码仅接受两位字母，否则回退默认值。 */
    private static String normalizeCountry(String value) {
        if (value == null) {
            return DEFAULT_DIRECTORY_COUNTRY;
        }
        String trimmed = value.trim().toLowerCase(java.util.Locale.ROOT);
        if (trimmed.length() != 2 || !trimmed.chars().allMatch(Character::isLetter)) {
            return DEFAULT_DIRECTORY_COUNTRY;
        }
        return trimmed;
    }

    // ---------------------------------------------------------- 播放增强设置

    @Override
    public PlaybackEnhancements getEnhancements() {
        try {
            Preferences preferences = store.getDataAsync().get();
            Float speed = preferences.get(KEY_DEFAULT_SPEED);
            Integer skipIntro = preferences.get(KEY_SKIP_INTRO_MS);
            Integer skipOutro = preferences.get(KEY_SKIP_OUTRO_MS);
            Boolean skipSilence = preferences.get(KEY_SKIP_SILENCE);
            Integer volumeBoost = preferences.get(KEY_VOLUME_BOOST_DB);
            Integer resumeBack = preferences.get(KEY_RESUME_AFTER_PAUSE_MS);
            return new PlaybackEnhancements(
                    speed == null ? PlaybackSpeed.DEFAULT : speed,
                    skipIntro == null ? 0 : skipIntro,
                    skipOutro == null ? 0 : skipOutro,
                    skipSilence != null && skipSilence,
                    volumeBoost == null ? 0 : volumeBoost,
                    resumeBack == null ? 0 : resumeBack);
        } catch (Exception e) {
            return PlaybackEnhancements.defaults();
        }
    }

    @Override
    public void setEnhancements(PlaybackEnhancements enhancements) {
        PlaybackEnhancements target = enhancements == null
                ? PlaybackEnhancements.defaults() : enhancements;
        try {
            store.updateDataAsync(preferences -> {
                MutablePreferences mutable = preferences.toMutablePreferences();
                mutable.set(KEY_DEFAULT_SPEED, target.getDefaultSpeed());
                mutable.set(KEY_SKIP_INTRO_MS, target.getSkipIntroMs());
                mutable.set(KEY_SKIP_OUTRO_MS, target.getSkipOutroMs());
                mutable.set(KEY_SKIP_SILENCE, target.isSkipSilence());
                mutable.set(KEY_VOLUME_BOOST_DB, target.getVolumeBoostDb());
                mutable.set(KEY_RESUME_AFTER_PAUSE_MS, target.getResumeAfterPauseMs());
                return mutable;
            }).get();
        } catch (Exception ignored) {
            // 设置写入失败时保持旧值
        }
    }

    @Override
    public float getDefaultSpeed() {
        return getEnhancements().getDefaultSpeed();
    }

    @Override
    public void setDefaultSpeed(float speed) {
        PlaybackEnhancements current = getEnhancements();
        setEnhancements(new PlaybackEnhancements(speed, current.getSkipIntroMs(), current.getSkipOutroMs(),
                current.isSkipSilence(), current.getVolumeBoostDb(), current.getResumeAfterPauseMs()));
    }

    @Override
    public SleepTimerOption getSleepTimerOption() {
        try {
            Preferences preferences = store.getDataAsync().get();
            String value = preferences.get(KEY_SLEEP_TIMER_OPTION);
            if (value == null) {
                return SleepTimerOption.OFF;
            }
            try {
                return SleepTimerOption.valueOf(value);
            } catch (IllegalArgumentException e) {
                return SleepTimerOption.OFF;
            }
        } catch (Exception e) {
            return SleepTimerOption.OFF;
        }
    }

    @Override
    public void setSleepTimerOption(SleepTimerOption option) {
        SleepTimerOption target = option == null ? SleepTimerOption.OFF : option;
        try {
            store.updateDataAsync(preferences -> {
                MutablePreferences mutable = preferences.toMutablePreferences();
                mutable.set(KEY_SLEEP_TIMER_OPTION, target.name());
                return mutable;
            }).get();
        } catch (Exception ignored) {
            // 设置写入失败时保持旧值
        }
    }

    @Override
    public PlaybackScene getPlaybackScene() {
        try {
            Preferences preferences = store.getDataAsync().get();
            return PlaybackScene.fromName(preferences.get(KEY_PLAYBACK_SCENE));
        } catch (Exception e) {
            return PlaybackScene.NONE;
        }
    }

    @Override
    public void setPlaybackScene(PlaybackScene scene) {
        PlaybackScene target = PlaybackScene.normalize(scene);
        try {
            store.updateDataAsync(preferences -> {
                MutablePreferences mutable = preferences.toMutablePreferences();
                mutable.set(KEY_PLAYBACK_SCENE, target.name());
                return mutable;
            }).get();
        } catch (Exception ignored) {
            // 设置写入失败时保持旧值
        }
    }
}
