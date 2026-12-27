package dev.local.games.gtank

internal const val GROUND = ".margs"
internal const val HQ_ARMOR = 24
internal const val TICKS_PER_SECOND = 20

// Level is zero-based. Waves are numbered from 1 on screen and in the schedule.
internal class Campaign(level: Int) {
    private val tier = level / 3
    private val extra = level % 3
    val waves = 5 + tier
    val cap = 3 + tier
    val total = waves * (6 + tier) + extra
    fun size(wave: Int) = 6 + tier + if (wave <= extra) 1 else 0
}

internal enum class Boost(val title: String, val seconds: Int, val detail: String) {
    SHIELD("护盾", 6, "免疫炮弹伤害"),
    RAPID("速射", 10, "每秒发射四轮"),
    SPREAD("散射", 10, "每轮射出三发"),
    POWER("重炮", 10, "单发造成双倍伤害"),
    DASH("疾驰", 10, "移动速度提高 40%");

    val icon get() = 4 + ordinal
}

internal class Supply(val pos: Int, var boost: Boost) {
    var readyAt = 0

    fun collect(tank: Tank, now: Int) {
        tank.lastPickup = boost
        tank.pickedAt = now
        tank.buffs[boost.ordinal] = boost.seconds * TICKS_PER_SECOND
        if (boost == Boost.RAPID) tank.cooldown = minOf(tank.cooldown, 4)
        readyAt = now + 14 * TICKS_PER_SECOND
        boost = Boost.entries[(boost.ordinal + 1) % Boost.entries.size]
    }
}

internal fun createSupplies(tiles: CharArray, level: Int): List<Supply> {
    // Reflected pairs start with the same token, independently cycling after collection.
    val positions = tiles.indices.filter { tiles[it] == 's' }
    return positions.mapIndexed { index, pos ->
        Supply(pos, Boost.entries[(level + index / 2 + 1) % Boost.entries.size])
    }
}
