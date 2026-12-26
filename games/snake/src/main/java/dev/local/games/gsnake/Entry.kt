package dev.local.games.gsnake

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = true
    override val info = GameInfo(
        id = "snake",
        name = "贪吃蛇",
        icon = R.drawable.snake_icon,
        backdrop = R.drawable.snake_backdrop,
        tagline = "滑动采果，越吃越长"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
