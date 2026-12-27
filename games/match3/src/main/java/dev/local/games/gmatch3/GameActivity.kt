package dev.local.games.gmatch3

import android.content.Context
import android.graphics.*
import android.media.AudioAttributes
import android.media.MediaPlayer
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
    private lateinit var play: OrchardView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        play = OrchardView(this) { finish() }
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

    override fun onResume() {
        super.onResume()
        play.syncMusic()
    }

    override fun onPause() {
        play.pause()
        super.onPause()
    }

    override fun onDestroy() {
        play.release()
        super.onDestroy()
    }
}

private enum class Mode { PLAY, PAUSE, WON, LOST }
private enum class Step(val ms: Long) { IDLE(1), SWAP(125), RETURN(125), POP(210), DROP(245) }

private class OrchardView(context: Context, private val leave: () -> Unit) : View(context) {
    private val save = context.getSharedPreferences("match3", Context.MODE_PRIVATE)
    private var board = Board.load(save.getInt("level", 1), save.getString("board_v1", null))
    private var best = save.getInt("best", 0)
    private val settings = AudioSettings(context)
    private val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
    private val pop = pool.load(context, R.raw.match3_pop, 1)
    private val bell = pool.load(context, R.raw.match3_bell, 1)
    private fun sound(id: Int, rate: Float = 1f) {
        if (settings.sound) pool.play(id,.55f,.55f,1,0,rate)
    }

    private var music: MediaPlayer? = null
    private var gardenStart = SystemClock.uptimeMillis()

    fun syncMusic() {
        if (mode != Mode.PLAY || !settings.music) {
            music?.pause()
            return
        }
        if (music == null) {
            music = MediaPlayer.create(context, R.raw.match3_bunny)?.apply {
                isLooping = true
                setVolume(.48f, .48f)
            }
        }
        music?.start()
    }

    fun release() {
        music?.release()
        music = null
        pool.release()
    }

    private var mode = Mode.PLAY
    private var step = Step.IDLE
    private var started = 0L
    private var pausedAt = 0L
    private var a = -1
    private var b = -1
    private var selected = -1
    private var hint: Pair<Int, Int>? = null
    private var message = "滑动水果，或点选相邻两颗"
    private var scale = 1f
    private var originX = 0f
    private var originY = 0f
    private var downX = 0f
    private var downY = 0f

