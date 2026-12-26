package dev.local.games.gbrick

import kotlin.math.*

fun main() {
    val layouts = mutableSetOf<String>()
    for (n in 1..Arcade.LAST) {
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
