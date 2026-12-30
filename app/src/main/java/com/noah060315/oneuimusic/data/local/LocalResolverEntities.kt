package com.noah060315.oneuimusic.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "local_tracks",
    indices = [
        Index(value = ["normTitleKey"]),
        Index(value = ["primaryArtistKey"]),
    ],
)
data class LocalTrackEntity(
    @PrimaryKey val mediaStoreId: Long,
    val contentUri: String,
    val rawTitle: String,
    val rawArtist: String,
    val rawAlbum: String?,
    val normTitleKey: String,
    val primaryArtistKey: String,
    val artistTokensCsv: String,
    val versionModifiersCsv: String,
    val mimeType: String,
    val codecLabel: String,
    val formatTier: String,
    val qualityRank: Int,
    val dateModifiedSec: Long,
    val sizeBytes: Long,
)

@Entity(tableName = "local_match_overrides")
data class LocalMatchOverrideEntity(
    @PrimaryKey val videoId: String,
    val mode: String, // "PIN" or "IGNORE"
    val pinnedUri: String? = null,
    val updatedAtMs: Long,
)

@Entity(tableName = "local_play_stats")
data class LocalPlayStatEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val playCount: Int,
    val lastPlayedAtMs: Long,
)

@Entity(tableName = "local_play_events")
data class LocalPlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val videoId: String,
    val playedAtMs: Long,
    val playedLocally: Boolean,
)

data class LocalTrackSyncSnapshot(
    val mediaStoreId: Long,
    val dateModifiedSec: Long,
    val sizeBytes: Long,
)
