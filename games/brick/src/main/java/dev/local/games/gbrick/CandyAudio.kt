package dev.local.games.gbrick

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.SystemClock
import dev.local.gameapi.AudioSettings

/** One player per activity. Short cues may overlap the looping instrumental. */
internal class CandyAudio(context: Context) {
    private val settings = AudioSettings(context)
    private val music = MediaPlayer.create(context, R.raw.brick_clouds)?.apply {
        isLooping = true
        setVolume(Cue.MUSIC_GAIN, Cue.MUSIC_GAIN)
    }
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val clips = mapOf(
        "tap" to R.raw.brick_tap, "launch" to R.raw.brick_launch,
        "paddle" to R.raw.brick_paddle, "pop" to R.raw.brick_pop,
        "burst" to R.raw.brick_burst, "prize" to R.raw.brick_prize,
        "miss" to R.raw.brick_miss, "win" to R.raw.brick_win
    ).mapValues { (_, res) -> pool.load(context, res, 1) }

    private val streams = IntArray(6)
    private var next = 0
    private var active = false
    private var released = false
    private var lastImpact = 0L

    fun sync(inForeground: Boolean, stage: Stage) {
        if (released) return
        active = inForeground && stage != Stage.PAUSED
        music?.let {
            val play = active && settings.music
            if (play && !it.isPlaying) it.start()
            if (!play && it.isPlaying) it.pause()
        }
        if (!active || !settings.sound) {
            streams.forEach { if (it != 0) pool.stop(it) }
            streams.fill(0)
        }
    }

    fun play(cue: Cue) {
        if (!active || released || !settings.sound) return
        if (cue == Cue.POP || cue == Cue.COMBO || cue == Cue.BURST) {
            val now = SystemClock.uptimeMillis()
            if (now - lastImpact < 45) return
            lastImpact = now
        }
        if (streams[next] != 0) pool.stop(streams[next])
        streams[next] = pool.play(clips.getValue(cue.clip),cue.gain,cue.gain,1,0,cue.rate)
        next = (next+1) % streams.size
    }

    fun release() {
        if (released) return
        released = true
        music?.release()
        pool.release()
    }
}
