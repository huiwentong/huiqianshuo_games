package dev.local.games.gtank

import android.graphics.*
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import kotlin.math.min

class GameActivity : ComponentActivity() {
    private lateinit var game: Battlefield

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        game = Battlefield(this)
        setContentView(game)
        onBackPressedDispatcher.addCallback(this) { game.back() }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        game.handleKey(event) || super.dispatchKeyEvent(event)

    override fun onDestroy() {
        game.release()
        super.onDestroy()
    }

    override fun onPause() {
        game.freeze()
        super.onPause()
    }
}

private enum class Page { MODES, MAPS, PLAY, PAUSE, END, GUIDE }
private data class Button(val bounds: RectF, val action: () -> Unit)

private class Battlefield(private val host: GameActivity) : View(host) {
    private val fields = host.assets.open("tank_maps.txt").bufferedReader().use { Field.parse(it.readText()) }
    private val prefs = host.getSharedPreferences("tank", 0)
    private var unlocked = prefs.getInt("unlocked", 1).coerceIn(1,10)
    private val sound = ToyAudio(host)
    private val audio = sound.settings
    private val sheet = BitmapFactory.decodeResource(resources, R.drawable.tank_toys)
    private val sprites = arrayOf(
        Rect(71,32,359,374), Rect(481,32,771,374), Rect(893,32,1184,374),
        Rect(79,486,348,768), Rect(494,484,759,768), Rect(856,433,1225,788),
        Rect(28,853,399,1216), Rect(458,877,792,1197), Rect(850,846,1227,1211)
    )
    private val extras = BitmapFactory.decodeResource(resources, R.drawable.tank_bonus)
    private val icons = arrayOf(
        Rect(51,53,388,393),
        Rect(456,54,792,394),
        Rect(864,54,1204,394),
        Rect(46,452,391,792),
        Rect(444,444,802,805),
        Rect(853,443,1209,806),
        Rect(33,834,404,1211),
        Rect(438,833,814,1210),
        Rect(844,833,1217,1210)
    )
    private var guideBack = Page.MAPS
    private val dest = RectF()
    private val spritePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val boardLeft = 134f
    private val topEdge = 44f
    private val cell = 28f
    private val cream = 0xffffedca.toInt()
    private val ink = 0xff533620.toInt()
    private val grass = 0xff78b655.toInt()
    private val controls = Controls()
    private var saved = loadBattle(prefs.getString("battle_v1", null), fields, unlocked)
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
    private val lawn = Paint()
    private val keyCodes = listOf(
        KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_A,
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT
    )

    fun handleKey(event: KeyEvent): Boolean {
        if (page != Page.PLAY && page != Page.PAUSE) return false
        val down = event.action == KeyEvent.ACTION_DOWN
        if (event.keyCode == KeyEvent.KEYCODE_SPACE) {
            if (down && event.repeatCount == 0) back()
            return true
        }
        val index = keyCodes.indexOf(event.keyCode)
        if (index < 0) return false
        if (page == Page.PLAY && event.repeatCount == 0) {
            controls.key(index / 4, directions[index % 4], down)
        }
        return true
    }

    override fun onSizeChanged(w: Int,h: Int,oldw: Int,oldh: Int) {
        super.onSizeChanged(w,h,oldw,oldh)
        if (w > 0 && h > 0) lawn.shader = RadialGradient(
            w * .5f, 0f, h * 1.3f, 0xff91ce5c.toInt(), 0xff418737.toInt(), Shader.TileMode.CLAMP
        )
    }

