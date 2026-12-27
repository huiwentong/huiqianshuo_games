package dev.local.balloons

import android.graphics.*
import kotlin.math.*

private const val WHITE = -1
private val ink = 0xff18557c.toInt()
private val colors = intArrayOf(0xffff4269.toInt(),0xffffc21f.toInt(),0xff368aff.toInt(),
    0xff20ce89.toInt(),0xffa468fa.toInt(),0xffff71bd.toInt())
private val rainbow = intArrayOf(colors[0],colors[1],colors[3],colors[2],colors[4])

class Scene(private val game: Round, private val meadow: Bitmap, atlas: Bitmap, toys: Bitmap) {
    private val toys = ToyArt(toys)
    private val birds = BirdArt(atlas)
    private val impact = ImpactArt()
    private val warningGlow = RadialGradient(0f,0f,1f,
        intArrayOf(0xbafff7ce.toInt(),0xbaffd5b8.toInt(),0x00ffefe5),floatArrayOf(0f,.56f,1f),Shader.TileMode.CLAMP)
    var music = true
    var sound = true
    var hit: Kind? = null
        private set
    private var scale = 1f
    private var left = 0f
    private val w get() = game.width
    private val h get() = game.height
    private val cx get() = w/2
    private val cy get() = h/2
    private val t get() = game.time
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()
    private val rect = RectF()
    private val src = Rect()
    private val star = Path().apply {
        repeat(10) {
            val a = it * PI / 5 - PI/2
            val r = if (it%2 == 0) 1f else .56f
            val x = cos(a).toFloat()*r
            val y = sin(a).toFloat()*r
            if (it == 0) moveTo(x,y) else lineTo(x,y)
        }
        close()
    }
    private val heart = Path().apply {
        moveTo(0f,1f)
        cubicTo(-2f,-.5f,-.65f,-1.5f,0f,-.55f)
        cubicTo(.65f,-1.5f,2f,-.5f,0f,1f)
        close()
    }
    private val buttonFill = LinearGradient(0f,-32f,0f,32f,
        intArrayOf(0xffa0ef55.toInt(),0xff48d04f.toInt(),0xff13ad73.toInt()),null,Shader.TileMode.CLAMP)
    private val buttonBlue = LinearGradient(0f,-23f,0f,23f,0xff42b4ec.toInt(),0xff1b76c2.toInt(),Shader.TileMode.CLAMP)
    private val gleam = RadialGradient(0f,0f,1f,intArrayOf(0xfafffded.toInt(),0xb6ffffff.toInt(),0x00ffffff),
        floatArrayOf(0f,.5f,1f),Shader.TileMode.CLAMP)
    private val guideTints = intArrayOf(0xfffff0c4.toInt(),0xffd2f7ef.toInt(),0xfff0e3fc.toInt(),
        0xffffdfeb.toInt(),0xffffe4d8.toInt(),0xffdceeff.toInt())

    private fun blend(a: Int,b: Int,f: Float) = Color.rgb(
        (Color.red(a)*(1-f)+Color.red(b)*f).toInt(),
        (Color.green(a)*(1-f)+Color.green(b)*f).toInt(),
        (Color.blue(a)*(1-f)+Color.blue(b)*f).toInt())

    fun resize(px: Int, py: Int, density: Float) {
        if (px == 0 || py == 0) return
        val tablet = min(px,py)/density >= 600
        scale = min(px/(if (tablet) 500f else 400f),py/600f)
        val oldW = w
        val oldH = h
        // The lane width also determines hit radius. Keep a bounded playfield on wide screens.
        game.width = min(px/scale, if (tablet) 600f else 480f)
        left = (px - game.width*scale)/2f
        game.height = py/scale
        game.lanes = if (tablet) 5 else 4
        if (game.screen == Screen.HOME) game.reset(true)
        else if (oldW != w || oldH != h) {
            game.pause()
            game.resizeBonus(oldW, oldH)
            game.balls.replaceAll { b ->
                val lane = b.lane.coerceAtMost(game.lanes-1)
                val size = w / game.lanes
                Balloon(lane,(lane+.5f)*size,b.y*h/oldH,.4f*size,b.speed*h/oldH,
                    b.phase,b.color,b.kind,b.smile)
            }
        }
    }

