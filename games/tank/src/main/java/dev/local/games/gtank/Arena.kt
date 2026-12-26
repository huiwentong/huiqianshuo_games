package dev.local.games.gtank

import kotlin.math.abs

internal const val W = 19
internal const val H = 13
internal const val CELLS = W * H
internal enum class Mode(val title: String, val rule: String) {
    TEAM("合作闯关", "守住南方基地，清空三波敌军"),
    DUEL("双人对战", "两人对决，先攻破对方基地获胜"),
    CHAOS("大乱斗", "攻破敌方基地，提防上下两路的紫色军团")
}

internal data class Field(val name: String, val tip: String, val tiles: String) {
    companion object {
        fun parse(text: String) = text.trim().replace("\r", "").split("\n\n").map { block ->
            val rows = block.lines()
            val (name, tip) = rows.first().split('|')
            require(rows.size == H + 1 && rows.drop(1).all { it.length == W && it.all { c -> c in ".b#~" } })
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
    val moves = IntArray(2)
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
            val dx = x - (t.pos % W + .5f)
            val dy = y - (t.pos / W + .5f)
            val squared = dx*dx + dy*dy
            if (squared < distance) { best = i; distance = squared }
        }
        if (best < 0 || owners[best] >= 0) return
        owners[best] = pointer
        offsetX[best] = x - (tanks[best].pos % W + .5f)
        offsetY[best] = y - (tanks[best].pos / W + .5f)
        drag(pointer, x, y)
    }

    fun drag(pointer: Int, x: Float, y: Float) {
        val i = owners.indexOf(pointer)
        if (i < 0) return
        targetX[i] = x - offsetX[i]
        targetY[i] = y - offsetY[i]
    }

    // Recompute each tick even if Android sends no new MOVE events.
    fun update(tanks: List<Tank>): IntArray {
        for (i in 0..1) {
            val t = tanks[i]
            if (t.hp == 0) {
                if (owners[i] >= 0) lift(owners[i])
                moves[i] = 0
                continue
            }
            if (owners[i] < 0) {
                moves[i] = held[i].lastOrNull() ?: 0
                continue
            }
            val x = targetX[i] - (t.pos % W + .5f)
            val y = targetY[i] - (t.pos / W + .5f)
            moves[i] = when {
                maxOf(abs(x), abs(y)) <= .52f -> 0
                abs(x) > abs(y) -> if (x > 0) 1 else -1
                else -> if (y > 0) W else -W
            }
        }
        return moves
    }

    fun lift(pointer: Int) {
        val i = owners.indexOf(pointer)
        if (i >= 0) { owners[i] = -1; moves[i] = 0 }
    }
    fun clear() {
        owners.fill(-1)
        moves.fill(0)
        held.forEach { it.clear() }
    }
}

internal enum class Kind(val armor: Int, val step: Int, val reload: Int) {
    PLAYER(4, 4, 10), SCOUT(1, 5, 18), ASSAULT(2, 8, 14), HEAVY(4, 12, 16), BOSS(8, 10, 8)
}

internal class Tank(val team: Int, val home: Int, var dir: Int, val kind: Kind = Kind.PLAYER) {
    var pos = home
    var hp = kind.armor
    var recovery = 0
    var shield = 0
    var cooldown = 0
    var wait = 0
}
internal class Base(val team: Int, val pos: Int, var hp: Int)
internal data class Burst(val pos: Int, val start: Int, val large: Boolean)
internal data class Shot(val team: Int, var pos: Int, val dir: Int)

// One tick is 50 ms. A stopped tank keeps its last heading.
internal class Arena(val mode: Mode, val level: Int, field: Field) {
    val tiles = field.tiles.toCharArray()
    val team = mode == Mode.TEAM
    val bases = if (team) listOf(Base(0, 11*W+9, 10))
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
    val victory get() = team && wave == 3 && tanks.size == 2 && bases[0].hp > 0

    private fun free(p: Int) = p >= 0 && tiles[p] == '.' &&
        bases.none { it.pos == p } && tanks.none { it.hp > 0 && it.pos == p }

    private fun distance(a: Int, b: Int) = abs(a%W-b%W) + abs(a/W-b/W)
    private fun nearby(p: Int) = if (free(p)) p else (0 until CELLS).filter { free(it) }.minBy { distance(it,p) }

    private fun spawn() {
        if (team && tanks.size == 2 && wave < 3 && waveDelay-- <= 0) {
            wave++
            val amount = 2 + level / 3
            repeat(amount) { n ->
                val kind = when {
                    level == 9 && wave == 3 && n == amount-1 -> Kind.BOSS
                    level >= 3 && (wave+n)%3 == 0 -> Kind.HEAVY
                    (n+wave)%2 == 0 -> Kind.SCOUT
                    else -> Kind.ASSAULT
                }
                val gate = W + listOf(2,9,16)[(n+wave-1)%3]
                tanks.add(Tank(2, nearby(gate), W, kind))
            }
            waveDelay = 59
        }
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
        if (aim != 0) { t.dir = aim; return 0 }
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

    private fun recordHit(pos: Int, large: Boolean = false) {
        hits++
        bursts.add(Burst(pos, ticks, large))
    }

    private fun impact(s: Shot): Boolean {
        if (s.pos < 0 || tiles[s.pos] == '#') return true
        if (tiles[s.pos] == 'b') { tiles[s.pos] = '.'; recordHit(s.pos); return true }
        bases.firstOrNull { it.pos == s.pos && it.team != s.team }?.let {
            it.hp = (it.hp-1).coerceAtLeast(0); recordHit(s.pos, it.hp == 0); return true
        }
        val t = tanks.firstOrNull { it.hp > 0 && it.team != s.team && it.pos == s.pos } ?: return false
        if (t.shield == 0) {
            recordHit(s.pos, t.hp == 1)
            if (--t.hp == 0) {
                destroyed++
                if (t.team == 2) kills++ else t.recovery = 60
            }
        }
        return true
    }

    fun tick(input: IntArray) {
        if (result != null) return
        ticks++
        bursts.removeAll { ticks - it.start >= 6 }
        spawn()
        tanks.forEachIndexed { i, t ->
            if (t.hp == 0) {
                if (--t.recovery <= 0) {
                    t.pos = nearby(t.home); t.hp = 4; t.shield = 40
                    t.wait = 0; t.cooldown = 0
                }
                return@forEachIndexed
            }
            if (t.shield > 0) t.shield--
            val d = if (i < 2) input[i] else if (t.wait <= 0) steer(t) else 0
            if (d != 0) {
                t.dir = d
                if (t.wait <= 0) {
                    val q = neighbor(t.pos,d)
                    if (free(q)) t.pos = q
                    t.wait = t.kind.step
                }
            }
            t.wait--
            if (t.cooldown-- <= 0) {
                if (i < 2) volleys++
                shots.add(Shot(t.team,t.pos,t.dir))
                t.cooldown = t.kind.reload-1
            }
        }
        shots.removeAll { s ->
            if (impact(s)) true else if (ticks%2 == 1) {
                s.pos = neighbor(s.pos,s.dir)
                impact(s)
            } else false
        }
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
