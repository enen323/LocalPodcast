package com.localpodcast.core.download;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadCleanupCandidate;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.repository.DownloadRepository;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 自动清理：按保留条数与超期天数删除不再需要的本地下载。
 *
 * <p>可清理项 = 已下载完成，且满足以下任一条件：
 * <ul>
 *   <li>已播完且最后播放时间超过设定天数；</li>
 *   <li>尚未听完，但超出该订阅保留的最近 N 条（更旧的那些）。</li>
 * </ul>
 *
 * <p>收藏、正在播放、下载中与排队中的项不会被清理。清理会删除本地文件并清除下载记录，
 * 已用空间与下载列表随之更新。
 */
public final class AutoCleanupService {

    /** 一天（毫秒）。 */
    public static final long DAY_MS = 24L * 60L * 60L * 1000L;

    /** 清理结果。 */
    public static final class Report {

        private final List<Long> cleanedEpisodeIds = new ArrayList<>();

        /** 被清理的剧集 id。 */
        public List<Long> getCleanedEpisodeIds() {
            return cleanedEpisodeIds;
        }

        /** 被清理的剧集数量。 */
        public int getCleanedCount() {
            return cleanedEpisodeIds.size();
        }
    }

    private final DownloadRepository repository;
    private final DownloadSettingsRepository settingsRepository;
    private final DownloadQuotaManager quotaManager;
    private final DownloadGuard guard;
    private final Clock clock;

    public AutoCleanupService(DownloadRepository repository, DownloadSettingsRepository settingsRepository,
                              DownloadQuotaManager quotaManager, DownloadGuard guard, Clock clock) {
        this.repository = repository;
        this.settingsRepository = settingsRepository;
        this.quotaManager = quotaManager;
        this.guard = guard;
        this.clock = clock;
    }

    /**
     * 执行一次清理评估。
     *
     * @return 清理结果
     */
    public Report evaluate() {
        Report report = new Report();
        if (!settingsRepository.isAutoCleanupEnabled()) {
            return report;
        }
        int keepUnplayed = Math.max(0, settingsRepository.getAutoCleanupKeepUnplayed());
        int deleteAfterDays = settingsRepository.getAutoCleanupDeleteAfterDays();
        long now = clock.nowMillis();

        List<DownloadCleanupCandidate> candidates = repository.findCleanupCandidates();
        if (candidates.isEmpty()) {
            return report;
        }

        // 按订阅分组，组内保持"发布时间倒序"（查询已排序）。
        Map<Long, List<DownloadCleanupCandidate>> byFeed = new LinkedHashMap<>();
        for (DownloadCleanupCandidate candidate : candidates) {
            List<DownloadCleanupCandidate> group = byFeed.get(candidate.getFeedId());
            if (group == null) {
                group = new ArrayList<>();
                byFeed.put(candidate.getFeedId(), group);
            }
            group.add(candidate);
        }

        for (Map.Entry<Long, List<DownloadCleanupCandidate>> entry : byFeed.entrySet()) {
            int unplayedIndex = 0;
            for (DownloadCleanupCandidate candidate : entry.getValue()) {
                if (isProtected(candidate)) {
                    continue;
                }
                if (!candidate.isCompleted()) {
                    // 未听：保留该订阅最近 N 条，更旧的清理。
                    if (unplayedIndex >= keepUnplayed) {
                        cleanup(candidate, report);
                    }
                    unplayedIndex++;
                    continue;
                }
                // 已播完：超过保留天数的清理。
                if (deleteAfterDays <= 0) {
                    continue;
                }
                Long lastPlayedAt = candidate.getLastPlayedAt();
                if (lastPlayedAt == null) {
                    continue;
                }
                long age = now - lastPlayedAt;
                if (age >= deleteAfterDays * DAY_MS) {
                    cleanup(candidate, report);
                }
            }
        }
        return report;
    }

    /** 收藏与正在播放的剧集不参与清理。 */
    private boolean isProtected(DownloadCleanupCandidate candidate) {
        if (candidate.isFavorite()) {
            return true;
        }
        return guard != null && guard.isCurrentlyPlaying(candidate.getEpisodeId());
    }

    /** 删除本地文件并清除下载记录。 */
    private void cleanup(DownloadCleanupCandidate candidate, Report report) {
        quotaManager.removeDownload(new com.localpodcast.core.model.DownloadTaskItem(
                candidate.getEpisodeId(), candidate.getFeedId(), candidate.getEpisodeTitle(), null,
                com.localpodcast.core.model.DownloadState.COMPLETED, 0L, 0L, null, null, 0, 0L, 0L,
                null, null, null));
        report.getCleanedEpisodeIds().add(candidate.getEpisodeId());
    }
}
