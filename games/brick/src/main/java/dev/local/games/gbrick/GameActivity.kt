package dev.local.games.gbrick

import android.content.Context
import android.graphics.*
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.local.gameapi.AudioSettings
import kotlin.math.*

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

    override fun onPause() { field.pause(); super.onPause() }
    override fun onDestroy() { field.release(); super.onDestroy() }
}

private class Field(context: Context, val leave: () -> Unit) : View(context) {
    private val prefs = context.getSharedPreferences("brick",Context.MODE_PRIVATE)
    private val audio = AudioSettings(context)
    private val tone = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 36) }.getOrNull()
    private val sky = context.getDrawable(R.drawable.brick_backdrop)!!
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val colors = intArrayOf(0xffff6288.toInt(),0xffffbc54.toInt(),0xff55edd4.toInt(),
        0xff6cbcff.toInt(),0xffbb92ff.toInt())
    private val mint = colors[2]
    private val ink = 0xff1b1539.toInt()
    private val muted = 0xffc3bceb.toInt()
    private var unlocked = prefs.getInt("level",1).coerceIn(1,Arcade.LAST)
    private var game = Arcade(unlocked)
    private var best = 0
    private var tick = 0L
    private var scale = 1f
    private var leftEdge = 0f
    private var topEdge = 0f
    private var pointer = -1
    private class Spark(var x: Float, var y: Float, val dx: Float, var dy: Float, val color: Int, var t: Float=.36f)
    private val sparks = mutableListOf<Spark>()
    private val trail = FloatArray(16)
    private var trailSize = 0

    init {
        setOnApplyWindowInsetsListener { _, insets ->
            val cutout = WindowInsetsCompat.toWindowInsetsCompat(insets,this)
                .getInsets(WindowInsetsCompat.Type.displayCutout())
            setPadding(cutout.left,cutout.top,cutout.right,cutout.bottom)
            insets
        }
        bind(Arcade.restore(prefs.getString("round_v1", null), unlocked) ?: Arcade(unlocked))
    }

    private fun beep(type: Int) {
        if (audio.sound) tone?.startTone(type, 65)
    }

    private var lastSave = 0L
    private fun store() {
        prefs.edit().putString("round_v1", game.checkpoint()).apply()
        lastSave = System.nanoTime()
    }

    private fun reset(level: Int) {
        bind(Arcade(level))
        store()
    }

    private fun bind(round: Arcade) {
        game = round
        best = prefs.getInt("best_${game.level}",0)
        sparks.clear()
        trailSize = 0
        game.hit = { tile ->
            beep(ToneGenerator.TONE_PROP_BEEP)
            repeat(8) {
                val a = it * .785f
                sparks += Spark(tile.x+18, tile.y+9, 94*cos(a), 94*sin(a), colors[tile.color])
            }
        }
        game.caught = { beep(ToneGenerator.TONE_PROP_ACK) }
        invalidate()
    }

    private fun update() {
        val now = System.nanoTime()
        val dt = ((now-tick)/1e9f).coerceIn(0f,.05f)
        tick = now
        for (i in sparks.indices.reversed()) {
            val p = sparks[i]
            p.t -= dt
            if (p.t <= 0) sparks.removeAt(i) else {
                p.x += p.dx*dt
                p.y += p.dy*dt
                p.dy += 260*dt
            }
        }
        trail.copyInto(trail,2,0,trail.size-2)
        trail[0] = game.x
        trail[1] = game.y
        trailSize = min(8,trailSize+1)
        game.advance(dt)
        if (game.stage != Stage.RUNNING) {
            trailSize = 0
            sparks.clear()
            if (game.stage == Stage.WON) {
                unlocked = max(unlocked, min(Arcade.LAST,game.level+1))
                best = max(best,game.score)
                prefs.edit().putInt("level",unlocked).putInt("best_${game.level}",best)
                    .remove("round_v1").apply()
                beep(ToneGenerator.TONE_PROP_ACK)
            } else {
                store()
                beep(ToneGenerator.TONE_PROP_NACK)
            }
        } else if (now - lastSave >= 2_000_000_000L) store()
    }

    fun back() { if (game.stage == Stage.RUNNING) pause() else leave() }
    fun pause() {
        game.pause()
        store()
        pointer = -1
        tone?.stopTone()
        invalidate()
    }
    fun release() { tone?.release() }
    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) pause()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = (event.x-leftEdge)/scale
        val y = (event.y-topEdge)/scale
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pointer = event.getPointerId(0)
                when {
                    y in 0f..62f && x < 76 -> back()
                    y in 0f..62f && x > 284 -> {
                        if (game.stage == Stage.RUNNING) pause()
                        else if (game.stage == Stage.PAUSED) resumeRound()
                    }
                    game.stage == Stage.RUNNING -> game.move(x)
                    game.stage == Stage.READY -> when {
                        y in 308f..387f && x in 42f..107f && game.level > 1 -> reset(game.level-1)
                        y in 308f..387f && x in 253f..318f && game.level < unlocked -> reset(game.level+1)
                        y in 388f..456f && x in 55f..305f -> {
                            tick = System.nanoTime()
                            game.launch()
                            pointer = -1
                        }
                        y > 506f -> game.move(x)
                    }
                    x in 54f..306f && y in 336f..396f -> when (game.stage) {
                        Stage.PAUSED -> resumeRound()
                        Stage.WON -> reset(if (game.level < Arcade.LAST) game.level+1 else 1)
                        else -> reset(game.level)
                    }
                    x in 54f..178f && y in 402f..464f -> reset(game.level)
                    x in 182f..306f && y in 402f..464f -> leave()
                }
            }
            MotionEvent.ACTION_MOVE -> if (pointer == event.getPointerId(0) &&
                (game.stage == Stage.RUNNING || (game.stage == Stage.READY && y > 506))) game.move(x)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pointer = -1
        }
        invalidate()
        return true
    }

    private fun resumeRound() {
        tick = System.nanoTime()
        game.stage = Stage.RUNNING
        pointer = -1
    }

    private fun Canvas.box(x: Float, y: Float, w: Float, h: Float, c: Int, r: Float=8f) {
        paint.color = c
        drawRoundRect(x,y,x+w,y+h,r,r,paint)
    }
    private fun Canvas.label(s: String, x: Float, y: Float, size: Float, c: Int = Color.WHITE) {
        paint.color = c
        paint.textSize = size
        drawText(s,x,y-(paint.ascent()+paint.descent())/2,paint)
    }
    private fun Canvas.dot(x: Float, y: Float, r: Float, c: Int) {
        paint.color = c
        drawCircle(x,y,r,paint)
    }
    private fun Canvas.button(y: Float, text: String) {
        box(65f,y+4,230f,50f,0xff158786.toInt(),18f)
        box(65f,y,230f,50f,mint,18f)
        label(text,180f,y+25,20f,ink)
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        if (game.stage == Stage.RUNNING) update()
        sky.setBounds(0,0,width,height)
        sky.draw(this)
        val w = width-paddingLeft-paddingRight
        val h = height-paddingTop-paddingBottom
        scale = min(w/360f,h/640f)
        leftEdge = paddingLeft+(w-360*scale)/2
        topEdge = paddingTop+(h-640*scale)/2
        save()
        translate(leftEdge,topEdge)
        scale(scale,scale)
        repeat(95) { dot((it*37%353).toFloat(),(it*71%637).toFloat(),if(it%7==0)1.4f else .75f,0x6fffffff) }
        box(12f,10f,60f,40f,0xff362c61.toInt(),16f)
        label(if (game.stage==Stage.RUNNING) "‹ 返回" else "‹ 大厅",42f,30f,14f)
        label("打 砖 块",180f,30f,24f)
        if (game.stage == Stage.RUNNING || game.stage == Stage.PAUSED) {
            box(288f,10f,60f,40f,0xff362c61.toInt(),16f)
            label(if (game.stage==Stage.RUNNING) "暂停" else "继续",318f,30f,14f,mint)
        }
        box(16f,62f,328f,40f,0xff302956.toInt(),14f)
        label("第 ${game.level} 关",68f,82f,16f,mint)
        label("${game.score} 分",180f,82f,18f)
        label("♥  ×  ${game.lives}",289f,82f,17f,colors[0])
        box(14f,110f,332f,482f,0x506299ff,13f)
        box(16f,112f,328f,478f,0xdd110f30.toInt(),12f)
        repeat(14) { row -> repeat(10) { col -> dot(36f+32*col,135f+32*row,1f,0x26a7ddff) } }
        for (t in game.tiles) {
            box(t.x,t.y,36f,18f,colors[t.color],5f)
            box(t.x+2,t.y+1,32f,3f,0x66ffffff,2f)
            if (t.hits > 1) box(t.x+4,t.y+6,28f,8f,0x99262146.toInt(),2f)
            t.gift?.let { label(it.symbol,t.x+18,t.y+9,13f,ink) }
        }
        for (drop in game.drops) {
            dot(drop.x,drop.y,11f,colors[1])
            label(drop.gift.symbol,drop.x,drop.y,16f,ink)
        }
        for (s in sparks) dot(s.x,s.y,s.t*9f,s.color)
        val ballColor = if (game.fire>0) colors[1] else Color.WHITE
        for (i in 0 until trailSize) dot(trail[i*2],trail[i*2+1],5f-i*.58f,0x5584eaff)
        dot(game.x,game.y,11f,0x3884eaff)
        dot(game.x,game.y,Arcade.R,ballColor)
        box(game.paddle-game.half,Arcade.FLOOR,2*game.half,13f,mint)
        box(game.paddle-game.half+5,Arcade.FLOOR+1,2*game.half-10,4f,Color.WHITE)
        when (game.stage) {
            Stage.READY -> {
                box(40f,320f,280f,185f,0xfa282150.toInt(),24f)
                if (game.level > 1) label("‹",76f,351f,36f,mint)
                if (game.level < unlocked) label("›",284f,351f,36f,mint)
                label("第 ${game.level} / 20 关",180f,349f,21f)
                label("本关最佳  $best",180f,375f,14f,muted)
                button(393f,if (game.lives < 3 || game.score > 0) "再次发射" else "发射小球")
                label("↔ 加宽     + 加生命     穿 穿透",180f,473f,15f,colors[1])
            }
            Stage.RUNNING -> Unit
            else -> {
                box(16f,112f,328f,478f,0x99110e29.toInt())
                box(35f,210f,290f,262f,0xff332859.toInt(),24f)
                val win = game.stage == Stage.WON
                val paused = game.stage == Stage.PAUSED
                label(when {
                    paused -> "已暂停"
                    win && game.level == Arcade.LAST -> "全关卡通关！"
                    win -> "闯关成功！"
                    else -> "挑战结束"
                },180f,259f,28f,if (win) colors[1] else Color.WHITE)
                label("得分  ${game.score}    ·    本关最佳  $best",180f,304f,16f,muted)
                button(340f,when {
                    paused -> "继续游戏"
                    win && game.level==Arcade.LAST -> "从第一关开始"
                    win -> "下一关"
                    else -> "再试一次"
                })
                label(if (game.stage == Stage.LOST) "选关" else "重玩",117f,432f,17f)
                label("回大厅",241f,432f,17f)
            }
        }
        val tip = if (game.wide>0 || game.fire>0)
            listOfNotNull(if (game.wide>0) "加宽 ${ceil(game.wide).toInt()} 秒" else null,
                if (game.fire>0) "穿透 ${ceil(game.fire).toInt()} 秒" else null).joinToString("    ")
            else "左右拖动挡板  ·  接住小球和道具"
        label(tip,180f,615f,15f,muted)
        restore()
        if (game.stage == Stage.RUNNING) postInvalidateOnAnimation()
    }
}
