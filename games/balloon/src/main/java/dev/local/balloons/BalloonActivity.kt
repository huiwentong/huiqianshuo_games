package dev.local.balloons

import android.graphics.BitmapFactory
import android.media.*
import android.os.Bundle
import android.view.MotionEvent

import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.local.gameapi.AudioSettings
import dev.local.games.balloon.R

class BalloonActivity : ComponentActivity() {
    private lateinit var round: Round
    private val runKey = "balloons.round.v1"
    private var lastSave = 0L

    private fun storeRound() {
        val snapshot = round.checkpoint() ?: return
        prefs.edit().putString(runKey, snapshot).apply()
        lastSave = System.nanoTime()
    }
    private lateinit var scene: Scene
    private val prefs by lazy { getSharedPreferences("audio", MODE_PRIVATE) }
    private val pool = SoundPool.Builder().setMaxStreams(5).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
    private var music: MediaPlayer? = null
    private var fever: MediaPlayer? = null
    private var narration: MediaPlayer? = null
    private var spoken = 0
    private val tracks = intArrayOf(R.raw.balloon_story0,R.raw.balloon_story1,R.raw.balloon_story2,R.raw.balloon_story3,R.raw.balloon_story4,R.raw.balloon_story5)
    private var pop = 0
    private var win = 0
    private lateinit var hitSounds: Map<Kind,Int>
    private var active by mutableStateOf(false)
    private var frame by mutableLongStateOf(0)
    private var resumed = false
    private var last = 0L

    private fun advance() {
        val now = System.nanoTime()
        val before = round.screen
        val reward = round.bonus > 0
        if (last != 0L && active) round.tick((now-last)/1e9f)
        if (round.screen == Screen.PLAY && now - lastSave >= 2_000_000_000L) storeRound()
        last = now
        if (before != round.screen || reward != (round.bonus>0f)) {
            syncAudio()
            if (round.screen == Screen.WON) play(win)
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window,false)
        val records = intent.getBooleanExtra(BalloonGameEntry.RECORDS, false)
        round = Round.load(prefs.getString("balloons.profile.v1", null),
            if (records) null else prefs.getString(runKey, null))
        round.profile.save = {
            prefs.edit().putString("balloons.profile.v1", it).remove(runKey).apply()
        }
        if (records) round.menu(Screen.RECORDS)
        scene = Scene(round, BitmapFactory.decodeResource(resources,R.drawable.balloon_meadow),
            BitmapFactory.decodeResource(resources,R.drawable.balloon_birds),
            BitmapFactory.decodeResource(resources,R.drawable.balloon_toys))
        val audio = AudioSettings(this)
        scene.music = audio.music
        scene.sound = audio.sound
        pop = pool.load(this,R.raw.balloon_pop,1)
        win = pool.load(this,R.raw.balloon_win,1)
        hitSounds = mapOf(
            Kind.BOMB to R.raw.balloon_hit_bomb,
            Kind.BIRD to R.raw.balloon_hit_star,
            Kind.CLOCK to R.raw.balloon_hit_clock,
            Kind.BAD to R.raw.balloon_hit_bad,
            Kind.LUCK to R.raw.balloon_hit_luck,
            Kind.BURST to R.raw.balloon_hit_burst,
            Kind.FLASH to R.raw.balloon_hit_flash
        ).mapValues { pool.load(this,it.value,1) }
        music = MediaPlayer.create(this,R.raw.balloon_music)?.apply {
            isLooping = true
            setVolume(.27f,.27f)
        }
        onBackPressedDispatcher.addCallback(this, object: OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (round.screen) {
                    Screen.LOBBY -> finish()
                    Screen.GUIDE -> round.menu(Screen.HOME)
                    Screen.HOME, Screen.RECORDS -> finish()
                    Screen.PLAY -> { round.pause(); storeRound() }
                    Screen.PAUSE -> round.resume()
                    Screen.WON, Screen.LOST -> finish()
                }
                syncAudio()
                frame++
            }
        })
        setContent {
            LaunchedEffect(active) {
                while (active) {
                    withFrameNanos { }
                    advance()
                    if (round.screen != Screen.PAUSE && round.screen != Screen.RECORDS) frame++
                }
            }
            Canvas(Modifier.fillMaxSize().displayCutoutPadding().onSizeChanged {
                scene.resize(it.width,it.height,resources.displayMetrics.density)
                if (round.screen == Screen.PAUSE) syncAudio()
            }.pointerInteropFilter { e ->
                if (active && (e.actionMasked == MotionEvent.ACTION_DOWN ||
                        e.actionMasked == MotionEvent.ACTION_POINTER_DOWN)) {
                    val before = round.screen
                    advance()
                    if (before != round.screen) { frame++; return@pointerInteropFilter true }
                    val i = e.actionIndex
                    val control = scene.touch(e.getX(i),e.getY(i),e.pointerCount == 1)
                    if (control) storeRound()
                    if (round.screen == Screen.LOBBY) {
                        finish()
                        return@pointerInteropFilter true
                    }
                    if (control) {
                        audio.music = scene.music
                        audio.sound = scene.sound
                        syncAudio()
                    }
                    scene.hit?.let { kind ->
                        syncAudio()
                        val cue = hitSounds[kind]
                        if (cue != null) play(cue, priority = if (kind.side==Side.DANGER) 3 else 2)
                        else play(pop,.92f + Math.random().toFloat() * .22f)
                    }
                    frame++
                }
                true
            }) {
                if (frame >= 0 && round.screen != Screen.LOBBY) scene.draw(drawContext.canvas.nativeCanvas)
            }
        }
    }

    private fun play(id: Int, pitch: Float = 1f, priority: Int = 1) {
        if (active && scene.sound) pool.play(id,.74f,.74f,priority,0,pitch)
    }

    private fun syncAudio() {
        val playing = active && round.screen != Screen.PAUSE
        if (round.screen != Screen.GUIDE || !active || spoken != scene.narration) {
            narration?.release()
            narration=null
            if (active && round.screen == Screen.GUIDE && spoken != scene.narration) {
                spoken = scene.narration
                narration = MediaPlayer.create(this,tracks[scene.selected])?.apply { start() }
            }
        }
        if (round.bonus<=0) {
            fever?.release()
            fever=null
        } else if (playing && scene.music) {
            if (fever==null) fever=MediaPlayer.create(this,R.raw.balloon_fever)?.apply { setVolume(.43f,.43f) }
            if (fever?.isPlaying==false && (fever?.currentPosition ?: 0)<4900) fever?.start()
        } else if (fever?.isPlaying==true) fever?.pause()
        if (playing && round.bonus<=0 && round.screen!=Screen.GUIDE && scene.music && round.screen != Screen.WON && round.screen != Screen.LOST) { if(music?.isPlaying==false) music?.start() }
        else if (music?.isPlaying == true) music?.pause()
        if (!playing || !scene.sound) pool.autoPause()
    }

    private fun updateActive(focus: Boolean) {
        if (!::scene.isInitialized || isDestroyed) return
        if (active) advance()
        last = System.nanoTime()
        active = resumed && focus
        if (!active) round.pause()
        syncAudio()
        frame++
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        updateActive(hasWindowFocus())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) WindowCompat.getInsetsController(window,window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        updateActive(hasFocus)
    }

    override fun onPause() {
        resumed = false
        updateActive(false)
        storeRound()
        super.onPause()
    }

    override fun onDestroy() {
        fever?.release()
        narration?.release()
        music?.release()
        pool.release()
        super.onDestroy()
    }
}
