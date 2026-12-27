package dev.local.balloons

import kotlin.math.*
import kotlin.random.Random
import dev.local.gameapi.Checkpoint
import dev.local.gameapi.finite
import dev.local.gameapi.intIn

enum class Screen { LOBBY, HOME, PLAY, PAUSE, WON, LOST, RECORDS, GUIDE }
enum class Kind(val stars: Int) { BASIC(1), HEART(2), STAR(3), RAINBOW(1), BOMB(0), BIRD(10), CLOCK(0), BAD(0), LUCK(0), BURST(0), FLASH(0) }

data class Card(val kind:Kind,val title:String,val unlock:Long,val story:String,val rule:String)
val cards = listOf(
    Card(Kind.BIRD,"超级星星小鸟",1,"每到夜晚，星星小鸟就提着小篮子，去灵河边捡星星。天一亮，它就飞来找你啦！","快点点它，一次就能收集十颗星星。"),
    Card(Kind.CLOCK,"增时小鸟",2,"滴答，滴答。增时小鸟的口袋里，装着清晨的第一缕阳光。它慢悠悠地飞，生怕阳光洒出来。","点点它，闯关时间就会多出三秒。"),
    Card(Kind.BAD,"坏坏鸟",3,"坏坏鸟把肚皮吹得圆滚滚，想扮成一朵大乌云。嘘，它正躲在气球中间，等着和你捉迷藏呢！","小心绕开它，点到它会少五颗星星。"),
    Card(Kind.LUCK,"送福小鸟",4,"送福小鸟收到了彩虹的礼物。猜猜看，它的小肚子里，藏着多少只气球呀？","点点它，时间就会停住。快在五秒内，戳破大泡泡里的气球，收集星星吧！"),
    Card(Kind.BURST,"爆裂小鸟",5,"爆裂小鸟有一身火红的羽毛。它一生气，就鼓起脸颊，打出一个响亮的大喷嚏！","别点它哦，它会震破屏幕上所有的气球，一颗星星也拿不到。"),
    Card(Kind.FLASH,"超级无敌鸟",6,"超级无敌鸟住在闪电城堡里。一眨眼，它就飞到了另一个地方，每次只停一秒。","每关最多见到它两次。抓住它，就能直接通关啦！")
)

class Balloon(val lane: Int, val base: Float, var y: Float, val r: Float,
              val speed: Float, val phase: Float, val color: Int, val kind: Kind, val smile: Boolean) {
    var x = base
    fun distance(px: Float, py: Float) = hypot(x - px, (y - py) / 1.15f)
}
class Burst(val b: Balloon, var age: Float = 0f, val reward:Boolean=true,val message:String="")

data class Result(val level: Long, val won: Boolean, val score: Long, val goal: Long,
                  val seconds: Int, val birds: Int, val bombs: Int, val date: Long)

class Profile {
    var wins = 0L
    var attempts = 0L
    var stars = 0L
    var birds = 0L
    var bombs = 0L
    var clean = 0L
    var best = 0
    val unlocked get() = wins + 1
    val history = mutableListOf<Result>()
    var save: (String) -> Unit = {}

    fun record(r: Result) {
        attempts++
        if (r.won) {
            wins++
            if (r.bombs == 0) clean++
            if (best == 0 || r.seconds < best) best = r.seconds
        }
        stars += r.score
        birds += r.birds
        bombs += r.bombs
        history.add(0,r)
        if (history.size > 100) history.removeAt(100)
        save(encode())
    }

    fun encode() = buildString {
        appendLine(listOf(wins,attempts,stars,birds,bombs,clean,best).joinToString(","))
        for (r in history) with(r) {
            appendLine("$level,${if (won) 1 else 0},$score,$goal,$seconds,$birds,$bombs,$date")
        }
    }

    fun restore(data: String?) {
        if (data.isNullOrBlank()) return
        val rows = data.trim().lines().map { row -> row.split(',').map { it.toLong() } }
        val a = rows.first()
        wins=a[0]; attempts=a[1]; stars=a[2]; birds=a[3]; bombs=a[4]; clean=a[5]; best=a[6].toInt()
        history.clear()
        for (v in rows.drop(1)) history += Result(v[0],v[1]==1L,v[2],v[3],
            v[4].toInt(),v[5].toInt(),v[6].toInt(),v[7])
    }
}

