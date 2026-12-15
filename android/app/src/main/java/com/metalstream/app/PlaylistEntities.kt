package com.metalstream.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.metalstream.app.Song

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    val playlistId: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Double,
    val fileName: String,
    val streamUrl: String
)

// Tabela associativa para a relação Muitos-para-Muitos
@Entity(
    tableName = "playlist_track_cross_ref",
    primaryKeys = ["playlistId", "trackId"]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    @ColumnInfo(index = true)
    val trackId: String,
    val addedAt: Long = System.currentTimeMillis()
)

// Modelo combinado que o Room preenche automaticamente ao fazer JOIN
data class PlaylistWithTracks(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "playlistId",
        entityColumn = "trackId",
        associateBy = Junction(PlaylistTrackCrossRef::class)
    )
    val tracks: List<TrackEntity>
)

// Funções auxiliares para converter entre o modelo da API (Song) e o da Base de Dados (TrackEntity)
fun Song.toTrackEntity(): TrackEntity = TrackEntity(
    trackId = id,
    title = title,
    artist = artist,
    album = album,
    durationSeconds = durationSeconds,
    fileName = fileName,
    streamUrl = streamUrl
)

fun TrackEntity.toSong(): Song = Song(
    id = trackId,
    title = title,
    artist = artist,
    album = album,
    durationSeconds = durationSeconds,
    fileName = fileName,
    streamUrl = streamUrl
)