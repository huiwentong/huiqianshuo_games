package dev.local.games.gskyfighter

import android.graphics.*
import dev.local.gameapi.AudioSettings
import kotlin.math.*

internal data class Button(val id: String, val rect: RectF)

internal class Radar {
    val buttons = mutableListOf<Button>()
    private lateinit var c: Canvas
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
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
    private fun shape(color: Int, vararg pts: Float) {
        path.rewind()
        path.moveTo(pts[0],pts[1])
        for (i in 2 until pts.size step 2) path.lineTo(pts[i],pts[i+1])
        path.close()
        p.color = color
        c.drawPath(path,p)
    }
    private fun button(id: String,x: Float,y: Float,w: Float,label: String=id,primary: Boolean=false) {
        buttons.add(Button(id,RectF(x,y,x+w,y+44)))
        box(x,y,w,44f,if(primary) aqua else tile,13f)
        text(label,x+w/2,y+22,if(primary) 17f else 14f,if(primary) dark else white,true)
    }

    private fun fighter(x: Float,y: Float,size: Float,color: Int,enemy: Boolean=false) {
        c.save()
        c.translate(x,y)
        c.scale(size,if(enemy) -size else size)
        shape(aqua,-4f,11f,0f,27f,4f,11f)
        shape(white,-2f,11f,0f,19f,2f,11f)
        shape(color,0f,-21f,6f,-4f,18f,6f,19f,13f,7f,9f,5f,14f,-5f,14f,-7f,9f,-19f,13f,-18f,6f,-6f,-4f)
        shape(0xff4177ad.toInt(),0f,-15f,5f,7f,0f,12f,-5f,7f)
        shape(dark,0f,-11f,3f,1f,0f,4f,-3f,1f)
        shape(aqua,0f,-9f,2f,-1f,0f,0f,-2f,-1f)
        for (side in sides) {
            c.save()
            c.scale(side,1f)
            shape(0xff3979c2.toInt(),6f,1f,17f,10f,7f,7f)
            box(12f,-2f,2f,9f,if(enemy) gold else aqua)
            c.restore()
        }
        c.restore()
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
        background(f?.tick ?: 0)
        if (f != null && page !in listOf(Page.BASE,Page.GUIDE,Page.RECORDS)) {
            battle(f)
            if (page == Page.PLAY) return
            buttons.clear()
            c.drawColor(0xcc060d20.toInt())
        }
        val mid = h/2
        when(page) {
            Page.BASE -> {
                text("S K Y   /   F I G H T E R",180f,mid-239,11f,aqua,true)
                text("无敌打飞机",180f,mid-202,35f,white,true)
                circle(180f,mid-104,68f,0x4059ecd3,1f)
                circle(180f,mid-104,54f,0x334eaedd,1f)
                fighter(180f,mid-106,2.65f,white)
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
        if (f.laser) {
            box(pilot.x-6,0f,12f,pilot.y,0x6650efd6)
            box(pilot.x-2,0f,4f,pilot.y,white)
        }
        for (e in f.enemies) {
            val x = e.x
            val y = e.y
            val r = e.kind.radius
            val color = if (e.hit>0) white else when(e.kind) {
                Kind.HUNTER,Kind.FLAGSHIP -> lilac
                Kind.CARRIER -> gold
                else -> coral
            }
            if (e.kind == Kind.ROCK) {
                shape(0xff9e8291.toInt(),x-18,y-6,x-7,y-18,x+11,y-15,x+19,y,x+9,y+17,x-11,y+14)
                circle(x-5,y-5,6f,0xff604e67.toInt())
                circle(x+7,y+6,4f,0xff604e67.toInt())
            } else if (e.kind.boss) {
                for(side in sides) {
                    box(x+side*29-9,y-22,18f,48f,color,5f)
                    box(x+side*29-5,y-15,10f,28f,dark,3f)
                }
                fighter(x,y,1.65f,color,true)
                text(when(e.kind){Kind.CARRIER->"航空母舰";Kind.CRUISER->"大型巡洋舰";else->"超级宇宙母舰"},x,y-49,12f,gold,true)
            } else fighter(x,y,r/19,color,true)
            if (e.kind != Kind.ROCK && (e.hp<e.kind.health || e.kind.boss)) {
                box(x-r,y+r+5,2*r,3f,dark)
                box(x-r,y+r+5,2*r*e.hp/e.kind.health,3f,coral)
            }
        }
        for (s in f.shots) {
            if (s.friendly) box(s.x-2,s.y-5,4f,10f,aqua)
            else {
                circle(s.x,s.y,5f,coral)
                circle(s.x,s.y,2.6f,gold)
            }
        }
        for (d in f.drops) {
            circle(d.x,d.y,14f,dark)
            circle(d.x,d.y,14f,gold,2f)
            text(d.pack.label.take(1),d.x,d.y,15f,gold,true)
        }
        for (fx in f.flashes) {
            val r = (23-fx.life)*1.5f
            circle(fx.x,fx.y,r,if(fx.friendly)aqua else gold,fx.life*.15f)
        }
        if (f.immune>0 || f.parry>0) circle(pilot.x,pilot.y,26f,if(f.parry>0)lilac else aqua,2f)
        fighter(pilot.x,pilot.y,1f,if(f.hurt>0)coral else white)
        if (f.hurt>0) c.drawColor(0x22ff5070)
        box(0f,0f,360f,54f,dark,0f)
        text("生命 ${ceil(f.hp).toInt()}",62f,18f,13f,white,true)
        box(14f,34f,96f,6f,tile)
        box(14f,34f,96*f.hp/f.pilot.maxHp,6f,aqua)
        text("第 ${f.level} 关",160f,17f,14f,white,true)
        text(if(f.bossRound)"首领战" else "${(1859-f.tick)/60} 秒",160f,37f,12f,muted)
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
