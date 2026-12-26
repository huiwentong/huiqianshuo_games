package dev.local.balloons.registry

import dev.local.balloons.BalloonGameEntry
import dev.local.gameapi.GameEntry

object GameRegistry {
    val games = listOf<GameEntry>(
        BalloonGameEntry,
        dev.local.games.gmatch3.Entry,
        dev.local.games.gbrick.Entry,
        dev.local.games.gskyfighter.Entry,
        dev.local.games.gsmartdraw.Entry,
        dev.local.games.gbabypuzzle.Entry,
        dev.local.games.gtank.Entry,
        // game-entry-anchor
    ).filter { it.enabled }
}