    private val startY get() = h*.452f
    private val panelY get() = cy + 47f
    fun touch(px: Float,py: Float,primary: Boolean): Boolean {
        hit = null
        val x = (px-left)/scale
        if (x !in 0f..w) return false
        val y = py/scale
        fun near(a: Float,b: Float,rx: Float = 29f,ry: Float = 29f) =
            abs(x-a)<rx && abs(y-b)<ry
        fun audio(left: Float,right: Float,top: Float): Boolean {
            if (near(left,top)) music = !music
            else if (near(right,top)) sound = !sound
            else return false
            return true
        }
        if (primary) when (game.screen) {
            Screen.LOBBY -> {
                if (audio(40f,w-40,43f)) return true
                if (near(cx,lobbyY,174f,90f)) game.menu(Screen.HOME)
                if (near(cx,recordY,146f,30f)) { page=0; game.menu(Screen.RECORDS) }
                return true
            }
            Screen.RECORDS -> {
                if (near(cx,historyY,65f)) game.menu(Screen.LOBBY)
                else if (near(cx-118,historyY,48f) && page>0) page--
                else if (near(cx+118,historyY,48f) && page+1<pages) page++
                return true
            }
            Screen.GUIDE -> {
                if(near(cx-84,cy+241,75f)) game.menu(Screen.HOME)
                else if(near(cx+84,cy+241,75f)) narration++
                else for(i in cards.indices) if(near(guideX(i),guideY(i),55f,48f)) {
                    selected=i
                    narration++
                }
                return true
            }
            Screen.HOME -> {
                if(near(cx,startY+83,143f,34f)) { game.menu(Screen.GUIDE); return true }
                if (audio(40f,w-40,43f)) return true
                if (near(cx,43f,62f)) { game.menu(Screen.LOBBY); return true }
                if (near(cx,startY,119f,39f)) { game.reset(); return true }
            }
            Screen.PLAY -> if (near(w-40,43f)) { game.pause(); return true }
            Screen.PAUSE, Screen.WON, Screen.LOST -> {
                val paused = game.screen == Screen.PAUSE
                if (near(cx,panelY,119f,37f)) {
                    if (paused) game.resume() else game.reset()
                } else if (near(cx,cy+124,57f)) game.menu(Screen.LOBBY)
                else if (paused && near(cx-104,cy+124)) game.reset()
                else if (paused && audio(cx-41,cx+41,cy-38)) return true
                return true
            }
        }
        if (game.screen == Screen.PLAY && y < 79) return false
        hit = game.tap(x,y)
        return false
    }

    private fun fill(color: Int, line: Float = 0f): Paint {
        paint.shader = null
        paint.color = color
        paint.style = if (line>0) Paint.Style.STROKE else Paint.Style.FILL
        if (line>0) paint.strokeWidth = line
        return paint
    }

    private fun Canvas.label(s: String,x: Float,y: Float,size: Float,color: Int,stroke: Float = 0f) {
        paint.textSize = size
        paint.isFakeBoldText = size < 40f
        drawText(s,x,y-(paint.ascent()+paint.descent())/2,fill(color,stroke))
    }

    private fun Canvas.badge(x: Float,y: Float,r: Float,earned: Boolean = true) =
        toys.star(this,x,y,r,scale,earned)

    private fun Canvas.bird(x: Float, y: Float, r: Float, kind: Kind) {
        birds.draw(this, kind, x, y, r, t, r * scale)
    }

    private fun Canvas.flyingBird(b: Balloon) {
        if (b.kind==Kind.BAD && game.badWindup>0f) {
            // Only the bird itself costs stars. The dashed path is safe to tap.
            val dx = game.badAimX-b.x
            val dy = game.badAimY-b.y
            val distance = hypot(dx,dy)
            val n = (distance/16).toInt()
            val ring = 19+22*game.badWindup
            for (i in 0 until n) {
                val f = (i+(t*3)%1)/n
                if ((1f-f)*distance < ring+7f) break
                drawCircle(b.x+dx*f,b.y+dy*f,5f,fill(0xcaffffff.toInt()))
                drawCircle(b.x+dx*f,b.y+dy*f,3.4f,fill(0xff9740be.toInt()))
            }
            drawCircle(game.badAimX,game.badAimY,ring,fill(0xcaffffff.toInt(),6f))
            drawCircle(game.badAimX,game.badAimY,ring,fill(0xff9740be.toInt(),3f))
            label("!",game.badAimX,game.badAimY,24f,WHITE,5f)
            label("!",game.badAimX,game.badAimY,24f,0xff762499.toInt())
        }
        if (b.kind==Kind.FLASH && game.blink>0)
            drawCircle(b.x,b.y,35+game.blink*150,fill(WHITE,3f))
        save()
        translate(b.x,b.y)
        val size = b.r*(if (b.kind==Kind.FLASH) 1.95f else 1.55f)
        scale(size,size)
        fill(WHITE).shader = if (b.kind.side==Side.DANGER) warningGlow else gleam
        drawCircle(0f,0f,1f,paint)
        restore()
        bird(b.x,b.y,b.r,b.kind)
        impact.mark(this,b.kind.side,b.markX(w),b.markY,b.markRadius)
    }

