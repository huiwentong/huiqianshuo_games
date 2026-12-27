package dev.local.games.gtank

import kotlin.math.abs
import kotlin.math.hypot

internal const val W = 19
internal const val H = 13
internal const val CELLS = W * H
internal enum class Mode(val title: String, val rule: String) {
    TEAM("合作闯关", "守住南方基地，抵挡多波增援"),
    DUEL("双人对战", "两人对决，先攻破对方基地获胜"),
    CHAOS("大乱斗", "攻破敌方基地，提防上下两路的紫色军团")
}

internal data class Field(val name: String, val tip: String, val tiles: String) {
    companion object {
        fun parse(text: String) = text.trim().replace("\r", "").split("\n\n").map { block ->
            val rows = block.lines()
            val (name, tip) = rows.first().split('|')
            require(rows.size == H + 1 && rows.drop(1).all { it.length == W && it.all { c -> c in "b#~" || c in GROUND } })
            Field(name, tip, rows.drop(1).joinToString(""))
        }
    }
}

internal val directions = listOf(-W, 1, W, -1)
internal fun neighbor(p: Int, d: Int): Int {
    val q = p + d
    return if (q in 0 until CELLS && abs(q % W - p % W) <= 1) q else -1
}

internal class Controls {
    val owners = intArrayOf(-1, -1)
    private val held = Array(2) { linkedSetOf<Int>() }

    fun key(player: Int, direction: Int, down: Boolean) {
        if (down) held[player].add(direction) else held[player].remove(direction)
    }

    private val targetX = FloatArray(2)
    private val targetY = FloatArray(2)
    private val offsetX = FloatArray(2)
    private val offsetY = FloatArray(2)

    // All positions are in map cells. Bind the nearest live player only on down.
    fun press(tanks: List<Tank>, pointer: Int, x: Float, y: Float) {
        if (pointer in owners) return
        var best = -1
        var distance = .88f * .88f
        for (i in 0..1) {
            val t = tanks[i]
            if (t.hp == 0) continue
            val dx = x - t.x
            val dy = y - t.y
            val squared = dx*dx + dy*dy
            if (squared < distance) { best = i; distance = squared }
        }
        if (best < 0 || owners[best] >= 0) return
        owners[best] = pointer
        offsetX[best] = x - tanks[best].x
        offsetY[best] = y - tanks[best].y
        drag(pointer, x, y)
    }

    fun drag(pointer: Int, x: Float, y: Float) {
        val i = owners.indexOf(pointer)
        if (i < 0) return
        targetX[i] = x - offsetX[i]
        targetY[i] = y - offsetY[i]
    }

    fun aim(i: Int, t: Tank): Vector {
        if (owners[i] >= 0) return Vector(targetX[i]-t.x, targetY[i]-t.y)
        val keys = held[i]
        return Vector(axis(keys,1),axis(keys,W))
    }

    private fun axis(keys: Set<Int>, d: Int) =
        (if (d in keys) 1f else 0f) - (if (-d in keys) 1f else 0f)

    fun lift(pointer: Int) {
        val i = owners.indexOf(pointer)
        if (i >= 0) owners[i] = -1
    }
    fun clear() {
        owners.fill(-1)
        held.forEach { it.clear() }
    }
}

internal enum class Kind(val armor: Int, val step: Int, val reload: Int) {
    PLAYER(4, 4, 10), SCOUT(1, 5, 18), ASSAULT(2, 8, 14), HEAVY(4, 12, 16), BOSS(8, 10, 8)
}

internal const val STEP_MS = 5
internal const val STEPS = 50 / STEP_MS
private const val HALF = .42f
internal data class Vector(val x: Float, val y: Float) {
    val length get() = hypot(x,y)
}
internal fun heading(d: Int) = Vector((d % W).toFloat(),(d / W).toFloat())
private fun cell(x: Float,y: Float) = y.toInt()*W + x.toInt()

