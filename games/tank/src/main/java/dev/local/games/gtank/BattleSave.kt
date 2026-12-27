package dev.local.games.gtank

import dev.local.gameapi.Checkpoint
import dev.local.gameapi.finite
import dev.local.gameapi.intIn
import java.io.DataInputStream

// No gestures or audio/particle state survive leaving a battle.
internal fun Arena.checkpoint(countdown: Int): String? {
    if (result != null) return null
    return Checkpoint.encode("tank/2") {
        writeUTF(mode.name)
        writeInt(level)
        writeInt(countdown)
        writeUTF(tiles.concatToString())
        writeInt(ticks)
        writeInt(phase)
        writeInt(wave)
        writeInt(waveDelay)
        writeInt(sent)
        writeInt(nextBatch)
        writeInt(baseGuardUntil)
        writeInt(pickups)
        for (supply in supplies) {
            writeUTF(supply.boost.name)
            writeInt(supply.readyAt)
        }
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
            writeInt(tank.repair)
            writeInt(tank.cover)
            writeUTF(tank.lastPickup?.name.orEmpty())
            writeInt(tank.pickedAt)
            tank.buffs.forEach { writeInt(it) }
        }
        writeInt(shots.size)
        for (shot in shots) {
            writeInt(shot.team)
            writeFloat(shot.x)
            writeFloat(shot.y)
            writeFloat(shot.facing.x)
            writeFloat(shot.facing.y)
            writeInt(shot.damage)
        }
    }
}

private fun DataInputStream.vector() = Vector(finite(),finite()).also {
    require(it.length in .999f..1.001f)
}

internal fun loadBattle(value: String?, fields: List<Field>, unlocked: Int) =
    readBattle(value, fields, unlocked, 2) ?: readBattle(value, fields, unlocked, 1)

private fun readBattle(value: String?, fields: List<Field>, unlocked: Int, version: Int) =
    Checkpoint.decode(value, "tank/$version") {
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
            // Old maps used plain ground where the new terrain and supply tiles stand.
            if (version == 1 && tiles[i] == '.' && original in GROUND) continue
            require(tiles[i] == original || (original == 'b' && tiles[i] == '.'))
            arena.tiles[i] = tiles[i]
        }
        arena.ticks = intIn(0..Int.MAX_VALUE)
        arena.phase = intIn(0 until STEPS)
        arena.wave = intIn(0..arena.plan.waves)
        arena.waveDelay = intIn(0..4 * TICKS_PER_SECOND)
        if (version >= 2) {
            arena.sent = intIn(0..arena.plan.size(arena.wave))
            arena.nextBatch = readInt()
            arena.baseGuardUntil = readInt()
            arena.pickups = readInt()
            for (supply in arena.supplies) {
                supply.boost = Boost.valueOf(readUTF())
                supply.readyAt = readInt()
            }
        } else if (arena.team && arena.wave > 0) {
            // Legacy waves released all enemies at once.
            arena.sent = 2 + level / 3
            arena.nextBatch = arena.ticks + arena.waveDelay
            arena.waveDelay = 0
        }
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
            if (version >= 2) {
                tank.repair = intIn(0..TICKS_PER_SECOND)
                tank.cover = intIn(0..4 * TICKS_PER_SECOND)
                tank.lastPickup = readUTF().takeIf { it.isNotEmpty() }?.let { Boost.valueOf(it) }
                tank.pickedAt = readInt()
                for (boost in Boost.entries) {
                    tank.buffs[boost.ordinal] = intIn(0..boost.seconds * TICKS_PER_SECOND)
                }
            }
        }
        repeat(intIn(0..512)) {
            arena.shots += Shot(intIn(0..2), finite(), finite(), vector(), if (version >= 2) intIn(1..2) else 1)
        }
        arena to countdown
    }