    var selected = 0
        private set
    var narration = 0
        private set
    private fun guideX(i:Int) = cx+(i%3-1)*118f
    private fun guideY(i:Int) = cy-173f+(i/3)*104
    private fun Canvas.guide() {
        drawColor(0x66134272)
        card(cx,cy,187f,287f)
        label("小鸟故事屋",cx,cy-254,26f,ink)
        impact.mark(this,Side.FRIEND,cx-154,cy-254,11f)
        label("点它",cx-123,cy-254,15f,0xff007351.toInt())
        impact.mark(this,Side.DANGER,cx+107,cy-254,11f)
        label("躲开",cx+139,cy-254,15f,0xffac1b2a.toInt())
        for ((i,c) in cards.withIndex()) {
            val x=guideX(i)
            val y=guideY(i)
            val active = selected == i
            val outline = if (c.kind.side==Side.DANGER) 0xffea4650.toInt() else 0xff0ba67c.toInt()
            val shade = if (active) outline else blend(guideTints[i],ink,.12f)
            drawRoundRect(x-55,y-47,x+55,y+49,16f,16f,fill(shade))
            drawRoundRect(x-54,y-47,x+54,y+46,16f,16f,fill(guideTints[i]))
            if (active) {
                drawRoundRect(x-54,y-47,x+54,y+46,16f,16f,fill(shade,3f))
            }
            impact.mark(this,c.kind.side,x-39,y-31,10f)
            drawOval(x-18,y+4,x+18,y+10,fill(0x1b633447))
            bird(x,y-17,23f,c.kind)
            label(c.title,x,y+19,14f,ink)
            label(if (game.profile.unlocked>=c.unlock) "已解锁" else "第 ${c.unlock} 关",x,y+36,12f,ink)
        }
        val c=cards[selected]
        label(c.title,cx,cy+6,22f,ink)
        fun paragraph(s:String,top:Float,color:Int) {
            paint.textSize=17f
            paint.isFakeBoldText=true
            var start=0
            var y=top
            while(start<s.length) {
                var n=paint.breakText(s,start,s.length,true,321f,null).coerceAtLeast(1)
                if(start+n<s.length && s[start+n] in "。，！呢？、" && n>1) n--
                label(s.substring(start,start+n),cx,y,17f,color)
                start+=n
                y+=24
            }
        }
        paragraph(c.story,cy+44,ink)
        val avoid = c.kind.side==Side.DANGER
        drawRoundRect(cx-169,cy+113,cx+169,cy+202,16f,16f,
            fill(if (avoid) 0xffffe2d8.toInt() else 0xffdef6e7.toInt()))
        paragraph(c.rule,cy+136,if (avoid) 0xff9b2434.toInt() else 0xff09644e.toInt())
        for(i in -1..1 step 2) {
            val x=cx+i*84
            pill(x,cy+241,75f,if(i<0) "返回" else "再听一次",i>0)
        }
    }

