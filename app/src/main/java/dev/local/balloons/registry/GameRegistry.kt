package dev.local.balloons.registry

import dev.local.balloons.BalloonGameEntry
import dev.local.gameapi.GameEntry

object GameRegistry {
    val games = listOf<GameEntry>(
        BalloonGameEntry,
        dev.local.games.gsnake.Entry,
        dev.local.games.gmatch3.Entry,
        dev.local.games.gbrick.Entry,
        dev.local.games.gskyfighter.Entry,
        // game-entry-anchor
    ).filter { it.enabled }
}
