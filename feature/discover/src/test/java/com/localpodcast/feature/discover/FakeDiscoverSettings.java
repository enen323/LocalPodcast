package com.localpodcast.feature.discover;

import com.localpodcast.core.model.repository.DiscoverSettingsRepository;

/**
 * 测试替身：播客发现设置。
 */
class FakeDiscoverSettings implements DiscoverSettingsRepository {

    boolean enabled = true;
    String baseUrl = DEFAULT_DIRECTORY_BASE_URL;
    String country = DEFAULT_DIRECTORY_COUNTRY;

    @Override
    public boolean isDiscoverEnabled() {
        return enabled;
    }

    @Override
    public void setDiscoverEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public String getDirectoryBaseUrl() {
        return baseUrl;
    }

    @Override
    public void setDirectoryBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    @Override
    public String getDirectoryCountry() {
        return country;
    }

    @Override
    public void setDirectoryCountry(String country) {
        this.country = country;
    }
}