    private val aurora=RadialGradient(0f,0f,1f,intArrayOf(0xff22b8ec.toInt(),
        0xff4359ca.toInt(),0xff43247a.toInt()),null,Shader.TileMode.CLAMP)
    private val halo=RadialGradient(0f,0f,1f,intArrayOf(0x002efaff,0x1128cdff,0x77adefff,0xfadfffff.toInt()),
        floatArrayOf(0f,.76f,.96f,1f),Shader.TileMode.CLAMP)
    private val glints=rainbow.map { c ->
        RadialGradient(0f,0f,1f,intArrayOf(WHITE,c,c and 0xffffff),floatArrayOf(0f,.12f,1f),Shader.TileMode.CLAMP)
    }
    private fun Canvas.bubble() {
        val y=cy+29
        val radius=min(w*.485f,(h-132)*.49f)
        val active=game.bonus>0
        val f=if(active) game.spread else 1-game.ripple/.55f
        if (active) {
            save()
            translate(cx,y)
            scale(w*.85f,h*.7f)
            fill(WHITE).shader=aurora
            drawRect(-1f,-1f,1f,1f,paint)
            restore()
        }
        if(active) {
            repeat(34) { i ->
                val angle=t*.23f+i*2.401f
                val dx=cos(angle)
                val dy=sin(angle)
                drawLine(cx+radius*.84f*dx,y+radius*.84f*dy,cx+h*dx,y+h*dy,
                    fill(if(i%2==0) 0x1652e9ff else 0x1cf4abff,3f+6f*sin(t+i).let { abs(it) }))
            }
        }
        repeat(90) { i ->
            val a=i*2.4f+t*(.2f+i%5*.07f)
            val d=if(active) ((t*.32f+i*.067f)%1)*h*.68f else radius*(1+f*(i%9+1)*.11f)
            val x=cx+cos(a)*d
            val py=y+sin(a)*d
            val size=if(active) 1f else 1-f
            if(i%3==0) {
                save()
                translate(x,py)
                val glow=(7+i%18)*size
                scale(glow,glow)
                fill(WHITE).shader=glints[i%5]
                drawCircle(0f,0f,1f,paint)
                restore()
            }
            if(i%6==0) drawCircle(x,py,3*size,fill(WHITE))
            else if (i%3==1) {
                val arm = size*(3+i%5)
                drawLine(x-arm,py,x+arm,py,fill(0xb0ffffff.toInt(),1.5f))
                drawLine(x,py-arm,x,py+arm,paint)
            }
        }
        val r=radius*(if(active) .3f+f*.7f else 1+f*.5f)
        if(active) {
            save()
            translate(cx,y)
            scale(r,r)
            fill(WHITE).shader=halo
            drawCircle(0f,0f,1f,paint)
            restore()
        }
        drawCircle(cx,y,r,fill(0x333fffff))
        drawCircle(cx,y,r,fill(0xb2abffff.toInt(),4f))
        drawArc(cx-r,y-r,cx+r,y+r,208f,49f,false,fill(WHITE,7f))
        if(active) {
            for(b in game.treats) {
                save()
                translate(game.tx(b)-b.x,game.ty(b)-b.y)
                toys.balloon(this,b,t,scale,bonus=true)
                restore()
            }
            label("时停奖励  ·  ${ceil(game.bonus).toInt()} 秒",cx,if(h<660f) 90f else 105f,21f,WHITE)
            drawRoundRect(30f,h-40,w-30,h-30,5f,5f,fill(0x55ffffff))
            drawRoundRect(30f,h-40,30+(w-60)*game.bonus/5,h-30,5f,5f,fill(colors[1]))
        }
    }

    private val lobbyY get() = h*.357f
    private val recordY get() = lobbyY + 141f
    private val historyY get() = cy + 226
    private var page = 0
    private val pages get() = max(1,(game.profile.history.size + 3)/4)
    private val date = java.text.SimpleDateFormat("MM/dd HH:mm",java.util.Locale.CHINA)
    private fun Canvas.card(x:Float,y:Float,halfW:Float,halfH:Float) {
        val r = min(halfH,30f)
        drawRoundRect(x-halfW,y-halfH+6,x+halfW,y+halfH+6,r,r,fill(0x30255982))
        drawRoundRect(x-halfW,y-halfH+3,x+halfW,y+halfH+3,r,r,fill(0xffbcdfef.toInt()))
        drawRoundRect(x-halfW,y-halfH,x+halfW,y+halfH,r,r,fill(WHITE))
        drawRoundRect(x-halfW+3,y-halfH+3,x+halfW-3,y+halfH-3,r-3,r-3,
            fill(if (halfH>60f) 0xfffffcf1.toInt() else 0xfff6fcff.toInt()))
    }

    private fun Canvas.pill(x:Float,y:Float,half:Float,caption:String,green:Boolean=false) {
        save()
        translate(x,y)
        val edge = if (green) 0xff07864d.toInt() else 0xff125f9b.toInt()
        drawRoundRect(-half,-23f,half,26f,24f,24f,fill(edge))
        fill(WHITE).shader = if (green) buttonFill else buttonBlue
        drawRoundRect(-half,-24f,half,21f,23f,23f,paint)
        drawRoundRect(-half+18,-21f,half-18,-18f,2f,2f,fill(0x7affffff))
        label(caption,0f,.8f,19f,edge,2f)
        label(caption,0f,-1f,19f,WHITE)
        restore()
    }

    private fun Canvas.lobby() {
        val y=lobbyY
        label("游戏大厅",cx,y-142,39f,WHITE,9f)
        label("游戏大厅",cx,y-142,39f,ink)
        card(cx,y,174f,90f)
        drawRoundRect(cx-159,y-73,cx-56,y+73,22f,22f,fill(0xffc8f2ff.toInt()))
        save()
        clipRect(cx-159,y-73,cx-56,y+71)
        for (i in 0..2) {
            val bx = cx-108 + (i-1)*25
            balloon(Balloon(i,bx,y+(if (i==1) -29 else 10)+sin(t*2+i)*4,
                if (i==1) 26f else 21f,0f,i.toFloat(),intArrayOf(2,0,1)[i],Kind.BASIC,true))
        }
        restore()
        label("快乐戳气球",cx+50,y-44,27f,ink)
        label("无限闯关  ·  第 ${game.profile.unlocked} 关",cx+50,y-7,if (game.profile.unlocked>=10000) 13f else 16f,ink)
        pill(cx+50,y+36,81f,"进入游戏",true)
        card(cx,recordY,146f,30f)
        badge(cx-104,recordY,17f)
        label("我的成就与战绩",cx+16,recordY,21f,ink)
        icon(40f,43f,"music",music)
        icon(w-40,43f,"sound",sound)
    }

