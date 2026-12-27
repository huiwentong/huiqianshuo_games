package dev.local.games.gtank

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import dev.local.gameapi.AudioSettings

internal class ToyAudio(private val context: Context) {
    val settings = AudioSettings(context)
    private var music: MediaPlayer? = null
    private val pool = SoundPool.Builder().setMaxStreams(5).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val fire = pool.load(context, R.raw.tank_fire, 1)
    private val hit = pool.load(context, R.raw.tank_hit, 1)
    private val pop = pool.load(context, R.raw.tank_pop, 1)
    private val bell = pool.load(context, R.raw.tank_bell, 1)

    private val streams = IntArray(5)
    private var cursor = 0

    fun sync(active: Boolean) {
        if (!active) {
            for (stream in streams) if (stream != 0) pool.stop(stream)
            streams.fill(0)
        }
        if (!active || !settings.music) {
            music?.pause()
            return
        }
        if (music == null) {
            music = MediaPlayer.create(context, R.raw.tank_parade)?.apply {
                isLooping = true
                setVolume(.23f, .23f)
            }
        }
        music?.start()
    }

    fun effects(fired: Boolean, damaged: Boolean, destroyed: Boolean, ended: Boolean, picked: Boolean = false) {
        if (!settings.sound) return
        fun play(id: Int, level: Float) {
            streams[cursor] = pool.play(id, level, level, 1, 0, 1f)
            cursor = (cursor + 1) % streams.size
        }
        if (ended) play(bell, .85f)
        else {
            if (picked) play(bell, .5f)
            if (fired) play(fire, .27f)
            if (destroyed) play(pop, .9f) else if (damaged) play(hit, .65f)
        }
    }

    fun release() {
        music?.release()
        music = null
        pool.release()
    }
}
