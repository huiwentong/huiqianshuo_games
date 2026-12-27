package dev.local.balloons

import kotlin.math.*
import kotlin.random.Random
import dev.local.gameapi.Checkpoint
import dev.local.gameapi.finite
import dev.local.gameapi.intIn

enum class Screen { LOBBY, HOME, PLAY, PAUSE, WON, LOST, RECORDS, GUIDE }
enum class Side { NORMAL, FRIEND, DANGER }
enum class Kind(val stars: Int, val side: Side = Side.NORMAL) {
    BASIC(1), HEART(2), STAR(3), RAINBOW(1), BOMB(0,Side.DANGER),
    BIRD(10,Side.FRIEND), CLOCK(0,Side.FRIEND), BAD(0,Side.DANGER),
    LUCK(0,Side.FRIEND), BURST(0,Side.DANGER), FLASH(0,Side.FRIEND)
}

data class Card(val kind:Kind,val title:String,val unlock:Long,val story:String,val rule:String)
val cards = listOf(
    Card(Kind.BIRD,"超级星星小鸟",1,"每到夜晚，星星小鸟就提着小篮子，去灵河边捡星星。天一亮，它就飞来找你啦！","快点点它，一次就能收集十颗星星。"),
    Card(Kind.CLOCK,"增时小鸟",2,"滴答，滴答。增时小鸟的口袋里，装着清晨的第一缕阳光。它慢悠悠地飞，生怕阳光洒出来。","点点它，闯关时间就会多出三秒。"),
    Card(Kind.BAD,"坏坏鸟",3,"坏坏鸟把肚皮吹得圆滚滚，想扮成一朵大乌云。嘘，它正躲在气球中间，等着和你捉迷藏呢！","小心绕开它，点到它会少五颗星星。"),
    Card(Kind.LUCK,"送福小鸟",4,"送福小鸟收到了彩虹的礼物。猜猜看，它的小肚子里，藏着多少只气球呀？","点点它，时间就会停住。快在五秒内，戳破大泡泡里的气球，收集星星吧！"),
    Card(Kind.BURST,"爆裂小鸟",5,"爆裂小鸟有一身火红的羽毛。它一生气，就鼓起脸颊，打出一个响亮的大喷嚏！","别点它哦，它会震破屏幕上所有的气球，一颗星星也拿不到。"),
    Card(Kind.FLASH,"超级无敌鸟",6,"超级无敌鸟住在闪电城堡里。一眨眼，它就飞到了另一个地方，每次只停一秒。","它很少出现，每局最多来一次。抓住它，就能直接通关啦！")
)