class Round(private val random: Random = Random.Default) {
    val profile = Profile()
    var screen = Screen.LOBBY
        private set
    var level = 1L
        private set
    // The relative pressure rises smoothly, while the maximum required tap rate stays bounded.
    val difficulty get() = (level - 1.0) / (level + 15.0)
    val goal get() = 30L + (level-1)*3L
    val budget get() = 85L + (level-1)*4L
    var extra = 0L
        private set
    var instant = false
        private set
    var bonus = 0f
        private set
    var ripple = 0f
        private set
    var blink = 0f
        private set
    private var originX=0f
    private var originY=0f
    val treats=mutableListOf<Balloon>()
    private val deck=mutableListOf<Kind>()
    private var first=true
    var flashes=0
        private set
    var elapsed = 0.0
        private set
    val remaining get() = ceil(budget + extra - elapsed).toLong().coerceAtLeast(0)
    var score = 0L
        private set
    private var drift = 0f
    var time = 0f
    var finish = 0f
    var lanes = 4
    var height = 780f
    var width = 400f
    val balls = mutableListOf<Balloon>()
    val bursts = mutableListOf<Burst>()
    var bird: Balloon? = null
        private set
    private var birdClock = 0f
    private var jumpX=0f
    private var jumpY=0f
    private var turn = 0f
    private var angle = 0f
    var birds = 0
        private set
    var bombs = 0
        private set
    private var delay = 0f
    private val spacing get() = width / lanes
    private val limit get() = if (screen == Screen.HOME) 4 else lanes * 2

    fun checkpoint(): String? {
        if (finish > 0 || (screen != Screen.PLAY && screen != Screen.PAUSE)) return null
        return Checkpoint.encode("balloon/1") {
            writeLong(level)
            writeLong(profile.attempts)
            writeInt(lanes)
            writeFloat(width)
            writeFloat(height)
            writeLong(score)
            writeDouble(elapsed)
            writeLong(extra)
            writeInt(birds)
            writeInt(bombs)
            writeInt(flashes)
            writeBoolean(first)
            writeFloat(time)
            writeFloat(drift)
            writeFloat(delay)
            writeFloat(bonus)
            writeFloat(originX)
            writeFloat(originY)
            writeFloat(birdClock)
            writeFloat(turn)
            writeFloat(angle)
            writeFloat(jumpX)
            writeFloat(jumpY)
            writeInt(deck.size)
            deck.forEach { writeUTF(it.name) }
            fun writeBall(b: Balloon) {
                writeInt(b.lane)
                writeFloat(b.base)
                writeFloat(b.x)
                writeFloat(b.y)
                writeFloat(b.r)
                writeFloat(b.speed)
                writeFloat(b.phase)
                writeInt(b.color)
                writeUTF(b.kind.name)
                writeBoolean(b.smile)
            }
            writeInt(balls.size)
            balls.forEach(::writeBall)
            writeInt(treats.size)
            treats.forEach(::writeBall)
            writeBoolean(bird != null)
            bird?.let(::writeBall)
        }
    }

    companion object {
        fun load(records: String?, saved: String?): Round {
            val resumed = Checkpoint.decode(saved, "balloon/1") {
                val g = Round()
                g.profile.restore(records)
                g.level = readLong()
                require(g.level == g.profile.unlocked && readLong() == g.profile.attempts)
                g.lanes = intIn(4..5)
                g.width = finite().also { require(it > 0) }
                g.height = finite().also { require(it > 0) }
                g.score = readLong().also { require(it in 0 until g.goal) }
                g.elapsed = readDouble()
                g.extra = readLong()
                require(g.elapsed >= 0 && g.elapsed < g.budget + g.extra)
                g.birds = readInt()
                g.bombs = readInt()
                g.flashes = intIn(0..2)
                g.first = readBoolean()
                g.time = finite()
                g.drift = finite()
                g.delay = finite()
                g.bonus = finite().also { require(it in 0f..5f) }
                g.originX = finite()
                g.originY = finite()
                g.birdClock = finite()
                g.turn = finite()
                g.angle = finite()
                g.jumpX = finite()
                g.jumpY = finite()
                repeat(intIn(0..7)) { g.deck += Kind.valueOf(readUTF()) }
                fun readBall(): Balloon {
                    val lane = intIn(-1..4)
                    val base = finite()
                    val x = finite()
                    return Balloon(lane,base,finite(),finite(),finite(),finite(),intIn(0..5),
                        Kind.valueOf(readUTF()),readBoolean()).also { it.x = x }
                }
                repeat(intIn(0..10)) { g.balls += readBall() }
                repeat(intIn(0..25)) { g.treats += readBall() }
                if (readBoolean()) g.bird = readBall()
                g.screen = Screen.PAUSE
                g
            }
            return resumed ?: Round().apply {
                profile.restore(records)
                menu(Screen.HOME)
            }
        }
    }