    private fun Canvas.records() {
        val p=game.profile
        drawColor(0x55105891)
        card(cx,cy,184f,278f)
        label("我的成就",cx,cy-244,28f,ink)
        label("快乐戳气球   ·   已过 ${p.wins} 关   ·   共 ${p.attempts} 局",cx,cy-207,16f,ink)
        label("累计 ${p.stars} 星    最快通关 ${if(p.best==0) "—" else "${p.best} 秒"}",cx,cy-180,16f,ink)
        val medals=listOf("初次通关" to (p.wins>=1),"百星达人" to (p.stars>=100),
            "捕鸟高手" to (p.birds>=5),"避开炸弹" to (p.clean>=3))
        val counts=listOf("${p.wins}/1关","${p.stars}/100星","${p.birds}/5只","${p.clean}/3关")
        medals.forEachIndexed { i, (name,earned) ->
            val x=cx+(i-1.5f)*85
            badge(x,cy-133,24f,earned)
            label(name,x,cy-93,15f,ink)
            label(if (earned) "已获得" else counts[i],x,cy-72,13f,if(earned) 0xff078755.toInt() else ink)
        }
        label("历史战绩    ${page+1} / $pages",cx,cy-34,19f,ink)
        if (p.history.isEmpty()) label("完成一局，就有第一条记录啦",cx,cy+80,17f,ink)
        p.history.drop(page*4).take(4).forEachIndexed { i,r ->
            val y=cy+10+i*51
            drawRoundRect(cx-168,y-20,cx+168,y+26,10f,10f,fill(0xffeaf7fc.toInt()))
            label("第${r.level}关",cx-129,y+2,if (r.level>=10000) 11f else 15f,ink)
            label(if(r.won) "通关" else "超时",cx-68,y+2,16f,if(r.won) 0xff088354.toInt() else 0xffbf4242.toInt())
            label("${r.score}/${r.goal} 星  ·  ${r.seconds} 秒",cx+58,y-7,15f,ink)
            label("${date.format(java.util.Date(r.date))}  鸟${r.birds}  炸弹${r.bombs}",cx+58,y+12,13f,ink)
        }
        if(page>0) label("上一页",cx-118,historyY,17f,ink)
        if(page+1<pages) label("下一页",cx+118,historyY,17f,ink)
        pill(cx,historyY,63f,"回大厅")
    }

    private fun Canvas.balloon(b: Balloon) = toys.balloon(this,b,t,scale,bonus=false)

    private fun Canvas.birdHit(effect: Burst) {
        val b = effect.b
        val p = effect.progress
        val color = when (b.kind) {
            Kind.BIRD -> colors[1]
            Kind.CLOCK -> 0xff00bcbc.toInt()
            Kind.BAD -> colors[4]
            Kind.LUCK -> colors[5]
            Kind.BURST -> 0xffff5131.toInt()
            else -> colors[2]
        }
        val ease = 1f - (1f-p)*(1f-p)
        val fade = (1f-p*p).coerceIn(0f,1f)
        val radius = min(b.r,48f) * (.55f + 2.25f * ease)
        val tint = Color.argb((220*fade).toInt(),Color.red(color),Color.green(color),Color.blue(color))
        save()
        translate(b.x,b.y)
        drawCircle(0f,0f,radius,fill(tint,6f*fade+.1f))
        when (b.kind) {
            Kind.CLOCK -> {
                val r = 33f + ease*12
                drawArc(-r,-r,r,r,-90f,ease*270f,false,fill(tint,6f))
                toys.watch(this,0f,0f,r*fade*.81f,scale)
            }
            Kind.BURST -> {
                drawCircle(0f,0f,radius*1.7f,fill(tint,10f*fade+.1f))
                repeat(12) {
                    rotate(30f)
                    drawLine(0f,radius,0f,radius*(if(it%2==0) 1.9f else 1.4f),fill(tint,7f*fade+.1f))
                }
            }
            else -> {
                val count = when(b.kind) {
                    Kind.BAD -> effect.lostStars.toInt()
                    Kind.BIRD -> 10
                    Kind.LUCK -> 8
                    else -> 6
                }
                repeat(count) { i ->
                    val a = i * (2f * PI.toFloat() / count) + ease * .8f
                    val d = radius * (if (i%2==0) 1f else 1.28f)
                    var x = d*cos(a)
                    var y = d*sin(a)
                    when (b.kind) {
                        Kind.BIRD -> {
                            // Gather the gold spray into the score counter.
                            val f = p*p*p
                            x += (42-b.x-x)*f
                            y += (43-b.y-y)*f
                        }
                        Kind.BAD -> y += p*p*175
                        else -> Unit
                    }
                    save()
                    translate(x,y)
                    val size = (if (b.kind==Kind.FLASH) 23f else 14f)*fade
                    rotate(if (b.kind==Kind.FLASH) 60f*i else 26f*sin(a))
                    toys.particle(this,b.kind,size,scale)
                    restore()
                }
            }
        }
        restore()
    }

