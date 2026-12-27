package dev.local.games.gbrick

import kotlin.math.*
import dev.local.gameapi.Checkpoint

private fun checkLegacy() {
    // An old level 1 had 38 slots (six in row one, then four rows of eight).
    val old = Checkpoint.encode("brick/1") {
        writeInt(1)
        writeBoolean(false)
        writeInt(2)
        writeInt(250)
        listOf(1f, 5f, 180f, 150f, 380f, 0f, -276f).forEach { writeFloat(it) }
        writeInt(38)
        repeat(38) { writeInt(if (it < 5) 0 else 1) }
        writeInt(1)
        writeUTF("LIFE")
        writeFloat(124f)
        writeFloat(410f)
    }
    val round = checkNotNull(Arcade.restore(old, 1))
    check(round.goal == Goal.CLEAR && round.remaining == 33 && round.target == 38)
    check(round.stage == Stage.PAUSED && round.score == 250 && round.lives == 2)
    check(round.fire == 1f && round.wide == 5f && round.drops.single().gift == Gift.LIFE)
    val saved = checkNotNull(round.checkpoint())
    check(Arcade.restore(saved, 1)?.checkpoint() == saved)
}

private fun Arcade.shoot(tile: Tile) {
    stage = Stage.RUNNING
    x = tile.x+18
    y = tile.y+18+Arcade.R+1
    vx = 0f
    vy = -speed
    advance(.005f)
}

private fun checkGoals() {
    check(levels.size == Arcade.LAST)
    check(levels.groupingBy { it.goal }.eachCount().values.all { it == 4 })
    for (n in 1..Arcade.LAST) {
        val game = Arcade(n)
        check(game.target > 0 && game.remaining == game.target)
        check(game.tiles.all { it.x in 16f..308f && it.y in 112f..311f })
    }
    val harvest = Arcade(1)
    check(harvest.target == 28)
    repeat(28) {
        harvest.shoot(harvest.tiles.last { !it.burst })
        check(harvest.stage == if (it == 27) Stage.WON else Stage.RUNNING)
    }
    check(harvest.tiles.size == 12 && harvest.stars == 3)
    val star = Arcade(2)
    val count = star.remaining
    star.shoot(star.tiles.last { !it.star && !it.burst })
    check(star.remaining == count)
    star.tiles.filter { it.star }.forEach { star.shoot(it) }
    check(star.stage == Stage.WON && star.tiles.isNotEmpty())
    val shell = Arcade(3)
    val hard = shell.tiles.filter { it.hits == 2 }
    hard.forEach { shell.shoot(it) }
    check(shell.stage == Stage.WON && hard.all { it.hits == 1 && it in shell.tiles })
    val crown = Arcade(5)
    val royal = crown.tiles.first { it.crown }
    repeat(2) { crown.shoot(royal) }
    check(royal.hits == 1 && crown.remaining == 2)
    crown.shoot(royal)
    check(crown.remaining == 1)
    crown.fire = 1f
    crown.shoot(crown.tiles.first { it.crown })
    crown.advance(.02f) // Cross the chocolate layer just below the crown.
    check(crown.stage == Stage.WON && crown.vy < 0)
}

private fun Arcade.miss() {
    x = 32f
    y = Arcade.FLOOR-10f
    vx = 0f
    vy = speed
    advance(.2f)
}

