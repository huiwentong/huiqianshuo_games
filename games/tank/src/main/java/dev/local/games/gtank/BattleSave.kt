package dev.local.games.gtank

import dev.local.gameapi.Checkpoint
import dev.local.gameapi.finite
import dev.local.gameapi.intIn
import java.io.DataInputStream

// No gestures or audio/particle state survive leaving a battle.
internal fun Arena.checkpoint(countdown: Int): String? {
    if (result != null) return null
    return Checkpoint.encode("tank/1") {
        writeUTF(mode.name)
        writeInt(level)
        writeInt(countdown)
        writeUTF(tiles.concatToString())
        writeInt(ticks)
        writeInt(phase)
        writeInt(wave)
        writeInt(waveDelay)
        writeInt(kills)
        writeInt(hits)
        writeInt(volleys)
        writeInt(destroyed)
        bases.forEach { writeInt(it.hp) }
        writeInt(tanks.size)
        for (tank in tanks) {
            writeInt(tank.team)
            writeInt(tank.home)
            writeUTF(tank.kind.name)
            writeFloat(tank.x)
            writeFloat(tank.y)
            writeFloat(tank.facing.x)
            writeFloat(tank.facing.y)
            writeInt(tank.waypoint)
            writeInt(tank.hp)
            writeInt(tank.recovery)
            writeInt(tank.shield)
            writeInt(tank.cooldown)
            writeInt(tank.wait)
        }
        writeInt(shots.size)
        for (shot in shots) {
            writeInt(shot.team)
            writeFloat(shot.x)
            writeFloat(shot.y)
            writeFloat(shot.facing.x)
            writeFloat(shot.facing.y)
        }
    }
}

private fun DataInputStream.vector() = Vector(finite(),finite()).also {
    require(it.length in .999f..1.001f)
}

internal fun loadBattle(value: String?, fields: List<Field>, unlocked: Int) =
    Checkpoint.decode(value, "tank/1") {
        val mode = Mode.valueOf(readUTF())
        val level = intIn(fields.indices)
        require(mode != Mode.TEAM || level < unlocked)
        val countdown = intIn(0..3000)
        require(countdown % STEP_MS == 0)
        val arena = Arena(mode, level, fields[level])
        val tiles = readUTF()
        require(tiles.length == CELLS)
        for (i in tiles.indices) {
            val original = arena.tiles[i]
            require(tiles[i] == original || (original == 'b' && tiles[i] == '.'))
            arena.tiles[i] = tiles[i]
        }
        arena.ticks = intIn(0..Int.MAX_VALUE)
        arena.phase = intIn(0 until STEPS)
        arena.wave = intIn(0..3)
        arena.waveDelay = intIn(0..59)
        arena.kills = readInt()
        arena.hits = readInt()
        arena.volleys = readInt()
        arena.destroyed = readInt()
        for (base in arena.bases) base.hp = intIn(1..base.hp)
        repeat(intIn(2..8)) { index ->
            val team = intIn(0..2)
            val home = intIn(0 until CELLS)
            val kind = Kind.valueOf(readUTF())
            val tank = if (index < 2) {
                arena.tanks[index].also {
                    require(team == it.team && kind == Kind.PLAYER && home == it.home)
                }
            } else {
                require(team == 2 && kind != Kind.PLAYER)
                Tank(team, home, W, kind).also { arena.tanks.add(it) }
            }
            tank.x = finite()
            tank.y = finite()
            require(tank.x >= 0 && tank.x < W && tank.y >= 0 && tank.y < H)
            tank.facing = vector()
            tank.waypoint = intIn(0 until CELLS)
            tank.hp = intIn(0..kind.armor)
            tank.recovery = intIn(0..60)
            tank.shield = intIn(0..40)
            tank.cooldown = intIn(0..kind.reload)
            tank.wait = intIn(0..kind.step)
        }
        repeat(intIn(0..512)) {
            arena.shots += Shot(intIn(0..2), finite(), finite(), vector())
        }
        arena to countdown
    }