    private val panel = 0xffaa6638.toInt()
    private val gold = 0xffffd154.toInt()
    private val pale = 0xfffff5dc.toInt()
    private val colors = intArrayOf(0xff075cb9.toInt(),0xffb64600.toInt(),0xff782cad.toInt())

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
        if (next == Page.PAUSE || next == Page.END) storeBattle()
        page = next
        controls.clear()
        buttons.clear()
        last = SystemClock.uptimeMillis()
        sound.sync(next == Page.PLAY && hasWindowFocus())
        invalidate()
    }

    private var lastStore = 0L
    private fun storeBattle() {
        saved = if (battle.result == null) battle to countdown else null
        prefs.edit().putString("battle_v1", battle.checkpoint(countdown))
            .putInt("unlocked", unlocked).apply()
        lastStore = SystemClock.uptimeMillis()
    }

    private fun start(level: Int) {
        battle = Arena(mode,level,fields[level])
        countdown = 3000
        storeBattle()
        show(Page.PLAY)
    }

    fun back() {
        when (page) {
            Page.MODES -> host.finish()
            Page.MAPS -> show(Page.MODES)
            Page.PLAY -> show(Page.PAUSE)
            Page.PAUSE -> show(Page.PLAY)
            Page.END -> show(Page.MAPS)
            Page.GUIDE -> show(guideBack)
        }
    }

    fun freeze() {
        if (page == Page.PLAY) show(Page.PAUSE) else sound.sync(false)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) freeze()
    }

    fun release() = sound.release()

    private fun advance() {
        val now = SystemClock.uptimeMillis()
        if (now-last > 250) last = now-250
        val pickups = battle.pickups
        val before = battle.hits
        val shots = battle.volleys
        val lost = battle.destroyed
        while (now-last >= STEP_MS) {
            last += STEP_MS
            if (countdown > 0) { countdown -= STEP_MS; continue }
            battle.step(controls)
            if (battle.result != null) {
                if (battle.victory) {
                    unlocked = maxOf(unlocked, min(10,battle.level+2))
                }
                show(Page.END)
                sound.effects(false, false, false, true)
                return
            }
        }
        if (now - lastStore >= 2000) storeBattle()
        sound.effects(shots != battle.volleys, before != battle.hits, lost != battle.destroyed, false, pickups != battle.pickups)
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
        box(x,y+3,w,44f,ink,15f)
        box(x,y,w,44f,if (bright) gold else panel,15f)
        box(x+9,y+2,w-18,3f,0x55ffffff,2f)
        label(s,x+w/2,y+22,17f,if (bright) ink else Color.WHITE)
        buttons.add(Button(RectF(x,y,x+w,y+44),action))
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        c.drawPaint(lawn)
        val sw = width-safe.left-safe.right
        val sh = height-safe.top-safe.bottom
        if (sw <= 0 || sh <= 0) return
        scale = min(sw/800f,sh/420f)
        dx = safe.left+(sw-800*scale)/2
        dy = safe.top+(sh-420*scale)/2
        c.save()
        c.translate(dx,dy)
        c.scale(scale,scale)
        if (page == Page.MODES) for (i in 0..8) {
            val x = i * 100f
            c.sprite(7,x,if (i%2==0) 415f else 3f,36f)
        }
        buttons.clear()
        if (page == Page.PLAY) advance()
        when (page) {
            Page.MODES -> c.menu()
            Page.MAPS -> c.maps()
            Page.GUIDE -> c.guide()
            else -> {
                c.scene()
                if (page != Page.PLAY) c.overlay()
            }
        }
        c.restore()
    }

    private fun Canvas.menu() {
        button(16f,14f,113f,"‹ 返回大厅") { host.finish() }
        saved?.let { (arena, remaining) ->
            button(608f,14f,178f,"继续上局 · 地图 ${arena.level+1}",true) {
                mode = arena.mode
                battle = arena
                countdown = remaining
                show(Page.PAUSE)
            }
        }
        label("双人坦克大战",400f,46f,34f,ink)
        label("双人坦克大战",400f,43f,34f,gold)
        label("按住坦克 360° 拖动   ·   松手停车   ·   自动开火",400f,88f,17f,pale)
        Mode.entries.forEachIndexed { i,m ->
            val x = 21f+i*256f
            box(x,122f,246f,215f,cream,20f)
            box(x+14,137f,218f,98f,grass,14f)
            vehicle(x+75,187f,1,0,55f)
            vehicle(x+171,187f,if (i==0) 1 else -1,1,55f)
            if (i==2) vehicle(x+123,159f,W,2,32f)
            else label(if (i==0) "+" else "VS",x+123,187f,17f,gold)
            label(m.title,x+123,267f,24f,colors[i])
            label(m.rule,x+123,306f,14f,ink)
            buttons.add(Button(RectF(x,122f,x+246,337f)) { mode=m; show(Page.MAPS) })
        }
        label("蓝色 1P     •     倒数 3 秒时就能按住坦克     •     橙色 2P",400f,381f,16f,pale)
    }

    private fun Canvas.maps() {
        button(14f,10f,110f,"‹ 选模式") { show(Page.MODES) }
        label(mode.title+"  /  选择地图",400f,32f,23f,gold)
        label(if (mode==Mode.TEAM) "已解锁 $unlocked / 10" else "十图任选",702f,32f,16f,pale)
        fields.forEachIndexed { i,f ->
            val x=15f+i%5*155f
            val y=68f+i/5*152f
            val open=mode!=Mode.TEAM || i<unlocked
            box(x,y,148f,144f,cream,12f)
            save()
            translate(x+7.5f,y+8)
            scale(7f,7f)
            terrain(f.tiles.toCharArray())
            val bases = if (mode==Mode.TEAM) listOf(218) else listOf(115,131)
            bases.forEachIndexed { j,p -> sprite(5+j,p%W+.5f,p/W+.5f,1.6f) }
            restore()
            label("${i+1}  ${f.name}",x+74,y+if (mode==Mode.TEAM) 111f else 121f,16f,ink)
            if (mode==Mode.TEAM) {
                val plan=Campaign(i)
                label("${plan.waves} 波 · ${plan.total} 辆",x+74,y+131,13f,panel)
            }
            if (open) buttons.add(Button(RectF(x,y,x+148,y+144)) { start(i) })
            else {
                box(x,y,148f,144f,0xb04c3723.toInt(),12f)
                label("待解锁",x+74,y+56,16f,pale)
            }
        }
        label("砖墙可击碎   ·   钢墙挡炮弹   ·   水面可射击",312f,391f,16f,pale)
        guideButton(609f,368f,152f)
    }

    private fun Canvas.guideButton(x: Float,y: Float,w: Float) {
        button(x,y,w,"地形与增益",true) { guideBack=page; show(Page.GUIDE) }
    }

    private fun Canvas.guide() {
        button(14f,10f,110f,"‹ 返回") { back() }
        label("地形与增益",400f,31f,26f,pale)
        box(15f,70f,368f,333f,cream,18f)
        box(396f,70f,389f,333f,cream,18f)
        label("方形地块  ·  驶入生效",199f,98f,19f,ink)
        label("圆形徽章  ·  拾取后 14 秒换新",590f,98f,18f,ink)
        val terrain = listOf("泥地" to "所有坦克减速 45%", "加速带" to "所有坦克加速 55%",
            "维修站" to "每秒恢复 1 点装甲", "灌木" to "每 4 秒抵挡一发炮弹")
        terrain.forEachIndexed { i,(name,desc) ->
            val y=152f+i*63f
            icon(i,63f,y,47f)
            label(name,136f,y,17f,ink)
            label(desc,271f,y,15f,ink)
        }
        label("维修站和灌木只帮助玩家",199f,381f,14f,panel)
        Boost.entries.forEachIndexed { i,boost ->
            val y=144f+i*50f
            icon(boost.icon,439f,y,42f)
            label(boost.title,498f,y,17f,ink)
            label(boost.detail,615f,y,15f,ink)
            label("${boost.seconds} 秒",744f,y,15f,panel)
        }
        label("不同增益可叠加，同类刷新，阵亡清空",590f,381f,14f,panel)
    }

    private fun Canvas.icon(id: Int,x: Float,y: Float,size: Float) {
        val r=size/2
        dest.set(x-r,y-r,x+r,y+r)
        drawBitmap(extras,icons[id],dest,spritePaint)
    }

    private fun Canvas.sprite(id: Int, x: Float, y: Float, size: Float) {
        val r = size / 2
        dest.set(x-r,y-r,x+r,y+r)
        drawBitmap(sheet,sprites[id],dest,spritePaint)
    }

    private fun Canvas.terrain(tiles: CharArray) {
        box(-.18f,-.18f,19.36f,13.36f,0xffff7f50.toInt(),.21f)
        box(0f,0f,19f,13f,grass,.08f)
        for (p in tiles.indices) {
            val x=(p%W).toFloat()
            val y=(p/W).toFloat()
            box(x,y,.98f,.97f,0xffc9ed9d.toInt(),.11f)
            box(x+.02f,y+.05f,.95f,.91f,
                if (p%2==0) 0xfface08d.toInt() else 0xffa7db89.toInt(),.10f)
            when (tiles[p]) {
                'm','a','r','g' -> icon("marg".indexOf(tiles[p]),x+.5f,y+.5f,.99f)
                '#','b' -> {
                    box(x+.04f,y+.10f,.98f,.96f,0x38244220,.15f)
                    sprite(if (tiles[p]=='b') 3 else 4,x+.5f,y+.48f,1.02f)
                }
                '~' -> {
                    box(x,y,1f,1f,0xff37bce1.toInt(),.08f)
                    box(x+.12f,y+.22f,.52f,.09f,0xffb6f5ff.toInt())
                    box(x+.48f,y+.68f,.33f,.07f,0xff91ebfa.toInt())
                }
            }
        }
    }

    private fun Canvas.vehicle(x: Float,y: Float,d: Int,id: Int,r: Float) =
        vehicle(x,y,heading(d),id,r)

    private fun Canvas.vehicle(x: Float,y: Float,d: Vector,id: Int,r: Float) {
        save()
        translate(x,y)
        rotate(kotlin.math.atan2(d.x,-d.y) * (180f / Math.PI.toFloat()))
        dest.set(-.5f*r,-.68f*r,.5f*r,.51f*r)
        drawBitmap(sheet,sprites[id],dest,spritePaint)
        restore()
    }

    private fun Canvas.scene() {
        val b=battle
        val f=fields[b.level]
        val status=when(mode) {
            Mode.TEAM -> {
                val next = when {
                    b.betweenWaves -> "整备 ${if (b.waveDelay==0) 4 else (b.waveDelay+19)/20}秒"
                    b.tanks.size==2 && b.pendingBatch>0 -> "增援 ${b.batchSeconds}秒"
                    b.wave==0 -> "守卫基地"
                    else -> "本波剩 ${b.plan.size(b.wave)-b.sent+b.tanks.size-2}"
                }
                "${maxOf(1,b.wave)}/${b.plan.waves} 波    $next    击毁 ${b.kills}/${b.plan.total}"
            }
            Mode.CHAOS -> "紫军增援 ${8-b.ticks/20%8} 秒    击毁 ${b.kills}"
            Mode.DUEL -> "摧毁敌方基地"
        }
        box(168f,4f,464f,32f,cream,14f)
        label("${b.level+1}  ${f.name}    ·    $status",400f,20f,16f,ink)
        save()
        translate(boardLeft,topEdge)
        scale(cell,cell)
        terrain(b.tiles)
        if (b.batchSeconds in 1..2) {
            for (i in 0 until b.pendingBatch) {
                val x=b.gate(i)%W+.5f
                box(x-.44f,.06f,.88f,.74f,colors[2],.22f)
                label("▼",x,.43f,.52f)
            }
        }
        for (drop in b.supplies) {
            val x=drop.pos%W+.5f
            val y=drop.pos/W+.5f
            if (b.ticks>=drop.readyAt) {
                paint.color=0x99fff8c2.toInt()
                drawCircle(x,y,.51f,paint)
                icon(drop.boost.icon,x,y,.88f+.045f*kotlin.math.sin(b.ticks*.25f))
            } else {
                paint.color=0x66425c36
                drawCircle(x,y,.29f,paint)
                label(((drop.readyAt-b.ticks+19)/20).toString(),x,y,.38f)
            }
        }
        b.bases.forEach {
            if (b.guardingBase) {
                paint.color=0x99ffffff.toInt()
                drawCircle(it.pos%W+.5f,it.pos/W+.5f,.69f,paint)
            }
            sprite(5+it.team,it.pos%W+.5f,it.pos/W+.5f,1.15f)
        }
        b.tanks.forEachIndexed { i,t ->
            if (t.hp==0) return@forEachIndexed
            val x=t.x
            val y=t.y
            val col=colors[min(i,2)]
            if (i<2 && b.tiles[t.pos]=='g' && t.cover==0) {
                paint.color=0xffb4ff36.toInt()
                drawCircle(x,y,.57f,paint)
            }
            if (t.invulnerable || (i<2 && (countdown>0 || controls.owners[i]>=0))) {
                paint.color=if (t.invulnerable) Color.WHITE else col
                paint.style=Paint.Style.STROKE
                paint.strokeWidth=.095f
                drawCircle(x,y,.66f,paint)
                paint.style=Paint.Style.FILL
            }
            vehicle(x,y,t.facing,if (t.kind==Kind.BOSS) 8 else min(i,2),when(t.kind) {
                Kind.BOSS -> 1.14f
                Kind.SCOUT -> .74f
                Kind.HEAVY -> 1f
                else -> .92f
            })
            if (i>=2) {
                box(x-.43f,y+.43f,.86f,.09f,cream)
                box(x-.43f,y+.43f,.86f*t.hp/t.kind.armor,.09f,col)
            }
        }
        b.shots.forEach {
            val x=it.x
            val y=it.y
            paint.color=if (it.team==2) colors[2] else if (it.damage>1) Color.RED else 0xffee7200.toInt()
            drawCircle(x,y,if (it.damage>1) .22f else .17f,paint)
            paint.color=Color.WHITE
            drawCircle(x,y,.10f,paint)
        }
        b.bursts.forEach { burst ->
            val age = b.ticks - burst.start
            val radius = (age + 1) * if (burst.large) .16f else .10f
            val x = burst.x
            val y = burst.y
            for (i in 0..7) {
                val angle = i * Math.PI / 4
                paint.color = if (i % 2 == 0) 0xffff822e.toInt() else 0xfffff9ba.toInt()
                drawCircle(x + radius * kotlin.math.cos(angle).toFloat(),
                    y + radius * kotlin.math.sin(angle).toFloat(), (6-age)*.025f, paint)
            }
        }
        restore()
        if (page==Page.PLAY) {
            button(692f,8f,96f,"暂停") { show(Page.PAUSE) }
            button(10f,8f,108f,"图鉴") { guideBack=Page.PAUSE; show(Page.GUIDE) }
        }
        for (i in 0..1) {
            val x=if (i==0) 64f else 736f
            val t=b.tanks[i]
            box(x-55,84f,110f,216f,ink,22f)
            box(x-55,79f,110f,216f,cream,22f)
            label(if (i==0) "蓝方 1P" else "橙方 2P",x,105f,19f,colors[i])
            vehicle(x,163f,-W,i,54f)
            label(if (t.hp>0) "装甲 ${t.hp}/4" else "复活 ${(t.recovery+19)/20}s",x,217f,16f,ink)
            for (j in 0..3) {
                paint.color=if (j<t.hp) colors[i] else 0xffccb99a.toInt()
                drawCircle(x-30+20*j,240f,8f,paint)
            }
            val base=b.bases[if (b.team) 0 else i]
            label("基地 ${base.hp}/${if (b.team) HQ_ARMOR else 8}",x,268f,15f,ink)
            val boostName=t.lastPickup?.title
            val effect = when {
                t.hp==0 -> ""
                boostName!=null && b.ticks-t.pickedAt<28 -> "获得$boostName"
                else -> when(b.tiles[t.pos]) {
                    'm' -> "泥地减速"
                    'a' -> "加速带"
                    'r' -> if (t.hp==4) "装甲已满" else "维修中"
                    'g' -> if (t.cover==0) "掩护就绪" else "掩护 ${(t.cover+19)/20}s"
                    else -> ""
                }
            }
            if (t.repair>0) {
                box(x-38,282f,76f,6f,ink,3f)
                box(x-38,282f,76f*t.repair/TICKS_PER_SECOND,6f,grass,3f)
            }
            if (effect.isNotEmpty()) label(effect,x,313f,15f,pale)
            var slot=0
            val buffCount=t.buffs.count { it>0 }
            for (boost in Boost.entries) if (t.active(boost)) {
                val columns=min(3,buffCount-3*(slot/3))
                val bx=x+33f*(slot%3-(columns-1)*.5f)
                val by=338f+43f*(slot/3)
                icon(boost.icon,bx,by,27f)
                label("${(t.buffs[boost.ordinal]+19)/20}s",bx,by+19,12f,pale)
                slot++
            }
            if (effect.isEmpty() && slot==0) sprite(7,x,359f,50f)
        }
        if (countdown>0 && page==Page.PLAY) {
            box(182f,150f,436f,128f,cream,18f)
            label("${(countdown+999)/1000}",400f,180f,36f,ink)
            label("按住坦克，向任意方向拖动",400f,218f,18f,ink)
            label(f.tip,400f,251f,15f,ink)
        }
    }

    private fun Canvas.overlay() {
        drawColor(0xb0101f30.toInt())
        box(178f,80f,444f,260f,cream,22f)
        label(battle.result ?: "已暂停",400f,121f,25f,ink)
        val more=battle.victory && battle.level<9
        if (page==Page.PAUSE) {
            guideButton(322f,350f,156f)
            button(206f,161f,120f,"继续游戏",true) { show(Page.PLAY) }
            button(340f,161f,120f,if (audio.music) "音乐 开" else "音乐 关") {
                audio.music=!audio.music; invalidate()
            }
            button(474f,161f,120f,if (audio.sound) "音效 开" else "音效 关") {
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
                if (page==Page.PLAY) {
                    controls.press(battle.tanks,e.getPointerId(i),(x-boardLeft)/cell,(y-topEdge)/cell)
                }
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> controls.lift(e.getPointerId(i))
            MotionEvent.ACTION_CANCEL -> { controls.clear(); return true }
        }
        if (page==Page.PLAY) {
            for (j in 0 until e.pointerCount) {
                val pointer=e.getPointerId(j)
                controls.drag(pointer,((e.getX(j)-dx)/scale-boardLeft)/cell,
                    ((e.getY(j)-dy)/scale-topEdge)/cell)
            }
        }
        return true
    }
}
