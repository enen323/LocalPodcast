package com.localpodcast.feature.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadSettings;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.repository.DiscoverSettingsRepository;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;
import com.localpodcast.core.model.repository.PlaybackSceneController;
import com.localpodcast.core.model.repository.SubscriptionNotificationSettingsRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

/**
 * 设置页 ViewModel 单测：下载配额、自动清理策略与"仅 Wi-Fi"开关的读写与持久化。
 */
public class SettingsViewModelTest {

    private static final long FIXED_NOW = 42L;

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private FakeSettingsRepository settings;
    private DownloadService downloadService;
    private PlaybackSceneController playbackController;
    private SettingsViewModel viewModel;

    @Before
    public void setUp() {
        settings = new FakeSettingsRepository();
        downloadService = mock(DownloadService.class);
        playbackController = mock(PlaybackSceneController.class);
        when(playbackController.getPlaybackScene())
                .thenReturn(new MutableLiveData<>(PlaybackScene.NONE));
        viewModel = new SettingsViewModel(settings, settings, settings, downloadService,
                Runnable::run, fixedClock(), playbackController);
    }

    @Test
    public void loadingStartsDisabled() {
        assertFalse(Boolean.TRUE.equals(viewModel.getLoading().getValue()));
    }

    @Test
    public void refreshedAtComesFromInjectedClock() {
        assertEquals(Long.valueOf(FIXED_NOW), viewModel.getRefreshedAt().getValue());
    }

    @Test
    public void quotaIsReadFromTheRepository() {
        settings.quotaBytes = 500L * 1024L * 1024L;

        viewModel.reload();

        SettingsUiState state = viewModel.getState().getValue();
        assertNotNull(state);
        assertEquals(500L * 1024L * 1024L, state.getQuotaBytes());
    }

    @Test
    public void changingQuotaDelegatesToDownloadServiceSoEvictionRuns() {
        viewModel.setQuotaBytes(2L * 1024L * 1024L * 1024L);

        verify(downloadService).setQuotaBytes(2L * 1024L * 1024L * 1024L);
    }

    @Test
    public void autoCleanupSwitchIsPersisted() {
        viewModel.setAutoCleanupEnabled(true);

        assertTrue(settings.autoCleanupEnabled);
    }

    @Test
    public void keepUnplayedCountIsPersisted() {
        viewModel.setKeepUnplayedCount(5);

        assertEquals(5, settings.keepUnplayed);
    }

    @Test
    public void deleteAfterDaysIsPersisted() {
        viewModel.setDeleteAfterDays(14);

        assertEquals(14, settings.deleteAfterDays);
    }

    @Test
    public void wifiOnlySwitchIsPersisted() {
        viewModel.setAutoDownloadWifiOnly(false);

        assertFalse(settings.wifiOnly);
    }

    @Test
    public void subscriptionNotificationsSwitchIsPersisted() {
        viewModel.setSubscriptionNotificationsEnabled(false);

        assertFalse(settings.subscriptionNotifications);
        assertFalse(viewModel.getState().getValue().isSubscriptionNotificationsEnabled());
    }

    @Test
    public void discoverSwitchIsPersisted() {
        viewModel.setDiscoverEnabled(false);

        assertFalse(settings.discoverEnabled);
        assertFalse(viewModel.getState().getValue().isDiscoverEnabled());
    }

    @Test
    public void directoryBaseUrlIsPersistedWhenValid() {
        viewModel.setDirectoryBaseUrl("https://directory.example.com/api/");

        assertEquals("https://directory.example.com/api/", settings.directoryBaseUrl);
        assertEquals("https://directory.example.com/api/",
                viewModel.getState().getValue().getDirectoryBaseUrl());
    }

    @Test
    public void invalidDirectoryBaseUrlIsRejectedWithoutPersisting() {
        settings.directoryBaseUrl = "https://itunes.apple.com/";

        viewModel.setDirectoryBaseUrl("not-a-url");

        assertEquals("https://itunes.apple.com/", settings.directoryBaseUrl);
        assertEquals("目录源地址需以 http/https 开头",
                viewModel.getMessages().getValue().consume());
    }

    @Test
    public void stateReflectsTheStoredSettings() {
        settings.autoCleanupEnabled = true;
        settings.keepUnplayed = 5;
        settings.deleteAfterDays = 14;
        settings.wifiOnly = false;

        viewModel.reload();

        SettingsUiState state = viewModel.getState().getValue();
        assertNotNull(state);
        assertTrue(state.isAutoCleanupEnabled());
        assertEquals(5, state.getKeepUnplayedCount());
        assertEquals(14, state.getDeleteAfterDays());
        assertFalse(state.isAutoDownloadWifiOnly());
    }