    private var settling = false
    fun pause() {
        pool.autoPause()
        music?.pause()
        // Finish an accepted swap before suspending, without playing background effects.
        if (mode == Mode.PLAY && step != Step.IDLE) {
            settling = true
            while (step != Step.IDLE) advance()
            settling = false
        }
        if (mode == Mode.PLAY) {
            save.edit().putString("board_v1", board.checkpoint()).apply()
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
        val delay = SystemClock.uptimeMillis() - pausedAt
        started += delay
        gardenStart += delay
        mode = Mode.PLAY
        syncMusic()
        invalidate()
    }

    private fun begin(next: Step) {
        step = next
        started = SystemClock.uptimeMillis()
        if (next == Step.POP) {
            message = if (board.combo > 1) "连锁 × ${board.combo}    +${board.gain}" else "+${board.gain} 分"
            if (!settling) sound(pop, min(1.9f, .93f + .14f*board.combo))
        }
    }

    private fun advance() {
        when (step) {
            Step.SWAP -> if (board.move(a,b)) begin(Step.POP) else {
                message = "三个相同水果连成一线"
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
                if (mode != Mode.PLAY) {
                    pausedAt = SystemClock.uptimeMillis()
                    syncMusic()
                }
                if (mode == Mode.WON && !settling) sound(bell)
                if (mode == Mode.PLAY && board.ensureMove()) message = "自动重排 · 不扣步数"
                save.edit().putInt("best",best)
                    .putString("board_v1", board.checkpoint())
                    .putInt("level", board.level + if (mode == Mode.WON) 1 else 0).apply()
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
                    resume()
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
        if (y in 508f..568f && x > 240f) {
            selected = -1
            hint = board.hint()
            message = "交换金框中的两个水果"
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
    private val orchard = Orchard(resources)
    private val gold = 0xffffdf69.toInt()
    private val cocoa = 0xff51230e.toInt()
    private val felt = 0xff114447.toInt()
    private val wood = LinearGradient(0f, 0f, 0f, 48f,
        0xffffe4ac.toInt(), 0xffeda65e.toInt(), Shader.TileMode.MIRROR)

    private fun Canvas.panel(x: Float, y: Float, w: Float, h: Float) {
        val r = min(21f,h/2)
        box(x,y+3,w,h,r,0xff713b1b.toInt())
        box(x,y,w,h,r,0xffb8672d.toInt())
        box(x+2,y+2,w-4,h-5,r-2,0xffffedbe.toInt())
        ink.shader = wood
        box(x+3,y+4,w-6,h-8,r-3,Color.WHITE)
        ink.shader = null
    }

    private fun Canvas.box(x: Float,y: Float,w: Float,h: Float,r: Float,color: Int) {
        ink.color = color
        drawRoundRect(x,y,x+w,y+h,r,r,ink)
    }
    private fun Canvas.title(text: String,x: Float,y: Float,size: Float,color: Int = cocoa) {
        ink.color = color
        ink.textSize = size
        drawText(text,x,y-(ink.ascent()+ink.descent())/2,ink)
    }
    private fun Canvas.fruit(i: Int, x: Float, y: Float, size: Float) {
        val gem = board.gems[i]
        orchard.sprite(this, gem%10, x, y, 37f*size)
        if (gem >= CROSS && size > .1f) {
            val bx = x + 11*size
            val by = y + 11*size
            ink.color = gold
            drawCircle(bx,by,9f*size,ink)
            ink.color = cocoa
            drawCircle(bx,by,8f*size,ink)
            title(if (gem >= PRISM) "★" else "+",bx,by,14f*size,gold)
        }
    }

    private fun cx(i: Int) = 36.5f + i%N*41
    private fun cy(i: Int) = 169.5f + i/N*41
    private fun Canvas.grid(t: Float) {
        panel(5f,137f,350f,351f)
        box(12f,145f,336f,336f,13f,0xff082e32.toInt())
        save()
        clipRect(16f,149f,344f,477f)
        for (i in board.gems.indices) {
            val marked = selected == i || hint?.first == i || hint?.second == i
            box(cx(i)-19.5f,cy(i)-19.5f,39f,39f,8f,if (marked) gold else felt)
            if (marked) box(cx(i)-17,cy(i)-17,34f,34f,6f,felt)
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
                    s = 1-t*t + .13f*sin(PI.toFloat()*t)
                    ink.color = gold
                    for (k in 0..5) {
                        val angle = k*PI/3
                        drawCircle(x+cos(angle).toFloat()*21*t,y+sin(angle).toFloat()*21*t,3*(1-t),ink)
                    }
                }
                Step.DROP -> y -= board.fall[i]*41*(1-t)*(1-t)
                Step.IDLE -> Unit
            }
            fruit(i,x,y,s)
        }
        restore()
    }

    override fun onDraw(c: Canvas) = with(c) {
        val w = width - paddingLeft - paddingRight
        val h = height - paddingTop - paddingBottom
        if (w <= 0 || h <= 0) return@with
        orchard.background(this)
        scale = min(w/360f,h/602f)
        originX = paddingLeft+(w-360*scale)/2
        originY = paddingTop+(h-602*scale)/2
        save()
        translate(originX,originY)
        scale(scale,scale)
        val now = if (mode == Mode.PLAY) SystemClock.uptimeMillis() else pausedAt
        if (mode == Mode.PLAY && step != Step.IDLE && now-started >= step.ms) advance()
        if (mode == Mode.PLAY) {
            if (step == Step.IDLE) postInvalidateDelayed(50L) else postInvalidateOnAnimation()
        }
        val t = ((now-started).toFloat()/step.ms).coerceIn(0f,1f)
        orchard.breeze(this, (now-gardenStart)/1000f, -originY/scale, (height-originY)/scale)
        panel(102f,12f,156f,45f)
        title("第 ${board.level} 关",180f,34f,22f)
        orchard.sprite(this,8,105f,40f,22f)
        orchard.sprite(this,8,255f,30f,18f)
        panel(301f,10f,45f,45f)
        box(315f,23f,6f,19f,3f,cocoa)
        box(326f,23f,6f,19f,3f,cocoa)

        panel(8f,69f,344f,66f)
        val cheer = board.combo > 1 && (step == Step.POP || step == Step.DROP)
        val hop = if (cheer) 5f*sin(PI.toFloat()*t) else 0f
        orchard.sprite(this,if (cheer || mode == Mode.WON) 7 else 6,51f,42f-hop,72f)
        title("得分  ${board.score} / ${board.goal}",112f,92f,16f)
        box(27f,108f,170f,12f,6f,cocoa)
        val progress = min(1f,board.score.toFloat()/board.goal)
        box(29f,110f,166f*progress,8f,4f,0xff91cc25.toInt())
        box(213f,82f,1.5f,40f,1f,0x5096481e)
        title("剩余",239f,103f,15f)
        title(board.moves.toString(),285f,101f,30f,0xffa12e0a.toInt())
        title("步",323f,103f,16f)
        grid(t)

        panel(10f,503f,225f,60f)
        title(message,122f,522f,15f)
        title("四连造十字  ·  五连清同色",122f,545f,13f)
        box(246f,516f,104f,46f,23f,0xffad5310.toInt())
        box(246f,512f,104f,46f,23f,gold)
        orchard.sprite(this,8,268f,535f,24f)
        title("提示",311f,535f,19f)
        panel(102f,570f,156f,29f)
        title("最高分  $best",180f,584f,14f)
        if (mode != Mode.PLAY) {
            drawColor(0xa013261a.toInt())
            panel(29f,176f,302f,267f)
            orchard.sprite(this,if (mode == Mode.WON) 7 else 6,180f,145f,84f)
            title(when(mode) {
                Mode.WON -> "闯关成功！"
                Mode.LOST -> "步数用完啦"
                else -> "游戏暂停"
            },180f,221f,28f)
            title("本关 ${board.score} 分   ·   目标 ${board.goal}",180f,271f,17f)
            box(54f,310f,252f,52f,24f,gold)
            title(when(mode) {
                Mode.WON -> "下一关"
                Mode.LOST -> "再试一次"
                else -> "继续游戏"
            },180f,336f,20f)
            title("返回大厅",180f,397f,18f)
        }
        restore()
    }
}
