package dev.local.games.gsnake

import android.graphics.*
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.SystemClock
import android.view.*
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.WindowCompat
import dev.local.gameapi.AudioSettings
import kotlin.math.*

class GameActivity : ComponentActivity() {
    private lateinit var orchard: OrchardView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        orchard = OrchardView(this)
        setContentView(orchard)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = orchard.back()
        })
    }

    override fun onPause() {
        orchard.suspendGame()
        super.onPause()
    }

    override fun onDestroy() {
        orchard.release()
        super.onDestroy()
    }
}

private const val Ink = 0xFF103F3B.toInt()
private const val Leaf = 0xFF008561.toInt()
private const val Sun = 0xFFFFD34E.toInt()
private const val White = Color.WHITE

private class OrchardView(private val host: GameActivity) : View(host) {
    private val prefs = host.getSharedPreferences("snake", 0)
    private val audio = AudioSettings(host)
    private var tone: ToneGenerator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val backdrop = host.getDrawable(R.drawable.snake_backdrop)!!
    private val icon = host.getDrawable(R.drawable.snake_icon)!!
    private var game = Orchard(prefs.getBoolean("rush", false))
    private val key get() = if (game.rush) "rushBest" else "classicBest"
    private var best = prefs.getInt(key, 0)
    private var last = 0L
    private var scale = 1f
    private var leftEdge = 0f
    private var topEdge = 0f
    private var pressX = 0f
    private var pressY = 0f
    private var dragging = false
    private var swipe = false

    init {
        isFocusableInTouchMode = true
        requestFocus()
        setOnApplyWindowInsetsListener { _, insets ->
            setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            insets
        }
    }