    private fun Canvas.hitNotice(effect: Burst) {
        val b = effect.b
        val p = effect.progress
        val danger = effect.penalty
        val font = if (danger) 20f else 18f
        paint.textSize = font
        paint.isFakeBoldText = true
        val half = min(w/2-6f,paint.measureText(effect.message)*.5f+36f)
        val x = b.x.coerceIn(half+6f,w-half-6f)
        val y = if (b.kind==Kind.LUCK) h-72f else
            (b.y-53f-38f*(2-p)*p).coerceIn(110f,h-35f)
        save()
        translate(x,y)
        val size = min(1f,7f*(1f-p)) * (1f-.18f*(1f-7f*p).coerceAtLeast(0f))
        scale(size,size)
        val edge = if (danger) 0xffa7102a.toInt() else 0xff0a926a.toInt()
        drawRoundRect(-half,-19f,half,27f,23f,23f,fill(0x44163b65))
        drawRoundRect(-half,-23f,half,23f,23f,23f,fill(WHITE))
        drawRoundRect(-half+2,-21f,half-2,21f,21f,21f,
            fill(if (danger) 0xffc32231.toInt() else 0xffe1fff1.toInt()))
        drawRoundRect(-half+3,-20f,half-3,20f,20f,20f,fill(edge,2f))
        impact.mark(this,b.kind.side,-half+24,0f,11f)
        label(effect.message,15f,0f,font,if (danger) WHITE else 0xff064d3e.toInt())
        restore()
    }

    private fun Canvas.burst(effect: Burst) {
        val b = effect.b
        val p = effect.progress
        if (effect.collateral) return impact.dissipate(this,b,p)
        if (b.kind==Kind.BOMB) return impact.explosion(this,b,p)
        if (b.kind.side!=Side.NORMAL) return birdHit(effect)
        val a = min(1f,p*1.52f)
        if (a<1) {
            val alpha = ((1-a)*255).toInt()
            drawCircle(b.x,b.y,b.r*(1+a),fill(Color.argb(alpha,255,255,255),4*(1-a)))
            repeat(19) { i ->
                val angle = i*2.4f
                val d = b.r*(.37f+(2*a-a*a)*(1+i%4*.43f))
                val x = b.x+cos(angle)*d
                val y = b.y+sin(angle)*d+76*a*a
                val color = if (b.kind == Kind.HEART) colors[0] else colors[i%6]
                save()
                translate(x,y)
                rotate(i*58f+angle*a*9)
                scale(7*(1-a),7*(1-a))
                if (i%3 == 0) drawPath(if (b.kind == Kind.HEART) heart else star,fill(color))
                else drawRoundRect(-.5f,-1f,.5f,1f,.3f,.3f,fill(color))
                restore()
            }
        }
        if (game.screen != Screen.HOME) {
            val f = p*p
            badge(b.x+(39-b.x)*f,b.y+(44-b.y)*f-54*sin(PI*p).toFloat(),22-10*f)
            if (a<1) {
                val text = "+${b.kind.stars}"
                label(text,b.x,b.y-30*a,24f,ink,4f)
                label(text,b.x,b.y-30*a,24f,WHITE)
            }
        }
    }

    private fun Canvas.icon(x: Float,y: Float,kind: String,on: Boolean = true) {
        save()
        translate(x,y)
        card(0f,0f,25f,25f)
        val c = if (on) ink else 0xff8cacc2.toInt()
        when (kind) {
            "pause" -> for (i in -1..1 step 2) drawLine(i*6f,-9f,i*6f,9f,fill(c,7f))
            "music" -> {
                drawCircle(-8f,7f,5f,fill(c))
                drawCircle(7f,4f,5f,paint)
                drawLine(-5f,7f,-5f,-9f,fill(c,4f))
                drawLine(10f,4f,10f,-12f,paint)
                drawLine(-5f,-9f,10f,-12f,fill(c,5f))
            }
            "sound" -> {
                path.rewind()
                path.moveTo(-14f,-5f)
                path.lineTo(-8f,-5f)
                path.lineTo(0f,-12f)
                path.lineTo(0f,12f)
                path.lineTo(-8f,5f)
                path.lineTo(-14f,5f)
                path.close()
                drawPath(path,fill(c))
                drawArc(-6f,-7f,7f,7f,-50f,100f,false,fill(c,3f))
                drawArc(-11f,-12f,13f,12f,-50f,100f,false,paint)
            }
        }
        if (!on) drawLine(-14f,14f,14f,-14f,fill(colors[0],4f))
        restore()
    }

