package dev.local.games.gbrick

import android.graphics.*
import android.media.ToneGenerator
import kotlin.math.*

internal enum class Touch { BACK, DRAG, BUTTON }
private enum class Panel { LEVELS, GUIDE }

// The board uses a 360 x 640 design space. The old simulation keeps its own 112..590
// vertical range so saved balls, bricks and drops all share the same transform.
internal class CandyScene(
    private val board: Bitmap,
    private val atlas: Bitmap,
    private val clouds: Bitmap,
    initial: Arcade,
    var unlocked: Int,
    val best: IntArray,
    val stars: IntArray
) {
    var game = initial
        private set
    var sound: (Int) -> Unit = {}
    private var aimRight = true
    private var panel: Panel? = null
    private var scale = 1f
    private var left = 0f
    private var top = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val chocolate = 0xff652d21.toInt()
    private val berry = 0xffb72453.toInt()
    private val cream = 0xffffefcb.toInt()
    private val gold = 0xffffca33.toInt()
    private val colors = intArrayOf(0xffff415c.toInt(), 0xffff8e17.toInt(), 0xffffdf45.toInt(),
        0xffb2ee31.toInt(), 0xff44baff.toInt(), 0xffdc57ff.toInt())
    private val target = RectF()
    private val starPath = Path()
    private val src = arrayOf(
        Rect(31,33,308,170), Rect(319,33,597,170),
        Rect(30,183,308,316), Rect(319,183,597,316),
        Rect(30,330,308,461), Rect(319,330,597,461),
        Rect(30,486,598,597)
    )

    private class Spark(var x: Float, var y: Float, val dx: Float, var dy: Float, val color: Int, var life: Float=.36f)
    private val sparks = mutableListOf<Spark>()
    private val trail = FloatArray(16)
    private var trailSize = 0
    private var flash = 0f
    private var flashText = ""
    private var flashX = 0f
    private var flashY = 0f

    init { bind(initial) }

    private fun bind(round: Arcade) {
        game = round
        aimRight = round.paddle <= 180
        panel = null
        sparks.clear()
        trailSize = 0
        flash = 0f
        game.hit = { t ->
            if (flash < .49f) sound(ToneGenerator.TONE_PROP_BEEP)
            val x = t.x+18
            val y = t.y+9
            repeat(7) {
                val a = it * .898f
                sparks += Spark(x, y, 93*cos(a), 93*sin(a), colors[t.color])
            }
            if (round.combo >= 2) {
                flash = .5f
                flashText = "${round.combo} 连击"
                flashX = x.coerceIn(56f, 304f)
                flashY = y+32
            }
        }
        game.caught = { sound(ToneGenerator.TONE_PROP_ACK) }
    }

    fun advance(dt: Float) {
        if (game.stage != Stage.RUNNING) return
        flash -= dt
        for (i in sparks.indices.reversed()) {
            val p = sparks[i]
            p.life -= dt
            if (p.life <= 0) sparks.removeAt(i) else {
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
            flash = 0f
            val n = game.level
            if (game.stage == Stage.WON) {
                unlocked = max(unlocked, min(Arcade.LAST,n+1))
                best[n] = max(best[n],game.score)
                stars[n] = max(stars[n],game.stars)
                sound(ToneGenerator.TONE_PROP_ACK)
            } else sound(ToneGenerator.TONE_PROP_NACK)
        }
    }

    fun closePanel(): Boolean {
        if (panel == null) return false
        panel = null
        return true
    }

    fun drag(px: Float) {
        if (panel == null && (game.stage == Stage.RUNNING || game.stage == Stage.READY))
            game.move((px-left)/scale)
    }

    fun tap(px: Float, py: Float): Touch {
        val x = (px-left)/scale
        val y = (py-top)/scale
        if (x !in 0f..360f || y !in 0f..640f) return Touch.BUTTON
        when {
            y in 24f..74f && x < 84 -> return Touch.BACK
            y in 24f..74f && x > 276 -> if (!closePanel()) {
                when (game.stage) {
                    Stage.RUNNING -> game.pause()
                    Stage.PAUSED -> game.stage = Stage.RUNNING
                    else -> panel = Panel.LEVELS
                }
            }
            panel != null -> {
                if (y in 487f..545f && x in 66f..294f) closePanel()
                else if (panel == Panel.LEVELS && y in 222f..<478f && x in 40f..<320f) {
                    val n = 1 + ((x-40)/56).toInt() + 5*((y-222)/64).toInt()
                    if (n <= unlocked) {
                        if (n == game.level && game.stage == Stage.READY) closePanel()
                        else bind(Arcade(n))
                    }
                }
            }
            game.stage == Stage.RUNNING || (game.stage == Stage.READY && y in 533f..597f) -> {
                drag(px)
                return Touch.DRAG
            }
            game.stage == Stage.READY -> when {
                y in 420f..478f && x in 58f..302f -> game.launch(aimRight)
                y in 479f..528f && x in 42f..178f -> aimRight = !aimRight
                y in 479f..528f && x in 182f..318f -> panel = Panel.GUIDE
            }
            x in 60f..300f && y in 366f..423f -> when (game.stage) {
                Stage.PAUSED -> game.stage = Stage.RUNNING
                Stage.WON -> if (game.level == Arcade.LAST) panel = Panel.LEVELS else bind(Arcade(game.level+1))
                else -> bind(Arcade(game.level))
            }
            y in 432f..485f && x in 44f..178f -> when (game.stage) {
                Stage.LOST -> panel = Panel.LEVELS
                else -> bind(Arcade(game.level))
            }
            y in 432f..485f && x in 182f..316f -> return Touch.BACK
        }
        return Touch.BUTTON
    }

    private fun Canvas.box(x: Float, y: Float, w: Float, h: Float, c: Int, r: Float=8f) {
        paint.color = c
        drawRoundRect(x,y,x+w,y+h,r,r,paint)
    }
    private fun Canvas.label(s: String, x: Float, y: Float, size: Float, c: Int = chocolate) {
        paint.color = c
        paint.textSize = size
        drawText(s,x,y-(paint.ascent()+paint.descent())/2,paint)
    }
    private fun Canvas.dot(x: Float, y: Float, r: Float, c: Int) {
        paint.color = c
        drawCircle(x,y,r,paint)
    }

    private fun Canvas.star(x: Float, y: Float, r: Float, filled: Boolean = true) {
        starPath.rewind()
        for (i in 0..9) {
            val a = i * PI / 5
            val d = if (i%2 == 0) r else r*.53f
            val px = x + d*sin(a).toFloat()
            val py = y - d*cos(a).toFloat()
            if (i == 0) starPath.moveTo(px,py) else starPath.lineTo(px,py)
        }
        starPath.close()
        paint.style = Paint.Style.FILL_AND_STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = r*.25f
        paint.color = if (filled) 0xffb95b0b.toInt() else 0xffd69567.toInt()
        drawPath(starPath,paint)
        paint.style = Paint.Style.FILL
        paint.color = if (filled) gold else 0xffffd6aa.toInt()
        drawPath(starPath,paint)
    }

    private fun Canvas.rating(x: Float, y: Float, r: Float, count: Int) {
        for (i in 0..2) star(x + (i-1)*r*2.55f,y,r,i<count)
    }

    private fun Canvas.sprite(index: Int, x: Float, y: Float, w: Float, h: Float) {
        target.set(x,y,x+w,y+h)
        paint.color = Color.WHITE
        drawBitmap(atlas,src[index],target,paint)
    }

    private fun Canvas.candy(t: Tile) {
        val x = t.x + 18
        val y = t.y + 9
        box(t.x+.7f,t.y+2,35f,18f,0x52460830,5f)
        sprite(t.color,t.x,t.y,36f,18f)
        when {
            t.star -> star(x,y,8f)
            t.crown -> {
                box(x-14,y-6,28f,13f,0xff79294b.toInt(),5f)
                label("♛",x-5,y,13f,gold)
                label(t.hits.toString(),x+6,y,11f,cream)
            }
            t.hits > 1 -> {
                box(x-14,y-5,28f,10f,0xff61271a.toInt(),3f)
                repeat(3) { box(x-12+it*8.5f,y-4,7f,6f,0xffa75631.toInt(),1.5f) }
            }
            t.burst -> {
                dot(x,y,7.5f,cream)
                dot(x,y,6f,berry)
                label("!",x,y,11f,Color.WHITE)
            }
            t.gift != null -> token(x,y,t.gift,7.5f)
        }
    }

    private fun Canvas.token(x: Float, y: Float, gift: Gift, r: Float) {
        dot(x,y+r*.09f,r,0xff9a480c.toInt())
        dot(x,y,r,0xfffff5b1.toInt())
        dot(x,y,r*.84f,gold)
        label(gift.symbol,x,y,r*1.28f,chocolate)
    }

    private fun Canvas.playfield() {
        save()
        clipRect(11f,136f,349f,580f)
        translate(0f,136f)
        scale(1f,444f/478f)
        translate(0f,-112f)
        for (t in game.tiles) candy(t)
        for (drop in game.drops) token(drop.x,drop.y,drop.gift,11f)
        for (p in sparks) dot(p.x,p.y,p.life*8f,p.color)
        if (flash > 0) {
            val y = flashY + flash*28
            box(flashX-33,y-10,66f,20f,0xdd722546.toInt(),10f)
            label(flashText,flashX,y,13f,cream)
        }
        val fire = game.fire > 0
        for (i in 0 until trailSize) {
            dot(trail[i*2],trail[i*2+1],5f-i*.56f,if (fire) 0x77ffb20c else 0x50fff9de)
        }
        dot(game.x,game.y+1,7f,0x56462427)
        dot(game.x,game.y,Arcade.R,if (fire) gold else 0xffffe6cc.toInt())
        dot(game.x-1,game.y-1,4.8f,if (fire) cream else Color.WHITE)
        if (game.shield) box(16f,581f,328f,4f,0xff9affee.toInt())
        sprite(6,game.paddle-game.half,Arcade.FLOOR,2*game.half,16f)
        restore()
    }

    private fun Canvas.card(y: Float, height: Float) {
        box(30f,y+6,300f,height,0x613c1731,25f)
        box(30f,y,300f,height,0xffb96039.toInt(),25f)
        box(31f,y,298f,height-3,0xffffb266.toInt(),24f)
        box(34f,y+3,292f,height-10,0xfffffaf0.toInt(),21f)
        box(36f,y+7,288f,height-16,cream,20f)
    }

    private fun Canvas.action(y: Float, text: String) {
        box(64f,y+4,232f,48f,0xff9f2445.toInt(),23f)
        box(64f,y,232f,48f,0xffe93766.toInt(),23f)
        box(69f,y+2,222f,18f,0xffff6484.toInt(),12f)
        box(85f,y+4,28f,3f,0x99ffffff.toInt())
        label(text,180f,y+24,19f,Color.WHITE)
    }

    private fun Canvas.pair(y: Float, first: String, second: String) {
        for (i in 0..1) {
            val x = 112f+i*136f
            box(x-62,y-17,124f,36f,0xffe69c5e.toInt(),17f)
            box(x-62,y-19,124f,35f,0xffffd69b.toInt(),17f)
            label(if (i == 0) first else second,x,y-2,15f)
        }
    }

    private fun Canvas.ready() {
        card(340f,192f)
        label(game.title,180f,361f,19f,berry)
        rating(120f,383f,8f,stars[game.level])
        label("最佳  ${best[game.level]} 分",223f,383f,13f)
        label(if (game.goal == Goal.HARVEST) "打碎 ${game.target} 块果冻就能过关" else game.goal.hint,180f,406f,14f)
        action(423f,if (aimRight) "向右发射  ↗" else "↖  向左发射")
        pair(503f,"换方向","玩法说明")
    }

    private fun Canvas.result() {
        val won = game.stage == Stage.WON
        val paused = game.stage == Stage.PAUSED
        card(210f,292f)
        label(when {
            paused -> "已暂停"
            won && game.level == Arcade.LAST -> "糖果大满贯！"
            won -> "闯关成功！"
            else -> "再试一次吧"
        },180f,247f,24f,berry)
        if (won) rating(180f,288f,17f,game.stars)
        else label(game.progress,180f,286f,17f)
        label("得分  ${game.score}    ·    最佳  ${best[game.level]}",180f,322f,15f)
        label("最高 ${game.peak} 连击    ·    漏球 ${game.misses} 次",180f,346f,13f,berry)
        action(369f,when {
            paused -> "继续游戏"
            won && game.level == Arcade.LAST -> "收集更多星星"
            won -> "下一关"
            else -> "重新挑战"
        })
        pair(459f,if (game.stage == Stage.LOST) "选关" else "重玩","回大厅")
    }

    private fun Canvas.selectLevel() {
        card(155f,401f)
        label("糖果乐园",180f,183f,21f,berry)
        star(137f,207f,8f)
        label("已收集  ${stars.sum()} / 60",195f,207f,13f)
        for (n in 1..Arcade.LAST) {
            val x = 68f + (n-1)%5 * 56
            val y = 254f + (n-1)/5 * 64
            val locked = n > unlocked
            val current = n == game.level
            val color = when {
                locked -> 0xffefd3bc.toInt()
                current -> 0xffff91ac.toInt()
                else -> 0xffffcd7e.toInt()
            }
            box(x-24,y-26,48f,55f,0xffc6865e.toInt(),12f)
            box(x-24,y-28,48f,54f,color,12f)
            label(n.toString(),x,y-8,17f,if (locked) 0xff996e59.toInt() else chocolate)
            if (locked) label("待解锁",x,y+12,10f,0xff855a49.toInt())
            else rating(x,y+11,5.6f,stars[n])
        }
        action(488f,"返回")
    }

    private fun Canvas.guide() {
        card(155f,401f)
        label("玩转糖果",180f,187f,21f,berry)
        label("左右拖动挡板，用两端改变球路",180f,222f,15f)
        label("看下方目标，完成即可解锁下一关",180f,247f,14f)
        label("击中感叹号，炸开周围八格",180f,272f,14f)
        label("金色道具要用挡板接住",180f,307f,16f,berry)
        Gift.entries.forEachIndexed { i,gift ->
            val x = 76f+i%2*124
            val y = 340f+i/2*35
            token(x,y,gift,11f)
            label(when (gift) {
                Gift.WIDE -> "加宽 12 秒"
                Gift.LIFE -> "生命 +1"
                Gift.FIRE -> "穿透 6 秒"
                Gift.SHIELD -> "防漏 1 次"
            },x+53,y,13f)
        }
        label("怎样拿三星？",180f,414f,16f,berry)
        label("过关、不漏球、三连击各得一星",180f,441f,14f)
        label("球回到挡板前，击中三次就算三连击",180f,464f,13f)
        action(488f,"知道了")
    }

    fun draw(c: Canvas, width: Int, height: Int) = with(c) {
        if (width <= 0 || height <= 0) return@with
        scale = min(width/360f,height/640f)
        left = (width-360*scale)/2
        top = (height-640*scale)/2
        if (left > .5f || top > .5f) {
            val span = max(width.toFloat(), height * 1.25f)
            target.set((width-span)/2,0f,(width+span)/2,height.toFloat())
            paint.color = Color.WHITE
            drawBitmap(clouds,null,target,paint)
        }
        save()
        translate(left,top)
        scale(scale,scale)
        target.set(0f,0f,360f,640f)
        paint.color = Color.WHITE
        drawBitmap(board,null,target,paint)
        label(if (panel != null || game.stage == Stage.RUNNING) "‹ 返回" else "‹ 大厅",43f,48f,15f)
        label(when {
            panel != null -> "关闭"
            game.stage == Stage.RUNNING -> "暂停"
            game.stage == Stage.PAUSED -> "继续"
            else -> "选关"
        },316f,48f,15f)
        label("第 ${game.level} 关",72f,99f,16f)
        label("${game.score} 分",180f,99f,19f)
        label("♥",267f,99f,22f,0xffed2347.toInt())
        label("× ${game.lives}",300f,99f,17f)
        playfield()
        if (panel != null || (game.stage != Stage.READY && game.stage != Stage.RUNNING))
            box(11f,136f,338f,444f,0x70381a38,14f)
        when (panel) {
            Panel.LEVELS -> selectLevel()
            Panel.GUIDE -> guide()
            null -> when (game.stage) {
                Stage.READY -> ready()
                Stage.RUNNING -> Unit
                else -> result()
            }
        }
        if (game.stage == Stage.RUNNING && (game.wide > 0 || game.fire > 0 || game.shield)) {
            val buffs = buildList {
                if (game.wide > 0) add("加宽 ${ceil(game.wide).toInt()}秒")
                if (game.fire > 0) add("穿透 ${ceil(game.fire).toInt()}秒")
                if (game.shield) add("护盾")
            }
            label(game.progress,180f,607f,13f)
            label(buffs.joinToString("  "),180f,620f,11f,berry)
        } else label(game.progress,180f,614f,15f)
        restore()
    }
}