    private fun beep(id: Int) {
        if (!audio.sound) return
        if (tone == null) tone = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 42) }.getOrNull()
        tone?.startTone(id, 95)
    }

    fun release() = tone?.release()
    fun suspendGame() {
        game.pause()
        tone?.stopTone()
        dragging = false
        invalidate()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) suspendGame()
    }

    fun back() {
        if (game.state == State.RUNNING) suspendGame() else host.finish()
    }

    private fun select(rush: Boolean) {
        game = Orchard(rush)
        prefs.edit().putBoolean("rush", rush).apply()
        best = prefs.getInt(key, 0)
    }

    private fun play() {
        if (game.state == State.OVER) select(game.rush)
        last = SystemClock.elapsedRealtime()
        game.start()
    }

    private fun update() {
        val now = SystemClock.elapsedRealtime()
        val previous = game.score
        game.advance(now - last)
        last = now
        if (game.score > best) {
            best = game.score
            prefs.edit().putInt(key, best).apply()
        }
        if (game.state == State.OVER) beep(ToneGenerator.TONE_PROP_NACK)
        else if (game.score > previous) beep(ToneGenerator.TONE_PROP_BEEP)
        if (game.state == State.RUNNING) postInvalidateDelayed(32)
    }

    private fun Canvas.box(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) {
        paint.color = color
        drawRoundRect(x, y, x+w, y+h, r, r, paint)
    }

    private fun Canvas.dot(x: Float, y: Float, radius: Float, color: Int) {
        paint.color = color
        drawCircle(x, y, radius, paint)
    }

    private fun Canvas.title(s: String, x: Float, y: Float, size: Float, color: Int = Ink) {
        paint.color = color
        paint.textSize = size
        drawText(s, x, y-(paint.ascent()+paint.descent())/2, paint)
    }

    private fun Canvas.button(x: Float, y: Float, w: Float, label: String, color: Int = White) {
        box(x, y+3, w, 46f, 18f, 0x30004834)
        box(x, y, w, 46f, 18f, color)
        title(label, x+w/2, y+23, 17f, if (color == Leaf) White else Ink)
    }

    private fun Canvas.board() {
        box(9f, 101f, 342f, 342f, 15f, Ink)
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            val color = if ((x+y)%2 == 0) 0xFFD3F491 else 0xFFC6ED84
            box(15f+x*22, 107f+y*22, 22f, 22f, 2f, color.toInt())
        }
        if (game.body.size < SIZE * SIZE) {
            val ax = 26f + game.apple.x*22
            val ay = 118f + game.apple.y*22
            dot(ax, ay+1, 9f, 0xFFBD334A.toInt())
            dot(ax, ay, 8.6f, 0xFFFF4958.toInt())
            dot(ax-3, ay-3, 2f, White)
            box(ax, ay-10, 7f, 4f, 2f, Leaf)
        }
        for (i in game.body.indices.reversed()) {
            val cell = game.body[i]
            val x = 26f+cell.x*22
            val y = 118f+cell.y*22
            dot(x, y+1, 11f, Ink)
            dot(x, y, 10f, if (i%2 == 0) Leaf else 0xFF0DAE79.toInt())
            if (i > 0) dot(x-2, y-3, 2.4f, 0x996AFFAF.toInt())
            else {
                val d = game.heading
                for (s in listOf(-5f, 5f)) {
                    val ex = x + d.dx*4 + d.dy*s
                    val ey = y + d.dy*4 + d.dx*s
                    dot(ex, ey, 4f, White)
                    dot(ex+d.dx, ey+d.dy, 2.3f, Ink)
                }
            }
        }
    }

    override fun onDraw(c: Canvas) = with(c) {
        if (game.state == State.RUNNING) update()
        backdrop.setBounds(0, 0, width, height)
        backdrop.draw(this)
        val w = width - paddingLeft - paddingRight
        val h = height - paddingTop - paddingBottom
        scale = min(w / 360f, h / 620f).coerceAtLeast(.01f)
        leftEdge = paddingLeft + (w - 360*scale)/2
        topEdge = paddingTop + (h - 620*scale)/2
        save()
        translate(leftEdge, topEdge)
        scale(scale, scale)
        val playing = game.state == State.RUNNING
        button(10f, 4f, 74f, if (playing) "暂停" else "大厅")
        title("贪吃蛇", 180f, 27f, 26f)
        box(276f, 4f, 74f, 46f, 18f, Ink)
        title(if (game.rush) "${(game.remaining+999)/1000} 秒" else "经典",313f,27f,17f,White)
        title("得分  ${game.score}", 94f, 78f, 19f)
        title("最佳  $best", 266f, 78f, 19f)
        board()
        if (playing) {
            title("滑动棋盘，或点按方向键", 180f, 468f, 15f)
            Direction.values().forEachIndexed { i, d ->
                val x = 10f + 86*i
                box(x, 499f, 82f, 86f, 23f, 0x55044939)
                box(x, 495f, 82f, 86f, 23f, White)
                title(listOf("←","↑","↓","→")[d.ordinal], x+41, 538f, 36f)
            }
        } else {
            box(15f,107f,330f,330f,10f,0x5509342A)
            box(41f,153f,278f,236f,26f,0xFFFFFCED.toInt())
            icon.setBounds(142, 167, 218, 243)
            icon.draw(this)
            val caption = when(game.state) {
                State.PAUSED -> "休息一下"
                State.OVER -> game.reason
                else -> if (game.rush) "限时穿墙" else "经典果园"
            }
            title(caption, 180f, 265f, 24f)
            title(when (game.state) {
                State.OVER -> "本局 ${game.score} 分 · 最佳 $best 分"
                State.PAUSED -> "进度已暂停"
                else -> if (game.rush) "60 秒内穿墙采果，别咬到自己" else "吃苹果变长，别撞墙或咬到自己"
            },180f, 302f,15f)
            button(72f,325f,216f,when (game.state) {
                State.PAUSED -> "继续游戏"
                State.OVER -> "再来一局"
                else -> "开始采果"
            },Sun)
            if (game.state == State.READY) {
                title("每颗苹果 +10 分，每 3 颗加速", 180f, 473f, 15f)
                button(16f,507f,158f,"经典果园",if (game.rush) White else Leaf)
                button(186f,507f,158f,"限时穿墙",if (game.rush) Leaf else White)
                title("滑动棋盘，或点按方向键",180f,584f,15f)
            } else {
                button(60f,465f,240f,"重选模式")
                button(60f,532f,240f,"返回大厅")
            }
        }
        restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = (event.x-leftEdge)/scale
        val y = (event.y-topEdge)/scale
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = false
                swipe = false
                if (x in 7f..88f && y in 0f..56f) back()
                else if (game.state == State.RUNNING) {
                    if (x in 10f..350f && y in 490f..590f)
                        game.turn(Direction.values()[((x-10)/86).toInt()])
                    else {
                        dragging = true
                        pressX = x
                        pressY = y
                    }
                } else if (x in 72f..288f && y in 325f..374f) play()
                else if (game.state == State.READY) {
                    if (x in 16f..344f && y in 507f..556f) select(x > 180)
                } else if (x in 60f..300f) {
                    if (y in 465f..514f) select(game.rush)
                    if (y in 532f..581f) host.finish()
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> if (dragging && !swipe) {
                val dx = x - pressX
                val dy = y - pressY
                if (max(abs(dx),abs(dy)) >= 12f) {
                    game.turn(if (abs(dx)>abs(dy)) {
                        if (dx<0) Direction.LEFT else Direction.RIGHT
                    } else if (dy<0) Direction.UP else Direction.DOWN)
                    swipe = true
                }
            }
            MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return true
    }
}
