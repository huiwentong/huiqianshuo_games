package dev.local.balloons.registry

import dev.local.balloons.BalloonGameEntry
import dev.local.gameapi.GameEntry

object GameRegistry {
    val games: List<GameEntry> = listOf(BalloonGameEntry)
}
