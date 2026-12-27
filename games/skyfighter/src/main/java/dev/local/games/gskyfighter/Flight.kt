package dev.local.games.gskyfighter

import kotlin.math.*
import kotlin.random.Random

private const val FIRE_INTERVAL = 20
private const val MAX_DPS = 100f
private fun cappedDamage(base: Float, lanes: Int) = min(base, MAX_DPS * FIRE_INTERVAL / (60 * lanes))

internal enum class Kind(val health: Int, val points: Int, val radius: Float) {
    SCOUT(50, 1, 12f), HUNTER(100, 2, 14f), ROCK(Int.MAX_VALUE, 0, 18f),
    CARRIER(500, 10, 37f), CRUISER(700, 20, 37f), FLAGSHIP(1000, 30, 42f);
    val boss get() = points >= 10
}
internal enum class Pack(val label: String, val skill: String) {
    WIDE("弹道", "环射"), POWER("伤害", "清场"), BEAM("激光", "护盾")
}
internal enum class Trick(val label: String) { DODGE("闪避"), BLINK("跃迁"), PARRY("弹反") }

internal enum class Cue(val gain: Float) { SHOT(.18f), HIT(.65f), BURST(.62f) }

internal enum class Upgrade(val label: String) { ARMOR("装甲"), POWER("火力"), ENGINE("引擎") }

internal data class Pilot(var balance: Int = 0, var armor: Int = 0, var power: Int = 0,
                          var record: Int = 0, var stage: Int = 0, var engine: Int = 0) {
    val maxSpeed get() = 360 + 10 * engine
    val maxHp get() = 500 + armor * 20
    val factor get() = 1f + power * .02f
    fun buy(part: Upgrade) {
        if (balance <= 0 || (part == Upgrade.POWER && factor * 30 >= 100)) return
        balance--
        when (part) {
            Upgrade.ARMOR -> armor++
            Upgrade.POWER -> power++
            Upgrade.ENGINE -> engine++
        }
    }
}

internal open class Point(var x: Float, var y: Float) {
    fun distance(a: Float, b: Float) = hypot(a - x, b - y)
}
internal class Shot(x: Float, y: Float, var dx: Float, var dy: Float, val damage: Float,
                    var friendly: Boolean) : Point(x, y)
internal class Drop(x: Float, y: Float, val pack: Pack) : Point(x, y)
internal class Flash(x: Float, y: Float, val friendly: Boolean, var life: Int = 22) : Point(x, y)
internal open class Enemy(val kind: Kind, x: Float, y: Float, val trigger: Float = 0f,
                          val parent: Enemy? = null, val slot: Int = 0) : Point(x, y) {
    var hp = kind.health.toFloat()
    var age = 0
    var refill = 0
    var contactDelay = 0
    var hit = 0
    var tracking = false
    open val lanes = 1
}
internal open class Cruiser(y: Float, kind: Kind = Kind.CRUISER) : Enemy(kind, 180f, y)
internal class Flagship(y: Float) : Cruiser(y, Kind.FLAGSHIP) {
    override val lanes = 3
}

// A short history of movement, independent of the save and the simulation RNG.
internal class JetWake {
    companion object { const val LENGTH = 30 }
    private val dx = FloatArray(LENGTH)
    private val dy = FloatArray(LENGTH)
    private var head = 0
    var size = 0
        private set

    fun clear() { size = 0 }

    fun record(vx: Float, vy: Float) {
        head = (head + LENGTH - 1) % LENGTH
        // Limit deflection so rapid dives and upgraded engines cannot reverse the plumes.
        dx[head] = (-vx * .42f).coerceIn(-3f, 3f)
        dy[head] = 1.9f - (vy * .16f).coerceIn(-1.1f, 1.1f)
        size = min(size + 1, LENGTH)
    }

    fun drift(age: Int) = dx[(head + age) % LENGTH]
    fun fall(age: Int) = dy[(head + age) % LENGTH]
}

