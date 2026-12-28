package com.localpodcast.core.model.repository;

/**
 * 播客发现的本地设置：总开关与可配置的目录源地址。
 */
public interface DiscoverSettingsRepository {

    /** 默认目录源地址（iTunes Search API）。 */
    String DEFAULT_DIRECTORY_BASE_URL = "https://itunes.apple.com/";

    /** 默认目录国家/地区代码。 */
    String DEFAULT_DIRECTORY_COUNTRY = "us";

    /** 是否开启播客发现入口，默认开启。 */
    boolean isDiscoverEnabled();

    /** 设置播客发现总开关。 */
    void setDiscoverEnabled(boolean enabled);

    /** 目录源基地址（需以 http/https 开头）。 */
    String getDirectoryBaseUrl();

    /** 设置目录源基地址；非法或空白时恢复默认值。 */
    void setDirectoryBaseUrl(String baseUrl);

    /** 目录国家/地区代码（如 us、cn）。 */
    String getDirectoryCountry();

    /** 设置目录国家/地区代码；空白或非法时恢复默认值。 */
    void setDirectoryCountry(String country);
}