    // The saved playfield can have a different aspect ratio from the current window.
    fun resizeBonus(oldW: Float, oldH: Float) {
        val sx = width / oldW
        val sy = height / oldH
        originX *= sx
        originY *= sy
        jumpX *= sx
        jumpY *= sy
        bird?.let { it.x *= sx; it.y *= sy }
        val ratio = min(width * .155f, (height - 150) / 6) /
            min(oldW * .155f, (oldH - 150) / 6)
        treats.replaceAll { b ->
            Balloon(0, width / 2 + (b.base - oldW / 2) * ratio,
                height / 2 + 29 + (b.y - oldH / 2 - 29) * ratio,
                b.r * ratio, b.speed, b.phase, b.color, b.kind, b.smile)
        }
    }

    fun menu(page: Screen) {
        require(page == Screen.LOBBY || page == Screen.RECORDS || page == Screen.HOME || page == Screen.GUIDE)
        if (page == Screen.HOME) reset(true) else {
            screen = page
            level = profile.unlocked
            balls.clear()
            bursts.clear()
            bird = null
            treats.clear()
            bonus = 0f
            finish = 0f
        }
    }

    fun reset(home: Boolean = false) {
        screen = if (home) Screen.HOME else Screen.PLAY
        level = profile.unlocked
        balls.clear()
        bursts.clear()
        score = 0
        extra = 0
        instant = false
        bonus = 0f
        blink = 0f
        ripple = 0f
        treats.clear()
        deck.clear()
        flashes = 0
        first = true
        elapsed = 0.0
        drift = 0f
        time = 0f
        finish = 0f
        birds = 0
        bombs = 0
        bird = null
        birdClock = 4f
        delay = .65f
        for (i in 0 until limit) {
            val depth = if (home) listOf(.37f,.093f,.075f,.39f)[i] else
                .23f + (i / lanes) * .4f + random.nextFloat() * .19f
            spawn(if (home) intArrayOf(0,1,lanes-2,lanes-1)[i] else i%lanes, depth * height)
        }
        if (!home && balls.none { it.kind == Kind.BOMB }) {
            val i = random.nextInt(lanes,limit)
            val old = balls.removeAt(i)
            spawn(old.lane,old.y,true)
        }
    }

    private fun spawn(lane: Int, y: Float, forceBomb: Boolean = false) {
        val home = screen == Screen.HOME
        val canBomb = balls.count { it.kind == Kind.BOMB } < (if (level < 6) 1 else 2) &&
            balls.none { it.lane == lane && it.kind == Kind.BOMB }
        val kind = when {
            home -> Kind.BASIC
            forceBomb || canBomb && random.nextDouble() < .055 + .125*difficulty -> Kind.BOMB
            else -> when (random.nextInt(100)) {
                in 0..7 -> Kind.HEART
                in 8..14 -> Kind.STAR
                in 15..19 -> Kind.RAINBOW
                else -> Kind.BASIC
            }
        }
        val radius = if (home) min(spacing*.33f,height*.042f) else spacing*(.37f + random.nextFloat()*.064f)
        val speed = (height + 3*radius) / (7f + lane%4*1.35f) * (1 + .62*difficulty).toFloat()
        balls += Balloon(lane,(lane+.5f)*spacing,y,radius,speed,random.nextFloat()*6.28f,
            if (home) lane else random.nextInt(6),kind,home || random.nextBoolean())
    }

    fun pause() { if (screen == Screen.PLAY && finish == 0f) screen = Screen.PAUSE }
    fun resume() { if (screen == Screen.PAUSE) screen = Screen.PLAY }

    private fun complete(won: Boolean) {
        profile.record(Result(level,won,score,goal,max(1,ceil(elapsed).toInt()),birds,bombs,System.currentTimeMillis()))
        if (won) finish = .85f else {
            screen = Screen.LOST
            time = 0f
        }
    }

