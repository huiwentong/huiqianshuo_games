package dev.local.games.gbrick

import android.content.Context
import android.graphics.*
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class GameActivity : ComponentActivity() {
    private lateinit var field: Field

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window,window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        field = Field(this, ::finish)
        setContentView(field)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = field.back()
        })
    }

    override fun onResume() { super.onResume(); field.foreground(true) }
    override fun onPause() { field.foreground(false); super.onPause() }
    override fun onDestroy() { field.release(); super.onDestroy() }
}

private class Field(context: Context, val leave: () -> Unit) : View(context) {
    private val prefs = context.getSharedPreferences("brick",Context.MODE_PRIVATE)
    private val audio = CandyAudio(context)
    private var resumed = false
    private val unlocked = prefs.getInt("level", 1).coerceIn(1, Arcade.LAST)
    private val scene = CandyScene(
        BitmapFactory.decodeResource(resources, R.drawable.brick_candy_board),
        BitmapFactory.decodeResource(resources, R.drawable.brick_candy_atlas),
        BitmapFactory.decodeResource(resources, R.drawable.brick_candy_clouds),
        BitmapFactory.decodeResource(resources, R.drawable.brick_candy_frames),
        Arcade.restore(prefs.getString("round_v1", null), unlocked) ?: Arcade(unlocked),
        unlocked,
        IntArray(Arcade.LAST+1) { prefs.getInt("best_$it", 0) },
        IntArray(Arcade.LAST+1) { prefs.getInt("stars_$it", 0).coerceIn(0, 3) }
    )
    private var tick = 0L
    private var lastSave = 0L
    private var pointer = -1

    init {
        setOnApplyWindowInsetsListener { _, insets ->
            val cutout = WindowInsetsCompat.toWindowInsetsCompat(insets,this)
                .getInsets(WindowInsetsCompat.Type.displayCutout())
            setPadding(cutout.left,cutout.top,cutout.right,cutout.bottom)
            insets
        }
        scene.sound = audio::play
    }

    private fun store() {
        val game = scene.game
        val editor = prefs.edit().putString("round_v1", game.checkpoint())
        if (game.stage == Stage.WON) {
            editor.putInt("level", scene.unlocked)
                .putInt("best_${game.level}", scene.best[game.level])
                .putInt("stars_${game.level}", scene.stars[game.level])
        }
        editor.apply()
        lastSave = System.nanoTime()
    }

    fun back() {
        when {
            scene.closePanel() -> invalidate()
            scene.game.stage == Stage.RUNNING -> pause()
            else -> leave()
        }
    }

    fun pause() {
        scene.game.pause()
        store()
        pointer = -1
        syncAudio()
        invalidate()
    }

    private fun syncAudio() = audio.sync(resumed && hasWindowFocus(), scene.game.stage)

    fun foreground(value: Boolean) {
        resumed = value
        if (value) syncAudio() else pause()
    }

    fun release() { audio.release() }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) syncAudio() else pause()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val before = scene.game
                val stage = before.stage
                pointer = -1
                when (scene.tap(event.x - paddingLeft, event.y - paddingTop)) {
                    Touch.BACK -> back()
                    Touch.DRAG -> pointer = event.getPointerId(0)
                    Touch.BUTTON -> {
                        if (before !== scene.game || stage != scene.game.stage) {
                            syncAudio()
                            tick = System.nanoTime()
                            store()
                        }
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(pointer)
                if (pointer >= 0 && index >= 0) scene.drag(event.getX(index) - paddingLeft)
            }
            MotionEvent.ACTION_POINTER_UP -> if (event.getPointerId(event.actionIndex) == pointer) pointer = -1
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pointer = -1
        }
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        if (scene.game.stage == Stage.RUNNING) {
            val now = System.nanoTime()
            scene.advance(((now-tick)/1e9f).coerceIn(0f, .05f))
            tick = now
            if (scene.game.stage != Stage.RUNNING) pointer = -1
            if (scene.game.stage != Stage.RUNNING || now - lastSave >= 2_000_000_000L) store()
        }
        canvas.save()
        canvas.translate(paddingLeft.toFloat(), paddingTop.toFloat())
        scene.draw(canvas, width-paddingLeft-paddingRight, height-paddingTop-paddingBottom)
        canvas.restore()
        if (scene.game.stage == Stage.RUNNING) postInvalidateOnAnimation()
    }
}
