package dev.local.games.gtank

import android.graphics.*
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import dev.local.gameapi.AudioSettings
import kotlin.math.min

class GameActivity : ComponentActivity() {
    private lateinit var game: Battlefield

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        game = Battlefield(this)
        setContentView(game)
        onBackPressedDispatcher.addCallback(this) { game.back() }
    }

    override fun onPause() {
        game.freeze()
        super.onPause()
    }
}

private enum class Page { MODES, MAPS, PLAY, PAUSE, END }
private data class Button(val bounds: RectF, val action: () -> Unit)

private class Battlefield(private val host: GameActivity) : View(host) {
    private val fields = host.assets.open("tank_maps.txt").bufferedReader().use { Field.parse(it.readText()) }
    private val prefs = host.getSharedPreferences("tank", 0)
    private var unlocked = prefs.getInt("unlocked", 1).coerceIn(1,10)
    private val audio = AudioSettings(host)
    private var tone: ToneGenerator? = null
    private val controls = Controls()
    private var mode = Mode.TEAM
    private var page = Page.MODES
    private lateinit var battle: Arena
    private val buttons = mutableListOf<Button>()
    private var last = 0L
    private var countdown = 0
    private var scale = 1f
    private var dx = 0f
    private var dy = 0f
    private var safe = Rect()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val navy = 0xff101f30.toInt()
    private val panel = 0xff223d50.toInt()
    private val gold = 0xffffd572.toInt()
    private val pale = 0xffc9e4ed.toInt()
    private val colors = intArrayOf(0xff52d6ff.toInt(),0xffff954b.toInt(),0xffcd93ff.toInt())

    init {
        setOnApplyWindowInsetsListener { _, insets ->
            @Suppress("DEPRECATION")
            safe = Rect(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            invalidate()
            insets
        }
    }

    private fun show(next: Page) {
        page = next
        controls.clear()
        buttons.clear()
        last = SystemClock.uptimeMillis()
        if (next != Page.PLAY) tone?.stopTone()
        invalidate()
    }

    private fun start(level: Int) {
        battle = Arena(mode,level,fields[level])
        countdown = 60
        show(Page.PLAY)
    }

    fun back() {
        when (page) {
            Page.MODES -> host.finish()
            Page.MAPS -> show(Page.MODES)
            Page.PLAY -> show(Page.PAUSE)
            Page.PAUSE -> show(Page.PLAY)
            Page.END -> show(Page.MAPS)
        }
    }

    fun freeze() {
        if (page == Page.PLAY) show(Page.PAUSE)
        tone?.release()
        tone = null
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) freeze()
    }

