package dev.local.games.gbrick

import kotlin.math.*

fun main() {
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
        val g = Arcade(n)
        check(g.tiles.isNotEmpty())
        check(layouts.add(g.tiles.joinToString { "${it.x}:${it.y}:${it.hits}" }))
        g.launch()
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
        while (g.stage == Stage.RUNNING && frame < 60*300) {
            g.move(g.x+sin(frame*.15f)*21)
            g.advance(1/60f)
            check(abs(hypot(g.vx,g.vy)-g.speed)<.05f)
            frame++
        }
        check(g.stage == Stage.WON) { "level=$n stage=${g.stage} tiles=${g.tiles.size} x=${g.x} y=${g.y}" }
        check(g.tiles.isEmpty())
    }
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
    println("PASS 20 levels, collision speed, pause, powerups and lost lives")
}
