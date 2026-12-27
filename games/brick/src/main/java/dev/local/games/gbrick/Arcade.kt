package dev.local.games.gbrick

import kotlin.math.*
import dev.local.gameapi.Checkpoint
import dev.local.gameapi.finite
import dev.local.gameapi.intIn

internal enum class Stage { READY, RUNNING, PAUSED, WON, LOST }
internal enum class Gift { WIDE, LIFE, FIRE, SHIELD }
internal class Drop(val gift: Gift, val x: Float, var y: Float)
internal class Tile(val x: Float, val y: Float, val color: Int, var hits: Int, val gift: Gift?,
                    val star: Boolean = false, val burst: Boolean = false, val crown: Boolean = false)

internal class Arcade(val level: Int, private val classic: Boolean = false) {
    companion object {
        const val LAST = 20
        const val FLOOR = 566f
        const val R = 6f

        fun restore(saved: String?, unlocked: Int): Arcade? =
            readRound(saved, unlocked, 2) ?: readRound(saved, unlocked, 1)

        private fun readRound(saved: String?, unlocked: Int, version: Int) = Checkpoint.decode(saved, "brick/$version") {
            val game = Arcade(intIn(1..unlocked), version == 1 || readBoolean())
            game.stage = if (readBoolean()) Stage.READY else Stage.PAUSED
            game.lives = intIn(1..5)
            game.score = intIn(0..Int.MAX_VALUE)
            game.fire = finite().also { require(it in 0f..6f) }
            game.wide = finite().also { require(it in 0f..12f) }
            game.move(finite())
            game.x = finite()
            game.y = finite()
            game.vx = finite()
            game.vy = finite()
            require(intIn(1..72) == game.tiles.size)
            for (tile in game.tiles) tile.hits = intIn(0..tile.hits)
            game.tiles.removeAll { it.hits == 0 }
            require(game.tiles.isNotEmpty())
            repeat(intIn(0..72)) { game.drops += Drop(Gift.valueOf(readUTF()), finite(), finite()) }
            if (version == 2) {
                game.shield = readBoolean()
                game.misses = intIn(0..72)
                game.combo = intIn(0..216)
                game.peak = intIn(game.combo..216)
                game.emptyReturns = intIn(0..2)
            }
            require(game.remaining > 0)
            game
        }
    }
    init { require(level in 1..LAST) }

    val recipe = levels[level-1]
    val goal = if (classic) Goal.CLEAR else recipe.goal
    val title = if (classic) "经典续局" else recipe.name
    var shield = false
    var misses = 0
        private set
    var combo = 0
        private set
    var peak = 0
        private set
    private var emptyReturns = 0
    val stars get() = if (stage != Stage.WON) 0 else 1 + (if (misses == 0) 1 else 0) + (if (peak >= 3) 1 else 0)
    var stage = Stage.READY
    var lives = 3
    var score = 0
    var paddle = 180f
    var x = 180f
    var y = FLOOR - R
    var vx = 0f
    var vy = 0f
    var fire = 0f
    var wide = 0f
    val half get() = if (wide > 0) 66f else 43f
    val speed = 270f + level * 6f
    val tiles = if (classic) classicBoard() else recipe.build()
    val drops = mutableListOf<Drop>()
    var hit: (Tile) -> Unit = {}
    var rebound: (Boolean) -> Unit = {}
    var wall: () -> Unit = {}
    var caught: () -> Unit = {}

    // brick/1 stores hits by position, so it needs the exact old slot order and gifts.
    private fun classicBoard(): MutableList<Tile> {
        val tiles = mutableListOf<Tile>()
        val rows = 5 + (level - 1) / 4
        for (row in 0 until rows) for (col in 0..7) {
            val edge = min(col, 7-col)
            if (when ((level - 1) % 4) {
                0 -> row == 0 && edge == 0
                1 -> (row + edge) % 4 == 0
                2 -> row < 3 - edge || row > rows - 1 - edge
                else -> edge == row % 4
            }) continue
            val code = row * 8 + col + 3 * level
            val gift = if (code % 7 == 0) Gift.values()[(code/7) % 3] else null
            val hits = if (gift == null && code % 10 <= level / 4) 2 else 1
            tiles += Tile(22f + col*40, 126f + row*23, (row+level-1)%5, hits, gift)
        }
        return tiles
    }

    // Preserve original slot order even when individual bricks have been removed.
    private val layout = tiles.toList()

    private fun countTargets() = when (goal) {
        Goal.STAR -> tiles.count { it.star }
        Goal.SHELL -> tiles.count { it.hits > 1 }
        Goal.CROWN -> tiles.count { it.crown }
        else -> tiles.size
    }

    val target = if (goal == Goal.HARVEST) (layout.size * 7 + 9) / 10 else countTargets()
    val remaining get() = if (goal == Goal.HARVEST) max(0, target - (layout.size - tiles.size)) else countTargets()
    val progress get() = "${goal.title}  ${target - remaining}/$target"

    fun checkpoint(): String? {
        if (stage == Stage.WON || stage == Stage.LOST) return null
        return Checkpoint.encode("brick/2") {
            writeInt(level)
            writeBoolean(classic)
            writeBoolean(stage == Stage.READY)
            writeInt(lives)
            writeInt(score)
            writeFloat(fire)
            writeFloat(wide)
            writeFloat(paddle)
            writeFloat(x)
            writeFloat(y)
            writeFloat(vx)
            writeFloat(vy)
            writeInt(layout.size)
            layout.forEach { writeInt(if (it in tiles) it.hits else 0) }
            writeInt(drops.size)
            drops.forEach { writeUTF(it.gift.name); writeFloat(it.x); writeFloat(it.y) }
            writeBoolean(shield)
            writeInt(misses)
            writeInt(combo)
            writeInt(peak)
            writeInt(emptyReturns)
        }
    }

