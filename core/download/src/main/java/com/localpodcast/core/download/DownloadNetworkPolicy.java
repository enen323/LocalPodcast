package com.localpodcast.core.download;

/**
 * 下载任务的网络要求。
 *
 * <p>后台任务框架的网络约束在未验证的网络上永远不满足，因此网络要求由
 * {@link NetworkAvailability} 在任务执行前判断，这里只描述"要求什么"。
 */
public enum DownloadNetworkPolicy {

    /** 任意可用网络。 */
    ANY,

    /** 仅在不计费网络（Wi-Fi）上下载。 */
    UNMETERED
}