    fun tap(x: Float, y: Float): Boolean {
        if (screen != Screen.PLAY && screen != Screen.HOME || finish > 0) return false
        if (bonus>0) return popTreat(x,y)
        bird?.let {
            if (hypot(it.x-x,it.y-y) <= it.r * (if(it.kind==Kind.BAD || it.kind==Kind.BURST) 1f else 1.2f)) {
                catchBird(it)
                return true
            }
        }
        val hit = balls.filter { it.distance(x,y) <= it.r * (if (it.kind == Kind.BOMB) .97f else 1.19f) }
                .minByOrNull { it.distance(x,y) } ?: return false
        val targets = mutableListOf(hit)
        when (hit.kind) {
            Kind.BOMB -> {
                bombs++
                score = 0
                bursts.clear()
            }
            Kind.RAINBOW -> targets += balls.filter {
                it !== hit && it.kind != Kind.BOMB && it.distance(hit.x,hit.y) < spacing*2
            }.sortedBy { it.distance(hit.x,hit.y) }.take(3)
            else -> Unit
        }
        for (b in targets) {
            balls.remove(b)
            bursts += Burst(b)
            if (screen == Screen.PLAY) score = min(goal,score+b.kind.stars)
        }
        if (score == goal) complete(true)
        delay = if (screen == Screen.HOME) .8f else min(delay,.2f)
        return true
    }

    private fun catchBird(b: Balloon) {
        bird = null
        birdClock = 4f + random.nextFloat()*2
        val message = when (b.kind) {
            Kind.BAD -> { score = max(0L,score-5); "星星 −5" }
            Kind.CLOCK -> { extra += 3; "时间 +3 秒" }
            Kind.BURST -> {
                val visible = balls.filter { it.y+it.r >= 0 && it.y-it.r <= height }
                visible.forEach { bursts += Burst(it, reward=false) }
                balls.removeAll(visible.toSet())
                delay = 0f
                "气球爆开！不加星"
            }
            Kind.LUCK -> {
                birds++
                originX = b.x
                originY = b.y
                bonus = 5f
                ripple = 0f
                bursts.clear()
                scatter()
                return
            }
            Kind.FLASH -> {
                birds++
                instant = true
                complete(true)
                "闪电通关！"
            }
            else -> {
                birds++
                score = min(goal,score+10)
                if (score == goal) complete(true)
                bursts += Burst(b)
                return
            }
        }
        bursts += Burst(b,reward=false,message=message)
    }

    private fun scatter() {
        treats.clear()
        val unit = min(width*.155f,(height-150)/6f)
        for (row in -2..2) for (col in -2..2) {
            if (abs(row)+abs(col)>3) continue
            val x = width/2 + col*unit
            val y = height/2+29 + row*unit*1.06f
            treats += Balloon(0,x,y,unit*.428f,0f,random.nextFloat()*6,random.nextInt(6),Kind.BASIC,true)
        }
    }

    val spread get() = 1f - (1f-((5f-bonus)/.42f).coerceIn(0f,1f)).pow(3)
    fun tx(b: Balloon) = originX+(b.base-originX)*spread
    fun ty(b: Balloon) = originY+(b.y-originY)*spread+sin(time*4+b.phase)*3f

    private fun popTreat(x:Float,y:Float):Boolean {
        val hit=treats.minByOrNull { hypot(tx(it)-x,ty(it)-y) } ?: return false
        if (hypot(tx(hit)-x,ty(hit)-y)>hit.r*1.2f) return false
        hit.x=tx(hit)
        hit.y=ty(hit)
        treats.remove(hit)
        bursts += Burst(hit)
        score++
        if (score>=goal) {
            bonus=0f
            treats.clear()
            complete(true)
        } else if(treats.isEmpty()) scatter()
        return true
    }