    @Test
    public void playbackSceneDefaultsToNoneAndIsExposed() {
        assertEquals(PlaybackScene.NONE, viewModel.getPlaybackScene().getValue());
    }

    @Test
    public void changingPlaybackSceneIsForwardedToTheController() {
        viewModel.setPlaybackScene(PlaybackScene.BEDSIDE);

        verify(playbackController).setPlaybackScene(PlaybackScene.BEDSIDE);
        assertEquals("播放场景已更新", viewModel.getMessages().getValue().consume());
    }

    @Test
    public void quotaPresetsCoverTheRequiredOptions() {
        assertEquals(4, SettingsViewModel.QUOTA_PRESETS.length);
        assertEquals(500L * 1024L * 1024L, SettingsViewModel.QUOTA_PRESETS[0]);
        assertEquals(1L * 1024L * 1024L * 1024L, SettingsViewModel.QUOTA_PRESETS[1]);
        assertEquals(2L * 1024L * 1024L * 1024L, SettingsViewModel.QUOTA_PRESETS[2]);
        assertEquals(5L * 1024L * 1024L * 1024L, SettingsViewModel.QUOTA_PRESETS[3]);
        assertEquals(DownloadSettings.DEFAULT_QUOTA_BYTES, SettingsViewModel.defaultQuotaBytes());
    }

    private static Clock fixedClock() {
        return () -> FIXED_NOW;
    }

    /** 设置仓库替身。 */
    private static final class FakeSettingsRepository implements DownloadSettingsRepository,
            SubscriptionNotificationSettingsRepository, DiscoverSettingsRepository {

        long quotaBytes = DownloadSettings.DEFAULT_QUOTA_BYTES;
        boolean autoCleanupEnabled;
        int keepUnplayed = DownloadSettings.DEFAULT_KEEP_UNPLAYED;
        int deleteAfterDays = DownloadSettings.DEFAULT_DELETE_AFTER_DAYS;
        boolean wifiOnly = true;
        boolean subscriptionNotifications = true;
        boolean discoverEnabled = true;
        String directoryBaseUrl = DEFAULT_DIRECTORY_BASE_URL;
        String directoryCountry = DEFAULT_DIRECTORY_COUNTRY;

        @Override
        public long getDownloadQuotaBytes() {
            return quotaBytes;
        }

        @Override
        public void setDownloadQuotaBytes(long bytes) {
            quotaBytes = bytes;
        }

        @Override
        public boolean isAutoCleanupEnabled() {
            return autoCleanupEnabled;
        }

        @Override
        public void setAutoCleanupEnabled(boolean enabled) {
            autoCleanupEnabled = enabled;
        }

        @Override
        public int getAutoCleanupKeepUnplayed() {
            return keepUnplayed;
        }

        @Override
        public void setAutoCleanupKeepUnplayed(int count) {
            keepUnplayed = count;
        }

        @Override
        public int getAutoCleanupDeleteAfterDays() {
            return deleteAfterDays;
        }

        @Override
        public void setAutoCleanupDeleteAfterDays(int days) {
            deleteAfterDays = days;
        }

        @Override
        public boolean isAutoDownloadWifiOnly() {
            return wifiOnly;
        }

        @Override
        public void setAutoDownloadWifiOnly(boolean wifiOnly) {
            this.wifiOnly = wifiOnly;
        }

        @Override
        public boolean isSubscriptionNotificationsEnabled() {
            return subscriptionNotifications;
        }

        @Override
        public void setSubscriptionNotificationsEnabled(boolean enabled) {
            subscriptionNotifications = enabled;
        }

        @Override
        public boolean isDiscoverEnabled() {
            return discoverEnabled;
        }

        @Override
        public void setDiscoverEnabled(boolean enabled) {
            discoverEnabled = enabled;
        }

        @Override
        public String getDirectoryBaseUrl() {
            return directoryBaseUrl;
        }

        @Override
        public void setDirectoryBaseUrl(String baseUrl) {
            directoryBaseUrl = baseUrl;
        }

        @Override
        public String getDirectoryCountry() {
            return directoryCountry;
        }

        @Override
        public void setDirectoryCountry(String country) {
            directoryCountry = country;
        }
    }
}
