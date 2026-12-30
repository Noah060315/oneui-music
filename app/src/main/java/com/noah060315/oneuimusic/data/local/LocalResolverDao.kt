package com.noah060315.oneuimusic.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalResolverDao {

    @Query("SELECT * FROM local_tracks WHERE normTitleKey = :normTitleKey")
    suspend fun findByNormTitle(normTitleKey: String): List<LocalTrackEntity>

    @Query("SELECT * FROM local_tracks WHERE primaryArtistKey = :primaryArtistKey")
    suspend fun findByPrimaryArtist(primaryArtistKey: String): List<LocalTrackEntity>

    @Query("SELECT * FROM local_tracks WHERE contentUri = :contentUri LIMIT 1")
    suspend fun findByContentUri(contentUri: String): LocalTrackEntity?

    @Query("SELECT mediaStoreId, dateModifiedSec, sizeBytes FROM local_tracks")
    suspend fun getAllSyncSnapshots(): List<LocalTrackSyncSnapshot>

    @Query("SELECT * FROM local_tracks ORDER BY rawTitle COLLATE NOCASE ASC")
    suspend fun getAllTracks(): List<LocalTrackEntity>

    @Query("SELECT COUNT(*) FROM local_tracks")
    fun observeTrackCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM local_tracks")
    suspend fun countTracks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<LocalTrackEntity>)

    @Query("DELETE FROM local_tracks WHERE mediaStoreId IN (:ids)")
    suspend fun deleteByMediaStoreIds(ids: List<Long>)

    @Query("DELETE FROM local_tracks WHERE contentUri = :contentUri")
    suspend fun deleteByContentUri(contentUri: String)

    @Transaction
    suspend fun applySyncDelta(
        upserts: List<LocalTrackEntity>,
        deletedIds: List<Long>,
    ) {
        if (upserts.isNotEmpty()) {
            upserts.chunked(200).forEach { upsertTracks(it) }
        }
        if (deletedIds.isNotEmpty()) {
            deletedIds.chunked(400).forEach { deleteByMediaStoreIds(it) }
        }
    }

    @Query("SELECT * FROM local_match_overrides WHERE videoId = :videoId LIMIT 1")
    suspend fun getOverride(videoId: String): LocalMatchOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOverride(override: LocalMatchOverrideEntity)

    @Query("DELETE FROM local_match_overrides WHERE videoId = :videoId")
    suspend fun deleteOverride(videoId: String)

    @Query("SELECT * FROM local_play_stats WHERE videoId = :videoId LIMIT 1")
    suspend fun getPlayStat(videoId: String): LocalPlayStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayStat(stat: LocalPlayStatEntity)

    @Insert
    suspend fun insertPlayEvent(event: LocalPlayEventEntity)

    @Query("SELECT * FROM local_play_stats ORDER BY playCount DESC, lastPlayedAtMs DESC LIMIT :limit")
    suspend fun getMostPlayed(limit: Int = 30): List<LocalPlayStatEntity>

    @Transaction
    suspend fun recordPlay(
        videoId: String,
        title: String,
        artist: String,
        thumbnailUrl: String?,
        playedLocally: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val existing = getPlayStat(videoId)
        val nextCount = (existing?.playCount ?: 0) + 1
        upsertPlayStat(
            LocalPlayStatEntity(
                videoId = videoId,
                title = title,
                artist = artist,
                thumbnailUrl = thumbnailUrl ?: existing?.thumbnailUrl,
                playCount = nextCount,
                lastPlayedAtMs = nowMs,
            ),
        )
        insertPlayEvent(
            LocalPlayEventEntity(
                videoId = videoId,
                playedAtMs = nowMs,
                playedLocally = playedLocally,
            ),
        )
    }
}
