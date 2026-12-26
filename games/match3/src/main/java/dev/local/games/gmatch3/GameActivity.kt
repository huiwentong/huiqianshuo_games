package dev.local.games.gmatch3

import android.content.Context
import android.graphics.*
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import dev.local.gameapi.AudioSettings
import kotlin.math.*

class GameActivity : ComponentActivity() {
    private lateinit var play: JewelView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        play = JewelView(this) { finish() }
        setContentView(play)
        ViewCompat.setOnApplyWindowInsetsListener(play) { v, insets ->
            val edges = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(edges.left, edges.top, edges.right, edges.bottom)
            insets
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = play.back()
        })
    }

    override fun onPause() {
        play.pause()
        super.onPause()
    }

    override fun onDestroy() {
        play.pool.release()
        super.onDestroy()
    }
}

private enum class Mode { PLAY, PAUSE, WON, LOST }
private enum class Step(val ms: Long) { IDLE(1), SWAP(125), RETURN(125), POP(210), DROP(245) }

private class JewelView(context: Context, private val leave: () -> Unit) : View(context) {
    private val save = context.getSharedPreferences("match3", Context.MODE_PRIVATE)
    private var board = Board(save.getInt("level", 1))
    private var best = save.getInt("best", 0)
    private val settings = AudioSettings(context)
    val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
    private val pop = pool.load(context, R.raw.match3_pop, 1)
    private val bell = pool.load(context, R.raw.match3_bell, 1)
    private fun sound(id: Int, rate: Float = 1f) {
        if (settings.sound) pool.play(id,.55f,.55f,1,0,rate)
    }

    private var mode = Mode.PLAY
    private var step = Step.IDLE
    private var started = 0L
    private var pausedAt = 0L
    private var a = -1
    private var b = -1
    private var selected = -1
    private var hint: Pair<Int, Int>? = null
    private var message = "滑动宝石，或点选相邻两颗"
    private var scale = 1f
    private var originX = 0f
    private var originY = 0f
    private var downX = 0f
    private var downY = 0f

    fun pause() {
        pool.autoPause()
        if (mode == Mode.PLAY) {
            pausedAt = SystemClock.uptimeMillis()
            mode = Mode.PAUSE
            invalidate()
        }
    }

    fun back() {
        when (mode) {
            Mode.PLAY -> pause()
            Mode.PAUSE -> resume()
            else -> leave()
        }
    }

    private fun resume() {
        started += SystemClock.uptimeMillis() - pausedAt
        mode = Mode.PLAY
        invalidate()
    }

    private fun begin(next: Step) {
        step = next
        started = SystemClock.uptimeMillis()
        if (next == Step.POP) {
            message = if (board.combo > 1) "连锁 × ${board.combo}    +${board.gain}" else "+${board.gain} 分"
            sound(pop, min(1.9f, .93f + .14f*board.combo))
        }
    }

    private fun advance() {
        when (step) {
            Step.SWAP -> if (board.move(a,b)) begin(Step.POP) else {
                message = "需要三个同色相连，再试试"
                begin(Step.RETURN)
            }
            Step.RETURN -> begin(Step.IDLE)
            Step.POP -> { board.collapse(); begin(Step.DROP) }
            Step.DROP -> if (board.chain()) begin(Step.POP) else {
                begin(Step.IDLE)
                best = max(best,board.score)
                mode = when {
                    board.score >= board.goal -> Mode.WON
                    board.moves == 0 -> Mode.LOST
                    else -> Mode.PLAY
                }
                if (mode == Mode.WON) sound(bell)
                save.edit().putInt("best",best)
                    .putInt("level", board.level + if (mode == Mode.WON) 1 else 0).apply()
                if (mode == Mode.PLAY && board.ensureMove()) message = "自动重排 · 不扣步数"
            }
            Step.IDLE -> Unit
        }
    }

    private fun index(x: Float, y: Float) = if (x >= 16 && x < 344 && y >= 149 && y < 477)
        ((y-149)/41).toInt()*N + ((x-16)/41).toInt() else -1

