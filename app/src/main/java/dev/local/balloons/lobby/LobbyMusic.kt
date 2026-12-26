package dev.local.balloons.lobby

import android.animation.ValueAnimator
import android.content.Context
import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.local.balloons.R

internal class LobbyMusic(private val context: Context) {
    private data class Track(val resource: Int, val title: String)
    private val bag = ShuffleBag(listOf(
        Track(R.raw.lobby_bubbles, "泡泡小步舞"),
        Track(R.raw.lobby_forest, "森林捉迷藏"),
        Track(R.raw.lobby_candy, "糖果火车"),
        Track(R.raw.lobby_tea, "小熊午茶"),
        Track(R.raw.lobby_cloud, "云端摇篮")
    ))
    private var track by mutableStateOf(bag.next())
    val title get() = track.title
    private var player: MediaPlayer? = null
    private var fade: ValueAnimator? = null
    private var position = 0
    private var active = false

    fun resume() {
        active = true
        if (player != null) return
        val current = MediaPlayer.create(context, track.resource) ?: return
        player = current
        current.setOnCompletionListener { if (it === player) next() }
        current.setOnErrorListener { failed, _, _ ->
            if (failed === player) release()
            true
        }
        if (position > 0) current.seekTo(position)
        current.setVolume(0f, 0f)
        current.start()
        animateVolume(current, 0f, .6f, 450)
    }

    fun fadeOut() {
        active = false
        player?.let { animateVolume(it, fade?.animatedValue as? Float ?: .6f, 0f, 150) }
    }

    private fun animateVolume(current: MediaPlayer, from: Float, to: Float, millis: Long) {
        fade?.cancel()
        fade = ValueAnimator.ofFloat(from, to).apply {
            duration = millis
            addUpdateListener {
                val gain = it.animatedValue as Float
                current.setVolume(gain, gain)
            }
            start()
        }
    }

    fun next() {
        if (!active) return
        release()
        position = 0
        track = bag.next()
        resume()
    }

    fun pause() {
        active = false
        player?.let { position = it.currentPosition }
        release()
    }

    private fun release() {
        fade?.cancel()
        fade = null
        player?.release()
        player = null
    }
}
