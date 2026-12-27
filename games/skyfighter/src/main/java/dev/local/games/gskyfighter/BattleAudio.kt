package dev.local.games.gskyfighter

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import dev.local.gameapi.AudioSettings

internal class BattleAudio(context: Context, private val settings: AudioSettings) {
    private val music = runCatching {
        MediaPlayer.create(context, R.raw.skyfighter_battle)?.apply {
            isLooping = true
            setVolume(.55f, .55f)
        }
    }.getOrNull()
    private val pool = SoundPool.Builder().setMaxStreams(5).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val loaded = mutableSetOf<Int>()
    private val effects = IntArray(5)
    private var slot = 0

    init {
        pool.setOnLoadCompleteListener { _, sample, status ->
            if (status == 0) loaded.add(sample)
        }
    }

    private val samples = Cue.entries.associateWith {
        val resource = when (it) {
            Cue.SHOT -> R.raw.skyfighter_shot
            Cue.HIT -> R.raw.skyfighter_hit
            Cue.BURST -> R.raw.skyfighter_burst
        }
        pool.load(context, resource, 1)
    }

    fun start(resume: Boolean) {
        if (!settings.music) return
        if (!resume) music?.seekTo(0)
        music?.start()
    }

    fun play(cue: Cue) {
        if (!settings.sound) return
        val id = samples.getValue(cue)
        if (id !in loaded) return
        effects[slot] = pool.play(id, cue.gain, cue.gain, 1, 0, 1f)
        slot = (slot + 1) % effects.size
    }

    fun pause() {
        if (music?.isPlaying == true) music.pause()
        effects.forEach { if (it != 0) pool.stop(it) }
        effects.fill(0)
    }

    fun close() {
        pause()
        pool.setOnLoadCompleteListener(null)
        pool.release()
        music?.release()
    }
}