    private fun action(x: Float, y: Float) {
        if (mode != Mode.PLAY) {
            if (x !in 54f..306f) return
            when (y) {
                in 310f..362f -> if (mode == Mode.PAUSE) resume() else {
                    board = Board(save.getInt("level",1))
                    mode = Mode.PLAY
                    message = "达成目标即可过关"
                    selected = -1
                    hint = null
                }
                in 370f..424f -> leave()
            }
            return
        }
        if (y in 0f..64f && x >= 292f) { pause(); return }
        if (step != Step.IDLE) return
        if (y in 520f..578f && x > 240f) {
            selected = -1
            hint = board.hint()
            message = "交换金框中的两颗宝石"
            return
        }
        val start = index(downX, downY)
        if (start < 0) return
        hint = null
        val dx = x-downX
        val dy = y-downY
        if (max(abs(dx),abs(dy)) > 13f) {
            a = start
            b = a + if (abs(dx) > abs(dy)) dx.sign.toInt() else N*dy.sign.toInt()
        } else {
            a = selected
            b = start
        }
        if (board.adjacent(a,b)) {
            selected = -1
            begin(Step.SWAP)
        } else selected = if (selected == start) -1 else start
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = (e.x-originX)/scale
        val y = (e.y-originY)/scale
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = x; downY = y }
            MotionEvent.ACTION_UP -> { action(x,y); invalidate() }
        }
        return true
    }

    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val white = Color.WHITE
    private val gold = 0xffffdf69.toInt()
    private val navy = 0xff20174d.toInt()
    private val plum = 0xff47317a.toInt()
    private val palette = intArrayOf(0xffff527c.toInt(),0xff1cd5fc.toInt(),0xff6befac.toInt(),
        0xffffbe3c.toInt(),0xffc78aff.toInt(),0xffff894c.toInt())
    private val sky = context.getDrawable(R.drawable.match3_backdrop)!!
    private fun Canvas.box(x: Float,y: Float,w: Float,h: Float,r: Float,color: Int) {
        ink.color = color
        drawRoundRect(x,y,x+w,y+h,r,r,ink)
    }
    private fun Canvas.title(text: String,x: Float,y: Float,size: Float,color: Int = white) {
        ink.color = color
        ink.textSize = size
        drawText(text,x,y-(ink.ascent()+ink.descent())/2,ink)
    }
    private fun polygon(count: Int, radius: Float, inner: Float = radius) = Path().apply {
        repeat(count) {
            val angle = it*2*PI/count - PI/2
            val r = if (it%2 == 0) radius else inner
            val x = cos(angle).toFloat()*r
            val y = sin(angle).toFloat()*r
            if (it == 0) moveTo(x,y) else lineTo(x,y)
        }
        close()
    }
    private val shapes = arrayOf(
        Path().apply {
            moveTo(0f,15f); cubicTo(-28f,-3f,-10f,-22f,0f,-10f)
            cubicTo(10f,-22f,28f,-3f,0f,15f); close()
        }, polygon(4,17f),polygon(6,16f),polygon(10,17f,10f),
        Path().apply { addCircle(0f,0f,14f,Path.Direction.CW) },
        Path().apply { addRoundRect(-13f,-13f,13f,13f,5f,5f,Path.Direction.CW) }
    )
    private fun Canvas.jewel(i: Int, x: Float, y: Float, size: Float) {
        val gem = board.gems[i]
        val shape = shapes[gem%10]
        save()
        translate(x,y)
        scale(size,size)
        ink.color = palette[gem%10]
        drawPath(shape,ink)
        ink.color = 0x660f0045
        drawPath(shape,ink)
        translate(0f,-3f)
        ink.color = palette[gem%10]
        drawPath(shape,ink)
        save()
        clipPath(shape)
        ink.color = 0x44ffffff
        drawOval(-20f,-21f,16f,-1f,ink)
        ink.color = 0xbbffffff.toInt()
        drawOval(-8f,-9f,-2f,-5f,ink)
        restore()
        if (gem >= CROSS) {
            ink.color = navy
            drawCircle(0f,1f,9f,ink)
            title(if (gem >= PRISM) "★" else "+",0f,1f,17f,gold)
        }
        restore()
    }

    private fun cx(i: Int) = 36.5f + i%N*41
    private fun cy(i: Int) = 169.5f + i/N*41
    private fun Canvas.grid(t: Float) {
        box(9f,141f,342f,345f,21f,0xff100d34.toInt())
        save()
        clipRect(16f,149f,344f,477f)
        for (i in board.gems.indices) {
            val marked = selected == i || hint?.first == i || hint?.second == i
            box(cx(i)-19.5f,cy(i)-19.5f,39f,39f,8f,if (marked) gold else plum)
            if (marked) box(cx(i)-17,cy(i)-17,34f,34f,6f,navy)
        }
        for (i in board.gems.indices) {
            var x = cx(i)
            var y = cy(i)
            var s = 1f
            when (step) {
                Step.SWAP, Step.RETURN -> if (i == a || i == b) {
                    val j = if (i == a) b else a
                    val p = if (step == Step.SWAP) t else 1-t
                    x += (cx(j)-x)*p
                    y += (cy(j)-y)*p
                }
                Step.POP -> if (i in board.hits) {
                    s = 1-t*t
                    ink.color = gold
                    for (k in 0..5) {
                        val angle = k*PI/3
                        drawCircle(x+cos(angle).toFloat()*21*t,y+sin(angle).toFloat()*21*t,3*(1-t),ink)
                    }
                }
                Step.DROP -> y -= board.fall[i]*41*(1-t)*(1-t)
                Step.IDLE -> Unit
            }
            jewel(i,x,y,s)
        }
        restore()
    }

    override fun onDraw(c: Canvas) = with(c) {
        val w = width - paddingLeft - paddingRight
        val h = height - paddingTop - paddingBottom
        if (w <= 0 || h <= 0) return@with
        sky.setBounds(0,0,width,height)
        sky.draw(this)
        scale = min(w/360f,h/602f)
        originX = paddingLeft+(w-360*scale)/2
        originY = paddingTop+(h-602*scale)/2
        save()
        translate(originX,originY)
        scale(scale,scale)
        fun elapsed() = (if (mode == Mode.PAUSE) pausedAt else SystemClock.uptimeMillis()) - started
        if (mode == Mode.PLAY && step != Step.IDLE && elapsed() >= step.ms) advance()
        if (mode == Mode.PLAY && step != Step.IDLE) postInvalidateOnAnimation()
        title("消消乐",64f,33f,27f)
        title("第 ${board.level} 关",181f,33f,18f,gold)
        box(292f,11f,58f,43f,18f,plum)
        title("暂停",321f,32f,15f)
        box(10f,65f,340f,66f,18f,navy)
        title("得分  ${board.score} / ${board.goal}",105f,88f,17f)
        title("剩余 ${board.moves} 步",277f,88f,17f,gold)
        box(30f,108f,300f,9f,5f,plum)
        box(30f,108f,300f*min(1f,board.score.toFloat()/board.goal),9f,5f,gold)
        grid((elapsed().toFloat()/step.ms).coerceIn(0f,1f))
        title(message,180f,505f,16f,gold)
        title("四连造十字  ·  五连清同色",126f,544f,15f)
        box(249f,523f,98f,43f,21f,gold)
        title("提示",298f,544f,17f,navy)
        title("最高分  $best",180f,588f,14f)
        if (mode != Mode.PLAY) {
            drawColor(0xba100932.toInt())
            box(29f,176f,302f,267f,26f,plum)
            title(when(mode) {
                Mode.WON -> "闯关成功！"
                Mode.LOST -> "步数用完啦"
                else -> "游戏暂停"
            },180f,221f,28f,gold)
            title("本关 ${board.score} 分   ·   目标 ${board.goal}",180f,271f,17f)
            box(54f,310f,252f,52f,24f,gold)
            title(when(mode) {
                Mode.WON -> "下一关"
                Mode.LOST -> "再试一次"
                else -> "继续游戏"
            },180f,336f,20f,navy)
            title("返回大厅",180f,397f,18f)
        }
        restore()
    }
}