internal class Tank(val team: Int, val home: Int, dir: Int, val kind: Kind = Kind.PLAYER) {
    var x = home%W + .5f
    var y = home/W + .5f
    var pos: Int
        get() = cell(x,y)
        set(p) { x = p%W + .5f; y = p/W + .5f; waypoint = p }
    var facing = heading(dir)
    var waypoint = home
    var hp = kind.armor
    var recovery = 0
    var shield = 0
    var cooldown = 0
    var wait = 0
    var repair = 0
    var cover = 0
    var lastPickup: Boost? = null
    var pickedAt = 0
    val buffs = IntArray(Boost.entries.size)
    fun active(boost: Boost) = buffs[boost.ordinal] > 0
    val invulnerable get() = shield > 0 || active(Boost.SHIELD)
}
internal class Base(val team: Int, val pos: Int, var hp: Int)
internal data class Burst(val x: Float, val y: Float, val start: Int, val large: Boolean)
internal class Shot(val team: Int, var x: Float, var y: Float, val facing: Vector, val damage: Int = 1) {
    constructor(team: Int, pos: Int, dir: Int): this(team,pos%W+.5f,pos/W+.5f,heading(dir))
    val pos get() = cell(x,y)
}

// One tick is 50 ms. A stopped tank keeps its last heading.
internal class Arena(val mode: Mode, val level: Int, field: Field) {
    val tiles = field.tiles.toCharArray()
    val team = mode == Mode.TEAM
    val plan = Campaign(level)
    val supplies = createSupplies(tiles,level)
    var pickups = 0
    var sent = 0
        internal set
    internal var nextBatch = 0
    val batchSeconds get() = (nextBatch - ticks + 19) / TICKS_PER_SECOND
    val pendingBatch get() = if (team && wave>0 && !betweenWaves)
        minOf(2, plan.cap - (tanks.size-2), plan.size(wave) - sent).coerceAtLeast(0) else 0

    fun gate(offset: Int) = W + when ((sent+offset+wave-1)%3) { 0 -> 2; 1 -> 16; else -> 9 }
    internal var baseGuardUntil = 0
    val guardingBase get() = ticks < baseGuardUntil
    val betweenWaves get() = team && wave>0 && wave<plan.waves && sent==plan.size(wave) && tanks.size==2
    val bases = if (team) listOf(Base(0, 11*W+9, HQ_ARMOR))
        else listOf(Base(0, 6*W+1, 8), Base(1, 6*W+17, 8))
    val tanks = if (team) mutableListOf(Tank(0, 11*W+6, -W), Tank(0, 11*W+12, -W))
        else mutableListOf(Tank(0, 6*W+2, 1), Tank(1, 6*W+16, -1))
    val shots = mutableListOf<Shot>()
    val bursts = mutableListOf<Burst>()
    var ticks = 0
    var wave = 0
    var waveDelay = 0
    var result: String? = null
    var kills = 0
    var hits = 0
    var volleys = 0
    var destroyed = 0
    val victory get() = team && wave == plan.waves && sent == plan.size(wave) && tanks.size == 2 && bases[0].hp > 0

    private fun free(p: Int) = p >= 0 && tiles[p] in GROUND &&
        bases.none { it.pos == p } && tanks.none { it.hp > 0 && (overlaps(it,p%W+.5f,p/W+.5f) ||
            (it.team == 2 && it.waypoint == p)) }

    private fun distance(a: Int, b: Int) = abs(a%W-b%W) + abs(a/W-b/W)
    private fun nearby(p: Int) = if (free(p)) p else (0 until CELLS).filter { free(it) }.minBy { distance(it,p) }

    private fun reinforce() {
        if (betweenWaves) {
            if (waveDelay == 0) {
                val hq = bases.single()
                hq.hp = minOf(HQ_ARMOR, hq.hp + 4)
                waveDelay = 4 * TICKS_PER_SECOND
            }
            if (--waveDelay > 0) return
        }
        if (wave == 0 || betweenWaves) {
            wave++
            sent = 0
            nextBatch = ticks
        }
        if (ticks < nextBatch || sent == plan.size(wave)) return
        val count = pendingBatch
        if (count == 0) return
        repeat(count) {
            val kind = when {
                level == 9 && wave == plan.waves && sent == plan.size(wave)-1 -> Kind.BOSS
                level >= 3 && (wave+sent)%3 == 0 -> Kind.HEAVY
                (sent+wave)%2 == 0 -> Kind.SCOUT
                else -> Kind.ASSAULT
            }
            tanks.add(Tank(2,nearby(gate(0)),W,kind))
            sent++
        }
        nextBatch = ticks + 90
    }

