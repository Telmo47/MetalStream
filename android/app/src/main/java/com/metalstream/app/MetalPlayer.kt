package com.metalstream.app

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

class MetalPlayer(
    context: Context,
    private val onIsPlayingChanged: (Boolean) -> Unit,
    private val onSongEnded: () -> Unit,
    private val onError: (String) -> Unit
) {
    private var mediaController: MediaController? = null
    private var pendingSong: Song? = null

    private val listener = object : Player.Listener {

                override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                onSongEnded()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            this@MetalPlayer.onIsPlayingChanged(isPlaying)
        }

        override fun onPlayerError(error: PlaybackException) {
            onError("Erro no leitor de áudio: ${error.localizedMessage ?: "Desconhecido"}")
        }
    }

    private val controllerFuture: ListenableFuture<MediaController>

    init {
        val appContext = context.applicationContext
        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, PlaybackService::class.java)
        )
        controllerFuture = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                try {
                    val controller = controllerFuture.get()
                    mediaController = controller
                    controller.addListener(listener)
                    onIsPlayingChanged(controller.isPlaying)

                    // Se já havia uma música pedida antes da ligação terminar, toca agora
                    pendingSong?.let {
                        pendingSong = null
                        playSong(it)
                    }
                } catch (e: Exception) {
                    onError("Erro ao ligar ao serviço de áudio: ${e.localizedMessage}")
                }
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    fun playSong(song: Song) {
        val controller = mediaController
        if (controller == null) {
            pendingSong = song
            return
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(song.streamUrl)
            .setMediaMetadata(metadata)
            .build()

        controller.setMediaItem(mediaItem)
        controller.prepare()
        controller.play()
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.play()
        }
    }

        fun getCurrentPositionMs(): Long {
        return mediaController?.currentPosition ?: 0L
    }

    fun getDurationMs(): Long {
        val duration = mediaController?.duration ?: 0L
        // O ExoPlayer devolve C.TIME_UNSET (negativo) enquanto ainda está a fazer buffer
        return if (duration > 0L) duration else 0L
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs)
    }

    // Desliga apenas a UI do serviço, mantendo a música a tocar em segundo plano
    fun release() {
        mediaController?.removeListener(listener)
        MediaController.releaseFuture(controllerFuture)
    }
}