class Balloon(val lane: Int, val base: Float, var y: Float, val r: Float,
              val speed: Float, val phase: Float, val color: Int, val kind: Kind, val smile: Boolean) {
    var x = base
    val markRadius get() = (r*.39f).coerceIn(11f,16f)
    fun markX(width:Float) = min(width-1.5f*markRadius,x+.74f*r)
    val markY get() = y+.58f*r
    fun distance(px: Float, py: Float) = hypot(x - px, (y - py) / 1.15f)
}
class Burst(val b: Balloon, val message: String = "", val lostStars: Long = 0L,
            val collateral: Boolean = false) {
    var age = 0f
    // An object swept away by the red bird never triggers its own hit effect.
    val penalty = !collateral && b.kind.side == Side.DANGER
    val duration = when {
        collateral -> .42f
        !penalty -> .85f
        b.kind == Kind.BOMB -> 1.24f
        else -> 1.06f
    }
    val progress get() = (age / duration).coerceIn(0f,1f)
}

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
    private var lastPopX = 0f
    private var lastPopY = 0f
    var badAimX = 0f
        private set
    var badAimY = 0f
        private set
    var badWindup = 0f
        private set
    var birds = 0
        private set
    var bombs = 0
        private set
    private var delay = 0f
    private val spacing get() = width / lanes
    private val limit get() = if (screen == Screen.HOME) 4 else lanes * 2

    fun checkpoint(): String? {
        if (finish > 0 || (screen != Screen.PLAY && screen != Screen.PAUSE)) return null
        return Checkpoint.encode("balloon/2") {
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
            writeFloat(lastPopX)
            writeFloat(lastPopY)
            writeFloat(badAimX)
            writeFloat(badAimY)
            writeFloat(badWindup)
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
            fun restore(version: Int) = Checkpoint.decode(saved, "balloon/$version") {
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
                if (version == 1) {
                    intIn(0..2) // Retired flash counter.
                    g.lastPopX = g.width / 2
                    g.lastPopY = g.height * .55f
                } else {
                    g.lastPopX = finite()
                    g.lastPopY = finite()
                    g.badAimX = finite()
                    g.badAimY = finite()
                    g.badWindup = finite()
                }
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
                if (version == 1) g.bird?.takeIf { it.kind == Kind.BAD }?.let { g.aimBad(it) }
                g.screen = Screen.PAUSE
                g
            }
            return restore(2) ?: restore(1) ?: Round().apply {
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
        lastPopX *= sx
        lastPopY *= sy
        badAimX *= sx
        badAimY *= sy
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
        first = true
        elapsed = 0.0
        drift = 0f
        time = 0f
        finish = 0f
        birds = 0
        bombs = 0
        bird = null
        birdClock = 4f
        lastPopX = width/2
        lastPopY = height*.55f
        badWindup = 0f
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
        // Leave room between the sound controls and the return button for the two top balloons.
        val top = home && lane != 0 && lane != lanes-1
        val center = when {
            !top -> (lane+.5f)*spacing
            lane == 1 -> width*.25f+5f
            else -> width*.75f-5f
        }
        val radius = if (home) min(spacing*(if (top) .29f else .33f),height*.042f) else spacing*(.37f + random.nextFloat()*.064f)
        val speed = (height + 3*radius) / (7f + lane%4*1.35f) * (1 + .62*difficulty).toFloat()
        balls += Balloon(lane,center,y,radius,speed,random.nextFloat()*6.28f,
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

    fun tap(x: Float, y: Float): Kind? {
        if (screen != Screen.PLAY && screen != Screen.HOME || finish > 0) return null
        if (bonus>0) return if (popTreat(x,y)) Kind.BASIC else null
        bird?.let {
            val friendly = it.kind.side==Side.FRIEND
            val inBody = hypot(it.x-x,it.y-y) <= it.r * (if (friendly) 1.2f else 1f)
            // Only the green plus extends the tap area. Keep the warning rim safe.
            if (inBody || friendly && hypot(it.markX(width)-x,it.markY-y)<=it.markRadius*1.15f) {
                catchBird(it)
                return it.kind
            }
        }
        val hit = balls.filter { it.distance(x,y) <= it.r * (if (it.kind == Kind.BOMB) .97f else 1.19f) }
                .minByOrNull { it.distance(x,y) } ?: return null
        lastPopX = hit.x
        lastPopY = hit.y
        delay = if (screen == Screen.HOME) .8f else min(delay,.2f)
        if (hit.kind == Kind.BOMB) {
            bombs++
            balls.remove(hit)
            bursts.clear()
            val message = if (score>0) "星星清零  −$score" else "小心炸弹！"
            bursts += Burst(hit,message,lostStars=score)
            score = 0
            return Kind.BOMB
        }
        val targets = mutableListOf(hit)
        if (hit.kind == Kind.RAINBOW) targets += balls.filter {
            it !== hit && it.kind != Kind.BOMB && it.distance(hit.x,hit.y) < spacing*2
        }.sortedBy { it.distance(hit.x,hit.y) }.take(3)
        for (b in targets) {
            balls.remove(b)
            bursts += Burst(b)
            if (screen == Screen.PLAY) score = min(goal,score+b.kind.stars)
        }
        if (score == goal) complete(true)
        return hit.kind
    }

    private fun catchBird(b: Balloon) {
        bird = null
        badWindup = 0f
        birdClock = 4f + random.nextFloat()*2
        val previousScore = score
        val message = when (b.kind) {
            Kind.BAD -> {
                val lost = min(5L, score)
                score -= lost
                if (lost == 0L) "小心坏坏鸟！" else "星星 −$lost"
            }
            Kind.CLOCK -> { extra += 3; "时间 +3 秒" }
            Kind.BURST -> {
                val visible = balls.filter { it.y+it.r >= 0 && it.y-it.r <= height }
                visible.forEach { bursts += Burst(it,collateral=true) }
                balls.removeAll(visible.toSet())
                delay = 0f
                "气球震破  不加星"
            }
            Kind.LUCK -> {
                birds++
                originX = b.x
                originY = b.y
                bonus = 5f
                ripple = 0f
                bursts.clear()
                scatter()
                "时停 5 秒"
            }
            Kind.FLASH -> {
                birds++
                instant = true
                complete(true)
                "闪电通关！"
            }
            Kind.BIRD -> {
                birds++
                val gained = min(goal - score, b.kind.stars.toLong())
                score += gained
                if (score == goal) complete(true)
                "星星 +$gained"
            }
            else -> error("Unexpected bird ${b.kind}")
        }
        bursts += Burst(b,message,lostStars=max(0L,previousScore-score))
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

    // Lock an interception point before showing the warning. Never steer mid-dive.
    private fun aimBad(b: Balloon) {
        val pad = b.r * 1.2f
        val top = 82f + pad
        val warning = .65f
        var best = Float.MAX_VALUE
        badAimX = lastPopX.coerceIn(pad,width-pad)
        badAimY = lastPopY.coerceIn(top,height-pad)
        if (hypot(b.x-badAimX,b.y-badAimY) < b.r*1.3f) {
            badAimX = if (b.x < width/2) width-pad else pad
        }
        for (ball in balls) {
            if (ball.kind == Kind.BOMB || ball.y > height + ball.r) continue
            val x = ball.x.coerceIn(pad,width-pad)
            // Allow for the balloon rising during the warning and the flight.
            val y = ball.y - ball.speed * (warning + hypot(x-b.x,ball.y-b.y)/b.speed*.7f)
            if (y < 100f) continue
            val target = y.coerceIn(top,height-pad)
            val distance = hypot(b.x-x,b.y-target)
            val priority = when (ball.kind) {
                Kind.STAR, Kind.RAINBOW -> 130f
                Kind.HEART -> 75f
                else -> 0f
            }
            val cost = hypot(lastPopX-x,lastPopY-target)+distance*.35f-priority
            if (cost < best && distance > b.r*1.3f) {
                best = cost
                badAimX = x
                badAimY = target
            }
        }
        badWindup = warning
        turn = .55f
    }

    private fun blockBalloons(b: Balloon, dt: Float) {
        val flightTime = dt - badWindup
        badWindup = max(0f,-flightTime)
        if (flightTime <= 0f) return
        val dx = badAimX-b.x
        val dy = badAimY-b.y
        val step = min(1f,flightTime*b.speed/max(.001f,hypot(dx,dy)))
        b.x += step*dx
        b.y += step*dy
        if (step == 1f) {
            turn -= flightTime
            if (turn <= 0f) aimBad(b)
        }
    }

    private fun fly(dt: Float) {
        birdClock -= dt
        if (birdClock <= 0) {
            if (bird != null) {
                bird=null
                badWindup=0f
                birdClock=4+random.nextFloat()*2
                return
            }
            if (deck.isEmpty()) {
                // One draw per round, never per deck refill. Level 6 gets its debut below.
                deck += cards.filter { it.unlock <= level && it.kind != Kind.FLASH }.map { it.kind }
                if (first && level > 6L && random.nextInt(5) == 0) deck += Kind.FLASH
                if(level>=2) deck += Kind.CLOCK
                deck.shuffle(random)
                if (first) cards.firstOrNull { it.unlock == level }?.let { debut ->
                    deck.remove(debut.kind)
                    deck.add(0, debut.kind)
                }
            }
            first=false
            val k=deck.removeAt(0)
            val r=when(k) { Kind.BAD -> min(width*.19f,84f); Kind.FLASH -> 24f; else -> 30f }
            val next=Balloon(-1,width/2,height*.42f,r,flightSpeed(k),0f,1,k,true)
            bird=next
            birdClock=when(k) { Kind.LUCK -> 3.5f; Kind.FLASH -> 4f; Kind.BAD -> 8f; else -> 6f }
            turn=0f
            if (k==Kind.BAD) {
                next.x = width * (if (lastPopX < width/2) .75f else .25f)
                aimBad(next)
                return
            }
            if (k==Kind.FLASH) { turn=1f; blink=.15f; return }
        }
        val b=bird ?: return
        if (b.kind==Kind.BAD) return blockBalloons(b,dt)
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
            Kind.BAD -> 169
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
        bursts.removeAll { it.age += dt; it.age >= it.duration }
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