    private fun beep(id: Int) {
        if (!audio.sound) return
        if (tone == null) tone = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC,30) }.getOrNull()
        tone?.startTone(id,70)
    }

    private fun advance() {
        val now = SystemClock.uptimeMillis()
        if (now-last > 250) last = now-250
        val before = battle.hits
        while (now-last >= 50) {
            last += 50
            if (countdown > 0) { countdown--; continue }
            battle.tick(controls.moves)
            if (battle.result != null) {
                if (battle.victory) {
                    unlocked = maxOf(unlocked, min(10,battle.level+2))
                    prefs.edit().putInt("unlocked",unlocked).apply()
                }
                show(Page.END)
                beep(ToneGenerator.TONE_PROP_ACK)
                return
            }
        }
        if (battle.hits != before) beep(ToneGenerator.TONE_PROP_BEEP)
        postInvalidateOnAnimation()
    }

    private fun Canvas.box(x: Float,y: Float,w: Float,h: Float,c: Int,r: Float = 6f) {
        paint.color = c
        drawRoundRect(x,y,x+w,y+h,r,r,paint)
    }

    private fun Canvas.label(s: String,x: Float,y: Float,size: Float,c: Int = Color.WHITE) {
        paint.color = c
        paint.textSize = size
        paint.isFakeBoldText = size >= 16
        drawText(s,x,y-(paint.descent()+paint.ascent())/2,paint)
    }

    private fun Canvas.button(x: Float,y: Float,w: Float,s: String,bright: Boolean = false,action: () -> Unit) {
        box(x,y,w,44f,if (bright) gold else panel,15f)
        label(s,x+w/2,y+22,17f,if (bright) navy else Color.WHITE)
        buttons.add(Button(RectF(x,y,x+w,y+44),action))
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        c.drawColor(navy)
        val sw = width-safe.left-safe.right
        val sh = height-safe.top-safe.bottom
        if (sw <= 0 || sh <= 0) return
        scale = min(sw/800f,sh/420f)
        dx = safe.left+(sw-800*scale)/2
        dy = safe.top+(sh-420*scale)/2
        c.save()
        c.translate(dx,dy)
        c.scale(scale,scale)
        buttons.clear()
        if (page == Page.PLAY) advance()
        when (page) {
            Page.MODES -> c.menu()
            Page.MAPS -> c.maps()
            else -> {
                c.scene()
                if (page != Page.PLAY) c.overlay()
            }
        }
        c.restore()
    }

    private fun Canvas.menu() {
        button(16f,14f,113f,"‹ 返回大厅") { host.finish() }
        label("双人坦克大战",400f,44f,34f,gold)
        label("同屏双人   /   每人一指控制方向   /   自动开火",400f,88f,17f,pale)
        Mode.entries.forEachIndexed { i,m ->
            val x = 21f+i*256f
            box(x,122f,246f,215f,panel,20f)
            box(x+14,137f,218f,98f,navy,14f)
            vehicle(x+75,187f,1,colors[0],40f)
            vehicle(x+171,187f,if (i==0) 1 else -1,colors[1],40f)
            if (i==2) vehicle(x+123,159f,W,colors[2],27f)
            else label(if (i==0) "+" else "VS",x+123,187f,17f,gold)
            label(m.title,x+123,267f,24f,colors[i])
            label(m.rule,x+123,306f,14f,pale)
            buttons.add(Button(RectF(x,122f,x+246,337f)) { mode=m; show(Page.MAPS) })
        }
        label("左手区  1P     •     选好地图后倒数 3 秒     •     2P  右手区",400f,381f,16f,pale)
    }

    private fun Canvas.maps() {
        button(14f,10f,110f,"‹ 选模式") { show(Page.MODES) }
        label(mode.title+"  /  选择地图",400f,32f,23f,gold)
        label(if (mode==Mode.TEAM) "已解锁 $unlocked / 10" else "十图任选",702f,32f,16f,pale)
        fields.forEachIndexed { i,f ->
            val x=15f+i%5*155f
            val y=68f+i/5*152f
            val open=mode!=Mode.TEAM || i<unlocked
            box(x,y,148f,144f,panel,12f)
            save()
            translate(x+7.5f,y+8)
            scale(7f,7f)
            terrain(f.tiles.toCharArray())
            val bases = if (mode==Mode.TEAM) listOf(218) else listOf(115,131)
            bases.forEachIndexed { j,p -> box(p%W-.2f,p/W-.2f,1.4f,1.4f,colors[j],.15f) }
            restore()
            label("${i+1}  ${f.name}",x+74,y+121,16f)
            if (open) buttons.add(Button(RectF(x,y,x+148,y+144)) { start(i) })
            else {
                box(x,y,148f,144f,0xb0101f30.toInt(),12f)
                label("待解锁",x+74,y+56,16f,pale)
            }
        }
        label("砖墙可击碎     ·     钢墙挡炮弹     ·     水面可射击",400f,392f,16f,pale)
    }

    private fun Canvas.terrain(tiles: CharArray) {
        box(0f,0f,19f,13f,0xff355c51.toInt(),.15f)
        for (p in tiles.indices) {
            val x=(p%W).toFloat()
            val y=(p/W).toFloat()
            when (tiles[p]) {
                '#' -> {
                    box(x,y,.99f,.99f,0xff192b39.toInt(),.09f)
                    box(x+.05f,y+.04f,.89f,.8f,0xff91a2ae.toInt(),.09f)
                    box(x+.2f,y+.2f,.59f,.5f,0xff5a7182.toInt(),.05f)
                }
                'b' -> {
                    box(x,y,.98f,.98f,0xff8c4433.toInt(),.05f)
                    box(x+.04f,y+.04f,.9f,.38f,0xffe79665.toInt(),.04f)
                    for (k in 0..1) box(x+.04f+.48f*k,y+.51f,.42f,.38f,0xffd97949.toInt(),.04f)
                }
                '~' -> {
                    box(x,y,1f,1f,0xff247ba4.toInt(),0f)
                    box(x+.2f,y+.3f,.55f,.09f,0xff70d4e1.toInt())
                }
                else -> if (p%2==0) box(x,y,1f,1f,0x09000000,0f)
            }
        }
    }

    private fun Canvas.vehicle(x: Float,y: Float,d: Int,color: Int,r: Float) {
        save()
        translate(x,y)
        rotate(90f*directions.indexOf(d))
        scale(r,r)
        for (a in listOf(-.49f,.26f)) {
            box(a,-.42f,.23f,.92f,navy,.06f)
            for (j in 0..3) box(a+.02f,-.35f+j*.22f,.19f,.08f,0xff5f7481.toInt(),.01f)
        }
        box(-.31f,-.41f,.62f,.87f,color,.1f)
        box(-.22f,-.23f,.44f,.47f,navy,.12f)
        box(-.08f,-.66f,.16f,.67f,Color.WHITE,.03f)
        box(-.15f,-.15f,.3f,.31f,color,.08f)
        restore()
    }

    private fun Canvas.scene() {
        val b=battle
        val f=fields[b.level]
        val status=when(mode) {
            Mode.TEAM -> "基地 ${b.bases[0].hp}/10    第 ${maxOf(1,b.wave)} 波 / 3    击毁 ${b.kills}"
            Mode.CHAOS -> "紫军增援 ${8-b.ticks/20%8} 秒    击毁 ${b.kills}"
            Mode.DUEL -> "摧毁敌方基地"
        }
        label("${b.level+1}  ${f.name}    ·    $status",400f,21f,16f,pale)
        save()
        translate(134f,44f)
        scale(28f,28f)
        terrain(b.tiles)
        b.bases.forEach {
            val x=(it.pos%W).toFloat()
            val y=(it.pos/W).toFloat()
            box(x,y,1f,1f,navy,.15f)
            label("★",x+.5f,y+.5f,.88f,colors[it.team])
        }
        b.tanks.forEachIndexed { i,t ->
            if (t.hp==0) return@forEachIndexed
            val x=t.pos%W+.5f
            val y=t.pos/W+.5f
            val col=colors[min(i,2)]
            if (t.shield>0) { paint.color=0x77ffffff; drawCircle(x,y,.61f,paint) }
            vehicle(x,y,t.dir,col,when(t.kind) {
                Kind.BOSS -> 1.18f
                Kind.SCOUT -> .72f
                Kind.HEAVY -> 1f
                else -> .91f
            })
            box(x-.43f,y-.54f,.86f,.09f,navy)
            box(x-.43f,y-.54f,.86f*t.hp/t.kind.armor,.09f,col)
        }
        b.shots.forEach {
            paint.color=if (it.team==2) 0xffffacf7.toInt() else gold
            drawCircle(it.pos%W+.5f,it.pos/W+.5f,.14f,paint)
        }
        restore()
        if (page==Page.PLAY) button(692f,8f,96f,"暂停") { show(Page.PAUSE) }
        for (i in 0..1) {
            val x=if (i==0) 67f else 733f
            val t=b.tanks[i]
            label("${i+1}P",x,101f,26f,colors[i])
            label(if (t.hp>0) "装甲 ${t.hp}/4" else "复活 ${(t.recovery+19)/20}s",x,137f,16f)
            if (!b.team) label("基地 ${b.bases[i].hp}/8",x,166f,16f,colors[i])
            paint.color=panel
            drawCircle(x,290f,61f,paint)
            directions.forEachIndexed { j,d ->
                label(listOf("▲","▶","▼","◀")[j],x+when(d){1->40;-1->-40;else->0},
                    290f+when(d){W->40;-W->-40;else->0},22f,if (d==controls.moves[i]) gold else colors[i])
            }
            paint.color=colors[i]
            drawCircle(x,290f,12f,paint)
        }
        if (countdown>0 && page==Page.PLAY) {
            box(161f,157f,478f,124f,0xe6101f30.toInt(),18f)
            label("${(countdown+19)/20}",400f,197f,43f,gold)
            label(f.tip,400f,247f,17f)
        }
    }

    private fun Canvas.overlay() {
        drawColor(0xb0101f30.toInt())
        box(178f,80f,444f,260f,navy,22f)
        label(battle.result ?: "已暂停",400f,121f,25f,gold)
        val more=battle.victory && battle.level<9
        if (page==Page.PAUSE) {
            button(206f,161f,185f,"继续游戏",true) { show(Page.PLAY) }
            button(409f,161f,185f,if (audio.sound) "音效 开" else "音效 关") {
                audio.sound=!audio.sound; invalidate()
            }
        } else {
            button(206f,161f,388f,if (more) "下一关" else "再来一局",true) {
                start(battle.level + if (more) 1 else 0)
            }
        }
        if (page==Page.PAUSE || more) {
            button(206f,219f,185f,"重新开始") { start(battle.level) }
            button(409f,219f,185f,"选择地图") { show(Page.MAPS) }
        } else {
            button(206f,219f,388f,"选择地图") { show(Page.MAPS) }
        }
        button(206f,277f,185f,"切换模式") { show(Page.MODES) }
        button(409f,277f,185f,"返回大厅") { host.finish() }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i=e.actionIndex
        val x=(e.getX(i)-dx)/scale
        val y=(e.getY(i)-dy)/scale
        when(e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val button=buttons.firstOrNull { it.bounds.contains(x,y) }
                if (button!=null) { button.action(); return true }
                if (page==Page.PLAY && y in 191f..405f) {
                    if (x in 0f..134f) controls.claim(0,e.getPointerId(i))
                    if (x in 666f..800f) controls.claim(1,e.getPointerId(i))
                }
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> controls.lift(e.getPointerId(i))
            MotionEvent.ACTION_CANCEL -> { controls.clear(); return true }
        }
        if (page==Page.PLAY) {
            for (j in 0 until e.pointerCount) {
                val pointer=e.getPointerId(j)
                val side=controls.owners.indexOf(pointer)
                if (side<0) continue
                val center=if (side==0) 67f else 733f
                controls.move(pointer,((e.getX(j)-dx)/scale-center)/61,((e.getY(j)-dy)/scale-290)/61)
            }
        }
        return true
    }
}
