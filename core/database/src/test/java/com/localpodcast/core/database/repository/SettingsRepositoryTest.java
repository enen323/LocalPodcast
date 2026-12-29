package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;

import android.content.Context;

import androidx.datastore.core.DataStore;
import androidx.datastore.core.DataStoreFactory;
import androidx.datastore.preferences.core.Preferences;
import androidx.datastore.preferences.core.PreferencesFileSerializer;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.RefreshInterval;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;

/**
 * 设置仓库单测：后台自动刷新间隔的读写与默认值。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SettingsRepositoryTest {

    private DataStoreSettingsRepository repository;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        File file = new File(context.getFilesDir(), "settings-test.preferences_pb");
        DataStore<Preferences> dataStore = DataStoreFactory.INSTANCE.<Preferences>create(
                PreferencesFileSerializer.INSTANCE,
                () -> file);
        repository = new DataStoreSettingsRepository(dataStore);
    }

    @Test
    public void defaultIntervalIsTwelveHours() {
        assertEquals(RefreshInterval.EVERY_12_HOURS, repository.getRefreshInterval());
    }

    @Test
    public void intervalCanBeChangedToSixHours() {
        repository.setRefreshInterval(RefreshInterval.EVERY_6_HOURS);

        assertEquals(RefreshInterval.EVERY_6_HOURS, repository.getRefreshInterval());
    }

    @Test
    public void intervalCanBeDisabled() {
        repository.setRefreshInterval(RefreshInterval.DISABLED);

        assertEquals(RefreshInterval.DISABLED, repository.getRefreshInterval());
        assertEquals(false, repository.getRefreshInterval().isEnabled());
    }

    @Test
    public void intervalCanBeChangedToTwentyFourHours() {
        repository.setRefreshInterval(RefreshInterval.EVERY_24_HOURS);

        assertEquals(RefreshInterval.EVERY_24_HOURS, repository.getRefreshInterval());
    }

    @Test
    public void discoverIsEnabledWithDefaultDirectoryByDefault() {
        assertEquals(true, repository.isDiscoverEnabled());
        assertEquals("https://itunes.apple.com/", repository.getDirectoryBaseUrl());
        assertEquals("us", repository.getDirectoryCountry());
    }

    @Test
    public void discoverCanBeDisabledAndDirectoryConfigured() {
        repository.setDiscoverEnabled(false);
        repository.setDirectoryBaseUrl("https://directory.example.com/api/");
        repository.setDirectoryCountry("cn");

        assertEquals(false, repository.isDiscoverEnabled());
        assertEquals("https://directory.example.com/api/", repository.getDirectoryBaseUrl());
        assertEquals("cn", repository.getDirectoryCountry());
    }

    @Test
    public void invalidDiscoverSettingsFallBackToDefaults() {
        repository.setDirectoryBaseUrl("not-a-url");
        repository.setDirectoryCountry("invalid");

        assertEquals("https://itunes.apple.com/", repository.getDirectoryBaseUrl());
        assertEquals("us", repository.getDirectoryCountry());
    }

    @Test
    public void playbackSceneDefaultsToNoneAndPersistsSelection() {
        assertEquals(PlaybackScene.NONE, repository.getPlaybackScene());

        repository.setPlaybackScene(PlaybackScene.WORKOUT);

        assertEquals(PlaybackScene.WORKOUT, repository.getPlaybackScene());

        repository.setPlaybackScene(null);

        assertEquals(PlaybackScene.NONE, repository.getPlaybackScene());
    }
}
