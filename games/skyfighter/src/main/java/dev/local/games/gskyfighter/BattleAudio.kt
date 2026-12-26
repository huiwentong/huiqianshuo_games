package dev.local.games.gskyfighter

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import dev.local.gameapi.AudioSettings

internal class BattleAudio(context: Context, private val settings: AudioSettings) {
    private val handler = Handler(Looper.getMainLooper())
    private val music = runCatching {
        MediaPlayer.create(context, R.raw.skyfighter_battle)?.apply { isLooping = true }
    }.getOrNull()
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val loaded = mutableSetOf<Int>()
    private var pending: Cue? = null
    private var voice = 0
    private var warning = false
    private val effects = IntArray(5)
    private var slot = 0
    private val restore = Runnable {
        warning = false
        voice = 0
        volume(.55f)
    }

    init {
        pool.setOnLoadCompleteListener { _, sample, status ->
            if (status == 0) {
                loaded.add(sample)
                playPending(sample)
            }
        }
    }

    private val samples = Cue.entries.associateWith {
        val resource = when (it) {
            Cue.LAUNCH -> R.raw.skyfighter_launch
            Cue.BOSS -> R.raw.skyfighter_boss
            Cue.SUPPLY -> R.raw.skyfighter_supply
            Cue.LOW -> R.raw.skyfighter_low
            Cue.POWER -> R.raw.skyfighter_power
            Cue.SHIELD -> R.raw.skyfighter_shield
            Cue.WIN -> R.raw.skyfighter_win
            Cue.LOSS -> R.raw.skyfighter_loss
            Cue.SHOT -> R.raw.skyfighter_shot
            Cue.HIT -> R.raw.skyfighter_hit
            Cue.BURST -> R.raw.skyfighter_burst
        }
        pool.load(context, resource, 1)
    }

    private fun playPending(sample: Int) {
        val cue = pending ?: return
        if (samples[cue] == sample) play(cue)
    }

    private fun volume(value: Float) { music?.setVolume(value,value) }

    fun start(resume: Boolean, boss: Boolean) {
        if (settings.music) {
            volume(.55f)
            if (!resume) music?.seekTo(0)
            music?.start()
        }
        if (!resume) play(if (boss) Cue.BOSS else Cue.LAUNCH)
    }

    fun play(cue: Cue) {
        if (!settings.sound) return
        val id = samples.getValue(cue)
        if (!cue.voice) {
            if (id in loaded) {
                effects[slot] = pool.play(id,cue.gain,cue.gain,1,0,1f)
                slot = (slot+1) % effects.size
            }
            return
        }
        if (warning && cue != Cue.WIN && cue != Cue.LOSS) return
        pending = if (id in loaded) null else cue
        if (pending != null) return
        handler.removeCallbacks(restore)
        if (voice != 0) pool.stop(voice)
        warning = cue == Cue.LOW
        volume(.16f)
        voice = pool.play(id,1f,1f,2,0,1f)
        handler.postDelayed(restore,1850L)
    }

    fun pause() {
        pending = null
        handler.removeCallbacks(restore)
        if (music?.isPlaying == true) music.pause()
        if (voice != 0) pool.stop(voice)
        effects.forEach { if (it != 0) pool.stop(it) }
        effects.fill(0)
        voice = 0
        warning = false
    }

    fun close() {
        pause()
        pool.setOnLoadCompleteListener(null)
        pool.release()
        music?.release()
    }
}
