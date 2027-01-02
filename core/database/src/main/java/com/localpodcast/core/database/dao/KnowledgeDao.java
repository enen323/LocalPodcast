package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import com.localpodcast.core.database.entity.EpisodeTranscriptEntity;
import com.localpodcast.core.database.entity.KnowledgeCardEntity;
import com.localpodcast.core.database.entity.TranscriptChunkEntity;

import java.util.List;

/**
 * 转写、分块索引与知识卡片的读写接口。
 */
@Dao
public interface KnowledgeDao {

    @Query("SELECT * FROM episode_transcripts WHERE episode_id = :episodeId")
    EpisodeTranscriptEntity findTranscript(long episodeId);

    @Query("SELECT * FROM episode_transcripts WHERE episode_id = :episodeId")
    LiveData<EpisodeTranscriptEntity> observeTranscript(long episodeId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void saveTranscript(EpisodeTranscriptEntity transcript);

    @Query("DELETE FROM episode_transcripts WHERE episode_id = :episodeId")
    void deleteTranscript(long episodeId);

    @Query("SELECT COUNT(*) FROM episode_transcripts")
    int countTranscripts();

    @Query("SELECT * FROM transcript_chunks WHERE episode_id = :episodeId ORDER BY start_ms ASC, id ASC")
    List<TranscriptChunkEntity> getChunksByEpisode(long episodeId);

    @Query("SELECT * FROM transcript_chunks ORDER BY episode_id ASC, start_ms ASC, id ASC")
    List<TranscriptChunkEntity> getAllChunks();

    @Query("DELETE FROM transcript_chunks WHERE episode_id = :episodeId")
    void deleteChunksByEpisode(long episodeId);

    @Insert
    void insertChunks(List<TranscriptChunkEntity> chunks);

    /** 事务化替换单集分块索引，避免读写并发看到半更新状态。 */
    @Transaction
    default void replaceChunks(long episodeId, List<TranscriptChunkEntity> chunks) {
        deleteChunksByEpisode(episodeId);
        insertChunks(chunks);
    }

    @Query("SELECT * FROM knowledge_cards WHERE episode_id = :episodeId")
    KnowledgeCardEntity findCard(long episodeId);

    @Query("SELECT * FROM knowledge_cards WHERE episode_id = :episodeId")
    LiveData<KnowledgeCardEntity> observeCard(long episodeId);

    @Query("SELECT * FROM knowledge_cards ORDER BY generated_at DESC, episode_id DESC")
    LiveData<List<KnowledgeCardEntity>> observeCards();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void saveCard(KnowledgeCardEntity card);

    @Query("DELETE FROM knowledge_cards WHERE episode_id = :episodeId")
    void deleteCard(long episodeId);
}
