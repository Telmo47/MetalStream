package com.metalstream.app

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

class MetalPlayer(
    context: Context,
    private val onIsPlayingChanged: (Boolean) -> Unit,
    private val onError: (String) -> Unit
) {
    // Cria a instância do ExoPlayer ligada ao contexto da aplicação
    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            onIsPlayingChanged(isPlaying)
        }

        override fun onPlayerError(error: PlaybackException) {
            onError("Erro no leitor de áudio: ${error.localizedMessage ?: "Desconhecido"}")
        }
    }

    init {
        exoPlayer.addListener(listener)
    }

    // Carrega o URL de stream HTTP da nossa API C# e começa a tocar
    fun playStream(streamUrl: String) {
        val mediaItem = MediaItem.fromUri(streamUrl)
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.play()
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
    }

    // FUNDAMENTAL: Liberta recursos nativos de áudio e rede quando o ecrã fecha
    fun release() {
        exoPlayer.removeListener(listener)
        exoPlayer.release()
    }
}