    private fun Canvas.button(y: Float,caption: String) {
        save()
        translate(cx,y)
        val pulse = 1 + .027f*sin(t*3)
        scale(pulse,pulse)
        drawRoundRect(-114f,-31f,114f,42f,37f,37f,fill(0x420a4972))
        drawRoundRect(-115f,-36f,115f,37f,37f,37f,fill(WHITE))
        drawRoundRect(-110f,-30f,110f,32f,32f,32f,fill(0xff129253.toInt()))
        fill(WHITE).shader = buttonFill
        drawRoundRect(-110f,-31f,110f,26f,32f,32f,paint)
        drawRoundRect(-84f,-26f,80f,-21f,3f,3f,fill(0x69ffffff))
        path.rewind()
        path.moveTo(-83f,-16f)
        path.lineTo(-83f,12f)
        path.lineTo(-59f,-2f)
        path.close()
        drawPath(path,fill(WHITE,3f))
        drawPath(path,fill(WHITE))
        label(caption,19f,0f,29f,0xff208649.toInt(),2f)
        label(caption,19f,-2f,29f,WHITE)
        restore()
    }

    private fun Canvas.home() {
        val y = h*.229f+sin(t*1.8f)*4
        val size = min(min(77f,w*.161f), h*.096f)
        val title = "快乐戳气球"
        for (layer in 0..3) {
            for (i in title.indices) {
                save()
                val n = i-2
                translate(cx+n*size*1.035f,y+n*n*3)
                rotate(n*4.5f)
                val glyph = title[i].toString()
                val color = colors[i]
                when (layer) {
                    0 -> label(glyph,0f,7f,size,0x50426a92,16f)
                    1 -> label(glyph,0f,0f,size,WHITE,15f)
                    2 -> label(glyph,0f,1.6f,size,blend(color,ink,.35f))
                    3 -> {
                        label(glyph,0f,0f,size,color,if (i == 2) .25f else 1.2f)
                        label(glyph,0f,0f,size,color)
                    }
                }
                restore()
            }
        }
        label("第 ${game.level} 关  ·  ${game.budget} 秒收集 ${game.goal} 星",cx,y+size*.94f,17f,ink)
        button(startY,"开始闯关")
        card(cx,startY+83,140f,30f)
        bird(cx-102,startY+84,22f,Kind.LUCK)
        label("角色卡片 · 听故事",cx+19,startY+83,20f,ink)
        card(cx,startY+149,140f,21f)
        toys.bomb(this,cx-111,startY+151,13f,scale,t)
        val unlock=cards.last { it.unlock<=game.level }
        label("炸弹清零 · ${unlock.title}已解锁",cx+13,startY+149,15f,ink)
        card(cx,43f,55f,20f)
        label("回大厅",cx,43f,18f,ink)
        icon(40f,43f,"music",music)
        icon(w-40,43f,"sound",sound)
    }

    private fun Canvas.hud() {
        val loss = game.bursts.lastOrNull { it.lostStars>0 || (it.penalty && it.b.kind==Kind.BOMB) }
        val fade = if (loss!=null) (1f-loss.progress*1.5f).coerceAtLeast(0f) else 0f
        save()
        if (loss!=null) translate(5f*fade*fade*sin(loss.age*45),0f)
        card(100f,43f,86f,25f)
        if (fade>0) drawRoundRect(14f,18f,186f,68f,25f,25f,fill(Color.argb((240*fade).toInt(),229,28,44),3f))
        val pulse = game.bursts.maxOfOrNull {
            if (it.b.kind.stars>0 && !it.collateral) max(0f,it.age-.62f) else 0f
        } ?: 0f
        badge(42f,43f,20f+pulse*24,fade<.45f || game.score>0)
        label("${game.score} / ${game.goal}",116f,36f,if(game.goal>=1000) 13f else 19f,
            if(fade>0) 0xffba1328.toInt() else ink)
        drawRoundRect(71f,52f,161f,60f,4f,4f,fill(0xffcde6ef.toInt()))
        if (loss!=null && fade>0) {
            val old = min(1f,(game.score+loss.lostStars*fade)/game.goal)
            drawRoundRect(71f,52f,71f+90f*old,60f,4f,4f,fill(0xffe73943.toInt()))
        }
        if (game.score>0) drawRoundRect(71f,52f,71f+game.score*90f/game.goal,60f,4f,4f,fill(colors[1]))
        restore()
        val mid = (w+119)/2
        card(mid,43f,(w-265)/2,25f)
        val textX = if (game.remaining<10000 && game.level<10000) {
            toys.watch(this,mid-42,46f,15f,scale)
            mid+15f
        } else mid
        label("第 ${game.level} 关",textX,32f,if (game.level>=10000) 12f else 15f,ink)
        label("${game.remaining} 秒",textX,53f,19f,if (game.remaining <= 10) colors[0] else ink)
        icon(w-40,43f,"pause")
    }

