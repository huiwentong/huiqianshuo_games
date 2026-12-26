package dev.local.balloons.registry

import dev.local.balloons.BalloonGameEntry
import dev.local.gameapi.GameEntry

object GameRegistry {
    val games = listOf<GameEntry>(
        BalloonGameEntry,
        // game-entry-anchor
    ).filter { it.enabled }
}
