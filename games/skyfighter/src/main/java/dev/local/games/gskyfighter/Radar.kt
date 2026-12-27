package dev.local.games.gskyfighter

import android.graphics.*
import dev.local.gameapi.AudioSettings
import kotlin.math.*

internal data class Button(val id: String, val rect: RectF)

internal class Radar(
    private val planes: Bitmap, private val combo: Bitmap, private val sea: Bitmap,
    private val supplies: Bitmap, private val enemies: Map<Kind, Bitmap>
) {
    val buttons = mutableListOf<Button>()
    private lateinit var c: Canvas
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sides = floatArrayOf(-1f,1f)
    private val white = 0xfff2fbff.toInt()
    private val aqua = 0xff50efd6.toInt()
    private val gold = 0xffffce69.toInt()
    private val coral = 0xffff7385.toInt()
    private val lilac = 0xffb7a0ff.toInt()
    private val muted = 0xffa3bbdb.toInt()
    private val dark = 0xff091830.toInt()
    private val tile = 0xff1c3355.toInt()
    private val bold = Typeface.create("sans-serif", Typeface.BOLD)
    private val sky = LinearGradient(0f,0f,170f,640f,0xff080e24.toInt(),0xff183960.toInt(),Shader.TileMode.CLAMP)
    private var h = 640f

    private fun box(x: Float, y: Float, w: Float, height: Float, color: Int, r: Float = 10f) {
        p.color = color
        c.drawRoundRect(x,y,x+w,y+height,r,r,p)
    }
    private fun text(s: String, x: Float, y: Float, size: Float, color: Int = white, strong: Boolean = false) {
        p.textAlign = Paint.Align.CENTER
        p.typeface = if (strong) bold else Typeface.DEFAULT
        p.color = color
        p.textSize = size
        c.drawText(s,x,y-(p.ascent()+p.descent())/2,p)
    }
    private fun circle(x: Float,y: Float,r: Float,color: Int,stroke: Float = 0f) {
        p.color = color
        p.style = if (stroke > 0) Paint.Style.STROKE else Paint.Style.FILL
        p.strokeWidth = stroke
        c.drawCircle(x,y,r,p)
        p.style = Paint.Style.FILL
    }
    private fun button(id: String,x: Float,y: Float,w: Float,label: String=id,primary: Boolean=false) {
        buttons.add(Button(id,RectF(x,y,x+w,y+44)))
        box(x,y,w,44f,if(primary) aqua else tile,13f)
        text(label,x+w/2,y+22,if(primary) 17f else 14f,if(primary) dark else white,true)
    }

    // Soft edges are rasterized once. Flight ticks drive both the wake and the cloud pass.
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bounds = RectF()
    private val flash = LightingColorFilter(Color.WHITE, 0x00909090)
    private val planeTiles = Array(8) { i ->
        val sheet = if (i < 4) planes else combo
        val col = i % 2
        val row = i / 2 % 2
        Rect(col*sheet.width/2, row*sheet.height/2, (col+1)*sheet.width/2, (row+1)*sheet.height/2)
    }
    private val packTiles = Pack.entries.associateWith { pack ->
        val col = when (pack) { Pack.WIDE -> 0; Pack.POWER -> 1; Pack.BEAM -> 2 }
        Rect(col*supplies.width/3, 0, (col+1)*supplies.width/3, supplies.height)
    }
    private val mist = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).also {
        val brush = Paint().apply {
            shader = RadialGradient(24f,24f,24f,Color.WHITE,0x00ffffff,Shader.TileMode.CLAMP)
        }
        Canvas(it).drawPaint(brush)
    }
    private val cloud = Bitmap.createBitmap(960, 320, Bitmap.Config.ARGB_8888).also {
        val layer = Canvas(it)
        val random = kotlin.random.Random(42)
        val brush = Paint(Paint.ANTI_ALIAS_FLAG)
        fun puff(x: Float, y: Float, r: Float, color: Int) {
            brush.shader = RadialGradient(x,y,r,color,color and 0xffffff,Shader.TileMode.CLAMP)
            layer.drawCircle(x,y,r,brush)
        }
        for (i in 0..16) {
            val x = i * 60f
            val y = 157f + 33f * sin(i * .83f)
            val r = 56f + random.nextFloat() * 39f
            puff(x, y + 20, r * 1.32f, 0x8b99caed.toInt())
            puff(x, y, r * 1.2f, 0xa5dfefff.toInt())
            repeat(14) {
                val px = x + (random.nextFloat() - .5f) * 1.6f * r
                val py = y + (random.nextFloat() - .55f) * r
                puff(px, py, r * (.22f + random.nextFloat() * .58f), 0x76ffffff)
            }
        }
    }

    private fun cloudPass(tick: Int) {
        val pass = tick / 600
        val age = tick % 600 - 162 - (pass * 47 % 105)
        if (age !in 0..180) return
        val t = age / 180f
        val center = -100f + (h + 200f) * t
        c.save()
        if (pass % 2 == 1) {
            c.translate(360f, 0f)
            c.scale(-1f, 1f)
        }
        val left = -105f + 90f * t
        bounds.set(left,center-80f,left+480f,center+80f)
        imagePaint.alpha = 148
        c.drawBitmap(cloud,null,bounds,imagePaint)
        bounds.set(-20f-100f*t,center-16f,520f-100f*t,center+84f)
        imagePaint.alpha = 56
        c.drawBitmap(cloud,null,bounds,imagePaint)
        imagePaint.alpha = 255
        c.restore()
    }

    private fun jetTrails(f: Flight) {
        val wake = f.wake
        var x = f.plane.x
        var y = f.plane.y + 11f
        for (age in 0 until wake.size) {
            val t = age.toFloat() / JetWake.LENGTH
            val phase = (f.tick - age) * .83f
            imagePaint.alpha = (225 * (1f - t) * (1f - t)).toInt()
            for (side in sides) {
                val swirl = sin(phase + side * 2f) + .45f * sin(phase * 2.6f)
                val cx = x + side * (6.4f + 4.5f * t) + swirl * t * 2.1f
                val r = 2.9f + t * (6.2f + swirl)
                bounds.set(cx-r, y-r, cx+r, y+r)
                c.drawBitmap(mist,null,bounds,imagePaint)
            }
            x += wake.drift(age)
            y += wake.fall(age)
        }
        imagePaint.alpha = 255
    }

    // Place glints once using the teal of the water, avoiding land and clouds.
    private class Glint(val u: Float, val v: Float, val phase: Float, val rate: Float, val width: Float)
    private val glints = buildList {
        val random = kotlin.random.Random(79)
        repeat(58) {
            val v = random.nextFloat()
            val u = if (it < 30) .24f + v * .24f + random.nextFloat() * .17f else random.nextFloat()
            repeat(10) {
                val x = u + (random.nextFloat() - .5f) * .17f
                val y = v + (random.nextFloat() - .5f) * .055f
                if (x in 0.02f..0.98f && y in 0.02f..0.98f) {
                    val pixel = sea.getPixel((x * sea.width).toInt(), (y * sea.height).toInt())
                    if (Color.red(pixel) < 42 && Color.blue(pixel) > 135 && Color.green(pixel) > 115) {
                        add(Glint(x, y, random.nextFloat()*6.28f, 2.4f+random.nextFloat()*2.6f,
                            1.1f+random.nextFloat()*3.2f))
                    }
                }
            }
        }
    }

    private fun ocean(f: Flight) {
        val time = f.tick / 60f
        val left = -10f + 4f * sin(time * .55f) - (f.plane.x - 180f) * .015f
        val top = -66f + 54f * sin(time * .094f - 1.1f) + 3f * sin(time * .88f)
        bounds.set(left,top,left+380f,top+h+132f)
        c.drawBitmap(sea,null,bounds,imagePaint)
        p.color = 0xffe1ffff.toInt()
        for (g in glints) {
            val phase = g.phase + time * g.rate
            val crest = sin(phase)
            if (crest < .45f) continue
            val light = (crest - .45f) / .55f
            val x = left + g.u * 380f + sin(phase * .51f) * 1.4f
            val y = top + g.v * (h + 132f) + sin(time * 1.5f + g.phase) * .9f
            val w = g.width * light
            if (light > .68f && g.width > 2.5f) {
                // Diffuse reflections around bright crests soften the pinpoints of light.
                imagePaint.alpha = (50 * light * light).toInt()
                bounds.set(x-w*2.7f,y-3.2f,x+w*2.7f,y+3.2f)
                c.drawBitmap(mist,null,bounds,imagePaint)
            }
            p.alpha = (178 * light * light).toInt()
            c.drawOval(x-w,y-.64f,x+w,y+.64f,p)
            if (light > .87f && g.width > 3.5f) {
                val r = 15f * (light - .87f)
                c.drawOval(x-.39f,y-r,x+.39f,y+r,p)
            }
        }
        p.alpha = 255
        imagePaint.alpha = 255
    }

    private fun player(x: Float, y: Float, halfSize: Float, tile: Int = 0) {
        bounds.set(x-halfSize,y-halfSize,x+halfSize,y+halfSize)
        c.drawBitmap(if (tile < 4) planes else combo, planeTiles[tile], bounds, imagePaint)
    }

    private fun enemy(e: Enemy) {
        val x = e.x
        val y = e.y
        val r = e.kind.radius
        val half = when (e.kind) {
            Kind.SCOUT, Kind.HUNTER -> r * 1.55f
            Kind.ROCK -> r * 1.27f
            else -> r * 1.16f
        }
        bounds.set(x-half,y-half,x+half,y+half)
        imagePaint.colorFilter = if (e.hit > 0) flash else null
        c.drawBitmap(enemies.getValue(e.kind),null,bounds,imagePaint)
        imagePaint.colorFilter = null
        if (e.kind != Kind.ROCK && (e.hp < e.kind.health || e.kind.boss)) {
            box(x-r,y+half+1,2*r,3f,dark)
            box(x-r,y+half+1,2*r*e.hp/e.kind.health,3f,coral)
        }
    }

    private fun background(tick: Int) {
        p.shader = sky
        c.drawRect(0f,0f,360f,h,p)
        p.shader = null
        circle(310f,170f,114f,0x1648d3ec)
        circle(310f,170f,108f,0x474e84b5)
        circle(326f,182f,107f,0xff122345.toInt())
        for(i in 1..110) {
            val y = (i*i*3.73f + tick*(.35f+i%4*.24f)) % h
            circle((i*173.31f)%360,y,if(i%6==0) 1.15f else .65f,if(i%4==0) 0xa6dbf6ff.toInt() else 0x507cb0ff)
        }
    }

    fun paint(canvas: Canvas, height: Float, page: Page, pilot: Pilot, f: Flight?, audio: AudioSettings, recordsOnly: Boolean) {
        c = canvas
        h = height
        buttons.clear()
        if (f != null && page !in listOf(Page.BASE,Page.GUIDE,Page.RECORDS)) {
            battle(f)
            if (page == Page.PLAY) return
            buttons.clear()
            c.drawColor(0xcc060d20.toInt())
        } else background(f?.tick ?: 0)
        val mid = h/2
        when(page) {
            Page.BASE -> {
                text("S K Y   /   F I G H T E R",180f,mid-239,11f,aqua,true)
                text("无敌打飞机",180f,mid-202,35f,white,true)
                circle(180f,mid-104,68f,0x4059ecd3,1f)
                circle(180f,mid-104,54f,0x334eaedd,1f)
                player(180f,mid-106,69f)
                text("可用积分   ${pilot.balance}     /     最佳   ${pilot.record}",180f,mid-9,14f,gold,true)
                fun upgrade(part: Upgrade, x: Float, value: String, gain: String) {
                    buttons.add(Button(part.label,RectF(x,mid+10,x+102,mid+70)))
                    box(x,mid+10,102f,60f,tile)
                    text(value,x+51,mid+29,15f,white,true)
                    text(part.label+"  "+gain,x+51,mid+51,12f,aqua)
                }
                upgrade(Upgrade.ARMOR,20f,"${pilot.maxHp} 生命","+20")
                upgrade(Upgrade.POWER,129f,"×%.2f".format(pilot.factor),if(pilot.factor*30>=100)"已满" else "+0.02")
                upgrade(Upgrade.ENGINE,238f,"${pilot.maxSpeed} 像素/秒","+10")
                text("点击属性，消耗 1 积分永久升级",180f,mid+86,12f,muted)
                if (f == null) button("出击",20f,mid+104,320f,"开始出击",true)
                else {
                    button("出击",20f,mid+104,204f,"继续游戏 · 第${f.level}关",true)
                    button("从头开始",232f,mid+104,108f)
                }
                button("作战指南",20f,mid+160,156f)
                button("飞行成就",184f,mid+160,156f)
                button("返回大厅",100f,mid+216,160f)
            }
            Page.READY -> if (f != null) {
                text("第 ${f.level} 关",180f,mid-146,32f,white,true)
                text("生命 ${ceil(f.hp).toInt()}    ·    本局 ${f.score} 分",180f,mid-96,16f,gold)
                button("出击",38f,mid-48,284f,"继续游戏",true)
                button("从头开始",38f,mid+10,284f)
                button("返回机库",38f,mid+68,284f)
            }
            Page.RESTART -> {
                text("从第 1 关重新开始？",180f,mid-102,23f,white,true)
                text("将替换当前进度，本局得分归零。",180f,mid-47,15f,muted)
                text("保留积分、永久升级和最高纪录。",180f,mid-20,15f,aqua)
                button("取消",38f,mid+20,284f,primary=true)
                button("确认重开",38f,mid+78,284f,"确认从头开始")
            }
            Page.RECORDS -> {
                text("飞行成就",180f,mid-166,29f,white,true)
                listOf("最高到达关卡" to pilot.stage,"单局最高得分" to pilot.record,"可用积分" to pilot.balance).forEachIndexed { i,v ->
                    val y = mid-110+74*i
                    box(28f,y,304f,62f,tile)
                    text(v.first,104f,y+31,15f,muted)
                    text(v.second.toString(),256f,y+31,24f,gold,true)
                }
                button(if(recordsOnly)"返回大厅" else "返回机库",48f,mid+149,264f,primary=true)
            }
            Page.GUIDE -> {
                text("作战指南",180f,mid-243,26f,white,true)
                val rows = listOf(
                    "拖动战机  /  自动开火" to "0.7 秒达到极速，升级引擎可提高速度。",
                    "生存 30 秒  /  每 4 关迎战首领" to "击毁首领过关。陨石撞击致命，无法弹反。",
                    "0.3 秒内完成手势" to "左右往返两次闪避 1 秒，画圈弹反 1 秒。",
                    "上下往返两次跃迁" to "危险在 50 像素以内时，瞬移至安全位置。",
                    "拾取补充包  /  双击战机放大招" to "弹道增列并可环射，伤害翻倍并可清场。",
                    "激光持续攻击  /  护盾免伤 5 秒" to "强化持续 10 秒，最新补充包提供一次大招。",
                    "击毁敌机和拾取补充包可得分" to "过关回满生命，积分可回机库永久升级。")
                rows.forEachIndexed { i,row ->
                    val y = mid-195+60*i
                    text(row.first,180f,y,15f,aqua,true)
                    text(row.second,180f,y+23,13f,white)
                }
                button("返回机库",40f,mid+211,280f,primary=true)
            }
            Page.PAUSE -> {
                text("飞行暂停",180f,mid-142,28f,white,true)
                button("音乐",38f,mid-82,136f, "音乐  "+if(audio.music)"开" else "关")
                button("音效",186f,mid-82,136f,"音效  "+if(audio.sound)"开" else "关")
                button("继续飞行",38f,mid-16,284f,primary=true)
                button("返回机库",38f,mid+42,138f)
                button("从头开始",184f,mid+42,138f)
                button("返回大厅",38f,mid+100,284f)
            }
            Page.WIN, Page.LOSS -> if (f!=null) {
                text("第 ${f.level} 关",180f,mid-158,17f,muted)
                text(if(f.won)"战区已通过" else "战机损毁",180f,mid-114,30f,if(f.won)aqua else coral,true)
                text("本关 +${f.score-f.carried}    本局 ${f.score}    最佳 ${pilot.record}",180f,mid-50,16f,gold)
                button(if(f.won)"下一关" else "重试本关",38f,mid,284f,primary=true)
                button("返回机库",38f,mid+58,284f)
                button("返回大厅",38f,mid+116,284f)
            }
            Page.PLAY -> Unit
        }
    }

    private fun battle(f: Flight) {
        val pilot = f.plane
        ocean(f)
        jetTrails(f)
        if (f.laser) {
            box(pilot.x-6,0f,12f,pilot.y,0x6650efd6)
            box(pilot.x-2,0f,4f,pilot.y,white)
        }
        for (e in f.enemies) enemy(e)
        player(pilot.x,pilot.y,26f,f.planeTile)
        cloudPass(f.tick)
        for (s in f.shots) {
            if (s.friendly) {
                box(s.x-3,s.y-6,6f,12f,0xffff4497.toInt())
                box(s.x-1.5f,s.y-4.5f,3f,9f,white)
            } else {
                circle(s.x,s.y,5f,coral)
                circle(s.x,s.y,2.6f,gold)
            }
        }
        for (d in f.drops) {
            bounds.set(d.x-17,d.y-17,d.x+17,d.y+17)
            c.drawBitmap(supplies,packTiles.getValue(d.pack),bounds,imagePaint)
        }
        for (fx in f.flashes) {
            val r = (23-fx.life)*1.5f
            circle(fx.x,fx.y,r,if(fx.friendly)aqua else gold,fx.life*.15f)
        }
        if (f.immune>0 || f.parry>0) circle(pilot.x,pilot.y,26f,if(f.parry>0)lilac else aqua,2f)
        if (f.hurt>0) c.drawColor(0x22ff5070)
        box(0f,0f,360f,54f,dark,0f)
        text("生命 ${ceil(f.hp).toInt()}",62f,18f,13f,white,true)
        box(14f,34f,96f,6f,tile)
        box(14f,34f,96*f.hp/f.pilot.maxHp,6f,if (f.hp <= f.pilot.maxHp * .25f) coral else aqua)
        text("第 ${f.level} 关",160f,17f,14f,white,true)
        val status = when (f.boss?.kind) {
            Kind.CARRIER -> "航空母舰"
            Kind.CRUISER -> "大型巡洋舰"
            Kind.FLAGSHIP -> "超级宇宙母舰"
            else -> "${(1859-f.tick)/60} 秒"
        }
        text(status,160f,37f,if (f.bossRound) 10f else 12f,if (f.bossRound) gold else muted)
        text("${f.score} 分",238f,27f,16f,gold,true)
        button("暂停",286f,5f,68f)
        box(0f,h-46,360f,46f,dark,0f)
        text(f.skill?.let { "双击 · "+it.skill } ?: "大招待补给",67f,h-23,13f,gold,true)
        Pack.entries.forEachIndexed { i,pack ->
            val end = f.buffs.lastOrNull { it.first == pack }?.second
            val name = when(pack) {
                Pack.WIDE -> "${f.columns}列"
                Pack.POWER -> "伤%.1f".format(f.damage)
                Pack.BEAM -> "激光"
            }
            text(name+(end?.let { " ${(it-f.tick+59)/60}s" } ?: ""),155f+77*i,h-23,12f,if(end!=null)aqua else muted)
        }
        if (f.tick<f.until || f.tick<155) {
            val s = if(f.tick<f.until) f.message else if(f.bossRound)"击毁首领" else "按住战机拖动 · 生存 30 秒"
            box(75f,66f,210f,29f,0xce132843.toInt())
            text(s,180f,80f,13f,white,true)
        }
    }
}