    private fun fly(dt: Float) {
        birdClock -= dt
        if (birdClock <= 0) {
            if (bird != null) {
                bird=null
                birdClock=4+random.nextFloat()*2
                return
            }
            if (deck.isEmpty()) {
                deck += cards.filter { it.unlock<=level && (it.kind!=Kind.FLASH || flashes<2) }.map { it.kind }
                if(level>=2) deck += Kind.CLOCK
                deck.shuffle(random)
                if(first && level in 1L..6L) {
                    val debut=cards[level.toInt()-1].kind
                    deck.remove(debut)
                    deck.add(0,debut)
                }
            }
            first=false
            val k=deck.removeAt(0)
            val r=when(k) { Kind.BAD -> 54f; Kind.FLASH -> 24f; else -> 30f }
            bird=Balloon(-1,width/2,height*.42f,r,flightSpeed(k),0f,1,k,true)
            birdClock=when(k) { Kind.LUCK -> 3.5f; Kind.FLASH -> 4f; else -> 6f }
            turn=0f
            if (k==Kind.FLASH) { flashes++; turn=1f; blink=.15f; return }
        }
        val b=bird ?: return
        val pad=b.r+9
        if (b.kind==Kind.FLASH) {
            if (turn>0f) {
                turn-=dt
                if (turn>0f) return
                val left=if(b.x<width/2) width*.57f else pad
                val right=if(b.x<width/2) width-pad else width*.43f
                jumpX=left+random.nextFloat()*(right-left)
                jumpY=110+pad+random.nextFloat()*(height-110-2*pad)
            }
            val distance=hypot(jumpX-b.x,jumpY-b.y)
            val f=min(1f,b.speed*dt/max(distance,.001f))
            b.x+=(jumpX-b.x)*f
            b.y+=(jumpY-b.y)*f
            blink=.15f
            if(f==1f) turn=1f
            return
        }
        turn-=dt
        if (turn<=0) {
            angle=random.nextFloat()*6.283185f
            turn=.38f+.52f*random.nextFloat()
        }
        b.x+=cos(angle)*dt*b.speed
        b.y+=sin(angle)*dt*b.speed
        if (b.x !in pad..width-pad) angle=PI.toFloat()-angle
        if (b.y !in 82+pad..height-pad) angle = -angle
        b.x=b.x.coerceIn(pad,width-pad)
        b.y=b.y.coerceIn(82+pad,height-pad)
    }

    fun flightSpeed(kind: Kind): Float {
        val base = when(kind) {
            Kind.BAD -> 49
            Kind.CLOCK -> 83
            Kind.BURST -> 145
            Kind.FLASH -> 1500
            else -> 220
        }
        return (base*(1+.7*difficulty)).toFloat()
    }

    fun tick(delta: Float) {
        if (screen == Screen.PAUSE) return
        var dt=delta
        time += dt
        if (screen != Screen.PLAY && screen != Screen.HOME) return
        bursts.removeAll { it.age += dt; it.age > .85f }
        if (finish > 0) {
            finish -= dt
            if (finish <= 0) { screen = Screen.WON; time = 0f }
            return
        }
        if (screen == Screen.PLAY) {
            ripple = max(0f,ripple-dt)
            blink = max(0f,blink-dt)
            if (bonus>0f) {
                val left = bonus-dt
                if (left>0.00001f) { bonus=left; return }
                bonus=0f
                treats.clear()
                ripple=.55f
                dt=max(0f,-left)
                if (dt == 0f) return
            }
            elapsed = min((budget+extra).toDouble(),elapsed + dt)
            if (elapsed >= budget+extra) { complete(false); return }
            fly(dt)
        }
        drift+=dt
        for (b in balls) {
            if (screen == Screen.HOME) {
                val outer = b.lane == 0 || b.lane == lanes-1
                b.y = height * (if (outer) .38f else .082f) + 7f*sin(time*1.7f+b.phase)
            } else b.y -= b.speed * dt
            b.x = b.base + sin(drift*1.55f+b.phase)*spacing*.068f
        }
        balls.removeAll { it.y < -it.r*2.6f }
        delay -= dt
        if (balls.size >= limit || delay > 0) return
        if (screen == Screen.HOME) {
            val lane = intArrayOf(0,1,lanes-2,lanes-1).first { i -> balls.none { it.lane == i } }
            spawn(lane,if (lane == 0 || lane == lanes-1) height*.38f else height*.082f)
            delay = .8f
            return
        }
        val lane = (0 until lanes).minBy { i -> balls.filter { it.lane == i }.maxOfOrNull { it.y } ?: -1f }
        if (balls.none { it.lane == lane && it.y > height-spacing*.86f }) {
            spawn(lane,height+spacing*.55f)
            delay = if (balls.size < lanes) .28f else .65f
        }
    }
}