    private fun Canvas.panel() {
        val won = game.screen == Screen.WON
        drawColor(0x700a3b63)
        if (won) repeat(78) { i ->
            val p = (t*.29f + i*.043f)%1f
            save()
            translate((i*83f%w)+sin(t*3+i)*17,p*(h+40)-20)
            rotate(180*p+i*38)
            drawRoundRect(-4f,-8f,4f,8f,2f,2f,fill(colors[i%6]))
            restore()
        }
        drawRoundRect(cx-166,cy-152,cx+166,cy+176,44f,44f,fill(0x38235683))
        drawRoundRect(cx-166,cy-160,cx+166,cy+166,44f,44f,fill(WHITE))
        drawRoundRect(cx-159,cy-153,cx+159,cy+159,39f,39f,fill(0xfffffae7.toInt()))
        if (won) {
            for (i in -1..1) {
                val r = if (i == 0) 55f else 38f
                val f = ((t-(i+1)*.13f)*4).coerceIn(0f,1f)
                if (f>0) badge(cx+i*84,cy-158+abs(i)*20,r*(f+.24f*sin(PI*f).toFloat()))
            }
            label("第 ${game.level} 关通过！",cx,cy-79,if (game.level>=10000) 23f else 28f,0xffeb7040.toInt())
            label(if(game.instant) "闪电通关  ·  ${game.score} 星" else "${game.goal} 星  ·  用时 ${ceil(game.elapsed).toInt()} 秒",cx,cy-27,22f,ink)
        } else if (game.screen == Screen.LOST) {
            label("时间到啦",cx,cy-103,32f,ink)
            label("第 ${game.level} 关  ·  ${game.score} / ${game.goal} 星",cx,cy-57,22f,ink)
            label("差 ${game.goal-game.score} 星，再试一次吧",cx,cy-20,17f,ink)
        } else {
            label("休息一下",cx,cy-105,32f,ink)
            icon(cx-41,cy-38,"music",music)
            icon(cx+41,cy-38,"sound",sound)
            label("重玩",cx-104,cy+124,19f,ink)
        }
        button(panelY,if (won) "下一关" else if (game.screen == Screen.LOST) "再试一次" else "继续游戏")
        label("回到大厅",cx,cy+124,20f,ink)
    }

    fun draw(canvas: Canvas) = with(canvas) {
        save()
        if (left > 0f) drawColor(0xff18557c.toInt())
        translate(left, 0f)
        scale(scale,scale)
        clipRect(0f,0f,w,h)
        val home = game.screen == Screen.HOME
        // On shorter screens let the lower flowers crop before the menu covers the characters' eyes.
        val shift = if (home) max(0f,startY+260f-h*.74f) else 0f
        val seam = h + shift - min(w * meadow.height / (2f * meadow.width), h * .54f)
        val half = meadow.height/2
        src.set(0,0,meadow.width,half)
        rect.set(0f,0f,w,seam)
        drawBitmap(meadow,src,rect,fill(WHITE))
        src.set(0,half,meadow.width,meadow.height)
        rect.set(0f,seam-.8f,w,h+shift)
        drawBitmap(meadow,src,rect,fill(WHITE))
        if (game.screen == Screen.GUIDE) {
            guide()
            restore()
            return@with
        }
        if (game.screen == Screen.LOBBY || game.screen == Screen.RECORDS) {
            if (game.screen == Screen.LOBBY) lobby() else records()
            restore()
            return@with
        }
        if (!home) drawColor(0x55e3faff)
        for (b in game.balls) balloon(b)
        game.bird?.let { flyingBird(it) }
        if (game.bonus>0 || game.ripple>0) bubble()
        game.bursts.lastOrNull { it.penalty }?.let { impact.dangerEdge(this,it,w,h) }
        for (effect in game.bursts) burst(effect)
        game.bursts.lastOrNull { it.message.isNotEmpty() }?.let { hitNotice(it) }
        if (home) home() else if (game.screen == Screen.PLAY) hud() else panel()
        restore()
    }
}
