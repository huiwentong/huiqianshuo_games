package dev.local.games.gskyfighter

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.Base64

internal enum class Page { BASE, READY, PLAY, PAUSE, RESTART, WIN, LOSS, GUIDE, RECORDS }

/** Keep the current run separate from the pilot's permanent records. */
internal class Campaign(val pilot: Pilot, saved: String?, recordsOnly: Boolean = false) {
    var flight: Flight? = if (recordsOnly) null else restore(saved)
    var page = when {
        recordsOnly -> Page.RECORDS
        flight != null -> Page.READY
        else -> Page.BASE
    }
        private set
    private var previous = Page.BASE

    fun navigate(next: Page) {
        if (next == Page.RESTART) previous = page
        if (next == Page.BASE && flight?.done == true) advance()
        page = next
        flight?.release()
    }

    fun cancelRestart() = previous

    fun launch(fresh: Boolean, height: Float, scale: Float) {
        if (fresh || flight == null) flight = Flight(pilot,height,pixelScale=scale)
        else if (flight?.done == true) advance()
        flight?.pixelScale = scale
    }

    private fun advance() {
        val f = checkNotNull(flight)
        flight = Flight(pilot, f.height, f.level + if (f.won) 1 else 0,
            if (f.won) f.score else f.carried, pixelScale = f.pixelScale)
    }

    fun buy(part: Upgrade) {
        val old = pilot.maxHp
        pilot.buy(part)
        flight?.let { it.hp += pilot.maxHp - old }
    }

    // Versioned, explicit binary fields; no object deserialization or stored input callbacks.
    fun checkpoint(): String? {
        val f = flight ?: return null
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            with(out) {
                writeInt(2)
                writeInt(if (f.won) f.level + 1 else f.level)
                writeInt(if (f.won) f.score else f.carried)
                writeFloat(f.height)
                writeBoolean(!f.done)
                if (f.done) return@use
                writeInt(f.seed)
                writeInt(f.tick)
                writeInt(f.score)
                writeInt(f.kills)
                writeFloat(f.hp)
                writeFloat(f.plane.x)
                writeFloat(f.plane.y)
                writeInt(f.immune)
                writeInt(f.parry)
                writeInt(f.skill?.ordinal ?: -1)
                writeInt(f.buffs.size)
                for ((pack, end) in f.buffs) {
                    writeInt(pack.ordinal)
                    writeInt(end)
                }
                writeInt(f.enemies.size)
                for (e in f.enemies) {
                    writeInt(e.kind.ordinal)
                    writeFloat(e.x)
                    writeFloat(e.y)
                    writeFloat(e.hp)
                    writeFloat(e.trigger)
                    writeBoolean(e.parent != null)
                    writeInt(e.slot)
                    writeInt(e.age)
                    writeInt(e.refill)
                    writeInt(e.contactDelay)
                    writeBoolean(e.tracking)
                }
                writeInt(f.shots.size)
                for (s in f.shots) {
                    writeFloat(s.x)
                    writeFloat(s.y)
                    writeFloat(s.dx)
                    writeFloat(s.dy)
                    writeFloat(s.damage)
                    writeBoolean(s.friendly)
                }
                writeInt(f.drops.size)
                for (d in f.drops) {
                    writeFloat(d.x)
                    writeFloat(d.y)
                    writeInt(d.pack.ordinal)
                }
            }
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    private fun restore(saved: String?): Flight? {
        // Legacy profiles only knew the highest stage. Do not infer a run score from the record.
        if (!saved.isNullOrEmpty()) {
            val oldStage = pilot.stage
            val decoded = runCatching {
                require(saved.length <= 1_000_000)
                DataInputStream(ByteArrayInputStream(Base64.getDecoder().decode(saved))).use { input ->
                    val restored = input.readFlight(pilot)
                    require(input.available() == 0)
                    restored
                }
            }.getOrNull()
            if (decoded != null) return decoded
            pilot.stage = oldStage
        }
        return if (pilot.stage > 0) Flight(pilot,640f,pilot.stage) else null
    }

    private fun DataInputStream.count() = readInt().also { require(it in 0..16384) }
    private fun DataInputStream.number() = readFloat().also { require(it.isFinite()) }

    private fun DataInputStream.readFlight(profile: Pilot): Flight {
        val version = readInt().also { require(it in 1..2) }
        val level = readInt().also { require(it > 0) }
        val carried = readInt().also { require(it >= 0) }
        val height = number().also { require(it in 560f..900f) }
        if (!readBoolean()) return Flight(profile,height,level,carried)
        val f = Flight(profile,height,level,carried,seed=readInt())
        f.tick = readInt().also { require(it >= 0) }
        f.score = readInt().also { require(it >= carried) }
        // V1 mixed kills and pickups in the score, so it cannot supply an exact count.
        if (version >= 2) f.restoreKills(readInt())
        f.hp = number().also { require(it > 0 && it <= profile.maxHp) }
        f.plane.x = number()
        f.plane.y = number()
        f.immune = readInt()
        f.parry = readInt()
        f.skill = readInt().let { if (it == -1) null else Pack.entries[it] }
        repeat(count()) { f.buffs.add(Pack.entries[readInt()] to readInt()) }
        f.enemies.clear()
        repeat(count()) {
            val kind = Kind.entries[readInt()]
            val x = number()
            val y = number()
            val hp = number()
            val trigger = number()
            val parent = if (readBoolean()) checkNotNull(f.boss) else null
            val slot = readInt()
            val e = if (kind.boss) {
                require(f.boss?.kind == kind)
                checkNotNull(f.boss).apply { this.x = x; this.y = y }
            } else Enemy(kind,x,y,trigger,parent,slot,level)
            e.hp = hp
            e.age = readInt()
            e.refill = readInt()
            e.contactDelay = readInt()
            e.tracking = readBoolean()
            f.enemies.add(e)
        }
        require(!f.done && f.enemies.count { it.kind.boss } == if (f.bossRound) 1 else 0)
        repeat(count()) { f.shots.add(Shot(number(),number(),number(),number(),number(),readBoolean())) }
        repeat(count()) { f.drops.add(Drop(number(),number(),Pack.entries[readInt()])) }
        return f
    }
}
