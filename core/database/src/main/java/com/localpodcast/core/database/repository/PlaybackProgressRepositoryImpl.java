package com.localpodcast.core.database.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.dao.PlaybackProgressDao;
import com.localpodcast.core.database.entity.PlaybackProgressEntity;
import com.localpodcast.core.database.mapper.DomainMappers;
import com.localpodcast.core.model.PlaybackProgress;
import com.localpodcast.core.model.repository.PlaybackProgressRepository;

import java.util.concurrent.Callable;

/**
 * 播放进度仓库实现。
 *
 * <p>进度写入 {@code playback_progress} 表；已完成标记一旦写入不会被后续的普通保存覆盖，
 * 只有显式 {@link #reset(long)} 才会清除，保证“重新播放到结尾仍保持已完成”。
 */
public final class PlaybackProgressRepositoryImpl implements PlaybackProgressRepository {

    private final PlaybackProgressDao progressDao;
    private final WriteQueue writeQueue;
    private final Clock clock;

    public PlaybackProgressRepositoryImpl(PlaybackProgressDao progressDao, WriteQueue writeQueue, Clock clock) {
        this.progressDao = progressDao;
        this.writeQueue = writeQueue;
        this.clock = clock;
    }

    @Override
    public LiveData<PlaybackProgress> observeProgress(long episodeId) {
        return Transformations.map(progressDao.observe(episodeId),
                entity -> entity == null ? null : DomainMappers.toDomain(entity));
    }

    @Override
    public PlaybackProgress findProgress(long episodeId) {
        PlaybackProgressEntity entity = progressDao.findByEpisode(episodeId);
        return entity == null ? null : DomainMappers.toDomain(entity);
    }

    @Override
    public PlaybackProgress findMostRecentlyPlayed() {
        PlaybackProgressEntity entity = progressDao.findMostRecentlyPlayed();
        return entity == null ? null : DomainMappers.toDomain(entity);
    }

    @Override
    public void save(long episodeId, long positionMs, long durationMs, boolean completed) {
        write(() -> {
            long now = clock.nowMillis();
            PlaybackProgressEntity entity = progressDao.findByEpisode(episodeId);
            boolean keepCompleted = entity != null && entity.completed;
            PlaybackProgressEntity target = new PlaybackProgressEntity();
            target.episodeId = episodeId;
            target.positionMs = Math.max(0L, positionMs);
            target.durationMs = Math.max(0L, durationMs);
            target.completed = completed || keepCompleted;
            target.lastPlayedAt = now;
            target.updatedAt = now;
            progressDao.upsert(target);
            return null;
        });
    }

    @Override
    public void markCompleted(long episodeId, long durationMs) {
        write(() -> {
            long now = clock.nowMillis();
            PlaybackProgressEntity entity = progressDao.findByEpisode(episodeId);
            PlaybackProgressEntity target = new PlaybackProgressEntity();
            target.episodeId = episodeId;
            target.positionMs = entity == null ? 0L : entity.positionMs;
            target.durationMs = Math.max(0L, durationMs);
            target.completed = true;
            target.lastPlayedAt = now;
            target.updatedAt = now;
            progressDao.upsert(target);
            return null;
        });
    }

    @Override
    public void reset(long episodeId) {
        write(() -> {
            progressDao.deleteByEpisode(episodeId);
            return null;
        });
    }

    private <T> T write(Callable<T> task) {
        try {
            return writeQueue.submitAndWait(task);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("进度写操作失败", e);
        }
    }
}