// Coordinates are logical pixels. All timers advance only on simulation ticks (60 Hz).
internal class Flight(val pilot: Pilot, val height: Float, val level: Int = 1, val carried: Int = 0,
                      rng: Random = Random.Default, var pixelScale: Float = 1f,
                      val seed: Int = rng.nextInt()) {
    var onCue: (Cue) -> Unit = {}
    val plane = Point(180f, height - 106)
    val wake = JetWake()
    val enemies = mutableListOf<Enemy>()
    val shots = mutableListOf<Shot>()
    val drops = mutableListOf<Drop>()
    val flashes = mutableListOf<Flash>()
    val buffs = mutableListOf<Pair<Pack, Int>>()
    var hp = pilot.maxHp.toFloat()
    var score = carried
    var tick = 0
    var immune = 0
    var parry = 0
    var hurt = 0
    var skill: Pack? = null
    var message = ""
    var until = 0
    var speed = 0f
        private set
    private var accelerationTicks = 0
    private var atTarget = 0
    private var target: Point? = null
    private val growth = 1f + .025f * (level - 1)
    val bossRound = level % 4 == 0
    val boss = if (!bossRound) null else when (Random(seed).nextInt(3)) {
        0 -> Enemy(Kind.CARRIER, 180f, height / 4)
        1 -> Cruiser(height / 4)
        else -> Flagship(height / 4)
    }
    val won get() = hp > 0 && (boss?.let { it.hp <= 0 } ?: (tick >= 1800))
    val done get() = hp <= 0 || won
    val columns get() = min(4, 1 + buffs.count { it.first == Pack.WIDE })
    val laser get() = buffs.any { it.first == Pack.BEAM }
    // Row-major tile index across the basic and combined 2x2 upgrade sheets.
    val planeTile: Int get() {
        val wide = columns > 1
        val power = buffs.any { it.first == Pack.POWER }
        return when {
            laser -> if (wide && power) 7 else if (power) 6 else if (wide) 5 else 3
            wide && power -> 4
            power -> 2
            wide -> 1
            else -> 0
        }
    }
    val damage get() = cappedDamage(10f * pilot.factor * 2f.pow(buffs.count { it.first == Pack.POWER }), columns)
    init {
        pilot.stage = max(pilot.stage, level)
        boss?.let {
            enemies.add(it)
            repeat(if (it.kind == Kind.CARRIER) 5 else 3) { slot -> escort(it, slot) }
        }
    }

    fun steer(x: Float, y: Float) {
        target = Point(x.coerceIn(17f, 343f), y.coerceIn(76f, height - 67))
    }
    fun release() {
        target = null
        speed = 0f
        accelerationTicks = 0
        atTarget = 0
    }

    private fun move() {
        val t = target ?: return
        val d = plane.distance(t.x, t.y)
        if (d == 0f) {
            // Preserve momentum between sparse touch samples, but stop on a held point.
            if (++atTarget >= 5) release()
            return
        }
        atTarget = 0
        accelerationTicks = min(42, accelerationTicks + 1)
        val remaining = 1f - accelerationTicks / 42f
        speed = pilot.maxSpeed * (1f - remaining * remaining * remaining)
        if (d <= speed / 60) {
            plane.x = t.x
            plane.y = t.y
        } else {
            plane.x += (t.x - plane.x) * speed / (60 * d)
            plane.y += (t.y - plane.y) * speed / (60 * d)
        }
    }

    fun announce(text: String) { message = text; until = tick + 55 }
    fun trick(type: Trick) {
        when (type) {
            Trick.DODGE -> immune = max(immune, 60)
            Trick.PARRY -> parry = 60
            Trick.BLINK -> {
                fun clearance(x: Float, y: Float): Float {
                    var gap = Float.MAX_VALUE
                    for (e in enemies) gap = min(gap, e.distance(x,y) - e.kind.radius - 10)
                    for (s in shots) if (!s.friendly) gap = min(gap, s.distance(x,y) - 13)
                    return gap
                }
                if (clearance(plane.x, plane.y) * pixelScale > 50) return
                for (radius in 40..height.toInt() step 20) {
                    for (i in 0..23) {
                        val a = i * PI.toFloat() / 12
                        val x = plane.x + radius * cos(a)
                        val y = plane.y + radius * sin(a)
                        if (x in 17f..343f && y in 76f..height-67 && clearance(x,y) * pixelScale > 50) {
                            flashes.add(Flash(plane.x, plane.y, true))
                            plane.x = x
                            plane.y = y
                            wake.clear()
                            release()
                            announce(type.label)
                            return
                        }
                    }
                }
                return
            }
        }
        announce(type.label)
    }

    private fun award(value: Int) {
        score += value
        pilot.balance += value
        pilot.record = max(pilot.record, score)
    }
    fun collect(pack: Pack) {
        award(1)
        buffs.add(pack to tick + 600)
        skill = pack
        announce(pack.label + "强化 · 双击" + pack.skill)
    }
    fun ultimate() {
        val p = skill ?: return announce("先拾取补充包")
        skill = null
        when (p) {
            Pack.WIDE -> repeat(48) {
                val a = it * PI.toFloat() / 24
                shots.add(Shot(plane.x, plane.y, 7*cos(a), 7*sin(a), 50f, true))
            }
            Pack.POWER -> enemies.filter { !it.kind.boss && it.kind != Kind.ROCK }.forEach { it.hp = 0f }
            Pack.BEAM -> immune = 300
        }
        announce(p.skill)
    }

    private fun escort(b: Enemy, slot: Int) {
        val kind = if (b.kind == Kind.CARRIER) Kind.SCOUT else Kind.HUNTER
        enemies.add(Enemy(kind, b.x, b.y, height / 4, b, slot))
    }
    private fun formation(b: Enemy) {
        val carrier = b.kind == Kind.CARRIER
        val count = if (carrier) 5 else 3
        val missing = (0 until count).firstOrNull { i -> enemies.none { it.parent === b && it.slot == i && it.hp > 0 } }
        if (missing == null) b.refill = 0
        else if (++b.refill >= (if (carrier) 60 else 180)) {
            escort(b, missing)
            b.refill = 0
        }
    }

    private fun spawn() {
        // The same seed and tick reproduce future waves after a checkpoint.
        if (tick % 99 != 1 && tick % 330 != 90) {
            if (boss != null) formation(boss)
            return
        }
        val rng = Random(seed xor tick)
        if (boss != null) formation(boss)
        else if (tick % 99 == 1) {
            val kind = when (rng.nextInt(10)) {
                0,1 -> Kind.ROCK
                2,3 -> Kind.HUNTER
                else -> Kind.SCOUT
            }
            enemies.add(Enemy(kind, rng.nextInt(25,336).toFloat(), -20f, height * (.2f + rng.nextFloat() * 2/15)))
        }
        if (tick % 330 == 90) drops.add(Drop(rng.nextInt(40,321).toFloat(), -10f, Pack.entries.random(rng)))
    }

    private fun advance(e: Enemy) {
        e.age++
        if (e.contactDelay > 0) e.contactDelay--
        if (e.hit > 0) e.hit--
        val b = e.parent
        when {
            e.kind.boss -> e.y = height / 4 + 9 * sin(tick / 45f)
            e.kind == Kind.ROCK -> { e.y += 1.35f; return }
            b != null && (e.kind == Kind.SCOUT || e.age < 75) -> {
                val a = e.slot * (if (e.kind == Kind.SCOUT) 1.25664f else 2.0944f) + tick / 110f
                e.x = b.x + 93 * cos(a)
                e.y = b.y + 58 * sin(a)
            }
            e.kind == Kind.HUNTER && (e.tracking || e.y >= e.trigger || b != null) -> {
                e.tracking = true
                val angle = e.age / 67f + e.slot * 2f
                val dx = (plane.x + 93*cos(angle)).coerceIn(16f,344f) - e.x
                val dy = (plane.y + 93*sin(angle)).coerceIn(72f,height-58) - e.y
                val k = min(1f, 1.85f * growth / hypot(dx,dy).coerceAtLeast(.01f))
                e.x += dx*k
                e.y += dy*k
            }
            else -> e.y += 1.4f * growth
        }
        if (e.kind == Kind.CARRIER || e.age % FIRE_INTERVAL != 0 || e.y < 48 || (e.kind == Kind.HUNTER && !e.tracking)) return
        val a = if (e.tracking) atan2(plane.y-e.y, plane.x-e.x) else PI.toFloat()/2
        repeat(e.lanes) {
            shots.add(Shot(e.x + (it - e.lanes/2)*28, e.y, 3.3f*cos(a), 3.3f*sin(a), cappedDamage(10f * growth, e.lanes), false))
        }
    }

    private fun hurt(damage: Float) {
        hp = max(0f, hp - damage)
        if (hurt == 0) onCue(Cue.HIT)
        hurt = 9
    }
    private fun combat() {
        if (tick % FIRE_INTERVAL == 1) onCue(Cue.SHOT)
        if (tick % FIRE_INTERVAL == 1) repeat(columns) {
            shots.add(Shot(plane.x + (it - (columns-1)/2f)*10, plane.y-13, 0f, -8f, damage, true))
        }
        enemies.forEach { e ->
            if (e.hp <= 0) return@forEach
            advance(e)
            val rock = e.kind == Kind.ROCK
            if (!rock && laser && abs(e.x-plane.x) < e.kind.radius+3 && e.y < plane.y) {
                e.hp -= MAX_DPS/60
                e.hit = 2
            }
            if (e.hp > 0 && plane.distance(e.x,e.y) < 10+e.kind.radius && immune == 0) {
                if (rock) hurt(hp)
                else if (e.contactDelay == 0) {
                    e.contactDelay = 15
                    if (parry > 0) e.hp -= 30 else hurt(30f)
                }
            }
        }
        shots.removeAll { s ->
            s.x += s.dx
            s.y += s.dy
            if (s.friendly) {
                val hit = enemies.firstOrNull { it.hp > 0 && s.distance(it.x,it.y) <= it.kind.radius + 3 }
                if (hit != null) {
                    if (hit.kind != Kind.ROCK) {
                        hit.hp -= s.damage
                        hit.hit = 4
                    }
                    return@removeAll true
                }
            } else if (s.distance(plane.x,plane.y) <= 13) {
                if (parry > 0) {
                    s.dx = -s.dx
                    s.dy = -s.dy
                    s.friendly = true
                } else {
                    if (immune == 0) hurt(s.damage)
                    return@removeAll true
                }
            }
            s.x !in -10f..370f || s.y !in -10f..height+10
        }
        if (enemies.any { it.hp <= 0 }) onCue(Cue.BURST)
        enemies.removeAll {
            if (it.hp <= 0) {
                award(it.kind.points)
                flashes.add(Flash(it.x,it.y,false))
            }
            it.hp <= 0 || it.y > height+30
        }
    }

    fun step() {
        if (done) return
        tick++
        if (hurt > 0) hurt--
        flashes.removeAll { --it.life <= 0 }
        buffs.removeAll { it.second <= tick }
        val oldX = plane.x
        val oldY = plane.y
        move()
        wake.record(plane.x - oldX, plane.y - oldY)
        spawn()
        drops.removeAll {
            it.y += 1.65f
            val got = plane.distance(it.x,it.y) <= 28
            if (got) collect(it.pack)
            got || it.y > height+15
        }
        combat()
        if (immune > 0) immune--
        if (parry > 0) parry--
    }
}