    fun move(to: Float) {
        paddle = to.coerceIn(16 + half,344 - half)
        if (stage == Stage.READY) x = paddle
    }

    fun launch(right: Boolean = paddle <= 180) {
        if (stage != Stage.READY) return
        stage = Stage.RUNNING
        bounce(if (right) .43f else -.43f)
    }

    fun pause() {
        if (stage == Stage.RUNNING) stage = Stage.PAUSED
    }

    private fun bounce(offset: Float) {
        // Never allow a perfectly vertical loop against the last few bricks.
        val angle = offset.coerceIn(-1f,1f) * 1.09f
        val a = if (abs(angle) >= .13f) angle else if (vx < 0) -.13f else .13f
        vx = speed * sin(a)
        vy = -speed * cos(a)
    }

    fun advance(seconds: Float) {
        if (stage != Stage.RUNNING || seconds <= 0) return
        // Bound each displacement to half the radius even on a slow frame.
        val count = ceil(speed * seconds / (R / 2)).toInt()
        repeat(count) {
            step(seconds / count)
            if (stage != Stage.RUNNING) return
        }
    }

    private fun step(dt: Float) {
        fire = max(0f, fire-dt)
        wide = max(0f, wide-dt)
        for (i in drops.indices.reversed()) {
            val drop = drops[i]
            drop.y += dt * 144
            if (drop.y >= FLOOR-9 && abs(drop.x-paddle) <= half+8) {
                when (drop.gift) {
                    Gift.WIDE -> { wide = 12f; move(paddle) }
                    Gift.LIFE -> lives = min(lives+1,5)
                    Gift.FIRE -> fire = 6f
                    Gift.SHIELD -> shield = true
                }
                score += 50
                caught()
                drops.removeAt(i)
            } else if (drop.y > FLOOR+10) drops.removeAt(i)
        }

        val prevY = y
        x += vx * dt
        y += vy * dt
        if (x < 16+R || x > 344-R) {
            x = x.coerceIn(16+R,344-R)
            vx = -vx
            wall()
        }
        if (y < 112+R) { y = 112+R; vy = abs(vy); wall() }
        if (vy > 0 && prevY <= FLOOR-R && y >= FLOOR-R) {
            val onPaddle = abs(x-paddle) <= half+R
            if (onPaddle || shield) {
                rebound(!onPaddle)
                if (!onPaddle) shield = false
                y = FLOOR-R
                if (combo == 0) emptyReturns++ else emptyReturns = 0
                combo = 0
                // After three empty returns, help the player reach a stray target.
                if (emptyReturns == 3) {
                    emptyReturns = 0
                    val aim = tiles.firstOrNull { when (goal) {
                        Goal.STAR -> it.star
                        Goal.CROWN -> it.crown
                        Goal.SHELL -> it.hits > 1
                        else -> true
                    } } ?: tiles.first()
                    val dx = aim.x + 18 - x
                    val dy = aim.y + 9 - y
                    val factor = speed / hypot(dx, dy)
                    vx = dx * factor
                    vy = dy * factor
                } else bounce(if (onPaddle) (x-paddle)/half else if (x < 180) .45f else -.45f)
            }
        }
        if (y > FLOOR+30) {
            misses++
            combo = 0
            emptyReturns = 0
            lives--
            stage = if (lives == 0) Stage.LOST else Stage.READY
            wide = 0f
            fire = 0f
            drops.clear()
            move(180f)
            y = FLOOR-R
            return
        }

        // Circle vs. rounded brick bounds. Resolve the normal at corners too.
        for (i in tiles.indices.reversed()) {
            val tile = tiles[i]
            val dx = x - x.coerceIn(tile.x, tile.x+36)
            val dy = y - y.coerceIn(tile.y, tile.y+18)
            val distance = dx*dx + dy*dy
            if (distance > R*R) continue
            if (fire <= 0f) {
                if (distance == 0f) continue
                val dot = vx*dx + vy*dy
                if (dot >= 0f) continue
                vx -= 2*dot*dx/distance
                vy -= 2*dot*dy/distance
                val push = R / sqrt(distance) - 1
                x += push*dx
                y += push*dy
                if (abs(vy) < speed*.25f) {
                    vy = if (vy < 0) -speed*.25f else speed*.25f
                    vx = sign(vx)*sqrt(speed*speed-vy*vy)
                }
            }
            strike(tile, fire > 0f)
            if (remaining == 0) stage = Stage.WON
            // A burst may remove several neighbours and invalidate the current index.
            return
        }
    }

    private fun strike(tile: Tile, pierce: Boolean) {
        if (tile !in tiles) return
        combo++
        peak = max(peak, combo)
        score += 10 + 5 * min(5, combo - 1)
        hit(tile)
        tile.hits--
        if (tile.hits > 0 && !pierce) return
        tiles.remove(tile)
        tile.gift?.let { drops += Drop(it, tile.x+18, tile.y+9) }
        if (tile.burst) {
            val neighbours = tiles.filter { abs(it.x-tile.x) <= 40 && abs(it.y-tile.y) <= 23 }
            neighbours.forEach { strike(it, false) }
        }
    }
}