    private fun spawn() {
        if (team) reinforce()
        if (mode == Mode.CHAOS && ticks % 160 == 0) {
            for (p in listOf(W+9, W*11+9)) {
                if (tanks.size < 8 && free(p)) tanks.add(Tank(2,p,if (p < W*6) W else -W,Kind.ASSAULT))
            }
        }
    }

    // Hold a clear firing lane. Otherwise search towards a hostile base or vehicle.
    private fun steer(t: Tank): Int {
        val targets = bases.map { it.pos } + tanks.take(2).filter { it.hp > 0 }.map { it.pos }
        val dirs = directions.drop(ticks%4) + directions.take(ticks%4)
        var nearest = Int.MAX_VALUE
        var aim = 0
        for (d in dirs) {
            var q = neighbor(t.pos,d)
            while (q >= 0 && tiles[q] !in "#b") {
                if (q in targets) {
                    if (distance(t.pos,q) < nearest) { nearest = distance(t.pos,q); aim = d }
                    break
                }
                q = neighbor(q,d)
            }
        }
        if (aim != 0) {
            t.facing = heading(aim)
            return 0
        }
        val first = IntArray(CELLS)
        val queue = ArrayDeque<Int>()
        queue.add(t.pos)
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            for (d in dirs) {
                val q = neighbor(p,d)
                if (q < 0 || q == t.pos || first[q] != 0 || tiles[q] in "#~") continue
                first[q] = if (p == t.pos) d else first[p]
                if (q in targets) return first[q]
                if (tanks.none { it.hp > 0 && it.pos == q }) queue.add(q)
            }
        }
        return 0
    }

    private fun overlaps(other: Tank,x: Float,y: Float) =
        abs(other.x-x) < 2*HALF && abs(other.y-y) < 2*HALF

    private fun clear(t: Tank,x: Float,y: Float): Boolean {
        if (x < HALF || y < HALF || x+HALF >= W || y+HALF >= H) return false
        for (row in (y-HALF).toInt()..(y+HALF).toInt()) {
            for (col in (x-HALF).toInt()..(x+HALF).toInt()) {
                val p = row*W+col
                if (tiles[p] !in GROUND || bases.any { it.pos==p }) return false
            }
        }
        return tanks.none { it !== t && it.hp > 0 && overlaps(it,x,y) }
    }

    // Short, independent axis sweeps let the tracks slide along a blocked edge.
    private fun move(t: Tank, delta: Vector) {
        val length = delta.length
        if (length < .001f) return
        val unit = Vector(delta.x/length,delta.y/length)
        t.facing = unit
        val ground = when (tiles[t.pos]) { 'm' -> .55f; 'a' -> 1.55f; else -> 1f }
        val boost = if (t.active(Boost.DASH)) 1.4f else 1f
        val step = minOf(length,ground*boost/(t.kind.step*STEPS))
        val x = t.x + unit.x*step
        val y = t.y + unit.y*step
        if (unit.x != 0f && clear(t,x,t.y)) t.x=x
        if (unit.y != 0f && clear(t,t.x,y)) t.y=y
    }

    private fun enemyMove(t: Tank, clock: Boolean) {
        val dx = t.waypoint%W+.5f-t.x
        val dy = t.waypoint/W+.5f-t.y
        if (abs(dx)+abs(dy) < .001f && clock && t.wait <= 0) {
            val d = steer(t)
            if (d != 0) {
                t.facing = heading(d)
                val q = neighbor(t.pos,d)
                if (free(q)) t.waypoint = q
                else t.wait = t.kind.step
            }
        }
        move(t,Vector(t.waypoint%W+.5f-t.x,t.waypoint/W+.5f-t.y))
    }

    private fun equipment(t: Tank) {
        for (i in t.buffs.indices) if (t.buffs[i]>0) t.buffs[i]--
        if (t.cover>0) t.cover--
        if (tiles[t.pos]=='r' && t.hp<t.kind.armor) {
            if (++t.repair >= TICKS_PER_SECOND) {
                t.hp++
                t.repair=0
            }
        } else t.repair=0
        if (tiles[t.pos]=='s') {
            val item = supplies.firstOrNull { it.pos==t.pos && ticks>=it.readyAt } ?: return
            item.collect(t,ticks)
            pickups++
        }
    }

    private fun fire(t: Tank) {
        val damage = if (t.active(Boost.POWER)) 2 else 1
        val d = t.facing
        shots.add(Shot(t.team,t.x,t.y,d,damage))
        if (t.active(Boost.SPREAD)) {
            // Rotate the two side shots by ±15 degrees about the true heading.
            for (sign in -1..1 step 2) {
                val sin = .258819f * sign
                val side = Vector(.965926f*d.x-sin*d.y, sin*d.x+.965926f*d.y)
                shots.add(Shot(t.team,t.x,t.y,side,damage))
            }
        }
        t.cooldown = if (t.active(Boost.RAPID)) 4 else t.kind.reload-1
    }

    private fun recordHit(s: Shot, large: Boolean = false) {
        hits++
        bursts.add(Burst(s.x,s.y,ticks,large))
    }

    private fun impact(s: Shot): Boolean {
        if (s.x < 0 || s.y < 0 || s.x >= W || s.y >= H || tiles[s.pos]=='#') return true
        if (tiles[s.pos]=='b') { tiles[s.pos]='.'; recordHit(s); return true }
        bases.firstOrNull { it.pos == s.pos && it.team != s.team }?.let {
            if (team && guardingBase) return true
            if (team) baseGuardUntil = ticks + TICKS_PER_SECOND
            it.hp = (it.hp-s.damage).coerceAtLeast(0)
            recordHit(s,it.hp==0)
            return true
        }
        val t = tanks.firstOrNull {
            it.hp > 0 && it.team != s.team && abs(it.x-s.x)<=.5f && abs(it.y-s.y)<=.5f
        } ?: return false
        if (t.invulnerable) return true
        if (t.kind==Kind.PLAYER && tiles[t.pos]=='g' && t.cover==0) {
            t.cover=4*TICKS_PER_SECOND
            bursts.add(Burst(s.x,s.y,ticks,false))
            return true
        }
        t.hp = (t.hp-s.damage).coerceAtLeast(0)
        recordHit(s,t.hp==0)
        if (t.hp == 0) {
            destroyed++
            if (t.team == 2) kills++ else {
                t.recovery = 60
                t.buffs.fill(0)
                t.lastPickup=null
                t.repair=0
                t.cover=0
            }
        }
        return true
    }

    // Keep the original 50 ms timers. Resolve movement and projectile hits every 5 ms.
    internal var phase = 0
    fun step(input: Controls) {
        if (result != null) return
        val clock = phase == 0
        phase = (phase+1)%STEPS
        if (clock) {
            ticks++
            bursts.removeAll { ticks-it.start >= 6 }
            spawn()
        }
        tanks.forEachIndexed { i,t ->
            if (t.hp == 0) {
                if (clock && --t.recovery <= 0) {
                    t.pos=nearby(t.home); t.hp=4; t.shield=40
                    t.wait=0; t.cooldown=0
                }
                return@forEachIndexed
            }
            if (clock && t.shield>0) t.shield--
            if (i<2) move(t,input.aim(i,t)) else enemyMove(t,clock)
            if (clock && i<2) equipment(t)
            if (clock && t.wait>0) t.wait--
            if (clock && t.cooldown-- <= 0) {
                if (i<2) volleys++
                fire(t)
            }
        }
        shots.removeAll { s ->
            if (impact(s)) true else {
                s.x += s.facing.x * (.5f / STEPS)
                s.y += s.facing.y * (.5f / STEPS)
                impact(s)
            }
        }
        for (i in 0..1) if (tanks[i].hp==0 && input.owners[i]>=0) input.lift(input.owners[i])
        tanks.removeAll { it.team == 2 && it.hp <= 0 }
        result = when {
            team && bases[0].hp == 0 -> "基地失守"
            victory -> if (level == 9) "十关全胜！" else "守卫成功！"
            !team && bases.all { it.hp == 0 } -> "双方基地同时被毁 · 平局"
            !team && bases[0].hp == 0 -> "橙方获胜"
            !team && bases[1].hp == 0 -> "蓝方获胜"
            else -> null
        }
    }
}
