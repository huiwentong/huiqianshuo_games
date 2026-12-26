package dev.local.games.gsnake

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = false
    override val info = GameInfo(
        id = "snake",
        name = "贪吃蛇",
        icon = R.drawable.snake_icon,
        backdrop = R.drawable.snake_backdrop,
        tagline = "开发预览"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
