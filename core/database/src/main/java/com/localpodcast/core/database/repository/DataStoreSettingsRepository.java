package com.localpodcast.core.database.repository;

import androidx.datastore.core.DataStore;
import androidx.datastore.guava.GuavaDataStore;
import androidx.datastore.preferences.core.MutablePreferences;
import androidx.datastore.preferences.core.Preferences;
import androidx.datastore.preferences.core.PreferencesKeys;

import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackSpeed;
import com.localpodcast.core.model.RefreshInterval;
import com.localpodcast.core.model.SleepTimerOption;
import com.localpodcast.core.model.repository.PlaybackSettingsRepository;
import com.localpodcast.core.model.repository.SettingsRepository;

/**
 * 基于 DataStore Preferences 的设置仓库。
 *
 * <p>使用 Java 友好的 ListenableFuture 适配（{@code datastore-guava}）读写设置项。
 */
public final class DataStoreSettingsRepository implements SettingsRepository, PlaybackSettingsRepository {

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
}
