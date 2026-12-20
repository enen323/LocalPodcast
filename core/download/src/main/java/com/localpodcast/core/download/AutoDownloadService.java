package com.localpodcast.core.download;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadCandidate;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.FeedRefreshListener;
import com.localpodcast.core.model.repository.DownloadRepository;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;
import com.localpodcast.core.model.repository.FeedRepository;

import java.util.List;

/**
 * 自动下载新剧集。
 *
 * <p>仅对开启自动下载之后刷新新增的剧集生效（不回溯开启前的旧剧集），
 * 排除视频、已下载、下载中与排队中的剧集，按发布时间最新优先取至多 N 条入队。
 *
 * <p>遵守"仅 Wi-Fi"设置与并发名额、配额约束；同一剧集不会产生重复任务。
 * 手动刷新与后台刷新都会触发（通过订阅刷新回调），且不阻塞界面。
 */
public final class AutoDownloadService implements FeedRefreshListener {

    private final FeedRepository feedRepository;
    private final DownloadRepository repository;
    private final DownloadScheduler scheduler;
    private final DownloadSettingsRepository settingsRepository;
    private final Clock clock;

    public AutoDownloadService(FeedRepository feedRepository, DownloadRepository repository,
                               DownloadScheduler scheduler, DownloadSettingsRepository settingsRepository,
                               Clock clock) {
        this.feedRepository = feedRepository;
        this.repository = repository;
        this.scheduler = scheduler;
        this.settingsRepository = settingsRepository;
        this.clock = clock;
    }

    @Override
    public void onFeedRefreshed(long feedId) {
        try {
            evaluateFeed(feedId);
        } catch (RuntimeException ignored) {
            // 自动下载失败不影响刷新结果
        }
    }

    /**
     * 评估某个订阅的新增剧集。
     *
     * @return 本次入队的剧集数量
     */
    public int evaluateFeed(long feedId) {
        Feed feed = feedRepository.findFeedById(feedId);
        if (feed == null || !feed.autoDownloadEnabled) {
            return 0;
        }
        Long since = feed.autoDownloadEnabledAt;
        if (since == null) {
            // 补记开启时间：只下载此后新增的剧集，不回溯历史剧集。
            feedRepository.updateAutoDownload(feedId, true, feed.autoDownloadLimit);
            return 0;
        }
        int limit = Math.max(0, feed.autoDownloadLimit);
        if (limit == 0) {
            return 0;
        }
        List<DownloadCandidate> candidates = repository.findAutoDownloadCandidates(feedId, since);
        boolean wifiOnly = settingsRepository.isAutoDownloadWifiOnly();
        int enqueued = 0;
        for (DownloadCandidate candidate : candidates) {
            if (enqueued >= limit) {
                break;
            }
            if (candidate.isVideo()) {
                continue;
            }
            long episodeId = candidate.getEpisodeId();
            repository.markQueued(episodeId, clock.nowMillis());
            if (wifiOnly) {
                scheduler.enqueueWifiOnly(episodeId);
            } else {
                scheduler.enqueue(episodeId);
            }
            enqueued++;
        }
        return enqueued;
    }

    /**
     * 评估全部开启了自动下载的订阅。
     *
     * @return 本次入队的剧集总数
     */
    public int evaluateAllFeeds() {
        int total = 0;
        for (Feed feed : feedRepository.observeFeeds().getValue() == null
                ? java.util.Collections.<Feed>emptyList()
                : feedRepository.observeFeeds().getValue()) {
            total += evaluateFeed(feed.id);
        }
        return total;
    }
}