private fun checkEffects() {
    val game = Arcade(1)
    game.launch(false)
    check(game.vx < 0)
    game.shoot(game.tiles.first { it.burst })
    check(game.combo == 9 && game.peak == 9 && game.score == 240)
    game.drops += Drop(Gift.SHIELD,game.paddle,Arcade.FLOOR-8)
    game.advance(.02f)
    check(game.shield)
    game.pause()
    val snapshot = checkNotNull(game.checkpoint())
    game.advance(8f)
    check(game.checkpoint() == snapshot)
    val resumed = checkNotNull(Arcade.restore(snapshot, 1))
    check(resumed.shield && resumed.peak == 9 && resumed.combo == 9)
    resumed.stage = Stage.RUNNING
    resumed.miss()
    check(!resumed.shield && resumed.vy < 0 && resumed.lives == 3 && resumed.combo == 0)
    resumed.miss()
    check(resumed.stage == Stage.READY && resumed.misses == 1 && resumed.peak == 9)
    check(Arcade.restore(resumed.checkpoint(), 1)?.misses == 1)
    resumed.stage = Stage.WON
    check(resumed.stars == 2)
    val low = Arcade(4)
    low.launch()
    low.miss()
    low.stage = Stage.WON
    check(low.stars == 1)
    val chain = Arcade(5)
    chain.shoot(chain.tiles.last { it.burst })
    check(chain.tiles.none { it.burst && it.y == 241f })
    check(chain.drops.size == 4)
    val timed = Arcade(6)
    timed.launch()
    timed.fire = .1f
    timed.wide = .2f
    timed.pause()
    timed.advance(10f)
    check(timed.fire == .1f && timed.wide == .2f)
    timed.stage = Stage.RUNNING
    timed.advance(.3f)
    check(timed.fire == 0f && timed.wide == 0f)
}

fun main() {
    checkLegacy()
    checkGoals()
    checkEffects()
    val layouts = mutableSetOf<String>()
    for (n in 1..Arcade.LAST) {
        val played = Arcade(n).apply {
            launch()
            advance(.21f)
            tiles.removeAt(0)
            tiles.last().hits = 1
            drops += Drop(Gift.LIFE, 62f, 450f)
            lives = 2
            score = 120
            wide = 7f
            fire = 1.5f
        }
        val encoded = checkNotNull(played.checkpoint())
        val paused = checkNotNull(Arcade.restore(encoded, n))
        check(paused.stage == Stage.PAUSED && paused.checkpoint() == encoded)
        check(Arcade.restore(encoded.dropLast(6), n) == null)
        check(Arcade.restore(encoded, n-1) == null)
        paused.stage = Stage.RUNNING
        paused.advance(.14f)
        played.advance(.14f)
        check(played.checkpoint() == paused.checkpoint())
        played.stage = Stage.WON
        check(played.checkpoint() == null)
        check(layouts.add(Arcade(n).tiles.joinToString { "${it.x}:${it.y}:${it.hits}" }))
        for (fps in listOf(30, 60, 120)) simulate(n, fps)
    }
    lostLives()
    println("PASS 20 levels at 30/60/120 fps, five goals, stars, combos, bursts, powerups, pause, lives and v1/v2 saves")
}

private fun simulate(n: Int, fps: Int) {
    val g = Arcade(n)
    check(g.tiles.isNotEmpty())
    g.launch(right = fps != 30)
    g.pause()
    val y = g.y
    g.advance(1f)
    check(g.y == y)
    g.stage = Stage.RUNNING
    g.drops.add(Drop(Gift.WIDE, g.paddle, Arcade.FLOOR-8))
    g.drops.add(Drop(Gift.LIFE, g.paddle, Arcade.FLOOR-8))
    g.drops.add(Drop(Gift.FIRE, g.paddle, Arcade.FLOOR-8))
    g.advance(.02f)
    check(g.wide > 0 && g.fire > 0 && g.lives == 4)
    g.fire = 0f
    // Deterministic paddle tracking with an oscillating aim.
    var frame = 0
    while (g.stage == Stage.RUNNING && frame < fps*300) {
        g.move(g.x+sin(frame*(9f/fps))*21)
        g.advance(1f/fps)
        check(abs(hypot(g.vx,g.vy)-g.speed)<.05f)
        frame++
    }
    check(g.stage == Stage.WON) { "level=$n fps=$fps stage=${g.stage} tiles=${g.tiles.size} x=${g.x} y=${g.y}" }
    check(g.remaining == 0 && g.stars in 2..3)
    check((g.goal != Goal.CLEAR) || g.tiles.isEmpty())
}

private fun lostLives() {
    val g = Arcade(20)
    repeat(3) {
        g.launch()
        g.x = 32f
        g.y = Arcade.FLOOR-10f
        g.vx = 0f
        g.vy = g.speed
        g.advance(.2f)
        check(g.lives == 2-it)
    }
    check(g.stage == Stage.LOST)
    check(g.checkpoint() == null && g.stars == 0)
}
